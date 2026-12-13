package lab.vtriage.feature.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lab.vtriage.data.Exporter
import lab.vtriage.data.TriageEntity
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Screen
import lab.vtriage.feature.home.fmtDur
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Empty
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Pill
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.TopBar
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.kit.iso
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.onColor
import lab.vtriage.ui.theme.readable
import lab.vtriage.ui.theme.tr
import lab.vtriage.ui.theme.ui

enum class Span(val days: Int?) { TODAY(0), WEEK(7), MONTH(30), ALL(null) }

fun spanFrom(s: Span, startOfToday: Long): Long = when (s.days) { null -> 0L; 0 -> startOfToday; else -> startOfToday - s.days * 86_400_000L }

@Composable
fun spanOptions() = listOf(Span.TODAY to tr("اليوم", "Today"), Span.WEEK to tr("7 أيام", "7 days"), Span.MONTH to tr("30 يومًا", "30 days"), Span.ALL to tr("الكل", "All"))

@Composable
fun HistoryScreen(vm: MainVM) {
    val p = VT.p
    val ar = VT.ar
    val ap by vm.active.collectAsStateWithLifecycle()
    var span by rememberSaveable { mutableStateOf(Span.TODAY) }
    var routeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val repo = vm.container.triage
    val from = remember(span) { spanFrom(span, repo.startOfToday()) }
    val rows by remember(from) { repo.observeRange(from, Long.MAX_VALUE) }.collectAsStateWithLifecycle(emptyList())
    val shown = rows.filter { routeFilter == null || it.routeId == routeFilter }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val sel = shown.firstOrNull { it.id == selected } ?: shown.firstOrNull()

    Column(Modifier.fillMaxSize()) {
        TopBar(ui(UiText.HISTORY), sub = tr("${shown.size} حالة", "${shown.size} cases"), onBack = { vm.go(Screen.Home) }) {
            Segmented(spanOptions(), span, { span = it }, Modifier.width(420.dp))
        }
        LazyRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(tr("كل المسارات", "All routes"), p.primary, routeFilter == null) { routeFilter = null } }
            items(ap?.protocol?.routes.orEmpty()) { r -> FilterChip(r.name.of(ar), Color(r.color), routeFilter == r.id) { routeFilter = if (routeFilter == r.id) null else r.id } }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.weight(1f).padding(horizontal = 20.dp).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel(Modifier.weight(0.55f).fillMaxHeight(), padding = 8.dp) {
                if (shown.isEmpty()) Empty(tr("لا توجد حالات في هذه الفترة", "No cases in this period"), Glyphs.history)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(shown, key = { _, r -> r.id }) { i, r ->
                        Row(Modifier.animateItem().enter(i, key = r.id, step = 25)) { HistoryRow(r, r.id == sel?.id) { selected = r.id } }
                    }
                }
            }
            val mm = VT.motion
            AnimatedContent(sel, Modifier.weight(0.45f).fillMaxHeight(), transitionSpec = {
                (fadeIn(tween(mm.ms(260))) + slideInVertically(tween(mm.ms(320))) { it / 12 }) togetherWith fadeOut(tween(mm.ms(120)))
            }, label = "detail") { r ->
                if (r != null) Detail(vm, r) else Box(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
fun FilterChip(text: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Tap(onClick, Modifier.height(44.dp), shape = RoundedCornerShape(50), color = if (selected) color else color.copy(alpha = 0.14f), scaleTo = 0.94f) {
        Text(text, style = VT.type.label, color = if (selected) onColor(color) else VT.p.ink, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun HistoryRow(r: TriageEntity, selected: Boolean, onClick: () -> Unit) {
    val p = VT.p
    val c = Color(r.routeColor)
    Tap(onClick, Modifier.fillMaxWidth().height(64.dp), color = if (selected) p.primarySoft else Color.Transparent, border = if (selected) BorderStroke(1.dp, p.primary) else null, scaleTo = 0.985f) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).height(40.dp).clip(RoundedCornerShape(3.dp)).background(c))
            Spacer(Modifier.width(12.dp))
            Text(iso("#${r.sequence}"), style = VT.type.heading, color = p.inkMuted, modifier = Modifier.width(54.dp))
            Column(Modifier.weight(1f)) {
                Text(if (VT.ar) r.routeNameAr else r.routeNameEn, style = VT.type.bodyStrong, color = p.ink)
                Text(iso(Exporter.local(r.startedUtc, r.zoneOffsetMin)) + "  ·  " + iso(fmtDur(r.durationMs)), style = VT.type.caption, color = p.inkMuted)
            }
            if (r.immediate) Pill(tr("فوري", "Immediate"), p.danger)
            if (r.overridden) { Spacer(Modifier.width(6.dp)); Pill(tr("مُعدَّل", "Changed"), p.warn, icon = Glyphs.edit) }
        }
    }
}

@Composable
private fun Detail(vm: MainVM, r: TriageEntity) {
    val p = VT.p
    val c = Color(r.routeColor)
    val answers = remember(r.id) { vm.container.triage.answers(r) }
    val ap by vm.active.collectAsStateWithLifecycle()
    Panel(Modifier.fillMaxSize(), padding = 0.dp) {
        Column(Modifier.fillMaxWidth().background(c).padding(20.dp)) {
            Text(iso("#${r.sequence}") + "  ·  " + iso(Exporter.local(r.startedUtc, r.zoneOffsetMin)), style = VT.type.label, color = onColor(c).copy(alpha = 0.85f))
            Text(if (VT.ar) r.routeNameAr else r.routeNameEn, style = VT.type.display, color = onColor(c))
            if (r.overridden) Text(
                tr("المقترح: ", "Proposed: ") + (ap?.protocol?.route(r.proposedRouteId)?.name?.of(VT.ar) ?: r.proposedRouteId) + " — " + r.overrideReason.orEmpty(),
                style = VT.type.label, color = onColor(c),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Row { Meta(tr("المدة", "Duration"), fmtDur(r.durationMs)); Meta(tr("إصدار البروتوكول", "Protocol"), "v${r.protocolVersion}") }
            Spacer(Modifier.height(12.dp))
            Text(ui(UiText.ANSWERS), style = VT.type.micro, color = p.inkMuted)
            answers.forEachIndexed { i, a ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Text(iso("${i + 1}"), style = VT.type.label, color = p.primary, modifier = Modifier.width(26.dp))
                    Column {
                        Text(if (VT.ar) a.qAr else a.qEn, style = VT.type.caption, color = p.inkMuted)
                        Text((if (VT.ar) a.oAr else a.oEn).joinToString("، "), style = VT.type.bodyStrong, color = p.ink)
                    }
                }
            }
            if (answers.isEmpty()) Text(tr("بدون أسئلة (زر الحالة الحرجة)", "No questions (critical button)"), style = VT.type.body, color = p.inkMuted)
            val precs = r.precautions.split(",").filter { it.isNotBlank() }.mapNotNull { ap?.protocol?.precaution(it) }
            if (precs.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(ui(UiText.PRECAUTIONS), style = VT.type.micro, color = p.inkMuted)
                Spacer(Modifier.height(6.dp))
                precs.forEach { Pill(it.name.of(VT.ar), Color(it.color), icon = Glyphs.of(it.icon)); Spacer(Modifier.height(6.dp)) }
            }
        }
    }
}

@Composable
private fun Meta(k: String, v: String) {
    Column(Modifier.padding(end = 28.dp)) {
        Text(k, style = VT.type.micro, color = VT.p.inkMuted)
        Text(iso(v), style = VT.type.heading, color = VT.p.ink)
    }
}
