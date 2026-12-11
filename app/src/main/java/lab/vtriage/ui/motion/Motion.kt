package lab.vtriage.ui.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import lab.vtriage.ui.theme.LocalReducedMotion

/**
 * THRESHOLD motion grammar. Durations/curves are design hypotheses (docs/DESIGN-MOTION-CONTRACT.md),
 * refined in DECISIONS.md D-007. Rules enforced here, not by convention:
 *  - reduced motion → every spec collapses to [snap] (static end state, same meaning);
 *  - no spec has a delay that gates clinical content (content specs have delay 0);
 *  - no infinite repeatables exist in this file; pulses are counted (see [Pulse]).
 */
object Curve {
    val precision = CubicBezierEasing(0.2f, 0f, 0f, 1f)   // general settle
    val snap = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)     // selection confirmation
    val glide = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)     // shared-bounds travel
    val exit = CubicBezierEasing(0.4f, 0f, 1f, 1f)        // leaving content
}

object Dur {
    const val PRESS = 70
    const val RELEASE = 120
    const val CHOICE = 140
    const val FOCUS = 200
    const val QUESTION = 220
    const val RAIL = 240
    const val ROOM = 280
    const val SCENE = 340
    const val RESULT = 420
    const val CHART = 560
    const val ASSEMBLY = 760   // S01 optional assembly (≤900 contract); skippable at t=0
}

/** Pulse policy: a pulse always has a finite count. Zero is the default for every element. */
data class Pulse(val count: Int, val periodMs: Int) {
    init { require(count in 0..2) { "pulses are bounded to at most 2 (no endless ready indicators)" } }
    companion object { val NONE = Pulse(0, 0) }
}

@Composable
@ReadOnlyComposable
fun <T> mTween(ms: Int, easing: androidx.compose.animation.core.Easing = Curve.precision, delay: Int = 0): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(ms, delay, easing)

fun <T> tweenOrSnap(reduced: Boolean, ms: Int, easing: androidx.compose.animation.core.Easing = Curve.precision, delay: Int = 0): FiniteAnimationSpec<T> =
    if (reduced) snap() else tween(ms, delay, easing)

@Suppress("unused")
fun <T> AnimationSpec<T>.describe() = toString()
