package lab.vtriage.legacy

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import org.robolectric.RuntimeEnvironment
import java.io.File
import lab.vtriage.core.Stage
import lab.vtriage.core.Starter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Host rendering (Robolectric native graphics) needs SDK 26+, so these run on SDK 35; API-19 compatibility is enforced by lint (NewApi) against minSdk 19. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1024dp-h600dp-land-mdpi")
class LegacyTest {
    private val dir = File(System.getProperty("vtriage.shots") ?: "build/shots").also { it.mkdirs() }

    private fun app() = RuntimeEnvironment.getApplication() as LegacyApp

    private fun idle() { repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400)) } }

    private fun shot(m: MainActivity, name: String) {
        idle()
        val v: View = m.window.decorView
        v.measure(View.MeasureSpec.makeMeasureSpec(1024, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1024, 600)
        val b = Bitmap.createBitmap(1024, 600, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun seed(a: LegacyApp, n: Int) {
        val (v, p) = a.protocol()
        val f = a.flow()
        val paths = listOf(listOf("danger" to "none"), listOf("danger" to "breath_severe"))
        repeat(n) { i ->
            var s = f.start(Store.newId(), System.currentTimeMillis() - 60_000L * (n - i))
            if (i % 3 == 0) s = f.criticalNow(s.id, s.startedUtc)!!
            else {
                // answer the first option of each question until complete
                var guard = 0
                while (f.evaluate(s).current != null && guard++ < 12) {
                    val q = p.question(f.evaluate(s).current)!!
                    // vary the path: avoid immediate routes so the board shows several streams
                    val calm = q.options.filter { o -> p.route(o.route)?.immediate != true }.ifEmpty { q.options }
                    val o = calm[(i + guard) % calm.size]
                    s = f.choose(s, q.id, o.id)
                    if (s.stage == Stage.QUESTIONS && f.evaluate(s).current == q.id) s = f.commitMulti(s, q.id)
                }
            }
            val e = f.evaluate(s)
            a.store.save(s.id, s.startedUtc, 20_000L + i * 7_000L, v, p, e, s.answers, f.finalRoute(s), null)
        }
        paths.size
    }

    @Test fun store_roundtrip() {
        val a = app()
        val st = a.store
        assertNotNull(st.active())
        assertFalse("starter is not approved", st.active()!!.approved)
        val (v, p) = a.protocol()
        val f = a.flow()
        val s = f.criticalNow("x1", 1000L)!!
        val e = f.evaluate(s)
        assertTrue(e.immediate)
        val r1 = st.save(s.id, s.startedUtc, 5000, v, p, e, s.answers, f.finalRoute(s), null)
        val r2 = st.save(s.id, s.startedUtc, 5000, v, p, e, s.answers, f.finalRoute(s), null)
        assertEquals("double save is ignored", r1.sequence, r2.sequence)
        assertEquals(1, st.range(0, Long.MAX_VALUE).size)
        // override is audited
        val s2 = f.override(f.criticalNow("x2", System.currentTimeMillis())!!, Starter.GENERAL, "test reason")
        val r3 = st.save(s2.id, s2.startedUtc, 4000, v, p, f.evaluate(s2), s2.answers, f.finalRoute(s2), s2.overrideReason)
        assertTrue(r3.overridden)
        assertTrue(st.auditLog().any { it.type == "ROUTE_CHANGED" })
        // publish → new unapproved version; approve; broken protocol rejected
        val nv = st.publish(p.copy(title = p.title.copy(en = "Edited")), "edit")!!
        assertEquals(v + 1, nv)
        assertFalse(st.active()!!.approved)
        st.approve(nv, "Name", "Head nurse", "")
        assertTrue(st.active()!!.approved)
        assertNull(st.publish(p.copy(entry = listOf("missing")), "broken"))
        assertEquals(nv, st.active()!!.version)
        // restore creates a new version
        assertEquals(nv + 1, st.restore(v))
        // pin
        val set = a.settings
        set.setPin("2468")
        assertFalse(set.verify("1111"))
        assertTrue(set.verify("2468"))
        // xlsx writes a zip
        val out = java.io.ByteArrayOutputStream()
        Xlsx.write(out, st.range(0, Long.MAX_VALUE), true, listOf("a" to "b"))
        assertTrue(out.size() > 500)
    }

    @Test fun scenes_ar() {
        val a = app(); seed(a, 9)
        val m = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(m, "L01_home_ar")
        // a question
        a.session = a.flow().start(Store.newId(), System.currentTimeMillis() - 12_000)
        m.go(TriageScene(m)); shot(m, "L02_question_ar")
        // answer "none of these" style path → next question
        val f = a.flow(); val p = f.protocol
        var s = a.session!!
        val q = p.question(f.evaluate(s).current)!!
        s = f.choose(s, q.id, q.options.last().id).let { if (f.evaluate(it).current == q.id) f.commitMulti(it, q.id) else it }
        a.session = s; m.go(TriageScene(m)); shot(m, "L03_question2_ar")
        // critical result
        a.session = f.criticalNow(Store.newId(), System.currentTimeMillis() - 4000)
        m.go(TriageScene(m)); shot(m, "L04_result_critical_ar")
        a.session = null
        m.go(HistoryScene(m)); shot(m, "L05_history_ar")
        m.go(ReportsScene(m)); shot(m, "L06_reports_ar")
        m.go(AdminScene(m)); shot(m, "L07_admin_gate_ar")
        // one danger sign commits at once and opens the critical result (never gated)
        a.session = f.start(Store.newId(), System.currentTimeMillis() - 9000).let { st -> f.choose(st, "danger", p.question("danger")!!.options[1].id) }
        m.go(TriageScene(m)); shot(m, "L13_danger_tap_goes_critical_ar")
    }

    @Test fun scenes_en_light() {
        val a = app(); seed(a, 5)
        a.settings.arabic = false; a.settings.preset = "daylight"
        val m = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(m, "L08_home_en_day")
        val f = a.flow(); val p = f.protocol
        var s = f.start(Store.newId(), System.currentTimeMillis() - 30_000)
        var guard = 0
        while (f.evaluate(s).current != null && guard++ < 12) {
            val q = p.question(f.evaluate(s).current)!!
            s = f.choose(s, q.id, q.options[minOf(1, q.options.size - 1)].id)
            if (s.stage == Stage.QUESTIONS && f.evaluate(s).current == q.id) s = f.commitMulti(s, q.id)
        }
        a.session = s
        m.go(TriageScene(m)); shot(m, "L09_result_en_day")
        a.settings.setPin("2468")
        val admin = AdminScene(m)
        m.go(admin)
        val fld = AdminScene::class.java.getDeclaredField("unlocked"); fld.isAccessible = true; fld.set(admin, true)
        m.refresh()
        val sc = m.scene as AdminScene
        fld.set(sc, true)
        val fill = AdminScene::class.java.getDeclaredMethod("fill"); fill.isAccessible = true; fill.invoke(sc)
        shot(m, "L10_admin_protocol_en_day")
        val secF = AdminScene::class.java.getDeclaredField("sec"); secF.isAccessible = true
        secF.set(sc, AdminScene.Sec.LOOK); fill.invoke(sc); shot(m, "L11_admin_look_en_day")
        secF.set(sc, AdminScene.Sec.QUESTIONS); fill.invoke(sc); shot(m, "L12_admin_questions_en_day")
    }
}
