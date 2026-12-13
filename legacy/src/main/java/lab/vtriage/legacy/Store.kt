package lab.vtriage.legacy

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.SecureRandom
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import lab.vtriage.core.Evaluation
import lab.vtriage.core.Protocol
import lab.vtriage.core.RouteDef
import lab.vtriage.core.Starter
import lab.vtriage.core.Validator

@Serializable
data class Snap(val q: String, val qAr: String, val qEn: String, val oAr: List<String>, val oEn: List<String>)

class Rec(
    val id: String, val startedUtc: Long, val durationMs: Long, val routeId: String, val routeAr: String, val routeEn: String,
    val routeColor: Long, val proposedId: String, val overridden: Boolean, val reason: String?, val immediate: Boolean,
    val answersJson: String, val precautions: String, val flags: String, val protocolVersion: Int, val sequence: Int,
) {
    fun answers(): List<Snap> = runCatching { Json.decodeFromString(ListSerializer(Snap.serializer()), answersJson) }.getOrDefault(emptyList())
}

class Version(val version: Int, val json: String, val createdUtc: Long, val note: String, val active: Boolean,
              val approvedBy: String?, val approvedRole: String?, val approvedUtc: Long?) {
    val approved get() = approvedBy != null
    val protocol: Protocol? by lazy { runCatching { Protocol.decode(json) }.getOrNull() }
}

class AuditRow(val atUtc: Long, val type: String, val entity: String, val detail: String, val result: String)

enum class RouteState { OPEN, BUSY, CLOSED }

/** Local SQLite store (framework API only, works on Android 4.4). No patient identifiers are ever stored. */
class Store(ctx: Context, name: String? = "vtriage_kitkat.db") : SQLiteOpenHelper(ctx, name, null, 1) {
    private val clock: () -> Long = System::currentTimeMillis

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE triage(id TEXT PRIMARY KEY, started INTEGER, ended INTEGER, duration INTEGER, route_id TEXT, route_ar TEXT,
            route_en TEXT, route_color INTEGER, proposed_id TEXT, overridden INTEGER, reason TEXT, immediate INTEGER, answers TEXT,
            precautions TEXT, flags TEXT, protocol_version INTEGER, sequence INTEGER)""")
        db.execSQL("CREATE INDEX triage_started ON triage(started)")
        db.execSQL("""CREATE TABLE protocols(version INTEGER PRIMARY KEY, json TEXT, created INTEGER, note TEXT, active INTEGER,
            approved_by TEXT, approved_role TEXT, approved_utc INTEGER, approved_note TEXT)""")
        db.execSQL("CREATE TABLE route_status(route_id TEXT PRIMARY KEY, status TEXT, at INTEGER)")
        db.execSQL("CREATE TABLE audit(id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER, type TEXT, entity TEXT, detail TEXT, result TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    private inline fun <T> Cursor.all(map: (Cursor) -> T): List<T> = use { c -> val out = ArrayList<T>(); while (c.moveToNext()) out += map(c); out }
    private fun Cursor.s(col: String): String? = getColumnIndexOrThrow(col).let { if (isNull(it)) null else getString(it) }
    private fun Cursor.l(col: String): Long = getLong(getColumnIndexOrThrow(col))

    // ---------------------------------------------------------------- audit
    fun audit(type: String, entity: String, detail: String, result: String = "OK") {
        writableDatabase.insert("audit", null, ContentValues().apply {
            put("at", clock()); put("type", type); put("entity", entity); put("detail", detail.take(200)); put("result", result)
        })
    }
    fun auditLog(n: Int = 200): List<AuditRow> = readableDatabase.rawQuery("SELECT * FROM audit ORDER BY id DESC LIMIT $n", null)
        .all { AuditRow(it.l("at"), it.s("type").orEmpty(), it.s("entity").orEmpty(), it.s("detail").orEmpty(), it.s("result").orEmpty()) }

    // ---------------------------------------------------------------- protocol versions
    private fun version(c: Cursor) = Version(
        c.l("version").toInt(), c.s("json").orEmpty(), c.l("created"), c.s("note").orEmpty(), c.l("active") == 1L,
        c.s("approved_by"), c.s("approved_role"), c.s("approved_utc")?.toLongOrNull(),
    )
    fun versions(): List<Version> = readableDatabase.rawQuery("SELECT * FROM protocols ORDER BY version DESC", null).all(::version)
    fun active(): Version? = readableDatabase.rawQuery("SELECT * FROM protocols WHERE active = 1 LIMIT 1", null).all(::version).firstOrNull()

    fun ensureSeeded() {
        if (active() != null) return
        insertVersion(Protocol.encode(Starter.protocol), "starter")
        audit("PROTOCOL_SEED", "protocol", "starter installed")
    }

    private fun insertVersion(json: String, note: String): Int {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = (db.rawQuery("SELECT IFNULL(MAX(version),0) FROM protocols", null).use { it.moveToFirst(); it.getInt(0) }) + 1
            db.execSQL("UPDATE protocols SET active = 0")
            db.insert("protocols", null, ContentValues().apply { put("version", v); put("json", json); put("created", clock()); put("note", note.take(120)); put("active", 1) })
            db.setTransactionSuccessful()
            return v
        } finally { db.endTransaction() }
    }

    /** New active version (unapproved). Refused if the validator finds errors. */
    fun publish(p: Protocol, note: String): Int? {
        if (!Validator.publishable(p)) { audit("PROTOCOL_PUBLISH", "protocol", "rejected: validation errors", "REJECTED"); return null }
        val v = insertVersion(Protocol.encode(p), note)
        audit("PROTOCOL_PUBLISH", "protocol v$v", note.take(120))
        return v
    }

    fun restore(version: Int): Int? = versions().firstOrNull { it.version == version }?.protocol?.let { publish(it, "restored from v$version") }

    fun approve(version: Int, name: String, role: String, note: String) {
        writableDatabase.execSQL("UPDATE protocols SET approved_by = ?, approved_role = ?, approved_utc = ?, approved_note = ? WHERE version = ?",
            arrayOf<Any>(name.trim().take(80), role.trim().take(80), clock(), note.trim().take(200), version))
        audit("PROTOCOL_APPROVE", "protocol v$version", "by ${name.trim().take(40)} (${role.trim().take(40)})")
    }

    // ---------------------------------------------------------------- route status
    fun status(): Map<String, RouteState> = readableDatabase.rawQuery("SELECT * FROM route_status", null)
        .all { (it.s("route_id") ?: "") to (runCatching { RouteState.valueOf(it.s("status") ?: "") }.getOrDefault(RouteState.OPEN)) }.toMap()
    fun setStatus(routeId: String, s: RouteState) {
        writableDatabase.insertWithOnConflict("route_status", null, ContentValues().apply { put("route_id", routeId); put("status", s.name); put("at", clock()) },
            SQLiteDatabase.CONFLICT_REPLACE)
        audit("ROUTE_STATUS", routeId, s.name)
    }

    // ---------------------------------------------------------------- triage records
    private fun rec(c: Cursor) = Rec(
        c.s("id").orEmpty(), c.l("started"), c.l("duration"), c.s("route_id").orEmpty(), c.s("route_ar").orEmpty(), c.s("route_en").orEmpty(),
        c.l("route_color"), c.s("proposed_id").orEmpty(), c.l("overridden") == 1L, c.s("reason"), c.l("immediate") == 1L,
        c.s("answers").orEmpty(), c.s("precautions").orEmpty(), c.s("flags").orEmpty(), c.l("protocol_version").toInt(), c.l("sequence").toInt(),
    )

    fun range(from: Long, to: Long): List<Rec> =
        readableDatabase.rawQuery("SELECT * FROM triage WHERE started >= ? AND started < ? ORDER BY started DESC", arrayOf("$from", "$to")).all(::rec)
    fun recent(n: Int): List<Rec> = readableDatabase.rawQuery("SELECT * FROM triage ORDER BY started DESC LIMIT $n", null).all(::rec)
    fun countsSince(t: Long): Map<String, Int> = readableDatabase.rawQuery("SELECT route_id, COUNT(*) FROM triage WHERE started >= ? GROUP BY route_id", arrayOf("$t"))
        .all { it.getString(0) to it.getInt(1) }.toMap()

    /** Saves a finished triage. Re-saving the same session id is ignored, so a double tap never creates two records. */
    fun save(id: String, startedUtc: Long, durationMs: Long, version: Int, p: Protocol, e: Evaluation, answers: Map<String, List<String>>,
             final: RouteDef, reason: String?): Rec {
        readableDatabase.rawQuery("SELECT * FROM triage WHERE id = ?", arrayOf(id)).all(::rec).firstOrNull()?.let { return it }
        val snaps = e.path.mapNotNull { qid ->
            val q = p.question(qid) ?: return@mapNotNull null
            val chosen = answers[qid].orEmpty().mapNotNull { oid -> q.options.firstOrNull { it.id == oid } }
            if (chosen.isEmpty()) null else Snap(qid, q.text.of(true), q.text.of(false), chosen.map { it.label.of(true) }, chosen.map { it.label.of(false) })
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val seq = db.rawQuery("SELECT IFNULL(MAX(sequence),0) FROM triage WHERE started >= ?", arrayOf("${startOfToday()}")).use { it.moveToFirst(); it.getInt(0) } + 1
            db.insert("triage", null, ContentValues().apply {
                put("id", id); put("started", startedUtc); put("ended", clock()); put("duration", durationMs)
                put("route_id", final.id); put("route_ar", final.name.of(true)); put("route_en", final.name.of(false)); put("route_color", final.color)
                put("proposed_id", e.route.id); put("overridden", if (final.id != e.route.id) 1 else 0); put("reason", reason?.take(80))
                put("immediate", if (e.immediate) 1 else 0)
                put("answers", Json.encodeToString(ListSerializer(Snap.serializer()), snaps))
                put("precautions", (e.precautions + final.precautions).distinct().joinToString(","))
                put("flags", e.flags.joinToString("|") { it.of(true) + "~" + it.of(false) })
                put("protocol_version", version); put("sequence", seq)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        if (final.id != e.route.id) audit("ROUTE_CHANGED", "triage ${id.take(8)}", "${e.route.id} → ${final.id}: ${reason.orEmpty().take(60)}")
        return range(0, Long.MAX_VALUE).first { it.id == id }
    }

    fun wipeRecords() { writableDatabase.delete("triage", null, null); audit("RECORDS_CLEARED", "triage", "all records deleted") }
    fun deleteBefore(t: Long): Int = writableDatabase.delete("triage", "started < ?", arrayOf("$t")).also { audit("RECORDS_PURGED", "triage", "$it older records deleted") }

    companion object {
        fun newId() = UUID.randomUUID().toString()
        fun startOfToday(): Long = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

/** Settings and admin PIN (SharedPreferences). */
class Settings(ctx: Context) {
    private val sp = ctx.getSharedPreferences("vtriage_kitkat", Context.MODE_PRIVATE)
    var arabic: Boolean get() = sp.getBoolean("ar", true); set(v) { sp.edit().putBoolean("ar", v).apply() }
    var preset: String get() = sp.getString("preset", "nightward") ?: "nightward"; set(v) { sp.edit().putString("preset", v).apply() }
    var primary: Long? get() = sp.getLong("primary", 0L).takeIf { it != 0L }; set(v) { sp.edit().putLong("primary", v ?: 0L).apply() }
    var textScale: Float get() = sp.getFloat("scale", 1f); set(v) { sp.edit().putFloat("scale", v).apply() }
    var motion: Boolean get() = sp.getBoolean("motion", true); set(v) { sp.edit().putBoolean("motion", v).apply() }
    var haptics: Boolean get() = sp.getBoolean("haptics", true); set(v) { sp.edit().putBoolean("haptics", v).apply() }
    var showRecent: Boolean get() = sp.getBoolean("recent", true); set(v) { sp.edit().putBoolean("recent", v).apply() }
    var title: String get() = sp.getString("title", "") ?: ""; set(v) { sp.edit().putString("title", v).apply() }
    var institution: String get() = sp.getString("inst", "") ?: ""; set(v) { sp.edit().putString("inst", v).apply() }

    // ---- PIN: PBKDF2WithHmacSHA1 (the strongest PBKDF2 on API 19), random salt, lockout after 5 failures
    val pinSet get() = sp.contains("pin")
    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        sp.edit().putString("pin", hex(derive(pin, salt))).putString("salt", hex(salt)).putInt("fails", 0).putLong("lock", 0).apply()
    }
    fun lockedFor(now: Long = System.currentTimeMillis()): Long = (sp.getLong("lock", 0) - now).coerceAtLeast(0)
    fun verify(pin: String, now: Long = System.currentTimeMillis()): Boolean {
        if (lockedFor(now) > 0) return false
        val salt = unhex(sp.getString("salt", "") ?: "")
        val ok = java.security.MessageDigest.isEqual(unhex(sp.getString("pin", "") ?: ""), derive(pin, salt))
        val fails = if (ok) 0 else sp.getInt("fails", 0) + 1
        val lock = if (fails >= 5) now + minOf(30_000L shl (fails - 5).coerceAtMost(5), 15 * 60_000L) else 0L
        sp.edit().putInt("fails", fails).putLong("lock", lock).apply()
        return ok
    }
    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
