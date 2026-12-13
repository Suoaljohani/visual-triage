package lab.vtriage.feature.reports

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.vtriage.BuildConfig
import lab.vtriage.data.Exporter
import lab.vtriage.data.Stats
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Screen
import lab.vtriage.feature.history.Span
import lab.vtriage.feature.history.spanFrom
import lab.vtriage.feature.history.spanOptions
import lab.vtriage.feature.home.fmtDur
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Count
import lab.vtriage.ui.kit.Ease
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.TopBar
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.kit.iso
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.t
import lab.vtriage.ui.theme.tr
import lab.vtriage.ui.theme.ui

@Composable
fun ReportsScreen(vm: MainVM) {
    val p = VT.p
    val ctx = LocalContext.current
    val ap by vm.active.collectAsStateWithLifecycle()
    var span by rememberSaveable { mutableStateOf(Span.TODAY) }
    val repo = vm.container.triage
    val from = remember(span) { spanFrom(span, repo.startOfToday()) }
    val rows by remember(from) { repo.observeRange(from, Long.MAX_VALUE) }.collectAsStateWithLifecycle(emptyList())
    val st = remember(rows) { Stats.of(rows) }
    val routes = ap?.protocol?.routes.orEmpty()
    val ar = VT.ar
    val scope = rememberCoroutineScope()
    val title = (if (ar) "تقرير الفرز البصري" else "Visual triage report") + " — " + VT.look.institution.t()
    val spanLabel = spanOptions().first { it.first == span }.second
    fun info() = listOf(
        (if (ar) "الفترة" else "Period") to spanLabel, (if (ar) "عدد الحالات" else "Cases") to "${st.total}",
        (if (ar) "وسيط زمن الفرز" else "Median triage time") to (st.medianDurationMs?.let(::fmtDur) ?: "—"),
        (if (ar) "تغييرات المسار" else "Route changes") to "${st.overridden}", (if (ar) "إصدار التطبيق" else "App version") to BuildConfig.VERSION_NAME,
        (if (ar) "المعرّفات" else "Identifiers") to (if (ar) "لا تُجمع أي بيانات تعريفية للمرضى" else "No patient identifiers are collected"),
    )
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val summary = routes.map { Triple(it.name.of(ar), st.byRoute[it.id] ?: 0, it.color) }
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri)?.use { Exporter.writePdf(ctx, it, rows, ar, title, info(), summary) } }.isSuccess }
            Toast.makeText(ctx, if (ok) tr2(ar, "تم حفظ PDF", "PDF saved") else tr2(ar, "تعذّر الحفظ", "Could not save"), Toast.LENGTH_SHORT).show()
        }
    }
    val xlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri)?.use { Exporter.writeXlsx(it, rows, ar, repo::answers, info()) } }.isSuccess }
            Toast.makeText(ctx, if (ok) tr2(ar, "تم حفظ Excel", "Excel saved") else tr2(ar, "تعذّر الحفظ", "Could not save"), Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(ui(UiText.REPORTS), onBack = { vm.go(Screen.Home) }) {
            Segmented(spanOptions(), span, { span = it }, Modifier.width(400.dp))
            GhostBtn("PDF", { pdf.launch("vtriage-${LocalDate.now()}.pdf") }, icon = Glyphs.download)
            GhostBtn("Excel", { xlsx.launch("vtriage-${LocalDate.now()}.xlsx") }, icon = Glyphs.download)
        }
        Column(Modifier.weight(1f).padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Kpi(tr("إجمالي الحالات", "Total cases"), Modifier.weight(1f).enter(0)) { Count(st.total, VT.type.number, p.ink) }
                Kpi(tr("وسيط زمن الفرز", "Median triage time"), Modifier.weight(1f).enter(1)) { Text(iso(st.medianDurationMs?.let(::fmtDur) ?: "—"), style = VT.type.number, color = p.ink) }
                Kpi(tr("حالات فورية", "Immediate"), Modifier.weight(1f).enter(2)) { Count(st.immediate, VT.type.number, p.danger) }
                Kpi(tr("تغيير المسار", "Route changed"), Modifier.weight(1f).enter(3)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Count(st.overridden, VT.type.number, p.warn)
                        if (st.total > 0) Text(iso("  ${st.overridden * 100 / st.total}%"), style = VT.type.heading, color = p.inkMuted)
                    }
                }
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Panel(Modifier.weight(0.5f).fillMaxHeight().enter(4)) {
                    Text(tr("الحالات حسب المسار", "Cases by route"), style = VT.type.heading, color = p.ink)
                    Spacer(Modifier.height(12.dp))
                    val max = (st.byRoute.values.maxOrNull() ?: 0).coerceAtLeast(1)
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        routes.sortedByDescending { st.byRoute[it.id] ?: 0 }.forEachIndexed { i, r ->
                            val n = st.byRoute[r.id] ?: 0
                            Bar(r.name.t(), n, n.toFloat() / max, Color(r.color), i)
                        }
                    }
                }
                Panel(Modifier.weight(0.5f).fillMaxHeight().enter(5)) {
                    Text(tr("الحالات حسب الساعة", "Cases by hour"), style = VT.type.heading, color = p.ink)
                    Spacer(Modifier.height(12.dp))
                    Hours(st.byHour, Modifier.weight(1f).fillMaxWidth())
                    Row(Modifier.fillMaxWidth()) {
                        listOf("00", "06", "12", "18").forEach { Text(it, style = VT.type.micro, color = p.inkFaint, modifier = Modifier.weight(1f)) }  // each label starts its 6-hour block
                    }
                }
            }
        }
    }
}

private fun tr2(ar: Boolean, a: String, e: String) = if (ar) a else e

@Composable
private fun Kpi(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Panel(modifier, padding = 16.dp) {
        Text(label, style = VT.type.micro, color = VT.p.inkMuted)
        value()
    }
}

@Composable
private fun Bar(label: String, n: Int, frac: Float, c: Color, i: Int) {
    val m = VT.motion
    val w = remember { Animatable(0f) }
    LaunchedEffect(frac) { w.animateTo(frac, tween(m.ms(700), delayMillis = m.ms(i * 60), easing = Ease.enter)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = VT.type.label, color = VT.p.ink, modifier = Modifier.width(130.dp), maxLines = 1)
        Box(Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(8.dp)).background(VT.p.sunk.copy(alpha = 0.6f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(w.value.coerceIn(0.001f, 1f)).clip(RoundedCornerShape(8.dp)).background(c))
        }
        Spacer(Modifier.width(10.dp))
        Text(iso("$n"), style = VT.type.heading, color = VT.p.ink, modifier = Modifier.width(44.dp))
    }
}

@Composable
private fun Hours(h: IntArray, modifier: Modifier) {
    val p = VT.p
    val m = VT.motion
    val grow = remember { Animatable(0f) }
    LaunchedEffect(h.contentHashCode()) { grow.snapTo(0f); grow.animateTo(1f, tween(m.ms(800), easing = Ease.enter)) }
    val max = (h.maxOrNull() ?: 0).coerceAtLeast(1)
    val rtl = VT.ar
    Canvas(modifier) {
        val gap = 4f
        val bw = (size.width - gap * 23) / 24
        for (i in 0 until 24) {
            val idx = if (rtl) 23 - i else i
            val v = h[idx].toFloat() / max
            val bh = size.height * v * grow.value
            drawRoundRect(p.sunk.copy(alpha = 0.5f), Offset(i * (bw + gap), 0f), Size(bw, size.height), CornerRadius(6f))
            if (bh > 0) drawRoundRect(p.primary, Offset(i * (bw + gap), size.height - bh), Size(bw, bh), CornerRadius(6f))
        }
    }
}
