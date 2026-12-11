package lab.vtriage.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.mTween
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.Palette
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/** Stable element-instance id → test tag. Every meaningful instance resolves to a passport (motion/Registry.kt). */
fun Modifier.passport(id: String) = testTag(id)

fun Palette.route(r: RouteId): Color = when (r) {
    RouteId.GENERAL -> routes.general; RouteId.RESPIRATORY -> routes.respiratory; RouteId.ISOLATION -> routes.isolation
    RouteId.FAST_TRACK -> routes.fastTrack; RouteId.CRITICAL -> routes.critical; RouteId.MINOR_TRAUMA -> routes.minorTrauma
}

@Composable
fun routeName(r: RouteId) = when (r) {
    RouteId.GENERAL -> tr("المسار العام", "General")
    RouteId.RESPIRATORY -> tr("المسار التنفسي", "Respiratory")
    RouteId.ISOLATION -> tr("العزل", "Isolation")
    RouteId.FAST_TRACK -> tr("المسار السريع", "Fast Track")
    RouteId.CRITICAL -> tr("الحالات الحرجة", "Critical")
    RouteId.MINOR_TRAUMA -> tr("الإصابات البسيطة", "Minor Trauma")
}

@Composable
fun isRtl() = LocalLayoutDirection.current == LayoutDirection.Rtl

// ------------------------------------------------------------------ text

@Composable
fun T(
    text: String,
    style: TextStyle,
    color: Color = VT.p.ink,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
) = BasicText(
    text, modifier, style.copy(color = color, textAlign = align ?: TextAlign.Start),
    overflow = TextOverflow.Ellipsis, maxLines = maxLines,
)

@Composable
fun Glyph(icon: ImageVector, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier, description: String? = null) =
    Image(icon, description, modifier.size(size), colorFilter = ColorFilter.tint(tint))

/** Micro label: tracked, used for scene/section identifiers. Always paired with a readable label nearby. */
@Composable
fun Micro(text: String, color: Color = VT.p.inkMuted, modifier: Modifier = Modifier) =
    T(text, VT.type.micro, color, modifier, maxLines = 1)

// ------------------------------------------------------------------ surfaces

@Composable
fun Plate(
    modifier: Modifier = Modifier,
    shape: Shape = TightShape,
    color: Color = VT.p.plane,
    accent: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit,
) {
    val rtl = isRtl()
    Box(
        modifier.clip(shape).background(color, shape).edgeLit(shape, VT.p.edgeLight, accent, rtl = rtl),
        content = content,
    )
}

@Composable
fun Rule(modifier: Modifier = Modifier, color: Color = VT.p.rule, vertical: Boolean = false) =
    Box(if (vertical) modifier.width(Geo.hair).fillMaxHeight().background(color) else modifier.height(Geo.hair).fillMaxWidth().background(color))

// ------------------------------------------------------------------ press feedback

/**
 * Press grammar: scale 1→0.97 in 70ms, release 120ms (precision curve); edge light rises.
 * Never blocks the click (feedback is parallel to the action). Reduced motion → no scale.
 */
@Composable
fun pressScale(source: MutableInteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val reduced = VT.reduced
    val s by animateFloatAsState(
        if (pressed && !reduced) 0.97f else 1f,
        mTween(if (pressed) Dur.PRESS else Dur.RELEASE, Curve.precision), label = "press",
    )
    return s
}

enum class KeyTone { PRIMARY, QUIET, CRITICAL, GHOST, TRAINING }

@Composable
fun Key(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: KeyTone = KeyTone.QUIET,
    enabled: Boolean = true,
    shape: Shape = KeyShape,
    height: Dp = Geo.touch,
    sublabel: String? = null,
    stateText: String? = null,
) {
    val p = VT.p
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val (bg, fg, edge) = when (tone) {
        KeyTone.PRIMARY -> Triple(p.brand, p.onBrand, Color.Transparent)
        KeyTone.QUIET -> Triple(p.raised, p.ink, p.ruleStrong.copy(alpha = 0.55f))
        KeyTone.CRITICAL -> Triple(p.routes.critical.copy(alpha = if (p.isDark) 0.14f else 0.08f), p.routes.critical, p.routes.critical)
        KeyTone.GHOST -> Triple(Color.Transparent, p.ink, Color.Transparent)
        KeyTone.TRAINING -> Triple(p.training.copy(alpha = if (p.isDark) 0.16f else 0.10f), p.ink, p.training)
    }
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier
            .heightIn(min = height)
            .defaultMinSize(minWidth = Geo.touch)
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            .clip(shape)
            .background(bg, shape)
            .then(if (edge.alpha > 0f) Modifier.border(if (tone == KeyTone.CRITICAL) 1.5.dp else 1.dp, edge, shape) else Modifier)
            .clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (stateText != null) stateDescription = stateText }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Glyph(icon, fg, 22.dp)
        Column {
            T(label, VT.type.label, fg, maxLines = 3)
            if (sublabel != null) T(sublabel, VT.type.caption, if (tone == KeyTone.PRIMARY) fg.copy(alpha = 0.8f) else p.inkMuted, maxLines = 2)
        }
    }
}

/** Icon-only key, 48dp target, always with an accessible label. */
@Composable
fun IconKey(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = VT.p.ink, enabled: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    Box(
        modifier.size(Geo.touch).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.4f }
            .clip(KeyShape).clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, tint, 22.dp) }
}

// ------------------------------------------------------------------ answer keys (stable positions)

enum class AnswerRole { YES, NO, UNKNOWN, OPTION }

/**
 * Answer key. Positions are stable per question (YES · NO · UNKNOWN, logical order) so muscle memory
 * never lands on the wrong answer. Selection is shown by glyph + thick edge + text state, never colour alone.
 * Selection animation: edge/fill 140ms snap. The key is never disabled by motion.
 */
@Composable
fun AnswerKey(
    label: String,
    role: AnswerRole,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: ImageVector? = null,
    height: Dp = Geo.keyHeight,
) {
    val p = VT.p
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val fill by animateColorAsState(if (selected) p.brandSoft else p.raised, mTween(Dur.CHOICE, Curve.snap), label = "fill")
    val edge by animateColorAsState(if (selected) p.brand else p.ruleStrong.copy(alpha = 0.5f), mTween(Dur.CHOICE, Curve.snap), label = "edge")
    val g = glyph ?: when (role) { AnswerRole.YES -> Glyphs.check; AnswerRole.NO -> Glyphs.no; AnswerRole.UNKNOWN -> Glyphs.unknown; AnswerRole.OPTION -> null }
    val selectedText = tr("محدد", "selected")
    Row(
        modifier.heightIn(min = height).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(KeyShape).background(fill, KeyShape)
            .border(if (selected) Geo.strokeActive else 1.dp, edge, KeyShape)
            .clickable(src, null, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected; if (selected) stateDescription = selectedText }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (g != null) Glyph(g, if (selected) p.brand else p.inkMuted, 24.dp)
        T(label, VT.type.key, p.ink, maxLines = 2)
        if (selected) Box(Modifier.size(8.dp).background(p.brand, RoundedCornerShape(50)))
    }
}

// ------------------------------------------------------------------ ledger

/** Editorial ledger row: label · value, hairline below. Used for result dimensions and metadata. */
@Composable
fun LedgerRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = VT.p.inkMuted,
    valueColor: Color = VT.p.ink,
    note: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val p = VT.p
    Column(modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Glyph(icon, accent, 20.dp); Spacer(Modifier.width(10.dp)) }
            T(label, VT.type.caption, p.inkMuted, Modifier.widthIn(min = 88.dp, max = 150.dp), maxLines = 2)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(value, VT.type.bodyStrong, valueColor, maxLines = 3)
                if (note != null) T(note, VT.type.caption, p.inkMuted, maxLines = 3)
            }
            if (onClick != null) Glyph(Glyphs.forward, p.inkFaint, 18.dp)
        }
        Rule()
    }
}

/** Status chip: glyph + word (non-colour cue) + tone. */
@Composable
fun StatusChip(text: String, color: Color, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(TightShape).border(1.dp, color.copy(alpha = 0.7f), TightShape).background(color.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Glyph(icon, color, 16.dp)
        T(text, VT.type.label, VT.p.ink, maxLines = 1)
    }
}

/** Section heading with a scene/element code. */
@Composable
fun SceneHeading(code: String, title: String, modifier: Modifier = Modifier, sub: String? = null, accent: Color = VT.p.brand) {
    Column(modifier) {
        Micro(code, accent)
        T(title, VT.type.title, VT.p.ink, Modifier.semantics { heading() }, maxLines = 2)
        if (sub != null) T(sub, VT.type.caption, VT.p.inkMuted, maxLines = 3)
    }
}

/** Diagonal hatch used ONLY to mark demo/training/synthetic content. */
fun Modifier.hatch(color: Color, gap: Float = 9f, width: Float = 2.2f) = drawBehind {
    var x = -size.height
    while (x < size.width) {
        drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), width)
        x += gap
    }
}

@Composable
fun EmptyState(title: String, body: String, icon: ImageVector, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    val p = VT.p
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(52.dp).border(1.dp, p.ruleStrong, TightShape), contentAlignment = Alignment.Center) { Glyph(icon, p.inkMuted, 26.dp) }
        T(title, VT.type.heading, p.ink)
        T(body, VT.type.body, p.inkMuted)
        if (action != null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = action)
    }
}

@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = VT.p
    Row(modifier.clip(KeyShape).border(1.dp, p.ruleStrong.copy(alpha = 0.6f), KeyShape)) {
        options.forEachIndexed { i, (key, label) ->
            val sel = key == selected
            val bg by animateColorAsState(if (sel) p.brandSoft else Color.Transparent, mTween(Dur.CHOICE, Curve.snap), label = "seg")
            Box(
                Modifier.heightIn(min = Geo.touch).background(bg).clickable(role = Role.RadioButton) { onSelect(key) }
                    .semantics { this.selected = sel }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (sel) Glyph(Glyphs.check, p.brand, 16.dp)
                    T(label, VT.type.label, if (sel) p.ink else p.inkMuted, maxLines = 1)
                }
            }
            if (i < options.lastIndex) Box(Modifier.width(1.dp).height(Geo.touch).background(p.rule))
        }
    }
}

@Composable
fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, sub: String? = null, icon: ImageVector? = null) {
    val p = VT.p
    val knob by animateFloatAsState(if (checked) 1f else 0f, mTween(Dur.CHOICE, Curve.snap), label = "knob")
    val on = tr("مفعّل", "On"); val off = tr("متوقف", "Off")
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch) { onChange(!checked) }
            .semantics { stateDescription = if (checked) on else off }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Glyph(icon, p.inkMuted, 22.dp); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            T(label, VT.type.bodyStrong, p.ink)
            if (sub != null) T(sub, VT.type.caption, p.inkMuted)
        }
        val rtl = isRtl()
        Canvas(Modifier.size(52.dp, 30.dp)) {
            val track = if (checked) p.brand else p.sunk
            drawRoundRect(track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            drawRoundRect(p.ruleStrong, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            val r = size.height / 2 - 4.dp.toPx()
            val t = if (rtl) 1f - knob else knob
            val cx = size.height / 2 + t * (size.width - size.height)
            drawCircle(if (checked) p.onBrand else p.inkMuted, r, Offset(cx, size.height / 2))
        }
        Spacer(Modifier.width(8.dp))
        T(if (checked) on else off, VT.type.caption, p.inkMuted, Modifier.width(44.dp), maxLines = 1)
    }
}

val Pad = PaddingValues(horizontal = Geo.inset)

/**
 * Scroll affordance for ledgers: a hairline + short ground-coloured fade at the trailing edge, drawn
 * only while more content exists below (non-colour cue: the hairline; never hides text — the fade
 * covers ≤ 18dp and scrolling reveals everything).
 */
fun Modifier.scrollEdge(state: androidx.compose.foundation.ScrollState, ground: Color, rule: Color): Modifier = drawWithContent {
    drawContent()
    if (state.canScrollForward) {
        val h = 18.dp.toPx()
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground), startY = size.height - h, endY = size.height),
            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - h), size = androidx.compose.ui.geometry.Size(size.width, h))
        drawLine(rule, androidx.compose.ui.geometry.Offset(0f, size.height - 0.5f), androidx.compose.ui.geometry.Offset(size.width, size.height - 0.5f), 1.dp.toPx())
    }
}
