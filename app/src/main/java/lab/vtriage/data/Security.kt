package lab.vtriage.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Local administrator access. A PIN grants LOCAL CONFIGURATION ACCESS ONLY.
 * Approval of the protocol is recorded by name/role and audited; the PIN alone never fabricates an approver.
 *
 * Verifier: PBKDF2WithHmacSHA256, random 16-byte salt, 120k iterations (platform JCA, no custom crypto).
 * Bounded retries: after 5 consecutive failures, exponential lockout 30s · 2^(n-5), capped at 15 min.
 * Session: in-memory only, expires after 3 minutes of inactivity; sensitive actions require re-auth
 * within the last 60 s.
 */
class AdminAuth(private val settings: Prefs, private val audit: AuditLog, private val clock: () -> Long = System::currentTimeMillis) {

    sealed interface Result {
        data object Ok : Result
        data class Wrong(val remainingBeforeLock: Int) : Result
        data class Locked(val untilUtc: Long) : Result
        data object NoPin : Result
        data object Invalid : Result
    }

    private val _session = MutableStateFlow<Long?>(null) // last-auth time
    val session: StateFlow<Long?> = _session
    private var lastActivity = 0L

    fun isUnlocked(): Boolean {
        val t = _session.value ?: return false
        if (clock() - maxOf(t, lastActivity) > SESSION_MS) { _session.value = null; return false }
        return true
    }
    fun touch() { if (isUnlocked()) lastActivity = clock() }
    fun recentlyAuthenticated(): Boolean = (_session.value?.let { clock() - it <= REAUTH_MS } ?: false)
    suspend fun lock() { _session.value = null; audit.record("ADMIN_LOCK", "admin", "manual lock", "OK") }

    suspend fun setPin(pin: String): Result {
        if (!valid(pin)) return Result.Invalid
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        settings.savePin(derive(pin, salt, ITER), b64(salt), ITER)
        audit.record("ADMIN_PIN_SET", "admin", "pin configured", "OK")
        _session.value = clock(); lastActivity = clock()
        return Result.Ok
    }

    suspend fun verify(pin: String): Result {
        val rec = settings.pin() ?: return Result.NoPin
        val now = clock()
        if (rec.lockUntil > now) return Result.Locked(rec.lockUntil)
        val ok = MessageDigest.isEqual(derive(pin, unb64(rec.salt), rec.iterations).toByteArray(), rec.verifier.toByteArray())
        return if (ok) {
            settings.clearPinFailures(); _session.value = now; lastActivity = now
            audit.record("ADMIN_UNLOCK", "admin", "pin ok", "OK"); Result.Ok
        } else {
            val n = rec.failures + 1
            val lock = if (n >= MAX_FREE) now + minOf(30_000L shl (n - MAX_FREE).coerceAtMost(5), 15 * 60_000L) else 0L
            settings.recordPinFailure(n, lock)
            audit.record("ADMIN_PIN_FAIL", "admin", "attempt $n", if (lock > 0) "LOCKED" else "REJECTED")
            if (lock > 0) Result.Locked(lock) else Result.Wrong(MAX_FREE - n)
        }
    }

    companion object {
        const val ITER = 120_000
        const val MAX_FREE = 5
        const val SESSION_MS = 3 * 60_000L
        const val REAUTH_MS = 60_000L
        fun valid(pin: String) = pin.length in 6..12 && pin.all { it.isDigit() } && pin.toSet().size > 1
        fun derive(pin: String, salt: ByteArray, iter: Int): String {
            val spec = PBEKeySpec(pin.toCharArray(), salt, iter, 256)
            return try { b64(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded) } finally { spec.clearPassword() }
        }
        fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
        fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)
    }
}

class AuditLog(private val dao: AuditDao, private val clock: () -> Long = System::currentTimeMillis) {
    suspend fun record(type: String, entity: String, detail: String, result: String, actor: String = "local-device") {
        dao.insert(AuditEntity(atUtc = clock(), type = type, actorRole = actor, entity = entity, detail = detail.take(240), result = result))
    }
}
