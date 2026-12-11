package lab.vtriage.slice

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import lab.vtriage.Fixtures
import lab.vtriage.Look
import lab.vtriage.Shots
import lab.vtriage.TestHost
import lab.vtriage.domain.screening.Mode
import lab.vtriage.feature.home.HomeScreen
import lab.vtriage.feature.home.HomeSummary
import lab.vtriage.feature.home.OpeningScreen
import lab.vtriage.feature.screening.ScreeningScreen
import lab.vtriage.feature.screening.ScreeningVM
import lab.vtriage.ui.chrome.ModeBadge
import lab.vtriage.ui.theme.Lang
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Vertical slice captures: S01, S02, S03–S07 and the clinical lock, rendered natively (Robolectric NATIVE graphics). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = Shots.PHONE)
class SliceShots {
    @get:Rule val rule = createComposeRule()
    private val dir get() = "${Shots.dir}/slice"
    private val emptyHome = HomeSummary(false, null, null, 0, false, 0, 0, 0, true)

    private fun cap(name: String) = rule.onRoot().captureRoboImage("$dir/$name.png")

    private fun screening(name: String, vm: ScreeningVM, look: Look = Look(), badge: ModeBadge = ModeBadge.DEMO) {
        rule.setContent { TestHost(look, badge) { ScreeningScreen(vm, {}, {}, {}, {}) } }
        rule.waitUntil(5_000) { !vm.ui.value.loading }
        rule.waitForIdle()
        cap(name)
    }

    private fun case(id: String) = Fixtures.demoCases.getValue(id)

    @Test fun s01_opening() { rule.setContent { TestHost(Look()) { OpeningScreen {} } }; cap("s01_opening_ar_dark") }
    @Test fun s02_home_ar() { rule.setContent { TestHost(Look()) { HomeScreen(emptyHome) {} } }; cap("s02_home_ar_dark") }
    @Test fun s02_home_en_light() { rule.setContent { TestHost(Look(dark = false, lang = Lang.EN)) { HomeScreen(emptyHome) {} } }; cap("s02_home_en_light") }

    @Test fun s03_age() = screening("s03_age_ar", Fixtures.demoVm(emptyMap(), "ask:A1"))
    @Test fun s04_branch() = screening("s04_branch_ar", Fixtures.demoVm(mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "yes"), "ask:E2"))
    @Test fun s05_question() = screening("s05_question_ar", Fixtures.demoVm(mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "no"), "ask:S1"))
    @Test fun s05_question_en() = screening("s05_question_en_light", Fixtures.demoVm(mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "no"), "ask:S1"), Look(dark = false, lang = Lang.EN))
    @Test fun s06_review() = screening("s06_review_ar", Fixtures.demoVm(case("c2_resp"), "review"))
    @Test fun s07_resp() = screening("s07_result_respiratory_ar", Fixtures.demoVm(case("c2_resp"), "result"))
    @Test fun s07_resp_en() = screening("s07_result_respiratory_en_light", Fixtures.demoVm(case("c2_resp"), "result"), Look(dark = false, lang = Lang.EN))
    @Test fun s07_critical() = screening("s07_result_critical_ar", Fixtures.demoVm(case("c3_critical"), "result"))
    @Test fun s07_unknown_flag() = screening("s07_result_unknown_flag_en", Fixtures.demoVm(case("c4_unknown_flag"), "result"), Look(lang = Lang.EN))
    @Test fun s07_incomplete() = screening("s07_result_incomplete_ar", Fixtures.demoVm(case("c8_incomplete"), "result"))
    @Test fun s07_isolation_large_font() = screening("s07_result_isolation_ar_font200", Fixtures.demoVm(case("c5_isolation"), "result"), Look(fontScale = 2f))
    @Test fun s05_clinical_blocked() = screening("s05_clinical_locked_ar",
        ScreeningVM(Fixtures.container, SavedStateHandle(), Mode.CLINICAL), badge = ModeBadge.CLINICAL_LOCKED)
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = Shots.COMPACT)
class SliceCompactShots {
    @get:Rule val rule = createComposeRule()
    @Test fun s05_compact() {
        val vm = Fixtures.demoVm(mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "no"), "ask:S1")
        rule.setContent { TestHost(Look()) { ScreeningScreen(vm, {}, {}, {}, {}) } }
        rule.waitUntil(5_000) { !vm.ui.value.loading }
        rule.onRoot().captureRoboImage("${Shots.dir}/slice/s05_question_ar_compact.png")
    }
    @Test fun s07_compact() {
        val vm = Fixtures.demoVm(Fixtures.demoCases.getValue("c2_resp"), "result")
        rule.setContent { TestHost(Look()) { ScreeningScreen(vm, {}, {}, {}, {}) } }
        rule.waitUntil(5_000) { !vm.ui.value.loading }
        rule.onRoot().captureRoboImage("${Shots.dir}/slice/s07_result_ar_compact.png")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = Shots.TABLET)
class SliceTabletShots {
    @get:Rule val rule = createComposeRule()
    @Test fun s07_tablet() {
        val vm = Fixtures.demoVm(Fixtures.demoCases.getValue("c7_fast"), "result")
        rule.setContent { TestHost(Look()) { ScreeningScreen(vm, {}, {}, {}, {}) } }
        rule.waitUntil(5_000) { !vm.ui.value.loading }
        rule.onRoot().captureRoboImage("${Shots.dir}/slice/s07_result_fast_ar_tablet.png")
    }
    @Test fun emergency_overlay() {
        rule.setContent { TestHost(Look(), emergencyInitially = true) { HomeScreen(HomeSummary(false, null, null, 0, false, 0, 0, 0, true)) {} } }
        rule.onRoot().captureRoboImage("${Shots.dir}/slice/emergency_overlay_ar_tablet.png")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port-xhdpi")
class PortraitGuardShots {
    @get:Rule val rule = createComposeRule()
    @Test fun portrait_guard() {
        val vm = Fixtures.demoVm(mapOf("A1" to "demo_adult"), "ask:R1")
        rule.setContent { TestHost(Look()) { ScreeningScreen(vm, {}, {}, {}, {}) } }
        rule.waitUntil(5_000) { !vm.ui.value.loading }
        rule.onRoot().captureRoboImage("${Shots.dir}/slice/portrait_guard_ar.png")
    }
}
