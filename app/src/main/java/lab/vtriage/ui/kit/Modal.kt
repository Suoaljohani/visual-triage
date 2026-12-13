package lab.vtriage.ui.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import lab.vtriage.ui.theme.VT

/** In-window modal (no separate dialog window): scrim + springy card. Tap outside closes when [dismissible]. */
@Composable
fun Modal(onDismiss: () -> Unit, maxWidth: Dp = 760.dp, dismissible: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val m = VT.motion
    val state = remember { MutableTransitionState(!m.enabled).apply { targetState = true } }
    Box(
        Modifier.fillMaxSize().zIndex(10f).background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, null) { if (dismissible) onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            state,
            enter = fadeIn(tween(m.ms(180))) + scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.88f),
            exit = fadeOut(tween(m.ms(120))) + scaleOut(targetScale = 0.95f),
        ) {
            Panel(
                Modifier.padding(24.dp).widthIn(max = maxWidth).clickable(remember { MutableInteractionSource() }, null) {},
                color = VT.p.panel, padding = 24.dp, content = content,
            )
        }
    }
}
