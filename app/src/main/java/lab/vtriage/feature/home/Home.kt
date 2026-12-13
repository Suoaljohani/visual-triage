package lab.vtriage.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lab.vtriage.core.RouteDef
import lab.vtriage.data.Exporter
import lab.vtriage.data.RouteState
import lab.vtriage.data.TriageEntity
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Screen
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.ApprovalStrip
import lab.vtriage.ui.kit.BrandBlock
import lab.vtriage.ui.kit.Clock
import lab.vtriage.ui.kit.Count
import lab.vtriage.ui.kit.Ease
import lab.vtriage.ui.kit.Empty
import lab.vtriage.ui.kit.IconBtn
import lab.vtriage.ui.kit.LangToggle
import lab.vtriage.ui.kit.Mark
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.kit.iso
import lab.vtriage.ui.kit.rememberHaptics
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.onColor
import lab.vtriage.ui.theme.readable
import lab.vtriage.ui.theme.t
import lab.vtriage.ui.theme.tr
import lab.vtriage.ui.theme.ui

@Composable
fun HomeScreen(vm: MainVM) {
    val ap by vm.active.collectAsStateWithLifecycle()
    val counts by vm.counts.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val lang by vm.lang.collectAsStateWithLifecycle()
    val a = VT.look
    val routes = ap?.protocol?.routes.orEmpty().filter { it.enabled }.sortedByDescending { it.priority }

    val short = VT.short
    val pad = if (short) 12.dp else 20.dp
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = pad, end = pad, top = if (short) 6.dp else 10.dp, bottom = if (short) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandBlock(Modifier.weight(1f).enter(0))
            if (a.showClock) { Clock(Modifier.enter(1)); Spacer(Modifier.width(16.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.enter(2)) {
                LangToggle(lang, vm::setLang)
                IconBtn(Glyphs.history, ui(UiText.HISTORY), { vm.go(Screen.History) })
                IconBtn(Glyphs.reports, ui(UiText.REPORTS), { vm.go(Screen.Reports) })
                IconBtn(Glyphs.admin, ui(UiText.ADMIN), { vm.go(Screen.Admin) })
            }
        }
        if (ap != null && ap?.approved == false) ApprovalStrip({ vm.go(Screen.Admin) }, Modifier.enter(3))

        Row(Modifier.weight(1f).fillMaxWidth().padding(pad), horizontalArrangement = Arrangement.spacedBy(if (short) 12.dp else 18.dp)) {
            // ---- action column
            Column(Modifier.weight(if (short) 0.36f else 0.40f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(if (short) 10.dp else 14.dp)) {
                StartHero(Modifier.weight(1f).fillMaxWidth().enter(1, rise = 40.dp), short) { vm.startTriage() }
                if (a.showCriticalButton) CriticalButton(Modifier.fillMaxWidth().enter(2, rise = 40.dp), short) { vm.criticalNow() }
                if (a.showCounts && !short) TodayStrip(counts.values.sum(), recent, Modifier.fillMaxWidth().enter(3))
            }
            // ---- routes board
            Column(Modifier.weight(if (short) 0.64f else 0.60f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = if (short) 6.dp else 10.dp).enter(2)) {
                    Text(ui(UiText.ROUTES), style = VT.type.heading, color = VT.p.ink, modifier = Modifier.weight(1f))
                    if (short && a.showCounts) {
                        Text(ui(UiText.TODAY) + "  ", style = VT.type.caption, color = VT.p.inkMuted)
                        Count(counts.values.sum(), VT.type.heading, VT.p.ink)
                    } else if (a.showStatus) Text(tr("اضغط الحالة لتغييرها", "Tap a status to change it"), style = VT.type.caption, color = VT.p.inkFaint)
                }
                val rows = routes.chunked(if (routes.size <= 4) 2 else 3)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (short) 8.dp else 12.dp)) {
                    rows.forEachIndexed { ri, row ->
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (short) 8.dp else 12.dp)) {
                            row.forEachIndexed { ci, r ->
                                RouteTile(
                                    r, counts[r.id] ?: 0, status[r.id] ?: RouteState.OPEN, a.showCounts, a.showStatus,
                                    { vm.setStatus(r.id, (status[r.id] ?: RouteState.OPEN).next()) },
                                    Modifier.weight(1f).fillMaxHeight().enter(3 + ri * row.size + ci, rise = 34.dp), short,
                                )
                            }
                            repeat(rows.first().size - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                if (a.showRecent && !short) {
                    Spacer(Modifier.height(12.dp))
                    RecentStrip(recent, Modifier.enter(9))
                }
            }
        }
    }
}

private fun RouteState.next() = when (this) { RouteState.OPEN -> RouteState.BUSY; RouteState.BUSY -> RouteState.CLOSED; RouteState.CLOSED -> RouteState.OPEN }

@Composable
private fun StartHero(modifier: Modifier, short: Boolean, onClick: () -> Unit) {
    val p = VT.p
    val m = VT.motion
    // One-shot light sweep across the hero when the board appears (no loop).
    val sweep = remember { Animatable(if (m.enabled) 0f else 1f) }
    LaunchedEffect(Unit) { if (m.enabled) sweep.animateTo(1f, tween(m.ms(1400), delayMillis = m.ms(350), easing = Ease.standard)) }
    Tap(onClick, modifier, shape = VT.shape, color = p.primary, scaleTo = 0.97f, label = ui(UiText.START)) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val x = size.width * (sweep.value * 1.6f - 0.3f)
                if (sweep.value < 1f) drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent), Offset(x - 160f, 0f), Offset(x + 160f, size.height)))
            },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.1f), size.minDimension), size.minDimension, Offset(size.width * 0.85f, size.height * 0.1f))
                drawCircle(Color.Black.copy(alpha = 0.10f), size.minDimension * 0.55f, Offset(size.width * 0.05f, size.height * 1.05f))
            }
            Column(Modifier.fillMaxSize().padding(if (short) 16.dp else 26.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val box = if (short) 44.dp else 64.dp
                    Box(Modifier.size(box).clip(RoundedCornerShape(box * 0.31f)).background(p.onPrimary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Glyphs.of("person"), null, tint = p.onPrimary, modifier = Modifier.size(box * 0.6f))
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Glyphs.forward, null, tint = p.onPrimary, modifier = Modifier.size(if (short) 28.dp else 36.dp))
                }
                Column {
                    Text(ui(UiText.START), style = if (short) VT.type.display else VT.type.hero, color = p.onPrimary, maxLines = 2)
                    if (!short) Spacer(Modifier.height(6.dp))
                    Text(ui(UiText.START_HINT), style = if (short) VT.type.caption else VT.type.body, color = p.onPrimary.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CriticalButton(modifier: Modifier, short: Boolean, onClick: () -> Unit) {
    val p = VT.p
    val h = rememberHaptics()
    Tap({ h.heavy(); onClick() }, modifier.height(if (short) 60.dp else 76.dp), shape = VT.shape, color = p.danger, scaleTo = 0.97f, haptic = false, label = ui(UiText.CRITICAL_NOW)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyphs.of("critical"), null, tint = p.onDanger, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(ui(UiText.CRITICAL_NOW), style = VT.type.title, color = p.onDanger)
                if (!short) Text(tr("بدون أسئلة — توجيه فوري", "No questions — immediate routing"), style = VT.type.caption, color = p.onDanger.copy(alpha = 0.85f))
            }
            Icon(Glyphs.forward, null, tint = p.onDanger, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun TodayStrip(total: Int, recent: List<TriageEntity>, modifier: Modifier) {
    val p = VT.p
    val today = recent.filter { it.startedUtc >= startOfDay() }
    val avg = today.map { it.durationMs }.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()?.toLong()
    Panel(modifier, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ui(UiText.TODAY), style = VT.type.micro, color = p.inkMuted)
                Count(total, VT.type.number, p.ink)
            }
            Box(Modifier.width(1.dp).height(48.dp).background(p.rule))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(tr("متوسط زمن الفرز (آخر الحالات)", "Avg. triage time (recent)"), style = VT.type.micro, color = p.inkMuted)
                Text(avg?.let { fmtDur(it) } ?: "—", style = VT.type.title, color = p.ink)
            }
        }
    }
}

private fun startOfDay(): Long = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
fun fmtDur(ms: Long): String { val s = ms / 1000; return if (s < 60) "${s}s" else "${s / 60}:${"%02d".format(s % 60)}" }

@Composable
private fun RouteTile(r: RouteDef, count: Int, state: RouteState, showCount: Boolean, showStatus: Boolean, onStatus: () -> Unit, modifier: Modifier, short: Boolean = false) {
    val p = VT.p
    val c = Color(r.color)
    val stColor by animateColorAsState(
        when (state) { RouteState.OPEN -> p.ok; RouteState.BUSY -> p.warn; RouteState.CLOSED -> p.danger }, tween(VT.motion.ms(300)), label = "st",
    )
    Box(modifier.clip(VT.shape).background(lerp(p.panel, c, if (p.isDark) 0.10f else 0.06f).copy(alpha = VT.look.panelOpacity.coerceIn(0.5f, 1f)))) {
        // colour spine on the logical start edge
        Box(Modifier.align(Alignment.CenterStart).width(6.dp).fillMaxHeight().background(c))
        val stLabel = when (state) { RouteState.OPEN -> tr("متاح", "Open"); RouteState.BUSY -> tr("مزدحم", "Busy"); RouteState.CLOSED -> tr("مغلق", "Closed") }
        if (short) {
            // Short screens: icon + count on one line, name and a status dot under it; whole tile cycles status.
            Tap(onStatus, Modifier.fillMaxSize(), color = Color.Transparent, shape = VT.shape, scaleTo = 0.96f, label = r.name.t() + " · " + stLabel) {
                Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Mark(Glyphs.of(r.icon), c, size = 34.dp)
                        Spacer(Modifier.weight(1f))
                        if (showCount) Count(count, VT.type.title, p.ink)
                    }
                    Text(r.name.t(), style = VT.type.label, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (showStatus) Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(stColor))
                        Spacer(Modifier.width(6.dp))
                        Text(stLabel, style = VT.type.micro, color = stColor, maxLines = 1)
                    }
                }
            }
            return@Box
        }
        Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Mark(Glyphs.of(r.icon), c, size = 46.dp)
                Spacer(Modifier.weight(1f))
                if (showCount) Count(count, VT.type.display, p.ink)
            }
            Spacer(Modifier.weight(1f))
            Text(r.name.t(), style = VT.type.heading, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!r.location.isBlank) Text(r.location.t(), style = VT.type.caption, color = readable(c, p), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showStatus) {
                Spacer(Modifier.height(6.dp))
                Tap(onStatus, Modifier.height(36.dp), color = stColor.copy(alpha = 0.16f), shape = RoundedCornerShape(50), scaleTo = 0.92f, label = stLabel) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(stColor))
                        Spacer(Modifier.width(8.dp))
                        Text(stLabel, style = VT.type.micro, color = stColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentStrip(recent: List<TriageEntity>, modifier: Modifier) {
    val p = VT.p
    Column(modifier) {
        Text(ui(UiText.RECENT), style = VT.type.micro, color = p.inkMuted, modifier = Modifier.padding(bottom = 6.dp))
        if (recent.isEmpty()) {
            Text(ui(UiText.EMPTY_RECENT), style = VT.type.caption, color = p.inkFaint, modifier = Modifier.height(44.dp).padding(top = 10.dp))
        } else LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(recent, key = { _, r -> r.id }) { i, r ->
                val c = Color(r.routeColor)
                Row(
                    Modifier.animateItem().enter(i, key = r.id, step = 30).clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                    Spacer(Modifier.width(8.dp))
                    Text(iso("#${r.sequence}") + "  " + iso(Exporter.local(r.startedUtc, r.zoneOffsetMin).takeLast(5)), style = VT.type.micro, color = p.inkMuted)
                    Spacer(Modifier.width(8.dp))
                    Text(if (VT.ar) r.routeNameAr else r.routeNameEn, style = VT.type.label, color = p.ink)
                    if (r.overridden) { Spacer(Modifier.width(6.dp)); Icon(Glyphs.edit, null, tint = p.inkFaint, modifier = Modifier.size(14.dp)) }
                }
            }
        }
    }
}
