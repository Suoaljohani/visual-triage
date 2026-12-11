package lab.vtriage.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lab.vtriage.R
import lab.vtriage.ui.chrome.LocalCompact
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.isRtl
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.tweenOrSnap
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/** Real local summary values for Home (no invented history). */
data class HomeSummary(
    val clinicalActive: Boolean,
    val clinicalPolicyLabel: String?,
    val roomsAvailable: Int?,
    val roomsTotal: Int,
    val roomsIllustrative: Boolean,
    val clinicalSessionsToday: Int,
    val trainingRecords: Int,
    val references: Int,
    val outbreakLocked: Boolean,
)

enum class Dest { DEMO, CLINICAL, ROOMS, HISTORY, ANALYTICS, OUTBREAK, TRAINING, REFERENCES, ADMIN, SETTINGS, PPE, INSTRUCTIONS }

/**
 * S02 HOME — anchored start gate (logical start) + wayfinding directory with live local values.
 * Not a scene selector, not a card grid: a signage directory with hairline rows.
 * The gate carries a preview of the passage datum that becomes the rail in S03–S07.
 */
@Composable
fun HomeScreen(s: HomeSummary, go: (Dest) -> Unit) {
    val p = VT.p
    val inset = bodyInset()
    val compact = LocalCompact.current
    Scene("S02", tr("الرئيسية", "Home"), onBack = null) {
        Row(Modifier.fillMaxSize().padding(inset), horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 24.dp)) {
            StartGate(s, Modifier.weight(0.42f).fillMaxHeight(), go)
            Column(Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("home.directory")) {
                Micro(tr("دليل الأقسام · بيانات محلية فعلية", "DIRECTORY · ACTUAL LOCAL DATA"), p.inkMuted)
                Spacer(Modifier.height(4.dp))
                val rooms = when {
                    s.roomsTotal == 0 -> tr("لا يوجد مخطط مُعدّ", "No plan configured")
                    s.roomsAvailable == null -> tr("${s.roomsTotal} مناطق · الحالة غير محدثة", "${s.roomsTotal} areas · status not set")
                    else -> tr("${s.roomsAvailable}/${s.roomsTotal} متاحة", "${s.roomsAvailable}/${s.roomsTotal} available")
                } + if (s.roomsIllustrative) tr(" · توضيحي", " · illustrative") else ""
                val rows = listOf(
                    Triple(Dest.ROOMS, Glyphs.rooms, tr("خريطة المناطق", "Area map") to rooms),
                    Triple(Dest.HISTORY, Glyphs.history, tr("السجل المحلي", "Local history") to tr("${s.clinicalSessionsToday} سريرية اليوم · ${s.trainingRecords} تدريبية", "${s.clinicalSessionsToday} clinical today · ${s.trainingRecords} training")),
                    Triple(Dest.ANALYTICS, Glyphs.analytics, tr("التقارير والتصدير", "Reports & export") to tr("PDF · XLSX محلي", "Local PDF · XLSX")),
                    Triple(Dest.OUTBREAK, Glyphs.outbreak, tr("وضع التفشي", "Outbreak mode") to if (s.outbreakLocked) tr("مقفل · لا بروتوكول معتمد", "Locked · no approved protocol") else tr("متاح", "Available")),
                    Triple(Dest.TRAINING, Glyphs.training, tr("التدريب", "Training") to tr("حالات خيالية منفصلة", "Separate fictional cases")),
                    Triple(Dest.REFERENCES, Glyphs.reference, tr("المراجع", "References") to tr("${s.references} مستند محلي", "${s.references} local documents")),
                    Triple(Dest.ADMIN, Glyphs.lock, tr("الإدارة المحلية", "Local admin") to tr("رمز PIN · السياسات · النسخ", "PIN · policies · backup")),
                    Triple(Dest.SETTINGS, Glyphs.settings, tr("الإعدادات", "Settings") to tr("اللغة · المظهر · الحركة", "Language · theme · motion")),
                )
                rows.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        pair.forEach { (d, g, t) -> DirectoryRow(g, t.first, t.second, Modifier.weight(1f).passport("home.dir.${d.name.lowercase()}")) { go(d) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryRow(icon: ImageVector, title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    val p = VT.p
    Column(modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(icon, p.inkMuted, 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(title, VT.type.bodyStrong, p.ink, maxLines = 1)
                T(value, VT.type.caption, p.inkMuted, maxLines = 1)
            }
            Glyph(Glyphs.forward, p.inkFaint, 18.dp)
        }
        Rule()
    }
}

@Composable
private fun StartGate(s: HomeSummary, modifier: Modifier, go: (Dest) -> Unit) {
    val p = VT.p
    Plate(modifier.passport("home.start-gate"), ChamferShape(), p.raised, p.brand.copy(alpha = 0.45f)) {
      BoxWithConstraints(Modifier.fillMaxSize()) {
        // Decor collapses before content: the datum preview yields first on short landscape screens.
        val roomy = maxHeight >= 360.dp
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(if (roomy) 8.dp else 6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Micro("S02 · ${tr("بوابة البدء", "START GATE")}", p.brand)
                    T(tr("الفرز البصري", "Visual screening"), if (roomy) VT.type.display else VT.type.prompt, p.ink, Modifier.semantics { heading() }, maxLines = 2)
                }
                HospitalMark(Modifier.size(if (roomy) 64.dp else 52.dp))
            }
            T(
                if (s.clinicalActive) tr("سياسة سريرية معتمدة نشطة: ", "Approved clinical policy active: ") + (s.clinicalPolicyLabel ?: "")
                else tr("الوضع السريري مقفل حتى تثبيت سياسة معتمدة. العرض التجريبي يستخدم متغيرات خيالية فقط.", "Clinical mode is locked until an approved policy is installed. The demo uses fictional variables only."),
                VT.type.caption, p.inkMuted, maxLines = 3,
            )
            Spacer(Modifier.weight(1f))
            if (roomy) DatumPreview(listOf(tr("العمر", "Age"), tr("خطر", "Flag"), tr("التعرض", "Exposure"), tr("الأعراض", "Symptoms"), tr("مراجعة", "Review"), tr("الوجهة", "Result")))
            if (roomy) Spacer(Modifier.height(6.dp))
            if (s.clinicalActive) {
                Key(tr("ابدأ فرزًا سريريًا", "Start clinical screening"), { go(Dest.CLINICAL) }, Modifier.fillMaxWidth().passport("home.start-clinical"), icon = Glyphs.forward, tone = KeyTone.PRIMARY, shape = ChamferShape(Geo.chamferSmall), height = 56.dp)
                Key(tr("عرض تجريبي (بيانات خيالية)", "Demo (fictional data)"), { go(Dest.DEMO) }, Modifier.fillMaxWidth(), icon = Glyphs.training, tone = KeyTone.TRAINING)
            } else {
                Key(tr("ابدأ فرزًا تجريبيًا", "Start demo screening"), { go(Dest.DEMO) }, Modifier.fillMaxWidth().passport("home.start-demo"),
                    icon = Glyphs.forward, tone = KeyTone.PRIMARY, shape = ChamferShape(Geo.chamferSmall), height = Geo.keyHeight, sublabel = tr("سياسة خيالية · لا يُستخدم مع المرضى", "Fictional policy · never for patients"))
                Key(tr("الفرز السريري · مقفل", "Clinical screening · locked"), { go(Dest.CLINICAL) }, Modifier.fillMaxWidth().passport("home.clinical-locked"), icon = Glyphs.lock, tone = KeyTone.QUIET, height = Geo.touch)
            }
        }
      }
    }
}

/** Passage preview: same datum grammar as the S03–S07 rail; draws once (≤ 260ms) — never loops. */
@Composable
private fun DatumPreview(labels: List<String>) {
    val p = VT.p
    val rtl = isRtl()
    val reduced = VT.reduced
    val t = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tweenOrSnap(reduced, 260, Curve.precision)) }
    val desc = labels.joinToString(" ← ")
    Column(Modifier.passport("home.datum").semantics(mergeDescendants = true) { contentDescription = desc }) {
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val y = size.height / 2
            val step = size.width / labels.size
            fun x(i: Float) = if (rtl) size.width - step * (i + 0.5f) else step * (i + 0.5f)
            val endX = if (rtl) size.width - size.width * t.value else size.width * t.value
            drawLine(p.ruleStrong, Offset(if (rtl) size.width else 0f, y), Offset(endX, y), 1.dp.toPx())
            labels.indices.forEach { i -> drawCircle(if (i == 0) p.brand else p.ruleStrong, if (i == 0) 5.dp.toPx() else 3.dp.toPx(), Offset(x(i.toFloat()), y)) }
        }
        Row { labels.forEach { T(it, VT.type.caption, p.inkFaint, Modifier.weight(1f), maxLines = 1, align = TextAlign.Center) } }
    }
}

/** Official hospital mark — untouched vector derivative; white version on dark. Never animated, never mirrored. */
@Composable
fun HospitalMark(modifier: Modifier = Modifier) {
    val p = VT.p
    val name = tr("مستشفى الحديثة العام", "Alhadithah General Hospital")
    Image(
        painterResource(if (p.isDark) R.drawable.hadithah_logo_white else R.drawable.hadithah_logo_color), name,
        modifier.passport("brand.hospital-mark"),
    )
}

/** S01 OPENING — optional one-time assembly. Brand static; datum draws once ≤760ms; continue available at t=0. */
@Composable
fun OpeningScreen(onContinue: () -> Unit) {
    val p = VT.p
    val reduced = VT.reduced
    val t = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tweenOrSnap(reduced, Dur.ASSEMBLY, Curve.precision)) }
    val rtl = isRtl()
    Box(Modifier.fillMaxSize().background(p.ground).clickable(onClick = onContinue).passport("opening.root")) {
        Row(Modifier.fillMaxSize().padding(32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            HospitalMark(Modifier.size(200.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Micro("S01 · V‑TRIAGE", p.brand)
                T(tr("أداة الفرز البصري", "Visual screening instrument"), VT.type.display, p.ink, Modifier.semantics { heading() })
                T(tr("أداة دعم عند مدخل الطوارئ. لا تغني عن الفرز الرسمي أو التقييم السريري أو رعاية الطوارئ.", "A support instrument at the ED entrance. It does not replace formal triage, clinical assessment or emergency care."), VT.type.body, p.inkMuted)
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    val y = size.height / 2
                    val end = size.width * t.value
                    drawLine(p.brand, Offset(if (rtl) size.width else 0f, y), Offset(if (rtl) size.width - end else end, y), 2.dp.toPx())
                }
                Key(tr("متابعة", "Continue"), onContinue, Modifier.passport("opening.continue"), icon = Glyphs.forward, tone = KeyTone.PRIMARY, shape = ChamferShape(Geo.chamferSmall))
            }
        }
    }
}
