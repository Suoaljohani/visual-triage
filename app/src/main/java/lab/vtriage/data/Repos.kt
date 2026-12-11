package lab.vtriage.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import lab.vtriage.domain.policy.Evaluation
import lab.vtriage.domain.policy.Finding
import lab.vtriage.domain.policy.PolicyKind
import lab.vtriage.domain.policy.PolicyPackage
import lab.vtriage.domain.policy.PolicyValidator
import lab.vtriage.domain.policy.ValidationReport
import lab.vtriage.domain.screening.Draft
import lab.vtriage.domain.screening.Mode

private val J = Json { encodeDefaults = true }

data class LoadedPolicy(val entity: PolicyVersionEntity, val pkg: PolicyPackage, val report: ValidationReport)

sealed interface ActivationResult {
    data object Activated : ActivationResult
    data class Refused(val reason: String) : ActivationResult
}

class PolicyRepo(
    private val context: Context?,
    private val db: OpsDb,
    private val audit: AuditLog,
    private val validator: PolicyValidator,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.policies()
    private val mutex = Mutex()
    @Volatile private var demoCache: LoadedPolicy? = null

    val versions: Flow<List<PolicyVersionEntity>> = dao.observeAll()

    /**
     * The active CLINICAL policy, re-validated on every read (dates can expire while installed).
     * Anything not clinically activatable at read time yields null → clinical mode locked (fail closed).
     */
    val activeClinical: Flow<LoadedPolicy?> = dao.observeActive().map { e -> e?.let { load(it) }?.takeIf { it.report.clinicallyActivatable } }

    /** One-shot read; re-validates (dates/trust may have changed since activation). */
    suspend fun activeClinicalNow(): LoadedPolicy? = dao.active()?.let { load(it) }?.takeIf { it.report.clinicallyActivatable }

    suspend fun load(e: PolicyVersionEntity): LoadedPolicy? = withContext(Dispatchers.Default) {
        val (report, pkg) = validator.validateEnvelopeText(e.payloadJson)
        pkg?.let { LoadedPolicy(e, it, report) }
    }

    /** Bundled SYNTHETIC fixture. Loaded for demo/training only; it can never become the clinical policy. */
    suspend fun demo(): LoadedPolicy = mutex.withLock {
        demoCache ?: run {
            val text = withContext(Dispatchers.IO) { requireNotNull(context).assets.open("policy/demo-fictional-policy.json").bufferedReader().use { it.readText() } }
            demoFromText(text)
        }.also { demoCache = it }
    }

    suspend fun demoFromText(text: String): LoadedPolicy {
        val (report, pkg) = validator.validateEnvelopeText(text)
        requireNotNull(pkg) { "demo fixture malformed: ${report.findings}" }
        check(pkg.kind == PolicyKind.DEMO_FICTIONAL) { "bundled fixture must be DEMO_FICTIONAL" }
        val e = entity(pkg, report, text, "BUNDLED_DEMO")
        if (dao.insert(e) != -1L) audit.record("POLICY_FIXTURE_REGISTERED", e.id, "synthetic demo fixture", if (report.structurallyValid) "VALID" else "INVALID")
        return LoadedPolicy(dao.byId(e.id) ?: e, pkg, report)
    }

    /** Import a package file. Malformed content is rejected and audited; parsed content is stored immutably for review. */
    suspend fun import(text: String): ValidationReport {
        val (report, pkg) = validator.validateEnvelopeText(text)
        if (pkg == null) { audit.record("POLICY_IMPORT", "file", report.findings.firstOrNull()?.code ?: "MALFORMED", "REJECTED"); return report }
        val e = entity(pkg, report, text, "IMPORTED_FILE")
        val inserted = dao.insert(e) != -1L
        audit.record("POLICY_IMPORT", e.id, "trust=${report.trust} dates=${report.dates} errors=${report.errors.size}", if (inserted) "STORED" else "DUPLICATE")
        return report
    }

    /**
     * Activation gate. A local PIN session is necessary for the ACTION but is never sufficient:
     * the package itself must be clinical, structurally valid, in date, and signed by a facility
     * trust anchor provisioned outside this app. No self-approval path exists.
     */
    suspend fun activate(id: String, adminRecentlyAuthenticated: Boolean): ActivationResult {
        val e = dao.byId(id) ?: return ActivationResult.Refused("not found")
        if (!adminRecentlyAuthenticated) return refuse(id, "administrator re-authentication required")
        val loaded = load(e) ?: return refuse(id, "package no longer parses")
        val r = loaded.report
        if (r.kind != PolicyKind.CLINICAL) return refuse(id, "synthetic/demo package can never be clinical")
        if (!r.structurallyValid) return refuse(id, "validation errors: ${r.errors.size}")
        if (r.trust != lab.vtriage.domain.policy.TrustStatus.VERIFIED) return refuse(id, "signature not verified (${r.trust})")
        if (r.dates != lab.vtriage.domain.policy.DateStatus.VALID) return refuse(id, "dates ${r.dates}")
        dao.activateAtomically(id)
        audit.record("POLICY_ACTIVATE", id, "hash=${e.hash.take(12)}", "ACTIVATED")
        return ActivationResult.Activated
    }

    private suspend fun refuse(id: String, why: String): ActivationResult {
        audit.record("POLICY_ACTIVATE", id, why, "REFUSED"); return ActivationResult.Refused(why)
    }

    private fun entity(pkg: PolicyPackage, r: ValidationReport, text: String, origin: String) = PolicyVersionEntity(
        id = "${pkg.policyId}@${pkg.version}#${r.hash!!.take(12)}", policyId = pkg.policyId, version = pkg.version, hash = r.hash,
        kind = pkg.kind.name, schemaVersion = pkg.schemaVersion, payloadJson = text, importedUtc = clock(), origin = origin,
        trust = r.trust.name, dateStatus = r.dates.name,
        findingsJson = J.encodeToString(ListSerializer(FindingDto.serializer()), r.findings.map { FindingDto(it.severity.name, it.code, it.where, it.detail) }),
        errorCount = r.errors.size,
    )

    fun findings(e: PolicyVersionEntity): List<Finding> = runCatching {
        J.decodeFromString(ListSerializer(FindingDto.serializer()), e.findingsJson).map { Finding(lab.vtriage.domain.policy.Severity.valueOf(it.s), it.c, it.w, it.d) }
    }.getOrDefault(emptyList())
}

@kotlinx.serialization.Serializable
data class FindingDto(val s: String, val c: String, val w: String, val d: String)

/**
 * Finalization of screening sessions. Clinical sessions go to [OpsDb]; demo/training sessions go to
 * the physically separate [TrainingDb]. There is no API that moves a record between them.
 */
class ScreeningRepo(private val ops: OpsDb, private val training: TrainingDb, private val audit: AuditLog, private val clock: () -> Long = System::currentTimeMillis) {

    suspend fun finalize(draft: Draft, eval: Evaluation, elapsedNowMs: Long, policy: PolicyVersionEntity): String {
        val end = clock()
        val elapsed = (elapsedNowMs - draft.startedElapsedMs).coerceAtLeast(0)
        return when (draft.mode) {
            Mode.CLINICAL -> {
                require(policy.kind == PolicyKind.CLINICAL.name && policy.active) { "clinical session requires the active clinical policy" }
                require(policy.hash == draft.policyHash) { "policy changed during session" }
                val id = UUID.randomUUID().toString()
                val s = SessionEntity(id, Mode.CLINICAL.name, draft.startedUtc, end, draft.zoneOffsetMin, elapsed,
                    if (eval.completeness.complete) "CONFIRMED" else "INCOMPLETE_CONFIRMED", policy.policyId, policy.version, policy.hash, draft.token)
                val answers = draft.answers.map { (q, c) -> AnswerEntity(id, q, c, draft.recordedUtc[q] ?: end) }
                val result = ResultEntity(id, eval.completeness.complete, eval.score, eval.threshold, eval.urgent.name, eval.precautions.joinToString(","),
                    eval.precautionsIndeterminate, eval.destination?.key, eval.destinationStatus.name, traceJson(eval), policy.hash)
                val saved = ops.sessions().finalize(s, answers, result)
                if (saved == id) audit.record("SESSION_CONFIRM", "session", "policy=${policy.hash.take(12)}", s.status)
                saved
            }
            Mode.DEMO -> {
                // Idempotent like the clinical path: one draft token → at most one training record.
                training.training().byToken(draft.token)?.let { return it.id }
                val id = UUID.randomUUID().toString()
                val ins = training.training().insert(TrainingSessionEntity(id, "DEMO_SCREENING", null, draft.startedUtc, end, draft.zoneOffsetMin, elapsed,
                    J.encodeToString(MapSerializer(String.serializer(), String.serializer()), draft.answers), eval.urgent.name, eval.destination?.key, eval.score,
                    eval.completeness.complete, null, null, eval.policyId, eval.policyHash, draft.token))
                if (ins == -1L) training.training().byToken(draft.token)?.id ?: error("training record conflict") else id
            }
        }
    }

    suspend fun recordAbort(draft: Draft) {
        if (draft.mode == Mode.CLINICAL) audit.record("SESSION_ABORT", "session", "answers=${draft.answers.size}", "ABORTED")
    }

    companion object {
        fun traceJson(e: Evaluation) = J.encodeToString(ListSerializer(TraceDto.serializer()), e.trace.map { TraceDto(it.ruleId, it.kind, it.outcome.name, it.inputs) })
        fun parseTrace(s: String): List<TraceDto> = runCatching { J.decodeFromString(ListSerializer(TraceDto.serializer()), s) }.getOrDefault(emptyList())
        fun parseAnswers(s: String): Map<String, String> = runCatching { J.decodeFromString(MapSerializer(String.serializer(), String.serializer()), s) }.getOrDefault(emptyMap())
    }
}

@kotlinx.serialization.Serializable
data class TraceDto(val rule: String, val kind: String, val outcome: String, val inputs: List<String>)

enum class RoomState { AVAILABLE, OCCUPIED, CLEANING, UNAVAILABLE, UNKNOWN }

class RoomsRepo(private val db: OpsDb, private val audit: AuditLog, private val clock: () -> Long = System::currentTimeMillis) {
    val rooms: Flow<List<RoomEntity>> = db.rooms().observeAll()
    fun room(id: String) = db.rooms().observe(id)
    fun events(id: String) = db.rooms().observeEvents(id)

    /** Manual, per-device status. Never an input to clinical evaluation. */
    suspend fun setState(id: String, s: RoomState, reason: String?) {
        if (db.rooms().changeState(id, s.name, clock(), "local-operator", reason)) audit.record("ROOM_STATE", id, s.name, "OK")
    }

    /** ILLUSTRATIVE schematic, clearly flagged — NOT the hospital plan (no room plan was supplied). */
    suspend fun seedIllustrative() {
        val t = clock()
        val sample = listOf(
            RoomEntity("G01", "منطقة عامة", "General area", "general", 0, 0, 2, 1, RoomState.UNKNOWN.name, t, true),
            RoomEntity("R01", "منطقة تنفسية", "Respiratory area", "respiratory", 2, 0, 2, 1, RoomState.UNKNOWN.name, t, true),
            RoomEntity("I01", "غرفة عزل 1", "Isolation room 1", "isolation", 4, 0, 1, 1, RoomState.UNKNOWN.name, t, true),
            RoomEntity("I02", "غرفة عزل 2", "Isolation room 2", "isolation", 5, 0, 1, 1, RoomState.UNKNOWN.name, t, true),
            RoomEntity("F01", "المسار السريع", "Fast track", "fast_track", 0, 2, 2, 1, RoomState.UNKNOWN.name, t, true),
            RoomEntity("C01", "الحالات الحرجة", "Critical bay", "critical", 2, 2, 2, 1, RoomState.UNKNOWN.name, t, true),
            RoomEntity("T01", "الإصابات البسيطة", "Minor trauma", "minor_trauma", 4, 2, 2, 1, RoomState.UNKNOWN.name, t, true),
        )
        db.rooms().upsertAll(sample)
        audit.record("ROOM_PLAN", "rooms", "illustrative sample loaded (${sample.size})", "OK")
    }

    suspend fun clearPlan() { db.rooms().wipeEvents(); db.rooms().wipeRooms(); audit.record("ROOM_PLAN", "rooms", "cleared", "OK") }
}

class ReferenceRepo(private val context: Context, private val db: OpsDb, private val audit: AuditLog, private val clock: () -> Long = System::currentTimeMillis) {
    val all = db.references().observeAll()
    suspend fun byId(id: String) = db.references().byId(id)
    fun file(r: ReferenceEntity) = File(context.filesDir, r.relPath)

    /** Copies a user-selected local document into app-private storage. No network, no remote links. */
    suspend fun import(uri: Uri, displayName: String?): Result<ReferenceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cr = context.contentResolver
            val mime = cr.getType(uri) ?: "application/octet-stream"
            require(mime == "application/pdf" || mime.startsWith("text/")) { "unsupported type $mime" }
            val id = UUID.randomUUID().toString()
            val dir = File(context.filesDir, "references").apply { mkdirs() }
            val ext = if (mime == "application/pdf") "pdf" else "txt"
            val out = File(dir, "$id.$ext")
            val md = MessageDigest.getInstance("SHA-256")
            cr.openInputStream(uri).use { input ->
                requireNotNull(input) { "cannot open" }
                out.outputStream().use { o -> val buf = ByteArray(64 * 1024); while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n); o.write(buf, 0, n) } }
            }
            val hash = md.digest().joinToString("") { "%02x".format(it) }
            val pages = if (ext == "pdf") ParcelFileDescriptor.open(out, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use { r -> r.pageCount } } else 1
            val e = ReferenceEntity(id, displayName?.substringBeforeLast('.') ?: "document", "—", "—", hash, pages, mime, "references/${out.name}", "IMPORTED_UNVERIFIED", clock(), out.length())
            if (db.references().insert(e) == -1L) { out.delete(); error("already imported (same hash)") }
            audit.record("REFERENCE_IMPORT", id, "sha=${hash.take(12)} pages=$pages", "STORED")
            e
        }
    }
}
