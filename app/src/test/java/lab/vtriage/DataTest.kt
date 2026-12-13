package lab.vtriage

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import lab.vtriage.core.Starter
import lab.vtriage.core.TriageEngine
import lab.vtriage.data.BackupError
import lab.vtriage.data.Exporter
import lab.vtriage.data.Stats
import lab.vtriage.data.TriageRepo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Local persistence: protocol versions/approval, triage records, encrypted backup and exports (synthetic data only). */
@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class DataTest {
    private fun c() = AppContainer(ApplicationProvider.getApplicationContext(), inMemory = true)

    @Test fun seed_is_active_and_unapproved() = runBlocking {
        val c = c(); c.protocols.ensureSeeded(); c.protocols.ensureSeeded()
        val ap = c.protocols.activeNow()!!
        assertEquals(1, ap.version)
        assertFalse(ap.approved)
    }

    @Test fun publish_creates_new_unapproved_version_and_rejects_broken() = runBlocking {
        val c = c(); c.protocols.ensureSeeded()
        c.protocols.approve(1, "Head nurse", "ED", "ok")
        assertTrue(c.protocols.activeNow()!!.approved)
        val v = c.protocols.publish(Starter.protocol.copy(title = Starter.protocol.title), "edit").getOrThrow()
        assertEquals(2, v)
        assertFalse("a newly published version needs approval again", c.protocols.activeNow()!!.approved)
        val broken = Starter.protocol.copy(fallbackRoute = "nowhere")
        assertTrue(c.protocols.publish(broken, "bad").isFailure)
        assertEquals(2, c.protocols.activeNow()!!.version)
        assertTrue(c.protocols.restore(1).isSuccess)
        assertEquals(3, c.protocols.activeNow()!!.version)
    }

    @Test fun save_counts_sequence_and_override_audit() = runBlocking {
        val c = c(); c.protocols.ensureSeeded()
        val ap = c.protocols.activeNow()!!
        val eng = TriageEngine(ap.protocol)
        val a = mapOf("danger" to listOf("none"), "complaint" to listOf("pain"), "pain" to listOf("mild"))
        val e = eng.evaluate(a)
        val now = System.currentTimeMillis()
        val id = TriageRepo.newId()
        val r1 = c.triage.save(id, now, 30_000, ap.version, ap.protocol, e, a, e.route, null)
        val r2 = c.triage.save(TriageRepo.newId(), now, 20_000, ap.version, ap.protocol, e, a, ap.protocol.route(Starter.GENERAL)!!, "تقدير سريري")
        assertEquals(1, r1.sequence); assertEquals(2, r2.sequence)
        assertFalse(r1.overridden); assertTrue(r2.overridden)
        assertEquals(3, c.triage.answers(r1).size)
        val counts = c.triage.observeTodayCounts().first()
        assertEquals(2, counts.values.sum())
        assertTrue(c.db.audit().all().any { it.type == "ROUTE_CHANGED" })
        // the same session id can never create a second record
        runCatching { c.triage.save(id, now, 30_000, ap.version, ap.protocol, e, a, e.route, null) }
        assertEquals(2, c.triage.range(0, Long.MAX_VALUE).size)
    }

    @Test fun backup_round_trip_and_wrong_passphrase() = runBlocking {
        val src = Seed.container()
        val out = ByteArrayOutputStream()
        src.backup.write(out, "correct horse battery".toCharArray(), "1.0.0")
        val bytes = out.toByteArray()
        val dst = c(); dst.protocols.ensureSeeded()
        val bad = runCatching { dst.backup.restore(bytes, "wrong passphrase!!".toCharArray()) }.exceptionOrNull()
        assertTrue(bad is BackupError)
        dst.backup.restore(bytes, "correct horse battery".toCharArray())
        assertEquals(src.triage.range(0, Long.MAX_VALUE).map { it.id }.toSet(), dst.triage.range(0, Long.MAX_VALUE).map { it.id }.toSet())
        assertNotNull(dst.protocols.activeNow())
    }

    @Test fun exports_xlsx_and_stats() = runBlocking {
        val c = Seed.container()
        val rows = c.triage.range(0, Long.MAX_VALUE)
        val x = ByteArrayOutputStream()
        Exporter.writeXlsx(x, rows, true, c.triage::answers, listOf("Period" to "today"))
        val names = mutableListOf<String>()
        ZipInputStream(x.toByteArray().inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; names += e.name } }
        assertTrue(names.contains("xl/workbook.xml"))
        assertTrue(names.any { it.startsWith("xl/worksheets/") })
        // PDF: android.graphics.pdf.PdfDocument has no host implementation under Robolectric -> verified on device only (QA: NOT_RUN).
        val st = Stats.of(rows)
        assertEquals(rows.size, st.total)
    }
}
