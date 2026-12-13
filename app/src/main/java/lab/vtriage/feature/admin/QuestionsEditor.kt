package lab.vtriage.feature.admin

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import lab.vtriage.core.Kind
import lab.vtriage.core.LText
import lab.vtriage.core.OptionDef
import lab.vtriage.core.Protocol
import lab.vtriage.core.QuestionDef
import lab.vtriage.core.Tone
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Btn
import lab.vtriage.ui.kit.Empty
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.IconBtn
import lab.vtriage.ui.kit.Pill
import lab.vtriage.ui.kit.SectionTitle
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.Switch
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/** Questions in flow order: depth-first from the starting questions, then any unreachable ones. */
fun treeOrder(p: Protocol): List<Pair<QuestionDef, Int>> {
    val out = mutableListOf<Pair<QuestionDef, Int>>()
    val seen = HashSet<String>()
    fun walk(id: String, depth: Int) {
        if (!seen.add(id)) return
        val q = p.question(id) ?: return
        out += q to depth
        q.options.flatMap { it.next }.distinct().forEach { walk(it, depth + 1) }
    }
    p.entry.forEach { walk(it, 0) }
    p.questions.filter { it.id !in seen }.forEach { out += it to -1 }
    return out
}

@Composable
fun QuestionsEditor(avm: AdminVM) {
    val d by avm.draft.collectAsStateWithLifecycle()
    val selId by avm.selectedQuestion.collectAsStateWithLifecycle()
    val p = d ?: return
    val order = remember(p) { treeOrder(p) }
    val sel = p.question(selId) ?: order.firstOrNull()?.first
    TwoPane(
        list = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(6.dp)) {
                Text(tr("شجرة الأسئلة", "Question tree"), style = VT.type.heading, color = VT.p.ink, modifier = Modifier.weight(1f))
                IconBtn(Glyphs.add, tr("سؤال جديد", "New question"), { avm.addQuestion() }, tint = VT.p.onPrimary, bg = VT.p.primary)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(order, key = { _, it -> it.first.id }) { i, (q, depth) ->
                    val s = q.id == sel?.id
                    Tap({ avm.selectedQuestion.value = q.id }, Modifier.fillMaxWidth().animateItem().enter(i, step = 20), color = if (s) VT.p.primarySoft else Color.Transparent,
                        border = if (s) BorderStroke(1.dp, VT.p.primary) else null, scaleTo = 0.98f) {
                        Row(Modifier.fillMaxWidth().padding(start = (10 + 18 * depth.coerceAtLeast(0)).dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (depth > 0) { Box(Modifier.width(10.dp).height(2.dp).background(VT.p.ruleStrong)); Spacer(Modifier.width(6.dp)) }
                            Icon(Glyphs.of(q.icon), null, tint = if (depth < 0) VT.p.warn else VT.p.primary, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(q.text.of(VT.ar), style = VT.type.label, color = VT.p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    (if (q.id in p.entry) tr("بداية · ", "Start · ") else if (depth < 0) tr("غير مرتبط · ", "Unlinked · ") else "") +
                                        tr("${q.options.size} خيارات", "${q.options.size} options") + if (q.kind == Kind.MULTI) tr(" · متعدد", " · multi") else "",
                                    style = VT.type.micro, color = VT.p.inkMuted,
                                )
                            }
                        }
                    }
                }
            }
        },
        editor = { if (sel == null) Empty(tr("أضف سؤالًا للبدء", "Add a question to start"), Glyphs.tree) else QuestionForm(avm, p, sel) },
    )
}

@Composable
private fun QuestionForm(avm: AdminVM, p: Protocol, q: QuestionDef) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(tr("السؤال", "Question")) {
            GhostBtn(tr("نسخ", "Duplicate"), { avm.duplicateQuestion(q.id) }, icon = Glyphs.copy)
            Spacer(Modifier.width(8.dp))
            GhostBtn(tr("حذف", "Delete"), { confirmDelete = true }, icon = Glyphs.delete, color = VT.p.danger)
        }
        LTextEdit(tr("نص السؤال", "Question text"), q.text, { v -> avm.updateQuestion(q.id) { it.copy(text = v) } }, singleLine = false)
        LTextEdit(tr("توضيح (اختياري)", "Hint (optional)"), q.hint, { v -> avm.updateQuestion(q.id) { it.copy(hint = v) } })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            LTextEdit(tr("اسم مختصر", "Short tag"), q.tag, { v -> avm.updateQuestion(q.id) { it.copy(tag = v) } }, Modifier.weight(2f))
            IconPick(tr("الأيقونة", "Icon"), q.icon, { v -> avm.updateQuestion(q.id) { it.copy(icon = v) } }, Modifier.weight(1f))
        }
        Segmented(listOf(Kind.SINGLE to tr("إجابة واحدة", "Single answer"), Kind.MULTI to tr("اختيار متعدد", "Multi-select")), q.kind, { k -> avm.updateQuestion(q.id) { it.copy(kind = k) } }, Modifier.fillMaxWidth())
        Switch(q.id in p.entry, { on -> avm.edit { it.copy(entry = if (on) it.entry + q.id else it.entry - q.id) } },
            tr("سؤال بداية", "Starting question"), sub = tr("يُسأل في بداية كل فرز (بالترتيب)", "Asked at the start of every triage (in order)"), icon = Glyphs.play)

        SectionTitle(tr("الخيارات — كل خيار يحدد المسار والأسئلة التالية", "Options — each sets a route and the follow-up questions")) {
            Btn(tr("خيار", "Option"), {
                avm.updateQuestion(q.id) { it.copy(options = it.options + OptionDef(avm.newId("opt", it.options.map { o -> o.id }), LText("خيار جديد", "New option"))) }
            }, icon = Glyphs.add)
        }
        q.options.forEachIndexed { i, o -> OptionCard(avm, p, q, o, i) }
        Spacer(Modifier.height(40.dp))
    }
    if (confirmDelete) Confirm(tr("حذف السؤال؟", "Delete question?"), tr("ستُزال كل الروابط إليه من الخيارات الأخرى.", "All links to it from other options will be removed."), tr("حذف", "Delete"), true, { confirmDelete = false }) {
        confirmDelete = false; avm.deleteQuestion(q.id)
    }
}

@Composable
private fun OptionCard(avm: AdminVM, p: Protocol, q: QuestionDef, o: OptionDef, index: Int) {
    val pal = VT.p
    var open by rememberSaveable(q.id, o.id) { mutableStateOf(false) }
    fun upd(f: (OptionDef) -> OptionDef) = avm.updateQuestion(q.id) { it.copy(options = it.options.map { x -> if (x.id == o.id) f(x) else x }) }
    fun move(d: Int) = avm.updateQuestion(q.id) { qq ->
        val l = qq.options.toMutableList(); val j = (index + d).coerceIn(0, l.lastIndex); l.add(j, l.removeAt(index)); qq.copy(options = l)
    }
    val route = p.route(o.route)
    val ar = VT.ar
    val noRoute = tr("لا يحدد مسارًا", "No route")
    Column(Modifier.fillMaxWidth().clip(VT.shapeSm).background(pal.sunk.copy(alpha = 0.45f)).padding(12.dp).animateContentSize()) {
        Tap({ open = !open }, Modifier.fillMaxWidth(), scaleTo = 0.99f) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyphs.of(o.icon), null, tint = route?.let { Color(it.color) } ?: pal.ink, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(o.label.of(VT.ar), style = VT.type.bodyStrong, color = pal.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        if (route != null) Pill("→ " + route.short.of(VT.ar), Color(route.color))
                        o.next.forEach { n -> p.question(n)?.let { Pill("↳ " + (it.tag.takeUnless { t -> t.isBlank } ?: it.text).of(VT.ar).take(22), pal.primary) } }
                        if (o.exclusive) Pill(tr("حصري", "exclusive"), pal.inkMuted)
                    }
                }
                IconBtn(Glyphs.up, tr("أعلى", "Up"), { move(-1) }, enabled = index > 0)
                Spacer(Modifier.width(6.dp))
                IconBtn(Glyphs.down, tr("أسفل", "Down"), { move(1) }, enabled = index < q.options.lastIndex)
                Spacer(Modifier.width(6.dp))
                Icon(Glyphs.expand, null, tint = pal.inkMuted, modifier = Modifier.size(26.dp))
            }
        }
        if (open) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LTextEdit(tr("نص الخيار", "Option text"), o.label, { v -> upd { it.copy(label = v) } })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconPick(tr("الأيقونة", "Icon"), o.icon, { v -> upd { it.copy(icon = v) } }, Modifier.weight(1f))
                Column(Modifier.weight(2f)) {
                    Text(tr("نوع الإجابة (اللون)", "Answer tone (colour)"), style = VT.type.micro, color = pal.inkMuted)
                    Spacer(Modifier.height(4.dp))
                    Segmented(listOf(Tone.NEUTRAL to tr("عادي", "Neutral"), Tone.YES to tr("آمن", "Safe"), Tone.NO to tr("لا", "No"), Tone.UNKNOWN to tr("غير معروف", "Unknown"), Tone.DANGER to tr("خطر", "Danger")),
                        o.tone, { v -> upd { it.copy(tone = v) } }, Modifier.fillMaxWidth())
                }
            }
            Text(tr("يوجّه إلى المسار", "Points to route"), style = VT.type.micro, color = pal.inkMuted)
            ChipSelect(listOf<String?>(null) + p.routes.map { it.id }, setOf(o.route), { id -> p.route(id)?.name?.of(ar) ?: noRoute },
                { id -> p.route(id)?.let { Color(it.color) } ?: pal.inkMuted }, { id -> upd { it.copy(route = id) } })
            Text(tr("الأسئلة التالية بعد هذه الإجابة (بالترتيب)", "Follow-up questions after this answer (in order)"), style = VT.type.micro, color = pal.inkMuted)
            ChipSelect(p.questions.filter { it.id != q.id }.map { it.id }, o.next.toSet(), { id -> p.question(id)?.let { (it.tag.takeUnless { t -> t.isBlank } ?: it.text).of(ar).take(30) } ?: id },
                { pal.primary }, { id -> upd { it.copy(next = if (id in it.next) it.next - id else it.next + id) } })
            GhostBtn(tr("إنشاء سؤال متابعة جديد لهذه الإجابة", "Create a new follow-up for this answer"), { avm.addQuestion(q.id to o.id) }, icon = Glyphs.add)
            Text(tr("احتياطات تُضاف عند هذه الإجابة", "Precautions added by this answer"), style = VT.type.micro, color = pal.inkMuted)
            ChipSelect(p.precautions.map { it.id }, o.precautions.toSet(), { id -> p.precaution(id)?.name?.of(ar) ?: id }, { id -> p.precaution(id)?.let { Color(it.color) } ?: pal.inkMuted },
                { id -> upd { it.copy(precautions = if (id in it.precautions) it.precautions - id else it.precautions + id) } })
            LTextEdit(tr("ملاحظة تظهر في النتيجة (اختياري)", "Note shown in the result (optional)"), o.flag, { v -> upd { it.copy(flag = v) } })
            if (q.kind == Kind.MULTI) Switch(o.exclusive, { v -> upd { it.copy(exclusive = v) } }, tr("خيار حصري", "Exclusive option"), sub = tr("مثل \"لا شيء مما سبق\": يلغي بقية الاختيارات", "Like \"none of these\": clears other ticks"))
            Row { Spacer(Modifier.weight(1f)); GhostBtn(tr("حذف الخيار", "Delete option"), { avm.updateQuestion(q.id) { it.copy(options = it.options.filter { x -> x.id != o.id }) } }, icon = Glyphs.delete, color = pal.danger) }
        }
    }
}
