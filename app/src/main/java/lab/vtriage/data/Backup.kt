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

/** Plaintext content of a backup: records, protocol versions, route status, audit, appearance and its images. */
@Serializable
data class BackupContent(
    val triage: List<TriageEntity> = emptyList(),
    val protocols: List<ProtocolEntity> = emptyList(),
    val status: List<RouteStatusEntity> = emptyList(),
    val audit: List<AuditEntity> = emptyList(),
    val appearanceJson: String? = null,
    val files: Map<String, String> = emptyMap(),   // relPath (app-private) → base64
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
) { companion object { const val FORMAT = "vtriage-backup/2" } }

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
        "triage" to c.triage.size, "protocols" to c.protocols.size, "status" to c.status.size, "audit" to c.audit.size, "files" to c.files.size,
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

/** Restore is all-or-nothing: on any failure the pre-restore state is re-applied. */
class BackupRepo(private val db: AppDb, private val prefs: Prefs, private val filesDir: java.io.File, private val audit: AuditLog) {

    private fun mediaFiles(): List<java.io.File> = java.io.File(filesDir, MEDIA).listFiles()?.filter { it.isFile }.orEmpty()

    suspend fun dump(): BackupContent = BackupContent(
        db.triage().all(), db.protocols().all(), db.status().all(), db.audit().all(), prefs.appearanceJson(),
        mediaFiles().associate { "$MEDIA/${it.name}" to Base64.getEncoder().encodeToString(it.readBytes()) },
    )

    suspend fun write(out: OutputStream, pass: CharArray, appVersion: String) {
        val c = dump()
        BackupCodec.encode(c, pass, appVersion, System.currentTimeMillis(), out)
        audit.record("BACKUP_CREATE", "backup", BackupCodec.counts(c).entries.joinToString { "${it.key}=${it.value}" }, "OK", "admin")
    }

    fun read(input: InputStream): ByteArray = ByteArrayOutputStream().also { input.copyTo(it) }.toByteArray()

    suspend fun restore(bytes: ByteArray, pass: CharArray): BackupManifest {
        val (manifest, content) = try { BackupCodec.decode(bytes, pass) } catch (e: BackupError) {
            audit.record("BACKUP_RESTORE", "backup", e.message ?: "error", "REJECTED", "admin"); throw e
        }
        val before = dump()
        try { apply(content) } catch (t: Throwable) {
            apply(before)
            audit.record("BACKUP_RESTORE", "backup", "failed: ${t.message}; rolled back", "ROLLED_BACK", "admin"); throw t
        }
        audit.record("BACKUP_RESTORE", "backup", "format=${manifest.format} created=${manifest.createdUtc}", "OK", "admin")
        return manifest
    }

    private suspend fun apply(c: BackupContent) {
        db.withTransaction {
            db.triage().wipe(); db.protocols().wipe(); db.status().wipe(); db.audit().wipe()
            c.triage.forEach { db.triage().insert(it) }
            c.protocols.forEach { db.protocols().insert(it) }
            c.status.forEach { db.status().upsert(it) }
            c.audit.forEach { db.audit().insert(it) }
        }
        c.files.forEach { (rel, data) ->
            if (data.isNotEmpty() && rel.startsWith("$MEDIA/") && !rel.contains("..")) java.io.File(filesDir, rel).apply { parentFile?.mkdirs() }.writeBytes(Base64.getDecoder().decode(data))
        }
        prefs.restoreAppearanceJson(c.appearanceJson)
    }

    companion object { const val MEDIA = "media" }
}
