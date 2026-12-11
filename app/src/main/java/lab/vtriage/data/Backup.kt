package lab.vtriage.data

import androidx.room.withTransaction
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Plaintext content of a backup. Includes both stores; they remain separate tables on restore. */
@Serializable
data class BackupContent(
    val policies: List<PolicyVersionEntity> = emptyList(),
    val sessions: List<SessionEntity> = emptyList(),
    val answers: List<AnswerEntity> = emptyList(),
    val results: List<ResultEntity> = emptyList(),
    val rooms: List<RoomEntity> = emptyList(),
    val roomEvents: List<RoomEventEntity> = emptyList(),
    val references: List<ReferenceEntity> = emptyList(),
    val referenceFiles: Map<String, String> = emptyMap(),   // relPath → base64 (app-private copies)
    val audit: List<AuditEntity> = emptyList(),
    val drafts: List<PolicyDraftEntity> = emptyList(),
    val training: List<TrainingSessionEntity> = emptyList(),
)

/** Authenticated (AAD) but unencrypted header: anyone can see WHAT a file is, nobody can alter it undetected. */
@Serializable
data class BackupManifest(
    val format: String = FORMAT,
    val createdUtc: Long,
    val appVersion: String,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int,
    val salt: String,
    val cipher: String = "AES/GCM/NoPadding",
    val iv: String,
    val plaintextSha256: String,
    val counts: Map<String, Int>,
) { companion object { const val FORMAT = "vtriage-backup/1" } }

sealed class BackupError(msg: String) : Exception(msg) {
    class NotABackup : BackupError("not a V-TRIAGE backup")
    class UnsupportedFormat(f: String) : BackupError("unsupported format $f")
    class WrongPassphraseOrTampered : BackupError("wrong passphrase or file was modified")
    class Corrupt(why: String) : BackupError("integrity check failed: $why")
    class WeakPassphrase : BackupError("passphrase must be at least 12 characters")
}

/**
 * Encrypted backup container (platform JCA only; no custom crypto):
 *   "VTBK\n" + manifestJson + "\n" + ciphertext(GCM, 128-bit tag)
 * Key = PBKDF2-HMAC-SHA256(passphrase, 16-byte salt, 210k) → 256-bit AES key. IV = 12 random bytes.
 * The manifest bytes are bound as AAD, so header edits fail authentication like ciphertext edits.
 */
object BackupCodec {
    private const val MAGIC = "VTBK\n"
    const val ITERATIONS = 210_000
    private val J = Json { encodeDefaults = true; ignoreUnknownKeys = false }

    fun validPassphrase(p: CharArray) = p.size >= 12

    fun counts(c: BackupContent) = mapOf(
        "policies" to c.policies.size, "sessions" to c.sessions.size, "answers" to c.answers.size, "results" to c.results.size,
        "rooms" to c.rooms.size, "roomEvents" to c.roomEvents.size, "references" to c.references.size, "audit" to c.audit.size,
        "drafts" to c.drafts.size, "training" to c.training.size,
    )

    fun encode(content: BackupContent, passphrase: CharArray, appVersion: String, now: Long, out: OutputStream, iterations: Int = ITERATIONS) {
        if (!validPassphrase(passphrase)) throw BackupError.WeakPassphrase()
        val plain = J.encodeToString(BackupContent.serializer(), content).toByteArray(Charsets.UTF_8)
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes); val iv = ByteArray(12).also(rnd::nextBytes)
        val manifest = BackupManifest(createdUtc = now, appVersion = appVersion, iterations = iterations, salt = b64(salt), iv = b64(iv), plaintextSha256 = sha(plain), counts = counts(content))
        val header = J.encodeToString(BackupManifest.serializer(), manifest).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(passphrase, salt, iterations), GCMParameterSpec(128, iv)); updateAAD(header)
        }
        val ct = cipher.doFinal(plain)
        out.write(MAGIC.toByteArray()); out.write(header); out.write('\n'.code); out.write(ct); out.flush()
    }

    /** Reads and authenticates the header only (no passphrase): used to show what a file contains. */
    fun peek(bytes: ByteArray): BackupManifest = split(bytes).first.let { J.decodeFromString(BackupManifest.serializer(), String(it, Charsets.UTF_8)) }

    fun decode(bytes: ByteArray, passphrase: CharArray): Pair<BackupManifest, BackupContent> {
        val (header, ct) = split(bytes)
        val manifest = runCatching { J.decodeFromString(BackupManifest.serializer(), String(header, Charsets.UTF_8)) }.getOrElse { throw BackupError.Corrupt("manifest") }
        if (manifest.format != BackupManifest.FORMAT) throw BackupError.UnsupportedFormat(manifest.format)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(passphrase, unb64(manifest.salt), manifest.iterations), GCMParameterSpec(128, unb64(manifest.iv))); updateAAD(header)
        }
        val plain = try { cipher.doFinal(ct) } catch (e: AEADBadTagException) { throw BackupError.WrongPassphraseOrTampered() }
        if (sha(plain) != manifest.plaintextSha256) throw BackupError.Corrupt("sha256")
        val content = runCatching { J.decodeFromString(BackupContent.serializer(), String(plain, Charsets.UTF_8)) }.getOrElse { throw BackupError.Corrupt("content") }
        if (counts(content) != manifest.counts) throw BackupError.Corrupt("counts")
        return manifest to content
    }

    private fun split(bytes: ByteArray): Pair<ByteArray, ByteArray> {
        val m = MAGIC.toByteArray()
        if (bytes.size < m.size + 2 || !bytes.copyOfRange(0, m.size).contentEquals(m)) throw BackupError.NotABackup()
        val nl = (m.size until bytes.size).firstOrNull { bytes[it] == '\n'.code.toByte() } ?: throw BackupError.NotABackup()
        return bytes.copyOfRange(m.size, nl) to bytes.copyOfRange(nl + 1, bytes.size)
    }

    private fun key(pass: CharArray, salt: ByteArray, iter: Int): SecretKeySpec {
        val spec = PBEKeySpec(pass, salt, iter, 256)
        try { return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") } finally { spec.clearPassword() }
    }
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
    private fun unb64(s: String) = Base64.getDecoder().decode(s)
}

/** Reads/writes both local stores. Restore is all-or-nothing: on any failure the pre-restore state is re-applied. */
class BackupRepo(private val ops: OpsDb, private val training: TrainingDb, private val filesDir: java.io.File, private val audit: AuditLog) {

    suspend fun dump(): BackupContent {
        val refs = ops.references().all()
        return BackupContent(
            ops.policies().all(), ops.sessions().allSessions(), ops.sessions().allAnswers(), ops.sessions().allResults(),
            ops.rooms().all(), ops.rooms().allEvents(), refs,
            refs.associate { r -> r.relPath to java.io.File(filesDir, r.relPath).takeIf { it.isFile }?.readBytes()?.let { Base64.getEncoder().encodeToString(it) }.orEmpty() },
            ops.audit().all(), ops.drafts().all(), training.training().range(0, Long.MAX_VALUE),
        )
    }

    suspend fun write(out: OutputStream, pass: CharArray, appVersion: String) {
        val c = dump()
        BackupCodec.encode(c, pass, appVersion, System.currentTimeMillis(), out)
        audit.record("BACKUP_CREATE", "backup", BackupCodec.counts(c).entries.joinToString { "${it.key}=${it.value}" }, "OK")
    }

    fun read(input: InputStream): ByteArray = ByteArrayOutputStream().also { input.copyTo(it) }.toByteArray()

    suspend fun restore(bytes: ByteArray, pass: CharArray): BackupManifest {
        val (manifest, content) = try { BackupCodec.decode(bytes, pass) } catch (e: BackupError) {
            audit.record("BACKUP_RESTORE", "backup", e.message ?: "error", "REJECTED"); throw e
        }
        val before = dump()
        try { apply(content) } catch (t: Throwable) {
            apply(before)   // roll back to the pre-restore state
            audit.record("BACKUP_RESTORE", "backup", "failed: ${t.message}; rolled back", "ROLLED_BACK"); throw t
        }
        audit.record("BACKUP_RESTORE", "backup", "format=${manifest.format} created=${manifest.createdUtc}", "OK")
        return manifest
    }

    private suspend fun apply(c: BackupContent) {
        ops.withTransaction {
            val s = ops.sessions()
            s.wipeResults(); s.wipeAnswers(); s.wipeSessions()
            ops.rooms().wipeEvents(); ops.rooms().wipeRooms(); ops.references().wipe(); ops.audit().wipe(); ops.drafts().wipe(); ops.policies().wipe()
            c.policies.forEach { ops.policies().insert(it) }
            c.sessions.forEach { s.insertSession(it) }
            if (c.answers.isNotEmpty()) s.insertAnswers(c.answers)
            c.results.forEach { s.insertResult(it) }
            ops.rooms().upsertAll(c.rooms); c.roomEvents.forEach { ops.rooms().insertEvent(it) }
            c.references.forEach { ops.references().insert(it) }
            c.audit.forEach { ops.audit().insert(it) }
            c.drafts.forEach { ops.drafts().upsert(it) }
        }
        training.withTransaction {
            training.training().wipe()
            c.training.forEach { training.training().insert(it) }
        }
        c.referenceFiles.forEach { (rel, data) ->
            if (data.isNotEmpty() && !rel.contains("..")) java.io.File(filesDir, rel).apply { parentFile?.mkdirs() }.writeBytes(Base64.getDecoder().decode(data))
        }
    }
}
