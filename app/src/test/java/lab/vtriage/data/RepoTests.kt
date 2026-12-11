package lab.vtriage.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lab.vtriage.AppContainer
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.screening.Draft
import lab.vtriage.domain.screening.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RepoTests {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private fun container() = AppContainer(ctx, inMemory = true)

    @Test fun demo_confirm_is_idempotent_and_never_reaches_the_clinical_store() = runBlocking {
        val c = container()
        val pol = c.policies.demo()
        val answers = pol.pkg.expectedCases.first().answers
        val ev = PolicyEngine(pol.pkg, pol.entity.hash).evaluate(answers)
        val d = Draft("tok-1", Mode.DEMO, pol.pkg.policyId, pol.entity.hash, 1L, SystemClock.elapsedRealtime(), 180, answers, emptyMap())
        val a = c.screening.finalize(d, ev, SystemClock.elapsedRealtime(), pol.entity)
        val b = c.screening.finalize(d, ev, SystemClock.elapsedRealtime(), pol.entity)
        assertEquals(a, b)
        assertEquals(1, c.training.training().count())
        assertEquals(0, c.ops.sessions().count())
    }

    @Test fun clinical_finalize_refuses_a_demo_policy() = runBlocking {
        val c = container()
        val pol = c.policies.demo()
        val ev = PolicyEngine(pol.pkg, pol.entity.hash).evaluate(emptyMap())
        val d = Draft("tok-2", Mode.CLINICAL, pol.pkg.policyId, pol.entity.hash, 1L, 0, 0, emptyMap(), emptyMap())
        assertTrue(runCatching { c.screening.finalize(d, ev, 0, pol.entity) }.isFailure)
        assertEquals(0, c.ops.sessions().count())
    }

    @Test fun activation_is_refused_for_demo_and_without_reauth() = runBlocking {
        val c = container()
        val pol = c.policies.demo()
        val r1 = c.policies.activate(pol.entity.id, adminRecentlyAuthenticated = false)
        val r2 = c.policies.activate(pol.entity.id, adminRecentlyAuthenticated = true)
        assertTrue(r1 is ActivationResult.Refused && r2 is ActivationResult.Refused)
        assertNull(c.policies.activeClinicalNow())
        assertTrue(c.ops.audit().all().count { it.type == "POLICY_ACTIVATE" && it.result == "REFUSED" } == 2)
    }

    @Test fun room_status_changes_are_audited() = runBlocking {
        val c = container()
        c.rooms.seedIllustrative()
        c.rooms.setState("G01", RoomState.AVAILABLE, "OTHER")
        assertEquals("AVAILABLE", c.ops.rooms().byId("G01")!!.state)
        assertEquals(1, c.ops.rooms().allEvents().size)
        assertTrue(c.ops.audit().all().any { it.type == "ROOM_STATE" })
    }

    @Test fun backup_restore_round_trip_and_rollback_on_wrong_passphrase() = runBlocking {
        val c = container()
        c.rooms.seedIllustrative()
        val out = java.io.ByteArrayOutputStream()
        c.backup.write(out, "a long passphrase".toCharArray(), "test")
        c.rooms.clearPlan()
        assertEquals(0, c.ops.rooms().all().size)
        val bad = runCatching { c.backup.restore(out.toByteArray(), "not the passphrase".toCharArray()) }
        assertTrue(bad.exceptionOrNull() is BackupError.WrongPassphraseOrTampered)
        assertEquals("nothing changed on failure", 0, c.ops.rooms().all().size)
        c.backup.restore(out.toByteArray(), "a long passphrase".toCharArray())
        assertEquals(7, c.ops.rooms().all().size)
    }

    @Test fun pin_lockout_is_bounded_and_persisted() = runBlocking {
        val file = File(ctx.cacheDir, "pin-test-${System.nanoTime()}.preferences_pb")
        val store = PreferenceDataStoreFactory.create(produceFile = { file })
        val c = container()
        var now = 1_000_000L
        val auth = AdminAuth(SettingsRepo(store), c.audit) { now }
        assertTrue(auth.setPin("111111") is AdminAuth.Result.Invalid)   // all same digit
        assertTrue(auth.setPin("12345") is AdminAuth.Result.Invalid)    // too short
        assertTrue(auth.setPin("482916") is AdminAuth.Result.Ok)
        auth.lock()
        repeat(4) { assertTrue(auth.verify("000000") is AdminAuth.Result.Wrong) }
        val locked = auth.verify("000000")
        assertTrue(locked is AdminAuth.Result.Locked)
        assertTrue("even the right PIN is refused while locked", auth.verify("482916") is AdminAuth.Result.Locked)
        now += 31_000
        assertTrue(auth.verify("482916") is AdminAuth.Result.Ok)
        assertEquals(0, SettingsRepo(store).failuresAndLock().first)
        assertTrue(SettingsRepo(store).flow.first().pinSet)
    }
}
