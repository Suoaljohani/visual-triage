package lab.vtriage.studies

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.shot
import lab.vtriage.Shots
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.AnswerKey
import lab.vtriage.ui.kit.AnswerRole
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.hatch
import lab.vtriage.ui.kit.route
import lab.vtriage.ui.theme.VT
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1 art-direction studies — three materially different SPATIAL systems (not palettes).
 * Rendered natively by Robolectric; captures live in design/studies/. These are sketches
 * with static fictional copy; they are not wired to the engine.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = Shots.PHONE)
class CompositionStudies {

    // ============ A · THRESHOLD LINE — connected instrument on a datum, signage gates ============
    @Test fun a_home() = shot("studies/A-threshold-home") {
        val p = VT.p
        Column(Modifier.fillMaxSize()) {
            StudyHeader("A · THRESHOLD")
            Row(Modifier.weight(1f).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Plate(Modifier.weight(0.42f).fillMaxHeight(), ChamferShape(), p.raised, p.brand.copy(alpha = .5f)) {
                    Column(Modifier.padding(20.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Micro("S02 · START GATE", p.brand)
                        Column {
                            T("بدء الفرز البصري", VT.type.display)
                            T("وضع تجريبي · بيانات خيالية", VT.type.caption, p.inkMuted)
                        }
                        Datum(listOf("العمر", "التعرض", "الأعراض", "المراجعة", "الوجهة"))
                    }
                }
                Column(Modifier.weight(0.58f)) {
                    listOf(Glyphs.rooms to "خريطة المناطق · 4/7 متاحة", Glyphs.history to "السجل المحلي · 0 جلسات سريرية",
                        Glyphs.analytics to "التقارير", Glyphs.training to "التدريب", Glyphs.reference to "المراجع").forEach { (g, s) ->
                        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Glyph(g, p.inkMuted); Spacer(Modifier.width(12.dp)); T(s, VT.type.bodyStrong, modifier = Modifier.weight(1f)); Glyph(Glyphs.forward, p.inkFaint, 18.dp)
                        }
                        Rule()
                    }
                }
            }
        }
    }

    @Test fun a_question() = shot("studies/A-threshold-question") {
        val p = VT.p
        Column(Modifier.fillMaxSize()) {
            StudyHeader("A · THRESHOLD")
            Box(Modifier.padding(horizontal = 20.dp)) { Datum(listOf("العمر ✓", "دلتا ✓", "سيغما ✓", "أوميغا", "المراجعة"), active = 3) }
            Row(Modifier.weight(1f).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Box(Modifier.size(132.dp).background(p.sunk).border(1.dp, p.rule), contentAlignment = Alignment.Center) { Glyph(Glyphs.wind, p.brand, 64.dp) }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column { Micro("S05 · SYMPTOM · S1", p.brand); T("هل العلامة التدريبية «أوميغا» موجودة؟", VT.type.prompt) }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AnswerKey("نعم", AnswerRole.YES, false, {}, Modifier.weight(1f))
                        AnswerKey("لا", AnswerRole.NO, true, {}, Modifier.weight(1f))
                        AnswerKey("غير معروف", AnswerRole.UNKNOWN, false, {}, Modifier.weight(1f))
                    }
                }
            }
        }
    }

    @Test fun a_result() = shot("studies/A-threshold-result") {
        val p = VT.p; val c = p.route(RouteId.RESPIRATORY)
        Column(Modifier.fillMaxSize()) {
            StudyHeader("A · THRESHOLD")
            Row(Modifier.weight(1f).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Plate(Modifier.weight(0.4f).fillMaxHeight(), ChamferShape(), p.raised, c) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.width(10.dp).fillMaxHeight().background(c))
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Micro("S07 · DESTINATION · DEMO", c)
                            Glyph(Glyphs.respiratory, c, 72.dp)
                            T("المسار التنفسي", VT.type.display)
                        }
                    }
                }
                Column(Modifier.weight(0.6f)) {
                    LedgerRow("الاستعجال", "لم تُحدَّد علامة خطر", icon = Glyphs.critical)
                    LedgerRow("الاحتياطات", "مجموعة «ألفا» (خيالية)", icon = Glyphs.shield)
                    LedgerRow("الاكتمال", "9 / 9 مُجاب", icon = Glyphs.check)
                    LedgerRow("المؤشر", "9 ≥ 6 (خيالي)", icon = Glyphs.analytics)
                }
            }
        }
    }

    // ============ B · CLINICAL LEDGER — editorial control surface, typographic grid, paper ============
    @Test fun b_home() = shot("studies/B-ledger-home", dark = false) {
        val p = VT.p
        Row(Modifier.fillMaxSize().padding(28.dp)) {
            Column(Modifier.weight(0.55f)) {
                Micro("V-TRIAGE · NO. 02", p.inkMuted)
                T("الفرز البصري", VT.type.numeral)
                T("عند مدخل الطوارئ — أداة دعم، لا تغني عن الفرز الرسمي.", VT.type.body, p.inkMuted)
                Spacer(Modifier.height(16.dp))
                Key("ابدأ تقييمًا تجريبيًا", {}, tone = KeyTone.PRIMARY)
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(p.ruleStrong))
            Column(Modifier.weight(0.45f).padding(start = 24.dp)) {
                listOf("01" to "المناطق", "02" to "السجل", "03" to "التقارير", "04" to "التدريب", "05" to "المراجع", "06" to "الإدارة").forEach { (n, s) ->
                    Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(n, VT.type.micro, p.inkFaint, Modifier.width(36.dp)); T(s, VT.type.heading)
                    }
                    Rule(color = p.ink.copy(alpha = .2f))
                }
            }
        }
    }

    @Test fun b_result() = shot("studies/B-ledger-result", dark = false) {
        val p = VT.p
        Row(Modifier.fillMaxSize().padding(28.dp)) {
            Column(Modifier.weight(0.5f)) {
                Micro("RESULT SLIP · DEMO", p.inkMuted)
                T("المسار التنفسي", VT.type.numeral, p.route(RouteId.RESPIRATORY))
                T("تقييم تجريبي — لا يُحفظ في السجلات السريرية", VT.type.caption, p.inkMuted)
            }
            Column(Modifier.weight(0.5f)) {
                LedgerRow("الاستعجال", "لم تُحدَّد علامة خطر")
                LedgerRow("الاحتياطات", "«ألفا» (خيالية)")
                LedgerRow("الاكتمال", "مكتمل 9/9")
                LedgerRow("الإصدار", "DEMO-FICTIONAL-01 · 0.6.0")
            }
        }
    }

    // ============ C · WAYFINDING WALL — architectural signage blocks, plan-like ============
    @Test fun c_home() = shot("studies/C-wayfinding-home") {
        val p = VT.p
        Column(Modifier.fillMaxSize()) {
            StudyHeader("C · WAYFINDING")
            Row(Modifier.weight(1f).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1.3f).fillMaxHeight().background(p.brand), contentAlignment = Alignment.BottomStart) {
                    Column(Modifier.padding(18.dp)) { Glyph(Glyphs.forward, p.onBrand, 56.dp); T("ابدأ الفرز", VT.type.display, p.onBrand) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouteId.entries.chunked(2).forEach { row ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { r -> Box(Modifier.weight(1f).fillMaxHeight().background(p.route(r).copy(alpha = .9f)).padding(10.dp)) { Glyph(Glyphs.route(r), p.ground, 28.dp) } }
                        }
                    }
                }
            }
        }
    }

    @Test fun c_result() = shot("studies/C-wayfinding-result") {
        val p = VT.p; val c = p.route(RouteId.RESPIRATORY)
        Column(Modifier.fillMaxSize()) {
            StudyHeader("C · WAYFINDING")
            Row(Modifier.weight(1f)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(c).padding(24.dp)) {
                    Column { Glyph(Glyphs.respiratory, p.ground, 96.dp); T("المسار التنفسي", VT.type.display, p.ground); Glyph(Glyphs.forward, p.ground, 64.dp) }
                }
                Column(Modifier.weight(1f).padding(20.dp)) {
                    LedgerRow("الاستعجال", "لم تُحدَّد علامة خطر"); LedgerRow("الاحتياطات", "«ألفا» (خيالية)")
                }
            }
        }
    }

    @Composable private fun StudyHeader(code: String) {
        val p = VT.p
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            T("V-TRIAGE", VT.type.heading); Spacer(Modifier.width(12.dp)); Micro(code, p.inkMuted)
            Spacer(Modifier.weight(1f))
            Box(Modifier.height(28.dp).width(150.dp).hatch(p.demo.copy(alpha = .25f)).border(1.dp, p.demo.copy(alpha = .6f)), contentAlignment = Alignment.Center) { T("عرض تجريبي", VT.type.label) }
            Spacer(Modifier.width(12.dp))
            Key("تصعيد فوري", {}, icon = Glyphs.critical, tone = KeyTone.CRITICAL, height = 40.dp)
        }
        Rule()
    }

    @Composable private fun Datum(labels: List<String>, active: Int = -1) {
        val p = VT.p
        Column {
            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                val y = size.height / 2
                drawLine(p.ruleStrong, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                labels.indices.forEach { i ->
                    val x = size.width * (i + 0.5f) / labels.size
                    val col = if (i < active || active < 0 && i == 0) p.brand else if (i == active) p.ink else p.ruleStrong
                    drawCircle(col, if (i == active) 6.dp.toPx() else 4.dp.toPx(), Offset(x, y))
                }
            }
            Row { labels.forEach { T(it, VT.type.caption, p.inkMuted, Modifier.weight(1f), maxLines = 1, align = androidx.compose.ui.text.style.TextAlign.Center) } }
        }
    }
}
