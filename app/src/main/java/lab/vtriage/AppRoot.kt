package lab.vtriage

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lab.vtriage.data.MotionLevel
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Screen
import lab.vtriage.feature.admin.AdminScreen
import lab.vtriage.feature.history.HistoryScreen
import lab.vtriage.feature.home.HomeScreen
import lab.vtriage.feature.reports.ReportsScreen
import lab.vtriage.feature.triage.TriageScreen
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.AppBackground
import lab.vtriage.ui.kit.Ease
import lab.vtriage.ui.theme.Fonts
import lab.vtriage.ui.theme.MotionSpec
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.VTheme
import lab.vtriage.ui.theme.systemAnimationsOff

@Composable
fun AppRoot(container: AppContainer) {
    val vm: MainVM = viewModel(factory = MainVM.Factory(container))
    val ctx = LocalContext.current
    val look by vm.appearance.collectAsStateWithLifecycle()
    val lang by vm.lang.collectAsStateWithLifecycle()
    val a = look ?: return  // first frame: window background already matches
    val font = remember { Fonts.load(ctx).first }
    val motionOn = when (a.motion) {
        MotionLevel.FULL -> true
        MotionLevel.SYSTEM -> !systemAnimationsOff(ctx)
        MotionLevel.REDUCED -> false
    }
    SideEffect { AppMotionScale.forceFull = a.motion == MotionLevel.FULL }
    VTheme(a, lang, isSystemInDarkTheme(), MotionSpec(motionOn, a.motionSpeed), font) {
        Box(Modifier.fillMaxSize()) {
            AppBackground()
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                if (maxWidth < maxHeight) RotatePrompt()
                // Content stays composed even while the rotate prompt shows, so no triage state is lost.
                Box(Modifier.fillMaxSize().then(if (maxWidth < maxHeight) Modifier.size(0.dp) else Modifier)) { Screens(vm) }
            }
        }
    }
}

@Composable
private fun Screens(vm: MainVM) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val m = VT.motion
    BackHandler(enabled = screen != Screen.Home) {
        when (screen) {
            Screen.Triage -> vm.back()
            else -> vm.go(Screen.Home)
        }
    }
    AnimatedContent(
        screen,
        transitionSpec = {
            val toHome = targetState == Screen.Home
            (fadeIn(tween(m.ms(380), easing = Ease.enter)) + scaleIn(tween(m.ms(460), easing = Ease.enter), initialScale = if (toHome) 1.04f else 0.94f)) togetherWith
                (fadeOut(tween(m.ms(200), easing = Ease.exit)) + scaleOut(tween(m.ms(260), easing = Ease.exit), targetScale = if (toHome) 0.96f else 1.03f))
        },
        label = "screen",
    ) { s ->
        when (s) {
            Screen.Home -> HomeScreen(vm)
            Screen.Triage -> TriageScreen(vm)
            Screen.History -> HistoryScreen(vm)
            Screen.Reports -> ReportsScreen(vm)
            Screen.Admin -> AdminScreen(vm)
        }
    }
}

@Composable
private fun RotatePrompt() {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        Icon(Glyphs.of("fast_track"), null, tint = VT.p.primary, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            if (VT.ar) "أدر الجهاز أفقيًا — حالتك الحالية محفوظة" else "Rotate to landscape — your current case is kept",
            style = VT.type.title, color = VT.p.ink, textAlign = TextAlign.Center,
        )
    }
}
