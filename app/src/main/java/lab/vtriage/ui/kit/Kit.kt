package lab.vtriage.ui.kit

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import lab.vtriage.R
import lab.vtriage.data.BgKind
import lab.vtriage.ui.theme.LocalAppearance
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.onColor

// ------------------------------------------------------------------ surfaces

/** Background chosen by the administrator: preset light field, solid, gradient or photo with dim. */
@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    val a = LocalAppearance.current
    val p = VT.p
    Box(modifier.fillMaxSize().background(p.ground)) {
        when (a.bgKind) {
            BgKind.PRESET -> Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(listOf(p.bgA, p.ground, p.bgB), Offset.Zero, Offset(size.width, size.height)))
                drawCircle(Brush.radialGradient(listOf(p.primary.copy(alpha = if (p.isDark) 0.16f else 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.05f), radius = size.minDimension * 0.9f), radius = size.minDimension * 0.9f, center = Offset(size.width * 0.12f, size.height * 0.05f))
                drawCircle(Brush.radialGradient(listOf(p.accent.copy(alpha = if (p.isDark) 0.10f else 0.07f), Color.Transparent),
                    center = Offset(size.width * 0.95f, size.height * 1.0f), radius = size.minDimension * 0.8f), radius = size.minDimension * 0.8f, center = Offset(size.width * 0.95f, size.height))
            }
            BgKind.SOLID -> Box(Modifier.fillMaxSize().background(Color(a.bgColor1)))
            BgKind.GRADIENT -> Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(a.bgColor1), Color(a.bgColor2)))))
            BgKind.IMAGE -> {
                val bmp = rememberFileBitmap(a.bgImage)
                if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(p.ground.copy(alpha = a.bgDim.coerceIn(0f, 0.95f))))
            }
        }
    }
}

@Composable
fun rememberFileBitmap(path: String?, maxPx: Int = 2400) = remember(path) {
    path?.let { File(it) }?.takeIf { it.isFile }?.let { f ->
        runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            var s = 1; while (maxOf(o.outWidth, o.outHeight) / s > maxPx) s *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
        }.getOrNull()
    }
}

/** Working surface. Opacity is admin-controlled so photos/gradients can show through. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color? = null,
    border: Color? = null,
    shape: Shape? = null,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = VT.p
    val a = LocalAppearance.current
    val sh = shape ?: VT.shape
    val c = color ?: p.panel.copy(alpha = a.panelOpacity.coerceIn(0.5f, 1f))
    Column(
        modifier
            .clip(sh)
            .background(c)
            .drawBehind {
                // top light edge: gives each panel a lit upper rim (optical depth without heavy shadow)
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (p.isDark) 0.05f else 0.35f), Color.Transparent), endY = 60f))
            }
            .border(BorderStroke(1.dp, border ?: p.rule), sh)
            .padding(padding),
        content = content,
    )
}

// ------------------------------------------------------------------ buttons

/** Base tappable: press spring, ripple-free (the scale is the feedback), 48dp minimum, haptic tick. */
@Composable
fun Tap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    color: Color = Color.Transparent,
    border: BorderStroke? = null,
    enabled: Boolean = true,
    label: String? = null,
    haptic: Boolean = true,
    scaleTo: Float = 0.96f,
    content: @Composable BoxScope.() -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val h = rememberHaptics()
    val sh = shape ?: VT.shapeSm
    Box(
        modifier
            .pressScale(src, scaleTo)
            .defaultMinSize(48.dp, 48.dp)
            .clip(sh)
            .background(color)
            .then(if (border != null) Modifier.border(border, sh) else Modifier)
            .clickable(src, null, enabled = enabled, role = Role.Button) { if (haptic) h.tap(); onClick() }
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun Btn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = VT.p.primary,
    textColor: Color = onColor(color),
    enabled: Boolean = true,
    big: Boolean = false,
) {
    Tap(onClick, modifier.height(if (big) 64.dp else 52.dp), color = color, enabled = enabled) {
        Row(Modifier.padding(horizontal = if (big) 26.dp else 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) { Icon(icon, null, tint = textColor, modifier = Modifier.size(if (big) 26.dp else 21.dp)); Spacer(Modifier.width(10.dp)) }
            Text(text, style = if (big) VT.type.title else VT.type.label, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun GhostBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = VT.p.ink, enabled: Boolean = true) {
    Tap(onClick, modifier.height(48.dp), border = BorderStroke(1.dp, VT.p.ruleStrong.copy(alpha = 0.6f)), enabled = enabled) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, style = VT.type.label, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun IconBtn(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = VT.p.ink, bg: Color = VT.p.raised.copy(alpha = 0.7f), enabled: Boolean = true) {
    Tap(onClick, modifier.size(48.dp), shape = CircleShape, color = bg, label = label, enabled = enabled) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = false) {
    val bg = if (filled) color else color.copy(alpha = 0.16f)
    val fg = if (filled) onColor(color) else color
    Row(
        modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = VT.type.micro, color = fg, maxLines = 1)
    }
}

/** Icon inside a tinted rounded square: the app's recurring "mark" container. */
@Composable
fun Mark(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp, solid: Boolean = false) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(if (solid) color else color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (solid) onColor(color) else color, modifier = Modifier.size(size * 0.56f)) }
}

// ------------------------------------------------------------------ inputs

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    number: Boolean = false,
    password: Boolean = false,
    style: TextStyle = VT.type.body,
    /** Force a writing direction, e.g. Ltr for the English half of a bilingual field inside an Arabic screen. */
    direction: androidx.compose.ui.text.style.TextDirection? = null,
) {
    val p = VT.p
    val st = if (direction != null) style.copy(textDirection = direction) else style
    Column(modifier) {
        if (label != null) { Text(label, style = VT.type.micro, color = p.inkMuted); Spacer(Modifier.height(4.dp)) }
        Box(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).clip(VT.shapeSm).background(p.sunk.copy(alpha = 0.7f))
                .border(1.dp, p.rule, VT.shapeSm).padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) Text(placeholder, style = st, color = p.inkFaint)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth(), singleLine = singleLine, textStyle = st.copy(color = p.ink),
                cursorBrush = SolidColor(p.primary),
                keyboardOptions = KeyboardOptions(keyboardType = when { password -> KeyboardType.NumberPassword; number -> KeyboardType.Number; else -> KeyboardType.Text }),
                visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            )
        }
    }
}

@Composable
fun Switch(on: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier, sub: String? = null, icon: ImageVector? = null) {
    val p = VT.p
    val dirSign = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
    val x by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), label = "sw")
    Tap({ onChange(!on) }, modifier.fillMaxWidth(), scaleTo = 0.985f) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, tint = p.inkMuted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(label, style = VT.type.bodyStrong, color = p.ink)
                if (sub != null) Text(sub, style = VT.type.caption, color = p.inkMuted)
            }
            Box(Modifier.width(52.dp).height(30.dp).clip(RoundedCornerShape(50)).background(androidx.compose.ui.graphics.lerp(p.sunk, p.primary, x)).padding(3.dp)) {
                Box(Modifier.size(24.dp).graphicsLayer { translationX = x * 22.dp.toPx() * dirSign }
                    .clip(CircleShape).background(if (on) p.onPrimary else p.inkMuted))
            }
        }
    }
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val p = VT.p
    Row(modifier.clip(VT.shapeSm).background(p.sunk.copy(alpha = 0.7f)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (v, label) ->
            val sel = v == selected
            Tap({ onSelect(v) }, Modifier.weight(1f).height(44.dp), color = if (sel) p.primary else Color.Transparent, scaleTo = 0.97f) {
                Text(label, style = VT.type.label, color = if (sel) p.onPrimary else p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp))
            }
        }
    }
}

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, display: String, modifier: Modifier = Modifier, steps: Int = 0) {
    val p = VT.p
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = VT.type.bodyStrong, color = p.ink, modifier = Modifier.weight(1f))
            Text(display, style = VT.type.label, color = p.primary)
        }
        Slider(value, onChange, valueRange = range, steps = steps, colors = SliderDefaults.colors(thumbColor = p.primary, activeTrackColor = p.primary, inactiveTrackColor = p.sunk))
    }
}

// ------------------------------------------------------------------ text helpers

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(VT.p.primary))
        Spacer(Modifier.width(10.dp))
        Text(text, style = VT.type.heading, color = VT.p.ink, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Counts animate between real values (never invented). */
@Composable
fun Count(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val m = VT.motion
    AnimatedContent(
        value, modifier,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(tween(m.ms(360), easing = Ease.enter)) { if (up) it else -it } + fadeIn(tween(m.ms(240)))) togetherWith
                (slideOutVertically(tween(m.ms(260), easing = Ease.exit)) { if (up) -it else it } + fadeOut(tween(m.ms(180))))
        }, label = "count",
    ) { Text("$it", style = style, color = color) }
}

/** Unicode first-strong isolate: keeps numbers/latin ids from scrambling Arabic punctuation. */
fun iso(s: String) = "\u2068$s\u2069"  // FIRST STRONG ISOLATE … POP DIRECTIONAL ISOLATE

@Composable
fun Logo(modifier: Modifier = Modifier, height: Dp = 40.dp) {
    val a = LocalAppearance.current
    if (!a.showLogo) return
    val custom = rememberFileBitmap(a.logoImage, 800)
    if (custom != null) Image(custom, null, modifier.height(height).widthIn(max = 220.dp), contentScale = ContentScale.Fit)
    else Image(painterResource(if (VT.p.isDark) R.drawable.hadithah_logo_white else R.drawable.hadithah_logo_color), null, modifier.height(height), contentScale = ContentScale.Fit)
}

@Composable
fun Empty(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = VT.p.inkFaint, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(8.dp))
        Text(text, style = VT.type.body, color = VT.p.inkMuted)
    }
}

val Zero = PaddingValues(0.dp)
