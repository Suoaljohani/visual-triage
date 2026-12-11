package lab.vtriage.ui.chrome

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lab.vtriage.domain.policy.EmergencyGuidance
import lab.vtriage.domain.policy.LText
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.IconKey
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.hatch
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.tweenOrSnap
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/** What the persistent mode badge must declare. Always visible in the header. */
enum class ModeBadge { DEMO, TRAINING, CLINICAL_LOCKED, CLINICAL_ACTIVE, ADMIN }

/** App-wide UI services provided from the root. */
class Chrome(
    val badge: ModeBadge,
    val activePolicyLabel: String?,
    val emergency: EmergencyGuidance?,
    val openEmergency: () -> Unit,
    val feedback: Feedback,
)

class Feedback(private val view: View?, private val haptic: Boolean, private val sound: Boolean) {
    fun confirm() { if (haptic) view?.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY); if (sound) view?.playSoundEffect(SoundEffectConstants.CLICK) }
    fun tick() { if (haptic) view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
}

val LocalChrome = staticCompositionLocalOf<Chrome> { error("Chrome not provided") }
val LocalCompact = compositionLocalOf { false }

/** Generic, non-clinical static guidance used when no approved emergency text is installed. */
val BuiltInEmergency = EmergencyGuidance(
    LText("اتبع إجراء الطوارئ المعتمد في المنشأة الآن", "Follow the facility's approved emergency procedure now"),
    listOf(
        LText("لا تنتظر أي سؤال أو نتيجة أو حركة على هذه الشاشة.", "Do not wait for any question, result or animation on this screen."),
        LText("صعّد الحالة فورًا عبر المسار المحلي المعتمد للطوارئ.", "Escalate immediately through the approved local emergency pathway."),
        LText("هذا الجهاز أداة فرز بصري داعمة، ولا يغني عن التقييم السريري.", "This device is a supportive visual-screening tool and does not replace clinical assessment."),
    ),
)

/**
 * Scene frame: header (52dp; 44dp when compact) + hairline + body. Header carries, on every scene:
 * wordmark + scene id, mode badge (demo/training/locked), and the Escalate key (never hidden).
 */
@Composable
fun Scene(
    code: String,
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val compact = LocalCompact.current
    Column(modifier.fillMaxSize().background(VT.p.ground)) {
        Header(code, title, onBack, if (compact) Geo.headerCompact else Geo.headerHeight, trailing)
        Column(Modifier.weight(1f).fillMaxWidth(), content = content)
    }
}

@Composable
private fun Header(code: String, title: String, onBack: (() -> Unit)?, height: Dp, trailing: (@Composable () -> Unit)?) {
    val p = VT.p
    val chrome = LocalChrome.current
    // Large text: the header grows (never clips) and the wordmark line — decor — yields first.
    val large = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) IconKey(Glyphs.back, tr("رجوع", "Back"), onBack, Modifier.passport("chrome.back")) else Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() }) {
                if (!large) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    T("V‑TRIAGE", VT.type.micro.copy(letterSpacing = VT.type.micro.letterSpacing), p.ink, maxLines = 1)
                    Micro(code, p.inkFaint)
                }
                T(title, VT.type.heading, p.ink, maxLines = 1, modifier = Modifier.passport("chrome.title"))
            }
            if (trailing != null) { trailing(); Spacer(Modifier.width(8.dp)) }
            ModeBadgeView(chrome.badge, chrome.activePolicyLabel)
            Spacer(Modifier.width(8.dp))
            Key(
                tr("تصعيد فوري", "Escalate now"), chrome.openEmergency, Modifier.passport("chrome.escalate"),
                icon = Glyphs.critical, tone = KeyTone.CRITICAL, height = Geo.touch,
            )
        }
        when (chrome.badge) {
            ModeBadge.DEMO -> Box(Modifier.fillMaxWidth().height(3.dp).clipToBounds().hatch(p.demo.copy(alpha = 0.55f), gap = 7f, width = 1.6f))
            ModeBadge.TRAINING -> Box(Modifier.fillMaxWidth().height(3.dp).background(p.training))
            else -> Rule()
        }
    }
}

@Composable
fun ModeBadgeView(badge: ModeBadge, policy: String?, modifier: Modifier = Modifier) {
    val p = VT.p
    val (text, icon, color) = when (badge) {
        ModeBadge.DEMO -> Triple(tr("عرض تجريبي · بيانات خيالية", "DEMO · fictional data"), Glyphs.training, p.demo)
        ModeBadge.TRAINING -> Triple(tr("تدريب · حالات خيالية", "TRAINING · fictional cases"), Glyphs.training, p.training)
        ModeBadge.CLINICAL_LOCKED -> Triple(tr("السريري مقفل", "Clinical locked"), Glyphs.lock, p.warn)
        ModeBadge.CLINICAL_ACTIVE -> Triple(tr("سريري", "Clinical") + (policy?.let { " · $it" } ?: ""), Glyphs.shield, p.ok)
        ModeBadge.ADMIN -> Triple(tr("إدارة محلية", "Local admin"), Glyphs.lock, p.brand)
    }
    Row(
        modifier.passport("chrome.mode-badge").height(36.dp).widthIn(max = 260.dp).clipToBounds()
            .then(if (badge == ModeBadge.DEMO) Modifier.hatch(p.demo.copy(alpha = 0.16f)) else Modifier.background(color.copy(alpha = 0.08f)))
            .border(1.dp, color.copy(alpha = 0.7f), TightShape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Glyph(icon, color, 16.dp)
        T(text, VT.type.label, p.ink, maxLines = 1)
    }
}

/**
 * EMERGENCY GUIDANCE — static, immediate (t=0), never gated by animation/form/score/room.
 * Optional single edge cue: critical border alpha 1→0.4 over 280ms ONCE (no loop, no flash);
 * reduced motion → static border. Close is always available.
 */
@Composable
fun EmergencyOverlay(guidance: EmergencyGuidance?, approved: Boolean, onClose: () -> Unit) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val g = guidance ?: BuiltInEmergency
    val reduced = VT.reduced
    val cue = remember { Animatable(1f) }
    LaunchedEffect(Unit) { if (!reduced) cue.animateTo(0.4f, tweenOrSnap(false, Dur.ROOM)) else cue.snapTo(0.4f) }
    BackHandler(onBack = onClose)
    val title = tr("إرشاد الطوارئ", "Emergency guidance")
    Box(
        Modifier.fillMaxSize().background(p.ground.copy(alpha = 0.97f))
            .clickable(remember { MutableInteractionSource() }, null) {} // consume touches behind
            .semantics { paneTitle = title }
            .passport("emergency.overlay")
            .drawWithContent { drawContent(); drawRect(p.routes.critical.copy(alpha = cue.value), style = Stroke(4.dp.toPx())) },
    ) {
        Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.weight(0.36f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Glyph(Glyphs.critical, p.routes.critical, 72.dp)
                Micro(tr("إرشاد ثابت · فوري", "STATIC · IMMEDIATE"), p.routes.critical)
                T(g.title.pick(isAr), VT.type.title, p.ink, Modifier.semantics { heading() })
                T(
                    if (approved) tr("النص من السياسة المعتمدة النشطة.", "Text from the active approved policy.")
                    else tr("لا توجد سياسة معتمدة مثبتة: هذا نص عام ثابت يحيل إلى إجراء المنشأة.", "No approved policy installed: generic static text that defers to the facility procedure."),
                    VT.type.caption, p.inkMuted,
                )
            }
            Column(Modifier.weight(0.64f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                g.steps.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(32.dp).border(1.5.dp, p.routes.critical, TightShape), contentAlignment = Alignment.Center) { T("${i + 1}", VT.type.label, p.routes.critical) }
                        Spacer(Modifier.width(14.dp))
                        T(s.pick(isAr), VT.type.prompt.copy(fontSize = VT.type.title.fontSize), p.ink, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Key(tr("إغلاق والعودة إلى الشاشة", "Close and return"), onClose, Modifier.passport("emergency.close"), icon = Glyphs.close, tone = KeyTone.QUIET)
            }
        }
    }
}

/**
 * Forced-portrait guard (Android 16 large screens may ignore sensorLandscape). Clinical content stays
 * COMPOSED underneath (session state preserved); this opaque layer shows rotation guidance and keeps the
 * Escalate path one tap away. It is never a portrait workflow.
 */
@Composable
fun OrientationGuard(content: @Composable () -> Unit) {
    val chrome = LocalChrome.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val compact = maxHeight < 380.dp || maxWidth < 700.dp
        CompositionLocalProvider(LocalCompact provides compact) { content() }
        if (portrait) {
            val p = VT.p
            Column(
                Modifier.fillMaxSize().background(p.ground).clickable(remember { MutableInteractionSource() }, null) {}.padding(28.dp).passport("guard.portrait"),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Glyph(Glyphs.device, p.inkMuted, 64.dp)
                T(tr("أدِر الجهاز إلى الوضع الأفقي", "Rotate the device to landscape"), VT.type.title, p.ink)
                T(tr("هذه الأداة مصممة للعرض الأفقي فقط. تم حفظ الجلسة الحالية كما هي.", "This instrument is landscape-only. Your current session is preserved."), VT.type.body, p.inkMuted)
                Key(tr("تصعيد فوري", "Escalate now"), chrome.openEmergency, icon = Glyphs.critical, tone = KeyTone.CRITICAL, height = 56.dp)
            }
        }
    }
}

/** Shared body padding that collapses on compact screens (decor collapses before content). */
@Composable
fun bodyInset(): Dp = if (LocalCompact.current) Geo.insetCompact else Geo.inset

@Composable
fun rememberFeedback(haptic: Boolean, sound: Boolean): Feedback {
    val view = LocalView.current
    return remember(view, haptic, sound) { Feedback(view, haptic, sound) }
}

@Suppress("unused") private val keepColor = Color.Unspecified
