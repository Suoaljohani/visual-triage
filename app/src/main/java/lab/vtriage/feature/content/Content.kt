package lab.vtriage.feature.content

import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lab.vtriage.AppContainer
import lab.vtriage.data.LoadedPolicy
import lab.vtriage.domain.policy.PolicyKind
import lab.vtriage.domain.policy.PpeZone
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.EmptyState
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.KeyShape
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.StatusChip
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.IconKey
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.route
import lab.vtriage.ui.kit.routeName
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.mTween
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/** Content source for PPE/instructions: the active approved policy if any, else the fictional demo (marked). */
@Composable
fun contentPolicy(c: AppContainer, demo: Boolean) = produceState<LoadedPolicy?>(null, demo) {
    value = if (demo) c.policies.demo() else c.policies.activeClinicalNow() ?: c.policies.demo()
}

@Composable
private fun SourceLine(lp: LoadedPolicy) {
    val p = VT.p
    val demo = lp.pkg.kind != PolicyKind.CLINICAL
    // Chip first, provenance id beneath it: the id is never truncated into an unreadable stub.
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (demo) StatusChip(tr("محتوى تدريبي خيالي", "Fictional training content"), p.demo, Glyphs.training)
        else StatusChip(tr("من السياسة المعتمدة", "From approved policy"), p.ok, Glyphs.shield)
        Micro(lab.vtriage.feature.more.iso("${lp.pkg.policyId} · v${lp.pkg.version}"), p.inkFaint)
    }
}

// =====================================================================================  S08 PPE

/**
 * S08 PPE — an original standing-figure diagram with five zone anchors joined by leader lines to a
 * zone ledger. Items come ONLY from the loaded policy (demo items are labelled training items).
 * Selecting a zone (diagram or ledger) brings its leader line forward; no item is invented.
 */
@Composable
fun PpeScreen(c: AppContainer, precautions: List<String>, demo: Boolean, onBack: () -> Unit) {
    val lp by contentPolicy(c, demo)
    Scene("S08", tr("معدات الوقاية الشخصية", "Personal protective equipment"), onBack) {
        val pol = lp ?: return@Scene
        val p = VT.p
        val isAr = LocalLang.current == Lang.AR
        val defs = pol.pkg.precautionDefs.filter { precautions.isEmpty() || it.id in precautions }
        val ids = defs.flatMap { it.ppe }.toSet()
        val items = pol.pkg.ppe.filter { precautions.isEmpty() || it.id in ids }
        var zone by rememberSaveable { mutableStateOf<String?>(null) }
        val inset = bodyInset()
        if (items.isEmpty()) {
            EmptyState(tr("لا توجد عناصر وقاية في السياسة", "No PPE items in the policy"),
                tr("لا تعرض الأداة معدات غير واردة في سياسة معتمدة.", "The instrument never shows equipment that is not in a policy."), Glyphs.ppe, Modifier.padding(inset))
            return@Scene
        }
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(0.36f).fillMaxHeight()) {
                SourceLine(pol)
                Spacer(Modifier.height(8.dp))
                if (precautions.isNotEmpty()) T(tr("مُرشَّح حسب: ", "Filtered by: ") + defs.joinToString(" · ") { it.label.pick(isAr) }, VT.type.caption, p.inkMuted, maxLines = 2)
                Figure(items.map { it.zone }.toSet(), zone?.let { PpeZone.valueOf(it) }, { zone = it.name }, Modifier.weight(1f).fillMaxWidth())
            }
            val sc = rememberScrollState()
            Column(Modifier.weight(0.64f).fillMaxHeight().scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("ppe.ledger")) {
                PpeZone.entries.filter { z -> items.any { it.zone == z } }.forEach { z ->
                    val on = zone == z.name
                    Column(Modifier.fillMaxWidth().clickable(role = Role.Tab) { zone = z.name }.semantics { selected = on }
                        .background(if (on) p.brandSoft else androidx.compose.ui.graphics.Color.Transparent).padding(vertical = 10.dp, horizontal = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Micro("${z.ordinal + 1}", if (on) p.brand else p.inkFaint)
                            T(zoneName(z), VT.type.heading, p.ink)
                        }
                        items.filter { it.zone == z }.forEach { i ->
                            Column(Modifier.padding(start = 26.dp, top = 6.dp)) {
                                T(i.label.pick(isAr), VT.type.bodyStrong, p.ink)
                                T(i.detail.pick(isAr), VT.type.caption, p.inkMuted)
                            }
                        }
                    }
                    Rule()
                }
            }
        }
    }
}

@Composable
fun zoneName(z: PpeZone) = when (z) {
    PpeZone.HEAD -> tr("الرأس", "Head"); PpeZone.EYES_FACE -> tr("العينان والوجه", "Eyes & face")
    PpeZone.RESPIRATORY -> tr("الجهاز التنفسي", "Respiratory"); PpeZone.BODY -> tr("الجسم", "Body"); PpeZone.HANDS -> tr("اليدان", "Hands")
}

/** Original schematic figure (not anatomical illustration). Zone anchors are numbered (non-colour cue). */
@Composable
private fun Figure(zones: Set<PpeZone>, selected: PpeZone?, onSelect: (PpeZone) -> Unit, modifier: Modifier) {
    val p = VT.p
    val glow by animateFloatAsState(if (selected != null) 1f else 0f, mTween(Dur.FOCUS, Curve.precision), label = "zone")
    val desc = zones.joinToString { it.name }
    Box(modifier.passport("ppe.figure").semantics { contentDescription = desc }) {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        var anchorsPx by androidx.compose.runtime.remember { mutableStateOf(emptyMap<PpeZone, Offset>()) }
        Canvas(Modifier.fillMaxSize().pointerInput(zones) {
            detectTapGestures { tap -> anchorsPx.filterKeys { it in zones }.minByOrNull { (it.value - tap).getDistance() }?.takeIf { (it.value - tap).getDistance() < 56.dp.toPx() }?.let { onSelect(it.key) } }
        }) {
            // Figure sits at the logical start; leader lines run toward the ledger at the logical end.
            val h = size.height; val cx = size.width * (if (rtl) 0.62f else 0.38f); val u = h / 10f
            val s = Stroke(1.6.dp.toPx())
            drawCircle(p.ruleStrong, u * 0.9f, Offset(cx, u * 1.3f), style = s)                                  // head
            val torso = Path().apply { moveTo(cx - u * 1.5f, u * 3f); lineTo(cx + u * 1.5f, u * 3f); lineTo(cx + u * 1.1f, u * 6.4f); lineTo(cx - u * 1.1f, u * 6.4f); close() }
            drawPath(torso, p.ruleStrong, style = s)
            drawLine(p.ruleStrong, Offset(cx - u * 1.5f, u * 3.1f), Offset(cx - u * 2.3f, u * 5.9f), s.width)   // arms
            drawLine(p.ruleStrong, Offset(cx + u * 1.5f, u * 3.1f), Offset(cx + u * 2.3f, u * 5.9f), s.width)
            drawLine(p.ruleStrong, Offset(cx - u * 0.6f, u * 6.4f), Offset(cx - u * 0.8f, u * 9.6f), s.width)    // legs
            drawLine(p.ruleStrong, Offset(cx + u * 0.6f, u * 6.4f), Offset(cx + u * 0.8f, u * 9.6f), s.width)
            val anchors = mapOf(
                PpeZone.HEAD to Offset(cx, u * 0.55f), PpeZone.EYES_FACE to Offset(cx + u * 0.35f, u * 1.15f),
                PpeZone.RESPIRATORY to Offset(cx, u * 1.85f), PpeZone.BODY to Offset(cx, u * 4.6f), PpeZone.HANDS to Offset(cx + u * 2.35f, u * 6.1f),
            )
            anchorsPx = anchors
            anchors.forEach { (z, o) ->
                if (z !in zones) return@forEach
                val on = z == selected
                val end = Offset(if (rtl) 4.dp.toPx() else size.width - 4.dp.toPx(), o.y)
                drawLine(if (on) p.brand.copy(alpha = 0.4f + 0.6f * glow) else p.rule, o, end, if (on) 2.dp.toPx() else 1.dp.toPx())
                drawCircle(if (on) p.brand else p.inkMuted, if (on) 6.dp.toPx() else 4.dp.toPx(), o)
            }
        }
        // Tap targets: anchors accept taps within 56dp; the zone ledger rows (≥48dp) are the accessible path.
    }
}

// =====================================================================================  S09 INSTRUCTIONS

/**
 * S09 PATIENT INSTRUCTIONS — a large reading plane for the person being guided. Language is chosen
 * for the PATIENT independently of the UI language. Text comes only from the policy's patient messages.
 */
@Composable
fun InstructionsScreen(c: AppContainer, initial: RouteId?, demo: Boolean, onBack: () -> Unit) {
    val lp by contentPolicy(c, demo)
    Scene("S09", tr("تعليمات المراجع", "Patient instructions"), onBack) {
        val pol = lp ?: return@Scene
        val p = VT.p
        var route by rememberSaveable { mutableStateOf(initial?.key ?: pol.pkg.patientMessages.firstOrNull()?.route) }
        val uiLang = localLangName()
        var patientLang by rememberSaveable { mutableStateOf(uiLang) }
        var scale by rememberSaveable { mutableStateOf(1f) }
        val inset = bodyInset()
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(220.dp).fillMaxHeight().verticalScroll(rememberScrollState()).passport("instr.routes"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SourceLine(pol)
                Spacer(Modifier.height(4.dp))
                RouteId.entries.forEach { r ->
                    val has = pol.pkg.patientMessages.any { it.route == r.key }
                    val on = route == r.key
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(KeyShape).background(if (on) p.raised else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.dp, if (on) p.route(r) else p.rule, KeyShape).clickable(enabled = has, role = Role.Tab) { route = r.key }
                        .semantics { selected = on }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Glyph(Glyphs.route(r), if (has) p.route(r) else p.inkFaint, 22.dp)
                        Column(Modifier.weight(1f)) {
                            T(routeName(r), VT.type.label, if (has) p.ink else p.inkFaint, maxLines = 2)
                            if (!has) T(tr("لا يوجد نص معتمد", "No approved text"), VT.type.caption, p.inkFaint, maxLines = 1)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Micro(tr("لغة المراجع", "PATIENT LANGUAGE"), p.inkMuted)
                    Segmented(listOf("AR" to "العربية", "EN" to "English"), patientLang, { patientLang = it })
                    Spacer(Modifier.weight(1f))
                    IconKey(Glyphs.no, tr("تصغير النص", "Smaller text"), { scale = (scale - 0.15f).coerceAtLeast(0.85f) }, enabled = scale > 0.85f)
                    // visible readout, so the two keys read as a size control rather than add/remove
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Micro(tr("حجم النص", "TEXT SIZE"), p.inkFaint)
                        T("${(scale * 100).roundToInt()}%", VT.type.bodyStrong, p.ink)
                    }
                    IconKey(Glyphs.plus, tr("تكبير النص", "Larger text"), { scale = (scale + 0.15f).coerceAtMost(1.6f) }, enabled = scale < 1.6f)
                }
                Spacer(Modifier.height(10.dp))
                val msg = pol.pkg.patientMessages.firstOrNull { it.route == route }
                val dir = if (patientLang == "AR") LayoutDirection.Rtl else LayoutDirection.Ltr
                Plate(Modifier.weight(1f).fillMaxWidth().passport("instr.plane"), TightShape, p.plane, route?.let { RouteId.of(it) }?.let { p.route(it) } ?: p.rule) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        val sc = rememberScrollState()
                        Column(Modifier.fillMaxSize().scrollEdge(sc, p.plane, p.ruleStrong).verticalScroll(sc).padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (msg == null) {
                                T(if (patientLang == "AR") "لا يوجد نص معتمد لهذه الوجهة." else "No approved text for this destination.", VT.type.prompt, p.inkMuted)
                            } else {
                                val r = RouteId.of(msg.route)
                                if (r != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Glyph(Glyphs.route(r), p.route(r), 40.dp)
                                    T(if (patientLang == "AR") arName(r) else enName(r), VT.type.title, p.inkMuted)
                                }
                                val st = VT.type.display
                                T(if (patientLang == "AR") msg.text.ar else msg.text.en, st.copy(fontSize = st.fontSize * scale * 0.85f, lineHeight = st.lineHeight * scale * 0.85f), p.ink, Modifier.passport("instr.text"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun localLangName() = if (LocalLang.current == Lang.AR) "AR" else "EN"

private fun arName(r: RouteId) = when (r) {
    RouteId.GENERAL -> "المسار العام"; RouteId.RESPIRATORY -> "المسار التنفسي"; RouteId.ISOLATION -> "العزل"
    RouteId.FAST_TRACK -> "المسار السريع"; RouteId.CRITICAL -> "الحالات الحرجة"; RouteId.MINOR_TRAUMA -> "الإصابات البسيطة"
}
private fun enName(r: RouteId) = when (r) {
    RouteId.GENERAL -> "General"; RouteId.RESPIRATORY -> "Respiratory"; RouteId.ISOLATION -> "Isolation"
    RouteId.FAST_TRACK -> "Fast Track"; RouteId.CRITICAL -> "Critical"; RouteId.MINOR_TRAUMA -> "Minor Trauma"
}

@Suppress("unused") private val keep = listOf(Size.Zero, 0.sp)
