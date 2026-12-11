package lab.vtriage

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import lab.vtriage.domain.screening.Mode
import lab.vtriage.feature.screening.ScreeningVM
import lab.vtriage.ui.chrome.Chrome
import lab.vtriage.ui.chrome.EmergencyOverlay
import lab.vtriage.ui.chrome.Feedback
import lab.vtriage.ui.chrome.LocalChrome
import lab.vtriage.ui.chrome.ModeBadge
import lab.vtriage.ui.chrome.OrientationGuard
import lab.vtriage.ui.theme.Fonts
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.VTheme

data class Look(val dark: Boolean = true, val lang: Lang = Lang.AR, val reduced: Boolean = true, val fontScale: Float = 1f)

/** Same providers as AppRoot (theme, chrome, orientation guard, emergency host) without navigation. */
@Composable
fun TestHost(look: Look, badge: ModeBadge = ModeBadge.CLINICAL_LOCKED, emergencyInitially: Boolean = false, content: @Composable () -> Unit) {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val family = remember { Fonts.load(ctx).first }
    var open by remember { mutableStateOf(emergencyInitially) }
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, look.fontScale)) {
        VTheme(dark = look.dark, lang = look.lang, reducedMotion = look.reduced, family = family) {
            CompositionLocalProvider(LocalChrome provides Chrome(badge, null, null, { open = true }, Feedback(null, false, false))) {
                Box(Modifier.fillMaxSize().background(VT.p.ground)) {
                    OrientationGuard { content() }
                    if (open) EmergencyOverlay(null, approved = false) { open = false }
                }
            }
        }
    }
}

object Fixtures {
    val container by lazy { AppContainer(ApplicationProvider.getApplicationContext(), inMemory = true) }
    val demoHash: String by lazy { runBlocking { container.policies.demo().entity.hash } }
    val demoCases: Map<String, Map<String, String>> by lazy {
        runBlocking { container.policies.demo().pkg.expectedCases.associate { it.id to it.answers } }
    }

    /** A demo screening VM restored at [stage] with [answers] (exercises the real SavedState restore path). */
    fun demoVm(answers: Map<String, String>, stage: String): ScreeningVM {
        val h = SavedStateHandle(mapOf(
            "s.token" to "fixture-${answers.hashCode()}-$stage", "s.hash" to demoHash, "s.mode" to Mode.DEMO.name,
            "s.start" to 1_700_000_000_000L, "s.elapsed" to 0L, "s.zone" to 180,
            "s.answers" to ArrayList(answers.map { (k, v) -> "$k=$v=1700000000000" }), "s.stage" to stage,
        ))
        return ScreeningVM(container, h, Mode.DEMO)
    }
}
