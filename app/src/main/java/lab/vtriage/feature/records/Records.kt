package lab.vtriage.feature.records

import lab.vtriage.domain.policy.UrgentStatus
import lab.vtriage.feature.training.urgentWord
import lab.vtriage.ui.kit.rememberStamp
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.vtriage.AppContainer
import lab.vtriage.BuildConfig
import lab.vtriage.data.Aggregates
import lab.vtriage.data.Dataset
import lab.vtriage.data.ExportSnapshot
import lab.vtriage.data.Exporter
import lab.vtriage.data.RecordRow
import lab.vtriage.data.ScreeningRepo
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.feature.screening.answerWord
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.EmptyState
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.StatusChip
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.route
import lab.vtriage.ui.kit.routeName
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.tweenOrSnap
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

enum class Span { TODAY, D7, D30, ALL }

fun Span.bounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
    val day = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return when (this) {
        Span.TODAY -> day to now; Span.D7 -> (day - 6 * 86_400_000L) to now
        Span.D30 -> (day - 29 * 86_400_000L) to now; Span.ALL -> 0L to now
    }
}

@Composable
private fun Filters(ds: Dataset, onDs: (Dataset) -> Unit, span: Span, onSpan: (Span) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(listOf(Dataset.CLINICAL.name to tr("السريري", "Clinical"), Dataset.TRAINING.name to tr("التدريب", "Training")), ds.name, { onDs(Dataset.valueOf(it)) }, Modifier.passport("records.dataset"))
        Segmented(listOf(Span.TODAY.name to tr("اليوم", "Today"), Span.D7.name to tr("7 أيام", "7 days"), Span.D30.name to tr("30 يومًا", "30 days"), Span.ALL.name to tr("الكل", "All")),
            span.name, { onSpan(Span.valueOf(it)) }, Modifier.passport("records.span"))
    }
}

@Composable
private fun DatasetNote(ds: Dataset) {
    val p = VT.p
    if (ds == Dataset.TRAINING) StatusChip(tr("بيانات تدريب/عرض خيالية — مخزن منفصل", "Fictional training/demo data — separate store"), p.demo, Glyphs.training)
    else StatusChip(tr("السجل التشغيلي المحلي", "Local operational log"), p.inkMuted, Glyphs.history)
}

@Composable
fun destinationWord(key: String?) = RouteId.of(key)?.let { routeName(it) } ?: tr("لا وجهة", "No destination")

// =====================================================================================  S12 HISTORY

/** S12 LOCAL HISTORY — a time datum (vertical) with records hanging from it; two isolated datasets. */
@Composable
fun HistoryScreen(c: AppContainer, onBack: () -> Unit, onOpen: (Dataset, String) -> Unit, onAnalytics: () -> Unit) {
    var ds by rememberSaveable { mutableStateOf(Dataset.TRAINING) }
    var span by rememberSaveable { mutableStateOf(Span.D7) }
    val (from, to) = remember(span) { span.bounds() }
    val rows by remember(ds, from) { c.records.observe(ds, from, Long.MAX_VALUE) }.collectAsState(initial = null)
    Scene("S12", tr("السجل المحلي", "Local history"), onBack, trailing = { Key(tr("التحليلات", "Analytics"), onAnalytics, icon = Glyphs.analytics, tone = KeyTone.GHOST) }) {
        val p = VT.p
        val inset = bodyInset()
        Column(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Filters(ds, { ds = it }, span, { span = it }); Spacer(Modifier.weight(1f)); DatasetNote(ds) }
            Spacer(Modifier.height(8.dp))
            val list = rows ?: return@Column
            if (list.isEmpty()) {
                EmptyState(tr("لا توجد سجلات في هذه الفترة", "No records in this period"),
                    if (ds == Dataset.CLINICAL) tr("لا تُنشأ سجلات سريرية إلا بعد تفعيل سياسة معتمدة وتأكيد جلسة.", "Clinical records exist only after an approved policy is active and a session is confirmed.")
                    else tr("تُحفظ جلسات العرض التجريبي والسيناريوهات هنا بشكل منفصل.", "Demo screenings and scenarios are stored here, separately."), Glyphs.history)
                return@Column
            }
            T(tr("${list.size} سجل", "${list.size} records"), VT.type.caption, p.inkMuted)
            LazyColumn(Modifier.weight(1f).fillMaxWidth().passport("history.list")) {
                items(list, key = { it.id }) { r -> HistoryRow(r) { onOpen(ds, r.id) } }
            }
        }
    }
}

@Composable
private fun HistoryRow(r: RecordRow, onClick: () -> Unit) {
    val p = VT.p
    val f = rememberStamp()
    val route = RouteId.of(r.destination)
    val desc = destinationWord(r.destination)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        // time datum: continuous vertical rule with a node per record
        Box(Modifier.width(28.dp).height(56.dp)) {
            val c = route?.let { p.route(it) } ?: p.warn
            Canvas(Modifier.fillMaxSize()) {
                drawLine(p.rule, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.dp.toPx())
                if (route != null) drawCircle(c, 5.dp.toPx(), center) else drawCircle(c, 5.dp.toPx(), center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            }
        }
        T(f(r.startedUtc), VT.type.caption, p.inkMuted, Modifier.width(170.dp), maxLines = 1)
        Glyph(route?.let { Glyphs.route(it) } ?: Glyphs.unknown, route?.let { p.route(it) } ?: p.warn, 20.dp)
        Spacer(Modifier.width(8.dp))
        T(desc, VT.type.bodyStrong, p.ink, Modifier.weight(1f), maxLines = 1)
        if (r.urgent == "ESCALATE") StatusChip(tr("تصعيد", "Escalate"), p.routes.critical, Glyphs.critical)
        if (r.urgent == "INDETERMINATE") StatusChip(tr("غير محدد", "Indeterminate"), p.warn, Glyphs.unknown)
        if (!r.complete) { Spacer(Modifier.width(6.dp)); StatusChip(tr("غير مكتمل", "Incomplete"), p.warn) }
        r.rubric?.let { Spacer(Modifier.width(6.dp)); StatusChip(tr("تقييم ", "Rubric ") + it, p.training, Glyphs.training) }
        Spacer(Modifier.width(8.dp))
        Micro(r.kind, p.inkFaint)
        Glyph(Glyphs.forward, p.inkFaint, 18.dp)
    }
    Rule()
}

// =====================================================================================  S13 RECORD DETAIL

/** S13 — read-only. Confirmed records are immutable: no edit path exists anywhere in the app. */
@Composable
fun RecordDetailScreen(c: AppContainer, ds: Dataset, id: String, onBack: () -> Unit) {
    data class Detail(val row: RecordRow?, val answers: Map<String, String>, val trace: List<lab.vtriage.data.TraceDto>, val threshold: Int?, val pkg: lab.vtriage.domain.policy.PolicyPackage?)
    val d by produceState<Detail?>(null, ds, id) {
        value = withContext(Dispatchers.IO) {
            val row = c.records.rows(ds, 0, Long.MAX_VALUE).firstOrNull { it.id == id }
            // The package the record was made under, only if its hash still matches (labels must not drift).
            val pkg = row?.let { r ->
                val loaded = if (ds == Dataset.TRAINING) c.policies.demo() else c.ops.policies().all().firstOrNull { it.hash == r.policyHash }?.let { c.policies.load(it) }
                loaded?.takeIf { it.entity.hash == r.policyHash }?.pkg
            }
            when (ds) {
                Dataset.CLINICAL -> Detail(row, c.ops.sessions().answers(id).associate { it.questionId to it.code },
                    c.ops.sessions().result(id)?.let { ScreeningRepo.parseTrace(it.traceJson) }.orEmpty(), c.ops.sessions().result(id)?.threshold, pkg)
                Dataset.TRAINING -> Detail(row, c.training.training().byId(id)?.let { ScreeningRepo.parseAnswers(it.answersJson) }.orEmpty(), emptyList(), null, pkg)
            }
        }
    }
    Scene("S13", tr("تفاصيل السجل", "Record detail"), onBack) {
        val det = d ?: return@Scene
        val r = det.row
        val p = VT.p
        val isAr = LocalLang.current == Lang.AR
        val inset = bodyInset()
        if (r == null) { EmptyState(tr("السجل غير موجود", "Record not found"), id, Glyphs.alert, Modifier.padding(inset)); return@Scene }
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            val s1 = rememberScrollState()
            Column(Modifier.weight(0.5f).fillMaxHeight().scrollEdge(s1, p.ground, p.ruleStrong).verticalScroll(s1).passport("detail.summary")) {
                DatasetNote(ds)
                Spacer(Modifier.height(8.dp))
                LedgerRow(tr("المعرّف", "Record"), r.id.take(8) + "…", icon = Glyphs.history)
                LedgerRow(tr("البدء (توقيت التسجيل)", "Started (recorded zone)"), stampAt(r.startedUtc, r.zoneOffsetMin), icon = Glyphs.history)
                LedgerRow(tr("المدة", "Duration"), if (r.elapsedMs > 0) tr("${r.elapsedMs / 1000} ث", "${r.elapsedMs / 1000} s") else "—", icon = Glyphs.motion)
                LedgerRow(tr("الوجهة", "Destination"), destinationWord(r.destination), icon = RouteId.of(r.destination)?.let { Glyphs.route(it) } ?: Glyphs.unknown,
                    accent = RouteId.of(r.destination)?.let { p.route(it) } ?: p.warn)
                LedgerRow(tr("الاستعجال", "Urgency"), r.urgent?.let { u -> runCatching { UrgentStatus.valueOf(u) }.getOrNull()?.let { urgentWord(it) } ?: u } ?: "—", icon = Glyphs.critical)
                LedgerRow(tr("المؤشر", "Score"), r.score?.let { "$it" + (det.threshold?.let { t -> " / $t" } ?: "") } ?: tr("غير محسوب", "Not computed"), icon = Glyphs.analytics)
                LedgerRow(tr("الاكتمال", "Completeness"), if (r.complete) tr("مكتمل", "Complete") else tr("غير مكتمل", "Incomplete"), icon = if (r.complete) Glyphs.check else Glyphs.unknown)
                LedgerRow(tr("السياسة", "Policy"), "${r.policyId} · ${r.policyHash.take(12)}", icon = Glyphs.reference)
                r.rubric?.let { LedgerRow(tr("التقييم التدريبي", "Training rubric"), it, icon = Glyphs.training) }
            }
            val s2 = rememberScrollState()
            Column(Modifier.weight(0.5f).fillMaxHeight().scrollEdge(s2, p.ground, p.ruleStrong).verticalScroll(s2).passport("detail.answers")) {
                Micro(tr("الإجابات المسجلة", "RECORDED ANSWERS"), p.inkMuted)
                val order = det.pkg?.questions?.map { it.id }.orEmpty()
                det.answers.entries.sortedBy { e -> order.indexOf(e.key).let { if (it < 0) Int.MAX_VALUE else it } }.forEach { (q, a) -> LedgerRow(q, det.pkg?.ageBands?.firstOrNull { it.id == a }?.label?.pick(isAr) ?: answerWord(a, isAr), icon = if (a == "unknown") Glyphs.unknown else Glyphs.check, accent = if (a == "unknown") p.warn else p.inkMuted) }
                if (det.trace.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Micro(tr("أثر القواعد", "RULE TRACE"), p.inkMuted)
                    det.trace.forEach { t -> LedgerRow("${t.kind} · ${t.rule}", "${t.inputs.joinToString(", ")} → ${t.outcome}", icon = Glyphs.node) }
                }
            }
        }
    }
}

// =====================================================================================  S14 ANALYTICS

/**
 * S14 ANALYTICS — only aggregates computed from local records. No benchmarks, targets or outcome
 * metrics are shown (none are approved). Bars draw once (560ms); reduced motion → static.
 */
@Composable
fun AnalyticsScreen(c: AppContainer, onBack: () -> Unit, onExport: (Dataset, Long, Long) -> Unit) {
    var ds by rememberSaveable { mutableStateOf(Dataset.TRAINING) }
    var span by rememberSaveable { mutableStateOf(Span.D30) }
    val (from, to) = remember(span) { span.bounds() }
    val rows by remember(ds, from) { c.records.observe(ds, from, Long.MAX_VALUE) }.collectAsState(initial = null)
    Scene("S14", tr("التحليلات المحلية", "Local analytics"), onBack, trailing = {
        Key(tr("تصدير", "Export"), { onExport(ds, from, to) }, icon = Glyphs.export, tone = KeyTone.GHOST, modifier = Modifier.passport("analytics.export"))
    }) {
        val p = VT.p
        val inset = bodyInset()
        Column(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Filters(ds, { ds = it }, span, { span = it }); Spacer(Modifier.weight(1f)); DatasetNote(ds) }
            Spacer(Modifier.height(10.dp))
            val list = rows ?: return@Column
            val a = remember(list) { Aggregates.of(list) }
            if (a.total == 0) {
                EmptyState(tr("لا توجد بيانات للتحليل", "Nothing to analyse yet"), tr("تُحسب المؤشرات من السجلات المحلية فقط؛ لا تُعرض أرقام افتراضية.", "Figures are computed from local records only; no placeholder numbers are shown."), Glyphs.analytics)
                return@Column
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(Modifier.weight(0.34f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("analytics.figures")) {
                    Figure(tr("السجلات", "Records"), "${a.total}")
                    Figure(tr("تصعيد فوري", "Escalations"), "${a.escalate}", p.routes.critical)
                    Figure(tr("استعجال غير محدد", "Urgency indeterminate"), "${a.indeterminateUrgent}", p.warn)
                    Figure(tr("غير مكتملة", "Incomplete"), "${a.incomplete}", p.warn)
                    Figure(tr("وسيط المدة", "Median duration"), a.medianElapsedMs?.let { "${it / 1000} s" } ?: "—")
                }
                DestinationBars(a, Modifier.weight(0.66f).fillMaxHeight())
            }
            T(tr("أرقام وصفية لهذا الجهاز فقط — ليست مؤشرات أداء أو نتائج سريرية.", "Descriptive counts for this device only — not performance or clinical outcome metrics."), VT.type.caption, p.inkFaint)
        }
    }
}

@Composable
private fun Figure(label: String, value: String, accent: androidx.compose.ui.graphics.Color = VT.p.ink) {
    val p = VT.p
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
        T(label, VT.type.label, p.inkMuted, Modifier.weight(1f))
        T(value, VT.type.title, accent)
    }
    Rule()
}

@Composable
private fun DestinationBars(a: Aggregates, modifier: Modifier) {
    val p = VT.p
    val reduced = VT.reduced
    val t = remember(a) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(a) { t.animateTo(1f, tweenOrSnap(reduced, Dur.CHART, Curve.precision)) }
    val keys: List<String?> = RouteId.entries.map { it.key } + listOf(null)
    val max = (a.byDestination.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val sc = rememberScrollState()
    Column(modifier.scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("analytics.bars"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Micro(tr("حسب الوجهة المقترحة", "BY PROPOSED DESTINATION"), p.inkMuted)
        keys.forEach { k ->
            val n = a.byDestination[k] ?: 0
            val r = RouteId.of(k)
            val col = r?.let { p.route(it) } ?: p.warn
            val label = destinationWord(k)
            Row(Modifier.fillMaxWidth().heightIn(min = 34.dp).semantics(mergeDescendants = true) { contentDescription = "$label: $n" }, verticalAlignment = Alignment.CenterVertically) {
                Glyph(r?.let { Glyphs.route(it) } ?: Glyphs.unknown, col, 18.dp)
                Spacer(Modifier.width(8.dp))
                T(label, VT.type.caption, p.ink, Modifier.width(130.dp), maxLines = 1)
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                    drawRect(p.sunk, size = size)
                    val w = size.width * (n.toFloat() / max) * t.value
                    drawRect(col, topLeft = Offset(if (rtl) size.width - w else 0f, 0f), size = Size(w, size.height))
                }
                Spacer(Modifier.width(10.dp))
                T("$n", VT.type.bodyStrong, p.ink, Modifier.width(40.dp), maxLines = 1)
            }
        }
    }
}

// =====================================================================================  S15 EXPORT

/** S15 — real files via the system document picker (SAF). No share-to-cloud integration exists. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(c: AppContainer, ds: Dataset, from: Long, to: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // An open-ended span ("All") is written as ending now, never as a sentinel far-future instant.
    val to = remember(to) { minOf(to, System.currentTimeMillis()) }
    val rows by produceState<List<RecordRow>?>(null, ds, from, to) { value = c.records.rows(ds, from, to) }
    val okText = tr("تم التصدير", "Exported"); val failText = tr("فشل التصدير", "Export failed")
    val title = if (ds == Dataset.TRAINING) "V-TRIAGE · training/demo records" else "V-TRIAGE · local operational records"
    fun run(uri: Uri?, pdf: Boolean) {
        val list = rows ?: return
        if (uri == null) return
        busy = true
        scope.launch {
            val snap = ExportSnapshot(ds, from, to, System.currentTimeMillis(), BuildConfig.VERSION_NAME, list.size, list.map { it.policyHash }.toSet())
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri, "wt").use { out ->
                        requireNotNull(out) { "cannot open destination" }
                        if (pdf) Exporter.writePdf(ctx, out, list, snap, title) else Exporter.writeXlsx(out, list, snap)
                    }
                }
            }
            c.audit.record("EXPORT", ds.name, "${if (pdf) "PDF" else "XLSX"} rows=${list.size}", if (r.isSuccess) "OK" else "FAILED")
            status = if (r.isSuccess) "$okText · ${list.size}" else "$failText · ${r.exceptionOrNull()?.message}"
            busy = false
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { run(it, true) }
    val xlsxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { run(it, false) }
    Scene("S15", tr("التقارير والتصدير", "Reports & export"), onBack) {
        val p = VT.p
        val inset = bodyInset()
        val list = rows ?: return@Scene
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(0.5f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("export.snapshot")) {
                Micro(tr("لقطة المرشّح · تُكتب داخل الملف", "FILTER SNAPSHOT · WRITTEN INTO THE FILE"), p.inkMuted)
                DatasetNote(ds)
                Exporter.snapshotLines(ExportSnapshot(ds, from, to, System.currentTimeMillis(), BuildConfig.VERSION_NAME, list.size, list.map { it.policyHash }.toSet()))
                    .forEach { (k, v) -> LedgerRow(k, v) }
            }
            Column(Modifier.weight(0.5f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Plate(Modifier.fillMaxWidth(), ChamferShape(), p.raised, p.brand.copy(alpha = 0.4f)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        T(tr("اختر الصيغة", "Choose a format"), VT.type.title, p.ink)
                        T(tr("يُحفظ الملف في الموقع الذي تختاره على هذا الجهاز. لا يُرسل إلى أي خدمة.", "The file is written where you choose on this device. Nothing is sent anywhere."), VT.type.caption, p.inkMuted)
                        val stamp = java.time.LocalDate.now().toString()
                        Key("PDF", { pdfLauncher.launch("vtriage-${ds.name.lowercase()}-$stamp.pdf") }, Modifier.fillMaxWidth().passport("export.pdf"), icon = Glyphs.export, tone = KeyTone.PRIMARY, enabled = !busy, shape = ChamferShape(Geo.chamferSmall), height = 56.dp)
                        Key("XLSX", { xlsxLauncher.launch("vtriage-${ds.name.lowercase()}-$stamp.xlsx") }, Modifier.fillMaxWidth().passport("export.xlsx"), icon = Glyphs.export, enabled = !busy, height = 56.dp)
                    }
                }
                status?.let { T(it, VT.type.bodyStrong, if (it.startsWith(okText)) p.ok else p.routes.critical, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                if (list.isEmpty()) T(tr("لا توجد سجلات في النطاق؛ سيحتوي الملف على لقطة المرشح فقط.", "No records in range; the file will contain the filter snapshot only."), VT.type.caption, p.warn)
            }
        }
    }
}

@Suppress("unused") private val keep = listOf(TightShape, Size.Zero)

/** Timestamp in the zone the record was made in (its stored offset), in the UI language's voice. */
@Composable
fun stampAt(utcMs: Long, offsetMin: Int): String {
    val lang = LocalLang.current
    val f = remember(lang) { lab.vtriage.ui.kit.Stamp.formatter(lang, java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.MEDIUM) }
    return f.withZone(java.time.ZoneOffset.ofTotalSeconds(offsetMin * 60)).format(java.time.Instant.ofEpochMilli(utcMs)) + " (UTC" + (if (offsetMin >= 0) "+" else "-") + "%02d:%02d".format(kotlin.math.abs(offsetMin) / 60, kotlin.math.abs(offsetMin) % 60) + ")"
}
