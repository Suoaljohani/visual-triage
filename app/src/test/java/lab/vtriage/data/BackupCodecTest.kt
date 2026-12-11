package lab.vtriage.data

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private val content = BackupContent(
        rooms = listOf(RoomEntity("G01", "عام", "General", "general", 0, 0, 1, 1, "AVAILABLE", 1L, true)),
        training = listOf(TrainingSessionEntity("t1", "SCENARIO", "TR-01", 1, 2, 180, 1000, "{}", "NONE_IDENTIFIED", "general", 0, true, 5, 9, "DEMO", "abc", "tok")),
    )
    private val pass = "correct horse battery".toCharArray()
    private fun enc(): ByteArray = ByteArrayOutputStream().also { BackupCodec.encode(content, pass, "test", 42L, it, iterations = 1000) }.toByteArray()

    @Test fun round_trip() {
        val (m, c) = BackupCodec.decode(enc(), pass)
        assertEquals(content, c); assertEquals(1, m.counts["rooms"]); assertEquals(42L, m.createdUtc)
    }

    @Test(expected = BackupError.WrongPassphraseOrTampered::class)
    fun wrong_passphrase() { BackupCodec.decode(enc(), "wrong passphrase!!".toCharArray()) }

    @Test(expected = BackupError.WrongPassphraseOrTampered::class)
    fun tampered_ciphertext() { val b = enc(); b[b.size - 5] = (b[b.size - 5].toInt() xor 1).toByte(); BackupCodec.decode(b, pass) }

    @Test fun tampered_manifest_is_detected() {
        val b = enc(); val s = String(b, Charsets.ISO_8859_1).replaceFirst("\"appVersion\":\"test\"", "\"appVersion\":\"evil\"")
        val r = runCatching { BackupCodec.decode(s.toByteArray(Charsets.ISO_8859_1), pass) }
        assertTrue(r.exceptionOrNull() is BackupError.WrongPassphraseOrTampered)
    }

    @Test(expected = BackupError.NotABackup::class)
    fun not_a_backup() { BackupCodec.decode("hello".toByteArray(), pass) }

    @Test(expected = BackupError.WeakPassphrase::class)
    fun weak_passphrase_refused() { BackupCodec.encode(content, "short".toCharArray(), "t", 0, ByteArrayOutputStream()) }
}
