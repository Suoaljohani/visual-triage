package lab.vtriage

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import lab.vtriage.core.Starter
import lab.vtriage.data.Appearance
import lab.vtriage.data.Lang
import lab.vtriage.data.Mode
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Screen
import lab.vtriage.feature.admin.AdminScreen
import lab.vtriage.feature.admin.AdminVM
import lab.vtriage.feature.admin.Section
import lab.vtriage.feature.history.HistoryScreen
import lab.vtriage.feature.home.HomeScreen
import lab.vtriage.feature.reports.ReportsScreen
import lab.vtriage.feature.triage.TriageScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenShots {
    @get:Rule val rule = createComposeRule()

    private fun vm(records: Boolean = true): MainVM {
        val vm = MainVM(Seed.container(records))
        return vm
    }

    private fun show(name: String, vm: MainVM, a: Appearance = Appearance(), lang: Lang = Lang.AR, motion: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { Host(a, lang, motion) { content() } }
        ready(vm)
        val t0 = System.currentTimeMillis()
        while (vm.recent.value.isEmpty() && System.currentTimeMillis() - t0 < 3_000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(10) }
        rule.waitForIdle()
        Thread.sleep(300); rule.waitForIdle()
        rule.onRoot().captureRoboImage("${Shots.dir}/$name.png")
    }

    /** Pumps the main looper until the active protocol has loaded from Room (more robust than waitUntil alone). */
    private fun ready(vm: MainVM) {
        val t0 = System.currentTimeMillis()
        while (vm.active.value == null && System.currentTimeMillis() - t0 < 30_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(10)
        }
        org.junit.Assert.assertNotNull("protocol loaded", vm.active.value)
        rule.waitForIdle()
    }

    @Test @Config(qualifiers = Shots.PHONE) fun home_phone_ar() { val v = vm(); show("01_home_phone_ar", v) { HomeScreen(v) } }
    @Test @Config(qualifiers = Shots.TABLET) fun home_tablet_ar() { val v = vm(); show("02_home_tablet_ar", v) { HomeScreen(v) } }
    @Test @Config(qualifiers = Shots.TABLET) fun home_tablet_en_light() {
        val v = vm(); show("03_home_tablet_en_day", v, Appearance(preset = "daylight", mode = Mode.LIGHT), Lang.EN) { HomeScreen(v) }
    }
    @Test @Config(qualifiers = Shots.TABLET) fun home_tablet_emerald_empty() {
        val v = vm(records = false); show("04_home_tablet_emerald_empty", v, Appearance(preset = "emerald")) { HomeScreen(v) }
    }

    private fun triage(v: MainVM, vararg steps: Pair<String, String>, commitMulti: List<String> = emptyList()) {
        rule.setContent { Host { TriageScreen(v) } }
        ready(v)
        rule.runOnIdle { v.startTriage() }
        steps.forEach { (q, o) -> rule.runOnIdle { v.choose(q, o) } }
        commitMulti.forEach { q -> rule.runOnIdle { v.commitMulti(q) } }
        rule.waitForIdle()
    }

    @Test @Config(qualifiers = Shots.PHONE) fun q_danger_phone() {
        val v = vm(); triage(v, "danger" to "none")
        rule.onRoot().captureRoboImage("${Shots.dir}/10_q_danger_phone_ar.png")
    }
    @Test @Config(qualifiers = Shots.TABLET) fun q_danger_tablet() {
        val v = vm(); triage(v)
        rule.onRoot().captureRoboImage("${Shots.dir}/11_q_danger_tablet_ar.png")
    }
    @Test @Config(qualifiers = Shots.TABLET) fun q_complaint_tablet() {
        val v = vm(); triage(v, "danger" to "none", commitMulti = listOf("danger"))
        rule.onRoot().captureRoboImage("${Shots.dir}/12_q_complaint_tablet_ar.png")
    }
    @Test @Config(qualifiers = Shots.PHONE) fun q_resp_isolation_phone() {
        val v = vm(); triage(v, "danger" to "none")
        rule.runOnIdle { v.commitMulti("danger"); v.choose("complaint", "resp"); v.choose("resp_severity", "yes"); v.choose("resp_isolation", "tb") }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("${Shots.dir}/13_q_followup_phone_ar.png")
    }
    @Test @Config(qualifiers = Shots.TABLET) fun result_isolation_tablet() {
        val v = vm(); triage(v, "danger" to "none")
        rule.runOnIdle { v.commitMulti("danger"); v.choose("complaint", "fever_rash") }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("${Shots.dir}/20_result_isolation_tablet_ar.png")
    }
    @Test @Config(qualifiers = Shots.PHONE) fun result_critical_phone() {
        val v = vm(); rule.setContent { Host { TriageScreen(v) } }; ready(v)
        rule.runOnIdle { v.criticalNow() }; rule.waitForIdle()
        rule.onRoot().captureRoboImage("${Shots.dir}/21_result_critical_phone_ar.png")
    }
    @Test @Config(qualifiers = Shots.TABLET) fun result_respiratory_en() {
        val v = vm()
        rule.setContent { Host(lang = Lang.EN) { TriageScreen(v) } }; ready(v)
        rule.runOnIdle { v.startTriage(); v.choose("danger", "none"); v.commitMulti("danger"); v.choose("complaint", "resp"); v.choose("resp_severity", "yes"); v.choose("resp_isolation", "none"); v.commitMulti("resp_isolation") }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("${Shots.dir}/22_result_respiratory_tablet_en.png")
    }
    @Test @Config(qualifiers = Shots.TABLET) fun saved_tablet() {
        val v = vm(); triage(v, "danger" to "none")
        rule.runOnIdle { v.commitMulti("danger"); v.choose("complaint", "pain"); v.choose("pain", "mild") }
        rule.waitForIdle()
        // Pause the clock so the auto-return to home (a delay on the frame clock) cannot fire before the capture.
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { v.confirm() }
        val t0 = System.currentTimeMillis()
        while (v.session.value?.saved == null && System.currentTimeMillis() - t0 < 20_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(16); Thread.sleep(5)
        }
        org.junit.Assert.assertNotNull("record saved", v.session.value?.saved)
        rule.mainClock.advanceTimeBy(1200)
        rule.onRoot().captureRoboImage("${Shots.dir}/23_saved_tablet_ar.png")
        rule.mainClock.autoAdvance = true
    }

    /** Motion evidence: frames captured mid-animation with motion ON (clock paused). */
    @Test @Config(qualifiers = Shots.TABLET) fun motion_result_reveal_frames() {
        val v = vm()
        rule.setContent { Host(motion = true) { TriageScreen(v) } }; ready(v)
        rule.runOnIdle { v.startTriage(); v.choose("danger", "none"); v.commitMulti("danger") }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { v.choose("complaint", "fever_rash") }
        listOf(80L, 240L, 520L).forEachIndexed { i, t ->
            rule.mainClock.advanceTimeBy(if (i == 0) t else t - listOf(80L, 240L, 520L)[i - 1])
            rule.onRoot().captureRoboImage("${Shots.dir}/30_motion_result_${t}ms.png")
        }
        rule.mainClock.autoAdvance = true
    }

    @Test @Config(qualifiers = Shots.TABLET) fun motion_home_entrance_frames() {
        val v = vm()
        rule.mainClock.autoAdvance = false
        rule.setContent { Host(motion = true) { HomeScreen(v) } }
        rule.mainClock.advanceTimeBy(50)
        rule.waitUntil(30_000) { v.active.value != null }
        listOf(120L, 360L).forEach { t -> rule.mainClock.advanceTimeBy(t); rule.onRoot().captureRoboImage("${Shots.dir}/31_motion_home_${t}ms.png") }
        rule.mainClock.autoAdvance = true
    }

    @Test @Config(qualifiers = Shots.TABLET) fun history_tablet() { val v = vm(); show("40_history_tablet_ar", v) { HistoryScreen(v) } }
    @Test @Config(qualifiers = Shots.TABLET) fun reports_tablet() { val v = vm(); show("41_reports_tablet_ar", v) { ReportsScreen(v) } }

    private fun admin(name: String, section: Section, unlocked: Boolean = true, lang: Lang = Lang.AR) {
        val v = vm()
        if (unlocked) runBlocking { v.container.admin.setPin("246813") }
        val avm = AdminVM(v.container)
        avm.section.value = section
        rule.setContent { Host(lang = lang) { androidx.compose.runtime.CompositionLocalProvider(androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides Owner(avm)) { AdminScreen(v) } } }
        ready(v)
        rule.waitUntil(30_000) { avm.draft.value != null || !unlocked }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("${Shots.dir}/$name.png")
    }

    @Test @Config(qualifiers = Shots.TABLET) fun admin_pin() { admin("50_admin_pin_tablet_ar", Section.QUESTIONS, unlocked = false) }
    @Test @Config(qualifiers = Shots.TABLET) fun admin_questions() { admin("51_admin_questions_tablet_ar", Section.QUESTIONS) }
    @Test @Config(qualifiers = Shots.TABLET) fun admin_routes() { admin("52_admin_routes_tablet_ar", Section.ROUTES) }
    @Test @Config(qualifiers = Shots.TABLET) fun admin_look() { admin("53_admin_look_tablet_ar", Section.LOOK) }
    @Test @Config(qualifiers = Shots.TABLET) fun admin_approval_en() { admin("54_admin_approval_tablet_en", Section.PROTOCOL, lang = Lang.EN) }
    @Test @Config(qualifiers = Shots.PHONE) fun admin_questions_phone() { admin("55_admin_questions_phone_ar", Section.QUESTIONS) }
}

/** Supplies a pre-built AdminVM to viewModel() inside AdminScreen. */
class Owner(private val avm: AdminVM) : androidx.lifecycle.ViewModelStoreOwner {
    override val viewModelStore = androidx.lifecycle.ViewModelStore().also { s ->
        val key = "androidx.lifecycle.ViewModelProvider.DefaultKey:" + AdminVM::class.java.canonicalName
        val m = androidx.lifecycle.ViewModelStore::class.java.getDeclaredMethod("put", String::class.java, androidx.lifecycle.ViewModel::class.java)
        m.isAccessible = true; m.invoke(s, key, avm)
    }
}
