package lab.vtriage.ui.kit

import android.view.HapticFeedbackConstants
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import lab.vtriage.ui.theme.LocalAppearance
import lab.vtriage.ui.theme.LocalMotion

/** Motion vocabulary: emphasized enter, quick exit, springy touch. Durations pass through [lab.vtriage.ui.theme.MotionSpec.ms]. */
object Ease {
    val enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/** Spring scale on press (0.96) + slight dim. Works for any clickable that shares [source]. */
fun Modifier.pressScale(source: MutableInteractionSource, scaleTo: Float = 0.96f): Modifier = composed {
    val m = LocalMotion.current
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed && m.enabled) scaleTo else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "press",
    )
    graphicsLayer { scaleX = s; scaleY = s }
}

/**
 * Staggered entrance: element rises [rise] and fades/scales in, [index] × [step] ms after first composition.
 * Content is laid out (and readable by accessibility) immediately; only the drawing is animated.
 */
fun Modifier.enter(index: Int = 0, key: Any? = Unit, step: Int = 45, rise: Dp = 28.dp, fromScale: Float = 0.94f, maxDelay: Int = 420): Modifier = composed {
    val m = LocalMotion.current
    if (!m.enabled) return@composed this
    val p = remember(key) { Animatable(0f) }
    val px = with(LocalDensity.current) { rise.toPx() }
    LaunchedEffect(key) {
        delay(m.ms((index * step).coerceAtMost(maxDelay)).toLong())
        p.animateTo(1f, tween(m.ms(520), easing = Ease.enter))
    }
    graphicsLayer {
        val v = p.value
        alpha = v
        translationY = (1f - v) * px
        val sc = fromScale + (1f - fromScale) * v
        scaleX = sc; scaleY = sc
    }
}

class Haptics(private val view: android.view.View, private val on: Boolean) {
    fun tick() { if (on) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    fun tap() { if (on) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    fun confirm() { if (on) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS) }
    fun reject() { if (on) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS) }
    fun heavy() { if (on) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
}

@Composable
fun rememberHaptics(): Haptics {
    val v = LocalView.current
    val on = LocalAppearance.current.haptics
    return remember(v, on) { Haptics(v, on) }
}
