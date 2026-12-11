package lab.vtriage.ui.kit

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import lab.vtriage.ui.theme.Geo

/**
 * Signage chamfer: a 45° cut at the LOGICAL top-end corner, small radii elsewhere.
 * It is the system's corner family for things that direct people (route gates, start gate,
 * primary actions). It mirrors with layout direction because it encodes reading flow,
 * not a medical symbol.
 */
class ChamferShape(private val cut: Dp = Geo.chamfer, private val radius: Dp = 3.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val r = with(density) { radius.toPx() }
        val w = size.width; val h = size.height
        val p = Path().apply {
            if (layoutDirection == LayoutDirection.Ltr) {
                moveTo(r, 0f); lineTo(w - c, 0f); lineTo(w, c); lineTo(w, h - r)
                quadraticTo(w, h, w - r, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r)
                lineTo(0f, r); quadraticTo(0f, 0f, r, 0f)
            } else {
                moveTo(c, 0f); lineTo(w - r, 0f); quadraticTo(w, 0f, w, r); lineTo(w, h - r)
                quadraticTo(w, h, w - r, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r)
                lineTo(0f, c); close()
            }
            close()
        }
        return Outline.Generic(p)
    }
}

val KeyShape = RoundedCornerShape(Geo.keyRadius)
val TightShape = RoundedCornerShape(4.dp)

/**
 * Optical edge light. Single source at upper LOGICAL start (design-tokens light.source).
 * Draws a 1dp stroke along the shape outline with a gradient that fades from the lit corner,
 * plus an optional accent edge (route/selection). Geometry is cached per size (drawWithCache):
 * no per-frame allocation. Purely decorative → no semantics.
 */
fun Modifier.edgeLit(
    shape: Shape,
    light: Color,
    accent: Color = Color.Transparent,
    accentWidth: Dp = Geo.strokeActive,
    rtl: Boolean,
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, this)
    val path = Path().apply {
        when (outline) {
            is Outline.Generic -> addPath(outline.path)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Rectangle -> addRect(outline.rect)
        }
    }
    val start = if (rtl) Offset(size.width, 0f) else Offset.Zero
    val end = if (rtl) Offset(size.width * 0.35f, size.height * 0.9f) else Offset(size.width * 0.65f, size.height * 0.9f)
    val brush = Brush.linearGradient(listOf(light, Color.Transparent), start, end)
    val hair = Stroke(1.dp.toPx())
    val acc = Stroke(accentWidth.toPx())
    onDrawWithContent {
        drawContent()
        drawPath(path, brush, style = hair)
        if (accent.alpha > 0f) drawPath(path, accent, style = acc)
    }
}

/** Hairline dashed rule used ONLY for "pending / not yet known" relationships. */
val PendingDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
