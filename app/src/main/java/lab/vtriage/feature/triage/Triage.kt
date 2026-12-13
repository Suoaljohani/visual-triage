package lab.vtriage.feature.triage

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lab.vtriage.core.Evaluation
import lab.vtriage.core.Kind
import lab.vtriage.core.OptionDef
import lab.vtriage.core.Protocol
import lab.vtriage.core.QuestionDef
import lab.vtriage.core.Tone
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Phase
import lab.vtriage.feature.Session
import lab.vtriage.feature.home.fmtDur
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Btn
import lab.vtriage.ui.kit.Ease
import lab.vtriage.ui.kit.IconBtn
import lab.vtriage.ui.kit.Mark
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Pill
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.kit.iso
import lab.vtriage.ui.kit.rememberHaptics
import lab.vtriage.ui.theme.Palette
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.onColor
import lab.vtriage.ui.theme.readable
import lab.vtriage.ui.theme.t
import lab.vtriage.ui.theme.tr
import lab.vtriage.ui.theme.ui

@Composable
fun TriageScreen(vm: MainVM) {
    val s by vm.session.collectAsStateWithLifecycle()
    val ap by vm.active.collectAsStateWithLifecycle()
    val session = s ?: return
    val p = ap?.protocol ?: return
    val e = remember(session, p) { vm.evaluate(session, p) }
    val m = VT.motion

    AnimatedContent(
        session.phase == Phase.QUESTIONS,
        transitionSpec = {
            (fadeIn(tween(m.ms(320))) + scaleIn(tween(m.ms(420), easing = Ease.enter), initialScale = 0.96f)) togetherWith fadeOut(tween(m.ms(160)))
        }, label = "phase",
    ) { asking ->
        if (asking) QuestionStage(vm, session, p, e) else ResultStage(vm, session, p, e)
    }
}

// ====================================================================== header

@Composable
private fun TriageHeader(vm: MainVM, session: Session, steps: Int, done: Int) {
    val p = VT.p
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.id) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = if (VT.short) 12.dp else 20.dp, vertical = if (VT.short) 4.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Glyphs.back, ui(UiText.BACK), vm::back)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(tr("فرز مريض", "Patient triage"), style = VT.type.heading, color = p.ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyphs.timer, null, tint = p.inkMuted, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(iso(fmtDur(now - session.startedUtc)), style = VT.type.label, color = p.inkMuted)
            }
        }
        Spacer(Modifier.width(22.dp))
        // progress: answered steps as filled bars, the current one glowing
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(steps.coerceAtMost(12)) { i ->
                val w by animateFloatAsState(if (i == done) 44f else 22f, spring(dampingRatio = 0.6f), label = "seg")
                val c by animateColorAsState(if (i < done) p.primary else if (i == done) p.primary.copy(alpha = 0.55f) else p.rule, tween(m(300)), label = "segc")
                Box(Modifier.width(w.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(c))
            }
        }
        if (VT.look.showCriticalButton) {
            val h = rememberHaptics()
            Btn(ui(UiText.CRITICAL_NOW), { h.heavy(); vm.criticalNow() }, icon = Glyphs.of("critical"), color = p.danger)
            Spacer(Modifier.width(8.dp))
        }
        IconBtn(Glyphs.close, ui(UiText.CANCEL_TRIAGE), vm::cancelTriage)
    }
}

@Composable private fun m(ms: Int) = VT.motion.ms(ms)

// ====================================================================== questions

@Composable
private fun QuestionStage(vm: MainVM, session: Session, p: Protocol, e: Evaluation) {
    val qid = e.current
    val answered = e.path.count { session.answers.containsKey(it) }
    Column(Modifier.fillMaxSize()) {
        TriageHeader(vm, session, answered + e.remaining, answered)
        val short = VT.short
        Row(Modifier.weight(1f).fillMaxWidth().padding(start = if (short) 12.dp else 20.dp, end = if (short) 12.dp else 20.dp, bottom = if (short) 10.dp else 16.dp), horizontalArrangement = Arrangement.spacedBy(if (short) 10.dp else 16.dp)) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val mm = VT.motion
            AnimatedContent(
                qid, Modifier.weight(if (short) 0.72f else 0.68f).fillMaxHeight(),
                transitionSpec = {
                    val fwd = session.direction >= 0
                    val sign = (if (fwd) 1 else -1) * (if (rtl) -1 else 1)
                    (slideInHorizontally(tween(mm.ms(420), easing = Ease.enter)) { sign * it / 3 } + fadeIn(tween(mm.ms(300)))) togetherWith
                        (slideOutHorizontally(tween(mm.ms(260), easing = Ease.exit)) { -sign * it / 4 } + fadeOut(tween(mm.ms(200))))
                }, label = "question",
            ) { id ->
                val q = p.question(id)
                if (q != null) QuestionCard(vm, session, q, p) else Box(Modifier.fillMaxSize())
            }
            LivePanel(vm, session, p, e, Modifier.weight(if (short) 0.28f else 0.32f).fillMaxHeight())
        }
    }
}

@Composable
private fun QuestionCard(vm: MainVM, session: Session, q: QuestionDef, p: Protocol) {
    val pal = VT.p
    val short = VT.short
    val selected = session.pending[q.id] ?: session.answers[q.id].orEmpty()
    val multi = q.kind == Kind.MULTI
    val pend = session.pending[q.id].orEmpty()
    Panel(Modifier.fillMaxSize(), padding = if (short) 14.dp else 22.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.enter(0)) {
            if (q.icon.isNotBlank()) { Mark(Glyphs.of(q.icon), pal.primary, size = if (short) 40.dp else 52.dp); Spacer(Modifier.width(if (short) 12.dp else 16.dp)) }
            Column(Modifier.weight(1f)) {
                if (!q.tag.isBlank) Text(q.tag.t(), style = VT.type.label, color = pal.primary)
                Text(q.text.t(), style = if (short) VT.type.title else VT.type.question, color = pal.ink, maxLines = if (short) 2 else 3, overflow = TextOverflow.Ellipsis)
                if (!q.hint.isBlank) Text(q.hint.t(), style = if (short) VT.type.caption else VT.type.body, color = pal.inkMuted, maxLines = if (short) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
            if (multi) {
                Spacer(Modifier.width(10.dp))
                if (short) Btn(ui(UiText.CONTINUE), { vm.commitMulti(q.id) }, icon = Glyphs.forward, enabled = pend.isNotEmpty())
                else Pill(tr("اختيار متعدد", "Multi-select"), pal.accent)
            }
        }
        Spacer(Modifier.height(if (short) 10.dp else 18.dp))

        // Exclusive options ("none of these") become one full-width bar after the grid.
        val regular = q.options.filterNot { it.exclusive }
        val bars = q.options.filter { it.exclusive }
        val gap = if (short) 8.dp else 12.dp
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val minW = if (short) 230.dp else 280.dp
            val fit = ((maxWidth + gap) / (minW + gap)).toInt().coerceIn(1, 4)
            val n = regular.size
            val ideal = when { n <= 1 -> 1; n <= 4 -> 2; n <= 6 -> 3; else -> 4 }
            val cols = (VT.look.optionColumns.takeIf { it in 1..5 } ?: ideal).coerceAtMost(fit).coerceAtLeast(1)
            val rows = regular.chunked(cols)
            val barH = if (short) 52.dp else 64.dp
            val slots = rows.size
            val avail = maxHeight - (if (bars.isNotEmpty()) (barH + gap) * bars.size else 0.dp) - gap * (slots - 1).coerceAtLeast(0)
            val minTile = if (short) 56.dp else 76.dp
            val maxTile = if (short) 96.dp else 150.dp
            val tileH = (avail / slots.coerceAtLeast(1)).coerceIn(minTile, maxTile)
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(gap)) {
                rows.forEachIndexed { ri, row ->
                    Row(Modifier.fillMaxWidth().height(tileH), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEachIndexed { ci, o ->
                            OptionTile(o, o.id in selected, multi, p, Modifier.weight(1f).fillMaxHeight().enter(1 + ri * cols + ci, step = 45, rise = 30.dp)) {
                                vm.choose(q.id, o.id)
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                bars.forEachIndexed { i, o ->
                    OptionTile(o, o.id in selected, multi, p, Modifier.fillMaxWidth().height(barH).enter(1 + regular.size + i, step = 45, rise = 30.dp), bar = true) {
                        vm.choose(q.id, o.id)
                    }
                }
            }
        }
        if (multi && !short) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (pend.isEmpty()) tr("اختر خيارًا واحدًا على الأقل — \"غير معروف\" لا يعني \"لا\"", "Pick at least one — unknown is not \"no\"")
                    else tr("تم اختيار ${pend.size}", "${pend.size} selected"),
                    style = VT.type.body, color = pal.inkMuted, modifier = Modifier.weight(1f),
                )
                Btn(ui(UiText.CONTINUE), { vm.commitMulti(q.id) }, icon = Glyphs.forward, enabled = pend.isNotEmpty(), big = true)
            }
        }
    }
}

private fun toneColor(t: Tone, p: Palette): Color = when (t) {
    Tone.DANGER -> p.danger; Tone.YES -> p.ok; Tone.NO -> p.inkMuted; Tone.UNKNOWN -> p.warn; Tone.NEUTRAL -> p.primary
}

@Composable
private fun OptionTile(o: OptionDef, selected: Boolean, multi: Boolean, p: Protocol, modifier: Modifier, bar: Boolean = false, onClick: () -> Unit) {
    val pal = VT.p
    val short = VT.short
    val ic = if (short || bar) 36.dp else 46.dp
    val routeColor = p.route(o.route)?.let { Color(it.color) }
    val tone = if (o.tone == Tone.NEUTRAL && routeColor != null) routeColor else toneColor(o.tone, pal)
    val bg by animateColorAsState(if (selected) tone else pal.raised.copy(alpha = 0.85f), tween(m(220)), label = "obg")
    val fg = if (selected) onColor(tone) else pal.ink
    val border by animateColorAsState(if (selected) tone else lerp(pal.rule, tone, 0.35f), tween(m(220)), label = "obd")
    Tap(onClick, modifier, shape = VT.shapeSm, color = bg, border = BorderStroke(if (selected) 2.dp else 1.dp, border), scaleTo = 0.95f, label = o.label.t()) {
        Row(Modifier.fillMaxSize().padding(horizontal = if (short) 12.dp else 16.dp, vertical = if (short) 6.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (o.icon.isNotBlank()) {
                Box(Modifier.size(ic).clip(RoundedCornerShape(ic * 0.3f)).background(if (selected) fg.copy(alpha = 0.16f) else tone.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Glyphs.of(o.icon), null, tint = if (selected) fg else tone, modifier = Modifier.size(ic * 0.6f))
                }
                Spacer(Modifier.width(if (short) 10.dp else 14.dp))
            }
            Text(o.label.t(), style = if (short) VT.type.label else VT.type.option, color = fg, modifier = Modifier.weight(1f), maxLines = if (short) 2 else 3, overflow = TextOverflow.Ellipsis)
            if (multi || selected) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(28.dp).clip(if (multi) RoundedCornerShape(8.dp) else CircleShape)
                        .border(2.dp, if (selected) fg else pal.ruleStrong, if (multi) RoundedCornerShape(8.dp) else CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.AnimatedVisibility(selected, enter = scaleIn(spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                        Icon(Glyphs.done, null, tint = fg, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** Right-hand panel: the proposed route updates live as answers arrive, plus the answer trail (tap to change). */
@Composable
private fun LivePanel(vm: MainVM, session: Session, p: Protocol, e: Evaluation, modifier: Modifier) {
    val pal = VT.p
    val answered = e.path.filter { session.answers.containsKey(it) }
    val hasOpinion = e.reasons.any { it.route != null }
    val rc = Color(e.route.color)
    val bg by animateColorAsState(if (hasOpinion) rc else pal.raised, tween(m(450), easing = Ease.standard), label = "live")
    val mm150 = m(150)
    val ar = VT.ar
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().clip(VT.shape).background(bg).padding(if (VT.short) 12.dp else 18.dp).enter(1)) {
            Column {
                Text(ui(UiText.PROPOSED), style = VT.type.micro, color = (if (hasOpinion) onColor(rc) else pal.inkMuted).copy(alpha = 0.85f))
                Spacer(Modifier.height(8.dp))
                AnimatedContent(
                    if (hasOpinion) e.route.id else "", label = "liveRoute",
                    transitionSpec = { (scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 1.2f) + fadeOut(tween(mm150))) },
                ) { id ->
                    val r = p.route(id)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (r != null) {
                            Icon(Glyphs.of(r.icon), null, tint = onColor(rc), modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(r.name.t(), style = VT.type.title, color = onColor(rc))
                        } else Text(tr("بانتظار الإجابات…", "Waiting for answers…"), style = VT.type.heading, color = pal.inkMuted)
                    }
                }
            }
        }
        if (e.precautions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().enter(2), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                e.precautions.take(3).forEach { id -> p.precaution(id)?.let { Pill(it.name.t(), Color(it.color), icon = Glyphs.of(it.icon)) } }
            }
        }
        Panel(Modifier.weight(1f).fillMaxWidth().enter(3), padding = 14.dp) {
            Text(ui(UiText.ANSWERS), style = VT.type.micro, color = pal.inkMuted)
            Spacer(Modifier.height(6.dp))
            if (answered.isEmpty()) Text(tr("ستظهر الإجابات هنا — اضغط أي إجابة لتعديلها", "Answers appear here — tap one to change it"), style = VT.type.caption, color = pal.inkFaint)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(answered, key = { _, id -> id }) { i, qid ->
                    val q = p.question(qid) ?: return@itemsIndexed
                    val opts = session.answers[qid].orEmpty().mapNotNull { oid -> q.options.firstOrNull { it.id == oid } }
                    Tap({ vm.reopen(qid) }, Modifier.fillMaxWidth().animateItem().enter(0, key = qid), color = pal.sunk.copy(alpha = 0.5f), scaleTo = 0.98f) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(iso("${i + 1}"), style = VT.type.label, color = pal.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text((q.tag.takeUnless { it.isBlank } ?: q.text).t(), style = VT.type.micro, color = pal.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(opts.joinToString("، ") { it.label.of(ar) }, style = VT.type.label, color = pal.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Glyphs.edit, null, tint = pal.inkFaint, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        if (!VT.short) Text(ui(UiText.SUPPORT_NOTE), style = VT.type.caption, color = pal.inkFaint)
    }
}

// ====================================================================== result

@Composable
private fun ResultStage(vm: MainVM, session: Session, p: Protocol, e: Evaluation) {
    val pal = VT.p
    val final = session.finalRoute?.let { p.route(it) } ?: e.route
    val status by vm.status.collectAsStateWithLifecycle()
    var changing by remember { mutableStateOf(false) }
    val h = rememberHaptics()
    LaunchedEffect(final.id) { if (final.immediate) h.heavy() else h.confirm() }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().padding(if (VT.short) 12.dp else 20.dp), horizontalArrangement = Arrangement.spacedBy(if (VT.short) 12.dp else 18.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalProtocol provides p) {
                RouteHero(final, e, session, status[final.id], Modifier.weight(0.44f).fillMaxHeight())
            }
            Column(Modifier.weight(0.56f).fillMaxHeight()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (final.instructions.isNotEmpty()) Panel(Modifier.fillMaxWidth().enter(2, key = final.id), padding = 16.dp) {
                        Text(ui(UiText.INSTRUCTIONS), style = VT.type.micro, color = pal.inkMuted)
                        Spacer(Modifier.height(6.dp))
                        final.instructions.forEachIndexed { i, ins ->
                            Row(Modifier.padding(vertical = 5.dp).enter(3 + i, key = final.id), verticalAlignment = Alignment.Top) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(final.color)), contentAlignment = Alignment.Center) {
                                    Text(iso("${i + 1}"), style = VT.type.label, color = onColor(Color(final.color)))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(ins.t(), style = VT.type.bodyStrong, color = pal.ink)
                            }
                        }
                    }
                    val precs = (e.precautions + final.precautions).distinct().mapNotNull { p.precaution(it) }
                    if (precs.isNotEmpty()) Panel(Modifier.fillMaxWidth().enter(4, key = final.id), padding = 16.dp) {
                        Text(ui(UiText.PRECAUTIONS), style = VT.type.micro, color = pal.inkMuted)
                        Spacer(Modifier.height(8.dp))
                        precs.forEachIndexed { i, pr ->
                            Row(Modifier.padding(vertical = 4.dp).enter(5 + i, key = final.id), verticalAlignment = Alignment.CenterVertically) {
                                Mark(Glyphs.of(pr.icon), Color(pr.color), size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(pr.name.t(), style = VT.type.bodyStrong, color = pal.ink)
                                    if (!pr.detail.isBlank) Text(pr.detail.t(), style = VT.type.caption, color = pal.inkMuted)
                                }
                            }
                        }
                    }
                    if (e.reasons.isNotEmpty() || e.flags.isNotEmpty()) Panel(Modifier.fillMaxWidth().enter(6, key = final.id), padding = 16.dp) {
                        Text(ui(UiText.WHY), style = VT.type.micro, color = pal.inkMuted)
                        Spacer(Modifier.height(6.dp))
                        e.flags.forEach { f -> Pill(f.t(), pal.warn, icon = Glyphs.warning); Spacer(Modifier.height(6.dp)) }
                        e.reasons.forEach { r ->
                            val rr = p.route(r.route)
                            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(rr?.let { Color(it.color) } ?: pal.inkFaint))
                                Spacer(Modifier.width(10.dp))
                                Text(r.question.t() + ": ", style = VT.type.caption, color = pal.inkMuted)
                                Text(r.option.t(), style = VT.type.label, color = pal.ink, modifier = Modifier.weight(1f, false))
                                if (rr != null) { Text("  →  ", style = VT.type.caption, color = pal.inkFaint); Text(rr.short.t(), style = VT.type.label, color = readable(Color(rr.color), pal)) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.enter(4)) {
                    Btn(ui(UiText.CONFIRM), vm::confirm, Modifier.weight(1f), icon = Glyphs.done, color = Color(final.color), big = !VT.short)
                    if (VT.short) {
                        IconBtn(Glyphs.route, ui(UiText.CHANGE_ROUTE), { changing = true })
                        IconBtn(Glyphs.edit, tr("تعديل الإجابات", "Edit answers"), vm::back)
                    } else {
                        lab.vtriage.ui.kit.GhostBtn(ui(UiText.CHANGE_ROUTE), { changing = true }, icon = Glyphs.route)
                        lab.vtriage.ui.kit.GhostBtn(tr("تعديل الإجابات", "Edit answers"), vm::back, icon = Glyphs.edit)
                    }
                }
            }
        }
        if (changing) ChangeRoute(p, e.route.id, final.id, onDismiss = { changing = false }) { rid, reason ->
            changing = false
            if (rid == e.route.id) vm.clearOverride() else vm.overrideRoute(rid, reason)
        }
        if (session.phase == Phase.SAVED) Saved(vm, session, final)
    }
}

@Composable
private fun RouteHero(r: lab.vtriage.core.RouteDef, e: Evaluation, session: Session, state: lab.vtriage.data.RouteState?, modifier: Modifier) {
    val c = Color(r.color)
    val on = onColor(c)
    val mm = VT.motion
    // circular reveal of the route colour from the icon outward
    val reveal = remember(r.id) { androidx.compose.animation.core.Animatable(if (mm.enabled) 0f else 1f) }
    LaunchedEffect(r.id) { reveal.animateTo(1f, tween(mm.ms(700), easing = Ease.enter)) }
    val iconScale = remember(r.id) { androidx.compose.animation.core.Animatable(if (mm.enabled) 0.3f else 1f) }
    LaunchedEffect(r.id) { delay(mm.ms(180).toLong()); iconScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) }
    Box(modifier.clip(VT.shape).background(VT.p.panel)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            clip = true
            shape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                val rad = kotlin.math.hypot(sz.width, sz.height) * reveal.value
                addOval(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset(sz.width * 0.25f, sz.height * 0.3f), rad))
            }
        }.background(c))
        // faint concentric rings anchored at the icon: geometry that echoes the reveal
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val o = androidx.compose.ui.geometry.Offset(if (layoutDirection == LayoutDirection.Rtl) size.width * 0.80f else size.width * 0.20f, size.height * 0.36f)
            for (i in 1..4) drawCircle(on.copy(alpha = 0.07f * reveal.value), radius = size.minDimension * 0.16f * i, center = o, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f.dp.toPx()))
        }
        val short = VT.short
        val precs = (e.precautions + r.precautions).distinct()
        Column(Modifier.fillMaxSize().padding(if (short) 16.dp else 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ui(UiText.PROPOSED), style = VT.type.label, color = on.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                if (r.immediate) Pill(tr("فوري", "Immediate"), on, filled = true)
            }
            Spacer(Modifier.weight(0.5f))
            val ring = if (short) 72.dp else 132.dp
            Box(
                Modifier.size(ring).graphicsLayer { scaleX = iconScale.value; scaleY = iconScale.value }.clip(CircleShape).background(on.copy(alpha = 0.14f))
                    .border(2.dp, on.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Glyphs.of(r.icon), null, tint = on, modifier = Modifier.size(ring * 0.58f)) }
            Spacer(Modifier.height(if (short) 8.dp else 16.dp))
            Text(r.name.t(), style = if (short) VT.type.display else VT.type.hero, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!r.location.isBlank) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Icon(Glyphs.of("place"), null, tint = on.copy(alpha = 0.9f), modifier = Modifier.size(if (short) 18.dp else 22.dp))
                Spacer(Modifier.width(6.dp))
                Text(r.location.t(), style = if (short) VT.type.bodyStrong else VT.type.title, color = on.copy(alpha = 0.92f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (precs.isNotEmpty()) {
                Spacer(Modifier.height(if (short) 6.dp else 12.dp))
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    precs.forEachIndexed { i, id ->
                        heroPrecaution(id, on, i, r.id)
                    }
                }
            }
            if (session.finalRoute != null && session.finalRoute != e.route.id) {
                Spacer(Modifier.height(10.dp))
                Pill(tr("تم التغيير من: ", "Changed from: ") + e.route.short.t() + " — " + session.overrideReason.orEmpty(), on, icon = Glyphs.edit)
            }
            if (state != null && state != lab.vtriage.data.RouteState.OPEN) {
                Spacer(Modifier.height(10.dp))
                Pill(
                    if (state == lab.vtriage.data.RouteState.BUSY) tr("تنبيه: المسار مزدحم حاليًا", "Note: route is busy now") else tr("تنبيه: المسار مغلق حاليًا", "Note: route is closed now"),
                    on, icon = Glyphs.warning,
                )
            }
            Spacer(Modifier.weight(1f))
            val secs = (System.currentTimeMillis() - session.startedUtc) / 1000
            val nq = e.path.count { session.answers.containsKey(it) }
            Row(Modifier.fillMaxWidth().clip(VT.shapeSm).background(on.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = if (short) 6.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroStat(tr("زمن الفرز", "Triage time"), iso(fmtDur(secs * 1000)), on, Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(28.dp).background(on.copy(alpha = 0.25f)))
                HeroStat(tr("الأسئلة", "Questions"), iso("$nq"), on, Modifier.weight(1f).padding(start = 14.dp))
                Box(Modifier.width(1.dp).height(28.dp).background(on.copy(alpha = 0.25f)))
                HeroStat(tr("الحالة", "Status"), when (state) {
                    lab.vtriage.data.RouteState.BUSY -> tr("مزدحم", "Busy"); lab.vtriage.data.RouteState.CLOSED -> tr("مغلق", "Closed"); else -> tr("متاح", "Open")
                }, on, Modifier.weight(1f).padding(start = 14.dp))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, on: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = VT.type.micro, color = on.copy(alpha = 0.75f), maxLines = 1)
        Text(value, style = VT.type.heading, color = on, maxLines = 1)
    }
}

@Composable
private fun heroPrecaution(id: String, on: Color, i: Int, key: String) {
    val ap = LocalProtocol.current ?: return
    val pr = ap.precaution(id) ?: return
    Row(
        Modifier.enter(4 + i, key = key, step = 70).clip(RoundedCornerShape(50)).background(on.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyphs.of(pr.icon), null, tint = on, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(pr.name.t(), style = VT.type.label, color = on, maxLines = 1)
    }
}

private val LocalProtocol = androidx.compose.runtime.staticCompositionLocalOf<Protocol?> { null }

@Composable
private fun ChangeRoute(p: Protocol, proposed: String, current: String, onDismiss: () -> Unit, onPick: (String, String) -> Unit) {
    val pal = VT.p
    var route by remember { mutableStateOf(current) }
    var reason by remember { mutableStateOf<String?>(null) }
    val reasons = p.overrideReasons.map { it.t() }
    lab.vtriage.ui.kit.Modal(onDismiss, maxWidth = 900.dp) {
        Text(ui(UiText.CHANGE_ROUTE), style = VT.type.title, color = pal.ink)
        Text(tr("التغيير يُسجَّل مع السبب في السجل", "The change is recorded with its reason"), style = VT.type.caption, color = pal.inkMuted)
        Spacer(Modifier.height(14.dp))
        val rs = p.routes.filter { it.enabled }.sortedByDescending { it.priority }
        rs.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { r ->
                    val sel = r.id == route
                    val c = Color(r.color)
                    Tap({ route = r.id }, Modifier.weight(1f).height(64.dp), color = if (sel) c else pal.raised, border = BorderStroke(1.dp, c.copy(alpha = 0.6f))) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Glyphs.of(r.icon), null, tint = if (sel) onColor(c) else c, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(r.name.t(), style = VT.type.label, color = if (sel) onColor(c) else pal.ink, modifier = Modifier.weight(1f))
                            if (r.id == proposed) Text(tr("مقترح", "proposed"), style = VT.type.micro, color = if (sel) onColor(c) else pal.inkMuted)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (route != proposed) {
            Spacer(Modifier.height(6.dp))
            Text(tr("سبب التغيير", "Reason"), style = VT.type.micro, color = pal.inkMuted)
            Spacer(Modifier.height(6.dp))
            reasons.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { rr ->
                        val sel = reason == rr
                        Tap({ reason = rr }, Modifier.weight(1f).height(52.dp), color = if (sel) pal.primary else pal.sunk.copy(alpha = 0.7f)) {
                            Text(rr, style = VT.type.label, color = if (sel) pal.onPrimary else pal.ink, modifier = Modifier.padding(horizontal = 8.dp), maxLines = 2)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(tr("اعتماد", "Apply"), { onPick(route, reason.orEmpty()) }, Modifier.weight(1f), icon = Glyphs.done, enabled = route == proposed || reason != null)
            lab.vtriage.ui.kit.GhostBtn(tr("إلغاء", "Cancel"), onDismiss)
        }
    }
}

@Composable
private fun Saved(vm: MainVM, session: Session, r: lab.vtriage.core.RouteDef) {
    val pal = VT.p
    val c = Color(r.color)
    val mm = VT.motion
    val draw = remember { androidx.compose.animation.core.Animatable(if (mm.enabled) 0f else 1f) }
    val pop = remember { androidx.compose.animation.core.Animatable(if (mm.enabled) 0.4f else 1f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.coroutineScope {
            launch { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
            launch { delay(mm.ms(150).toLong()); draw.animateTo(1f, tween(mm.ms(520), easing = Ease.standard)) }
        }
    }
    val auto = VT.look.autoReturnSeconds
    if (auto > 0) LaunchedEffect(session.id) { delay(auto * 1000L); vm.home() }
    Box(Modifier.fillMaxSize().background(pal.ground.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.foundation.Canvas(Modifier.size(150.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
                drawCircle(c)
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f); lineTo(size.width * 0.44f, size.height * 0.68f); lineTo(size.width * 0.74f, size.height * 0.36f)
                }
                val pm = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
                val seg = androidx.compose.ui.graphics.Path()
                pm.getSegment(0f, pm.length * draw.value, seg, true)
                drawPath(seg, onColor(c), style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.width * 0.08f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            Spacer(Modifier.height(18.dp))
            Text(tr("تم الحفظ والتوجيه", "Saved and routed"), style = VT.type.display, color = pal.ink, modifier = Modifier.enter(2))
            Text(r.name.t() + (session.saved?.let { "  ·  " + iso("#${it.sequence}") } ?: ""), style = VT.type.title, color = readable(c, pal), modifier = Modifier.enter(3))
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.enter(4)) {
                Btn(ui(UiText.NEW_TRIAGE), vm::newTriage, icon = Glyphs.add, big = true)
                lab.vtriage.ui.kit.GhostBtn(tr("الرئيسية", "Home"), vm::home, icon = Glyphs.dashboard)
            }
        }
    }
}
