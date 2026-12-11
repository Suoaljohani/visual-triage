package lab.vtriage.feature.screening

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lab.vtriage.domain.policy.Code
import lab.vtriage.domain.policy.Question
import lab.vtriage.domain.policy.Section
import lab.vtriage.domain.screening.Stage
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.isRtl
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.mTween
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/**
 * PASSAGE RAIL — the lineage element shared by S03–S07 (motion key "passage").
 * One horizontal datum; one node per APPLICABLE question (from policy, not decoration) + Review + Result.
 * Node encodes the recorded answer: yes = filled, no = bar, unknown = dashed ring (unknown ≠ no),
 * current = large ring. Section labels sit under their real span. Mirrors with layout direction.
 * The active ring travels between nodes (240ms glide); reduced motion → jumps.
 * Not interactive (edit happens in S06 review rows, 48dp targets); exposes a text summary to TalkBack.
 */
@Composable
fun PassageRail(questions: List<Question>, answers: Map<String, String>, stage: Stage, modifier: Modifier = Modifier) {
    val p = VT.p
    val rtl = isRtl()
    val n = questions.size + 2
    val activeIndex = when (stage) {
        is Stage.Ask -> questions.indexOfFirst { it.id == stage.questionId }.coerceAtLeast(0)
        Stage.Review -> questions.size
        Stage.Result -> questions.size + 1
    }
    val active by animateFloatAsState(activeIndex.toFloat(), mTween(Dur.RAIL, Curve.glide), label = "rail")
    val answered = questions.count { answers[it.id] != null }
    val summary = tr("المرحلة ${activeIndex + 1} من $n · مُجاب $answered من ${questions.size}", "Step ${activeIndex + 1} of $n · answered $answered of ${questions.size}")
    val sections = questions.map { it.section }
    val sectionLabels = mapOf(
        Section.AGE to tr("العمر", "Age"), Section.RED_FLAG to tr("خطر", "Red flag"),
        Section.EXPOSURE to tr("التعرض", "Exposure"), Section.SYMPTOM to tr("الأعراض", "Symptoms"),
    )
    val reviewLabel = tr("مراجعة", "Review"); val resultLabel = tr("الوجهة", "Result")

    // Large text: labels (decor) yield; node encoding and the TalkBack summary remain.
    val large = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
    BoxWithConstraints(modifier.fillMaxWidth().height(if (large) 20.dp else 40.dp).passport("rail.passage").semantics { contentDescription = summary }) {
        val w = maxWidth
        val step = w / n
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val y = size.height / 2
            val stepPx = size.width / n
            fun x(i: Float) = if (rtl) size.width - stepPx * (i + 0.5f) else stepPx * (i + 0.5f)
            drawLine(p.rule, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            // progress segment along the datum up to the active ring
            drawLine(p.brand.copy(alpha = 0.55f), Offset(x(0f), y), Offset(x(active), y), 2.dp.toPx())
            for (i in 0 until n) {
                val cx = x(i.toFloat())
                val code = questions.getOrNull(i)?.let { answers[it.id] }
                when {
                    i >= questions.size -> drawCircle(p.ruleStrong, 3.5.dp.toPx(), Offset(cx, y), style = Stroke(1.5.dp.toPx()))
                    code == null -> drawCircle(p.ruleStrong, 3.dp.toPx(), Offset(cx, y))
                    code == Code.UNKNOWN -> drawCircle(p.warn, 5.dp.toPx(), Offset(cx, y), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))))
                    code == Code.NO -> drawLine(p.inkMuted, Offset(cx - 5.dp.toPx(), y), Offset(cx + 5.dp.toPx(), y), 2.5.dp.toPx())
                    else -> drawCircle(p.brand, 5.dp.toPx(), Offset(cx, y))
                }
            }
            drawCircle(p.ink, 8.dp.toPx(), Offset(x(active), y), style = Stroke(2.dp.toPx()))
        }
        if (large) return@BoxWithConstraints
        // section labels under the real span of each section
        var i = 0
        while (i < sections.size) {
            val s = sections[i]; var j = i
            while (j + 1 < sections.size && sections[j + 1] == s) j++
            val span = step * (j - i + 1)
            val start = step * i // Box aligns to the logical start and offset() mirrors in RTL
            T(sectionLabels[s] ?: "", VT.type.caption, if (activeIndex in i..j) p.ink else p.inkFaint,
                Modifier.offset(x = start, y = 20.dp).width(span), maxLines = 1, align = TextAlign.Center)
            i = j + 1
        }
        listOf(questions.size to reviewLabel, questions.size + 1 to resultLabel).forEach { (idx, label) ->
            val start = step * idx
            T(label, VT.type.caption, if (activeIndex == idx) p.ink else p.inkFaint, Modifier.offset(x = start, y = 20.dp).width(step), maxLines = 1, align = TextAlign.Center)
        }
    }
}
