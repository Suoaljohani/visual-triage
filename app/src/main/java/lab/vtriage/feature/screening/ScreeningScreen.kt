package lab.vtriage.feature.screening

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lab.vtriage.domain.policy.Code
import lab.vtriage.domain.policy.DestinationStatus
import lab.vtriage.domain.policy.Evaluation
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.policy.PolicyPackage
import lab.vtriage.domain.policy.Question
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.domain.policy.Section
import lab.vtriage.domain.policy.UrgentStatus
import lab.vtriage.domain.screening.Mode
import lab.vtriage.domain.screening.Phase
import lab.vtriage.domain.screening.Stage
import lab.vtriage.ui.chrome.LocalChrome
import lab.vtriage.ui.chrome.LocalCompact
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.AnswerKey
import lab.vtriage.ui.kit.AnswerRole
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyShape
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import lab.vtriage.ui.kit.PendingDash
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithContent
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.hatch
import lab.vtriage.ui.kit.isRtl
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.route
import lab.vtriage.ui.kit.routeName
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.tweenOrSnap
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

@Composable
fun ScreeningScreen(
    vm: ScreeningVM,
    onExit: () -> Unit,
    onPpe: (List<String>) -> Unit,
    onInstructions: (RouteId) -> Unit,
    onOpenDemo: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val exit = { vm.abort(); onExit() }
    BackHandler { if (ui.savedId != null || !vm.back()) exit() }
    val code = when (val s = ui.stage) {
        is Stage.Ask -> vm.questions().firstOrNull { it.id == s.questionId }?.let { lab.vtriage.domain.screening.StageFlow.sceneOf(it) } ?: "S05"
        Stage.Review -> "S06"; Stage.Result -> "S07"
    }
    val title = when {
        ui.phase == Phase.BLOCKED -> tr("الفرز السريري مقفل", "Clinical screening locked")
        ui.mode == Mode.DEMO -> tr("فرز تجريبي", "Demo screening")
        else -> tr("الفرز البصري", "Visual screening")
    }
    Scene(if (ui.phase == Phase.BLOCKED) "S06·LOCK" else code, title, onBack = { if (ui.savedId != null || !vm.back()) exit() }) {
        when {
            ui.loading -> Unit // loading is real (policy parse) and sub-frame; no fake spinner
            ui.phase == Phase.BLOCKED -> BlockedScene(ui.blockedReason, onExit = exit, onOpenDemo = onOpenDemo)
            else -> ScreeningBody(vm, ui, onPpe, onInstructions, onDone = onExit)
        }
    }
}

@Composable
private fun ScreeningBody(vm: ScreeningVM, ui: ScreeningUi, onPpe: (List<String>) -> Unit, onInstructions: (RouteId) -> Unit, onDone: () -> Unit) {
    val pol = ui.policy ?: return
    val draft = ui.draft ?: return
    val eval = ui.eval ?: return
    val questions = vm.questions()
    val inset = bodyInset()
    val reduced = VT.reduced
    Column(Modifier.fillMaxSize().padding(horizontal = inset)) {
        Spacer(Modifier.height(6.dp))
        PassageRail(questions, draft.answers, ui.stage)
        // Critical status surfaces the moment an urgent rule is TRUE — no completion dependency.
        if (eval.urgent == UrgentStatus.ESCALATE && ui.stage !is Stage.Result) UrgentStrip(eval, pol.pkg)
        val sceneKey = when (val s = ui.stage) {
            is Stage.Ask -> questions.firstOrNull { it.id == s.questionId }?.section?.name ?: "SYMPTOM"
            Stage.Review -> "REVIEW"; Stage.Result -> "RESULT"
        }
        SharedTransitionLayout(Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = sceneKey,
                transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(Dur.FOCUS, easing = Curve.precision), initialAlpha = 0.55f) togetherWith ExitTransition.None
                },
                label = "scene",
            ) { key ->
                val inst = InstrumentScopes(this@SharedTransitionLayout, this, reduced)
                when (key) {
                    "REVIEW" -> ReviewScene(pol.pkg, questions, draft.answers, eval, onEdit = { vm.goTo(Stage.Ask(it)) }, onResult = { vm.goTo(Stage.Result) }, onBack = { vm.back() })
                    "RESULT" -> ResultScene(ui, eval, pol.pkg, inst, onConfirm = vm::confirm, onEdit = { vm.goTo(Stage.Review) }, onPpe = { onPpe(eval.precautions) }, onInstructions = onInstructions, onDone = onDone)
                    else -> {
                        val s = ui.stage as? Stage.Ask ?: return@AnimatedContent
                        val q = questions.firstOrNull { it.id == s.questionId } ?: return@AnimatedContent
                        AskScene(pol.pkg, q, questions, draft.answers, inst, onAnswer = { vm.answer(q.id, it) }, onBack = { vm.back() })
                    }
                }
            }
        }
    }
    if (ui.notice != null) LaunchedEffect(ui.notice) { vm.dismissNotice() }
}

/** Shared "instrument" identity between the subject well (S03–S05) and the destination gate (S07). */
class InstrumentScopes(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope, val reduced: Boolean) {
    @Composable
    fun Modifier.instrument(): Modifier = if (reduced) this else with(shared) {
        this@instrument.sharedBounds(rememberSharedContentState("instrument"), visibility,
            boundsTransform = { _, _ -> tween(Dur.SCENE, easing = Curve.glide) })
    }
}

@Composable
private fun UrgentStrip(eval: Evaluation, pkg: PolicyPackage) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val label = pkg.rules.urgent.filter { it.id in eval.urgentRuleIds }.joinToString(" · ") { it.label.pick(isAr) }
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(TightShape).background(p.routes.critical.copy(alpha = 0.14f)).border(1.5.dp, p.routes.critical, TightShape)
            .semantics { liveRegion = LiveRegionMode.Assertive }.passport("screening.urgent-strip").padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Glyph(Glyphs.critical, p.routes.critical, 22.dp)
        Column(Modifier.weight(1f)) {
            T(tr("تصعيد فوري مطلوب", "Immediate escalation required"), VT.type.bodyStrong, p.ink, maxLines = 1)
            T(label, VT.type.caption, p.inkMuted, maxLines = 1)
        }
        Key(tr("إرشاد الطوارئ", "Emergency guidance"), LocalChrome.current.openEmergency, tone = KeyTone.CRITICAL, icon = Glyphs.critical)
    }
}

// =====================================================================================  S03 / S04 / S05

@Composable
private fun AskScene(pkg: PolicyPackage, q: Question, questions: List<Question>, answers: Map<String, String>, inst: InstrumentScopes, onAnswer: (String) -> Unit, onBack: () -> Unit) {
    when (q.section) {
        Section.AGE -> AgeAxisScene(pkg, q, answers[q.id], inst, onAnswer)
        Section.EXPOSURE -> PromptScene(pkg, q, questions, answers, inst, onAnswer, onBack, branchMap = true)
        Section.RED_FLAG, Section.SYMPTOM -> PromptScene(pkg, q, questions, answers, inst, onAnswer, onBack, branchMap = false)
    }
}

@Composable
private fun QuestionPrompt(q: Question, code: String, accent: Color, modifier: Modifier = Modifier) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val reduced = VT.reduced
    val rtl = isRtl()
    AnimatedContent(
        q, modifier, contentKey = { it.id },
        transitionSpec = {
            if (reduced) EnterTransition.None togetherWith ExitTransition.None
            else (fadeIn(tween(Dur.QUESTION, easing = Curve.precision), initialAlpha = 0.6f) +
                slideInHorizontally(tween(Dur.QUESTION, easing = Curve.precision)) { (if (rtl) -1 else 1) * it / 60 }) togetherWith ExitTransition.None
        }, label = "prompt",
    ) { shown ->
        Column(Modifier.passport("ask.prompt")) {
            Micro(code, accent)
            Spacer(Modifier.height(4.dp))
            T(shown.text.pick(isAr), VT.type.prompt, p.ink, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
            shown.help?.let { Spacer(Modifier.height(6.dp)); T(it.pick(isAr), VT.type.caption, p.inkMuted) }
        }
    }
}

@Composable
private fun AnswerRow(q: Question, current: String?, onAnswer: (String) -> Unit, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().passport("ask.answers"), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) Key(tr("السابق", "Previous"), onBack, icon = Glyphs.back, tone = KeyTone.GHOST, height = 64.dp)
        // Stable logical order YES · NO · UNKNOWN regardless of policy listing order.
        listOf(Code.YES to AnswerRole.YES, Code.NO to AnswerRole.NO, Code.UNKNOWN to AnswerRole.UNKNOWN).filter { it.first in q.responses }.forEach { (code, role) ->
            AnswerKey(
                when (role) { AnswerRole.YES -> tr("نعم", "Yes"); AnswerRole.NO -> tr("لا", "No"); else -> tr("غير معروف", "Unknown") },
                role, current == code, { onAnswer(code) }, Modifier.weight(if (role == AnswerRole.UNKNOWN) 0.9f else 1f).passport("ask.answer.$code"),
            )
        }
    }
}

/** S05 (and S04 with branch map): dominant prompt, subject well at the logical start, stable answer row. */
@Composable
private fun PromptScene(pkg: PolicyPackage, q: Question, questions: List<Question>, answers: Map<String, String>, inst: InstrumentScopes, onAnswer: (String) -> Unit, onBack: () -> Unit, branchMap: Boolean) {
    val p = VT.p
    val compact = LocalCompact.current
    val accent = if (q.section == Section.RED_FLAG) p.routes.critical else p.brand
    val sectionName = when (q.section) { Section.EXPOSURE -> tr("التعرض", "EXPOSURE"); Section.RED_FLAG -> tr("علامة خطر", "RED FLAG"); else -> tr("الأعراض", "SYMPTOM") }
    val idx = questions.indexOfFirst { it.id == q.id } + 1
    Column(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 12.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 24.dp)) {
            val wellW = if (branchMap) 0.34f else 0.22f
            Box(Modifier.weight(wellW).fillMaxHeight()) {
                with(inst) {
                    if (branchMap) BranchMap(pkg, questions, answers, q, Modifier.fillMaxSize().instrument())
                    else SubjectWell(q, accent, Modifier.fillMaxSize().instrument())
                }
            }
            QuestionPrompt(q, "${if (branchMap) "S04" else "S05"} · $sectionName · ${q.id} · $idx/${questions.size}", accent,
                Modifier.weight(1f - wellW).fillMaxHeight().verticalScroll(rememberScrollState()))
        }
        Spacer(Modifier.height(10.dp))
        AnswerRow(q, answers[q.id], onAnswer, onBack.takeIf { idx > 1 })
    }
}

@Composable
private fun SubjectWell(q: Question, accent: Color, modifier: Modifier) {
    val p = VT.p
    val reduced = VT.reduced
    val s = remember(q.id) { Animatable(if (reduced) 1f else 0.92f) }
    LaunchedEffect(q.id) { s.animateTo(1f, tweenOrSnap(reduced, Dur.QUESTION, Curve.precision)) }
    Box(modifier.clip(TightShape).background(p.sunk).border(1.dp, p.rule, TightShape).passport("ask.subject-well"), contentAlignment = Alignment.Center) {
        Glyph(glyphFor(q.glyph), accent, 64.dp, Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value })
    }
}

fun glyphFor(key: String?) = when (key) {
    "age" -> Glyphs.age; "alert" -> Glyphs.critical; "route" -> Glyphs.route; "person" -> Glyphs.person; "wind" -> Glyphs.wind
    "node" -> Glyphs.node; "minor_trauma" -> Glyphs.minorTrauma; "shield" -> Glyphs.shield; "lung" -> Glyphs.respiratory
    else -> Glyphs.scan
}

/**
 * S04 BRANCH MAP — draws the REAL dependency edges of the exposure section (appliesWhen references),
 * not decorative connectors. Nodes: answered (mark), current (ring), not applicable (dashed).
 */
@Composable
private fun BranchMap(pkg: PolicyPackage, applicable: List<Question>, answers: Map<String, String>, current: Question, modifier: Modifier) {
    val p = VT.p
    val rtl = isRtl()
    val nodes = pkg.questions.filter { it.section == Section.EXPOSURE }
    val applicableIds = applicable.map { it.id }.toSet()
    val edges = nodes.flatMap { n -> n.appliesWhen?.let { PolicyEngine.refs(it) }.orEmpty().filter { r -> nodes.any { it.id == r } }.map { it to n.id } }
    val desc = tr("خريطة فروع التعرض: ${nodes.size} عقد", "Exposure branch map: ${nodes.size} nodes")
    Box(modifier.clip(TightShape).background(p.sunk).border(1.dp, p.rule, TightShape).padding(14.dp).passport("ask.branch-map").semantics { contentDescription = desc }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight; val w = maxWidth
            Canvas(Modifier.fillMaxSize()) {
                val step = size.height / (nodes.size + 0.5f)
                fun c(i: Int): Offset { val x = if (rtl) size.width - 28.dp.toPx() - i * 26.dp.toPx() else 28.dp.toPx() + i * 26.dp.toPx(); return Offset(x, step * (i + 0.75f)) }
                edges.forEach { (from, to) ->
                    val a = c(nodes.indexOfFirst { it.id == from }); val b = c(nodes.indexOfFirst { it.id == to })
                    val active = to in applicableIds
                    drawLine(if (active) p.brand else p.ruleStrong, a, Offset(a.x, b.y), 1.5.dp.toPx(),
                        pathEffect = if (active) null else androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                    drawLine(if (active) p.brand else p.ruleStrong, Offset(a.x, b.y), b, 1.5.dp.toPx(),
                        pathEffect = if (active) null else androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                }
                nodes.forEachIndexed { i, n ->
                    val o = c(i); val a = answers[n.id]
                    when {
                        n.id == current.id -> { drawCircle(p.ink, 9.dp.toPx(), o, style = Stroke(2.dp.toPx())); drawCircle(p.brand, 4.dp.toPx(), o) }
                        n.id !in applicableIds -> drawCircle(p.ruleStrong, 6.dp.toPx(), o, style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 3f))))
                        a == Code.YES -> drawCircle(p.brand, 6.dp.toPx(), o)
                        a == Code.NO -> drawLine(p.inkMuted, Offset(o.x - 6.dp.toPx(), o.y), Offset(o.x + 6.dp.toPx(), o.y), 2.5.dp.toPx())
                        a == Code.UNKNOWN -> drawCircle(p.warn, 6.dp.toPx(), o, style = Stroke(1.5.dp.toPx()))
                        else -> drawCircle(p.ruleStrong, 5.dp.toPx(), o, style = Stroke(1.5.dp.toPx()))
                    }
                }
            }
            val isAr = LocalLang.current == Lang.AR
            nodes.forEachIndexed { i, n ->
                val step = h / (nodes.size + 0.5f)
                val indent = 28.dp + 26.dp * i + 18.dp
                Column(Modifier.padding(top = step * (i + 0.75f) - 10.dp).padding(start = indent).widthIn(max = w - indent)) {
                    T(n.id + if (n.id !in applicableIds) " · " + tr("لا ينطبق", "n/a") else "", VT.type.label, if (n.id == current.id) p.ink else p.inkMuted, maxLines = 1)
                    n.appliesWhen?.let { T(tr("يظهر إذا: ", "shown if: ") + describe(it, isAr), VT.type.caption, p.inkFaint, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun describe(pr: lab.vtriage.domain.policy.Pred, isAr: Boolean): String = when (pr) {
    is lab.vtriage.domain.policy.Pred.AnswerIs -> "${pr.q} = " + pr.anyOf.joinToString("/") { answerWord(it, isAr) }
    else -> if (isAr) "شرط مركب" else "compound"
}

fun answerWord(code: String, isAr: Boolean) = when (code) {
    Code.YES -> if (isAr) "نعم" else "yes"; Code.NO -> if (isAr) "لا" else "no"; Code.UNKNOWN -> if (isAr) "غير معروف" else "unknown"
    PolicyEngine.NOT_APPLICABLE -> if (isAr) "لا ينطبق" else "n/a"; else -> code
}

/** S03 AGE AXIS — bands from policy laid on a horizontal axis; "unknown" detached and dashed (not on the axis). */
@Composable
private fun AgeAxisScene(pkg: PolicyPackage, q: Question, current: String?, inst: InstrumentScopes, onAnswer: (String) -> Unit) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val bands = pkg.ageBands.filter { it.id in q.responses }
    Column(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 12.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            with(inst) { SubjectWell(q, p.brand, Modifier.width(110.dp).fillMaxHeight().instrument()) }
            QuestionPrompt(q, "S03 · ${tr("العمر", "AGE")} · ${q.id}", p.brand, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(80.dp).passport("age.axis"), horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
            bands.forEachIndexed { i, b ->
                val sel = current == b.id
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable(role = Role.RadioButton) { onAnswer(b.id) }.semantics { selected = sel }
                        .passport("age.band.${b.id}"),
                ) {
                    Box(Modifier.fillMaxWidth().height(12.dp)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val y = size.height / 2
                            drawLine(if (sel) p.brand else p.ruleStrong, Offset(0f, y), Offset(size.width, y), if (sel) 6.dp.toPx() else 2.dp.toPx())
                            drawLine(p.ruleStrong, Offset(0f, 0f), Offset(0f, size.height), 1.5.dp.toPx())
                            if (i == bands.lastIndex) drawLine(p.ruleStrong, Offset(size.width, 0f), Offset(size.width, size.height), 1.5.dp.toPx())
                        }
                    }
                    Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        if (sel) { Glyph(Glyphs.check, p.brand, 22.dp); Spacer(Modifier.width(8.dp)) }
                        T(b.label.pick(isAr), VT.type.key, if (sel) p.ink else p.inkMuted, maxLines = 2, align = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.width(18.dp))
            AnswerKey(tr("غير معروف", "Unknown"), AnswerRole.UNKNOWN, current == Code.UNKNOWN, { onAnswer(Code.UNKNOWN) }, Modifier.widthIn(min = 150.dp).passport("age.unknown"), height = 64.dp)
        }
    }
}

// =====================================================================================  S06 REVIEW

@Composable
private fun ReviewScene(pkg: PolicyPackage, questions: List<Question>, answers: Map<String, String>, eval: Evaluation, onEdit: (String) -> Unit, onResult: () -> Unit, onBack: () -> Unit) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    Row(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        Column(Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Micro("S06 · ${tr("المؤشر والاكتمال", "SCORE & COMPLETENESS")}", p.brand)
            ScoreGauge(pkg, eval)
            CompletenessBar(eval)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Key(tr("السابق", "Previous"), onBack, icon = Glyphs.back, tone = KeyTone.GHOST)
                Key(tr("عرض النتيجة", "Show result"), onResult, Modifier.weight(1f).passport("review.show-result"), icon = Glyphs.forward, tone = KeyTone.PRIMARY, shape = ChamferShape(lab.vtriage.ui.theme.Geo.chamferSmall), height = 56.dp)
            }
        }
        val ledgerScroll = rememberScrollState()
        Column(Modifier.weight(0.58f).fillMaxHeight().scrollEdge(ledgerScroll, VT.p.ground, VT.p.ruleStrong).verticalScroll(ledgerScroll).passport("review.ledger")) {
            Micro(tr("الإجابات المسجلة · اضغط للتعديل", "RECORDED ANSWERS · TAP TO EDIT"), p.inkMuted)
            questions.forEach { q ->
                val a = answers[q.id]
                val value = when {
                    a == null -> tr("لم يُجب", "Not answered")
                    q.section == Section.AGE -> pkg.ageBands.firstOrNull { it.id == a }?.label?.pick(isAr) ?: answerWord(a, isAr)
                    else -> answerWord(a, isAr)
                }
                LedgerRow("${q.id} · " + q.text.pick(isAr), value, icon = if (a == Code.UNKNOWN) Glyphs.unknown else if (a == null) Glyphs.alert else Glyphs.check,
                    accent = if (a == Code.UNKNOWN || a == null) p.warn else p.inkMuted, onClick = { onEdit(q.id) }, modifier = Modifier.passport("review.row.${q.id}"))
            }
        }
    }
}

/** Linear precision gauge. Numeral is the real final value at t=0; fill traces 0→value in 220ms after, once. */
@Composable
private fun ScoreGauge(pkg: PolicyPackage, eval: Evaluation) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val scoring = pkg.rules.scoring
    if (scoring == null) { T(tr("لا تتضمن السياسة مؤشرًا رقميًا.", "Policy defines no numeric score."), VT.type.body, p.inkMuted); return }
    val max = scoring.items.filter { it.group == null }.sumOf { it.weight } + scoring.groups.sumOf { it.weight }
    val reduced = VT.reduced
    val fill = remember(eval.score) { Animatable(if (reduced || eval.score == null) 1f else 0f) }
    LaunchedEffect(eval.score) { if (eval.score != null) fill.animateTo(1f, tweenOrSnap(reduced, Dur.QUESTION, Curve.precision)) }
    val rtl = isRtl()
    Column(Modifier.passport("review.score-gauge")) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            T(eval.score?.toString() ?: "—", VT.type.numeral, if (eval.score == null) p.inkFaint else p.ink, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Column {
                T(scoring.label.pick(isAr), VT.type.label, p.ink, maxLines = 1)
                T(
                    if (eval.score == null) tr("غير مكتمل: ${eval.scoreIncompleteItems.size} بند دون إجابة معروفة", "Incomplete: ${eval.scoreIncompleteItems.size} item(s) without a known answer")
                    else scoring.threshold?.let { tr("الحد في السياسة: $it", "Policy threshold: $it") } ?: "",
                    VT.type.caption, if (eval.score == null) p.warn else p.inkMuted, maxLines = 2,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(28.dp).clipToBounds().then(if (eval.score == null) Modifier.hatch(p.warn.copy(alpha = 0.25f)) else Modifier)) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height / 2
                fun x(v: Float) = (v / max.coerceAtLeast(1)).let { f -> if (rtl) size.width * (1 - f) else size.width * f }
                drawLine(p.ruleStrong, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                for (t in 0..max) drawLine(p.rule, Offset(x(t.toFloat()), y - 4.dp.toPx()), Offset(x(t.toFloat()), y + 4.dp.toPx()), 1.dp.toPx())
                scoring.threshold?.let { th -> drawLine(p.ink, Offset(x(th.toFloat()), 2.dp.toPx()), Offset(x(th.toFloat()), size.height - 2.dp.toPx()), 2.dp.toPx()) }
                eval.score?.let { sc -> drawLine(p.brand, Offset(x(0f), y), Offset(x(sc * fill.value), y), 6.dp.toPx()) }
            }
        }
    }
}

@Composable
private fun CompletenessBar(eval: Evaluation) {
    val p = VT.p
    val c = eval.completeness
    val text = tr("مُجاب ${c.answered} · غير معروف ${c.unknown} · ناقص ${c.missing} من ${c.applicable}", "Answered ${c.answered} · unknown ${c.unknown} · missing ${c.missing} of ${c.applicable}")
    Column(Modifier.passport("review.completeness").semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth().height(12.dp).clip(TightShape)) {
            if (c.answered > 0) Box(Modifier.weight(c.answered.toFloat()).fillMaxHeight().background(p.brand))
            if (c.unknown > 0) Box(Modifier.weight(c.unknown.toFloat()).fillMaxHeight().clipToBounds().hatch(p.warn, 6f, 2f))
            if (c.missing > 0) Box(Modifier.weight(c.missing.toFloat()).fillMaxHeight().border(1.dp, p.ruleStrong))
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(if (c.complete) Glyphs.check else Glyphs.unknown, if (c.complete) p.ok else p.warn, 18.dp); Spacer(Modifier.width(6.dp))
            T((if (c.complete) tr("مكتمل · ", "Complete · ") else tr("غير مكتمل · ", "Incomplete · ")) + text, VT.type.caption, p.inkMuted)
        }
    }
}

// =====================================================================================  S07 RESULT

@Composable
private fun ResultScene(ui: ScreeningUi, eval: Evaluation, pkg: PolicyPackage, inst: InstrumentScopes, onConfirm: () -> Unit, onEdit: () -> Unit, onPpe: () -> Unit, onInstructions: (RouteId) -> Unit, onDone: () -> Unit) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val compact = LocalCompact.current
    Column(Modifier.fillMaxSize().padding(top = 8.dp, bottom = 10.dp)) {
        if (eval.urgent == UrgentStatus.ESCALATE) UrgentStrip(eval, pkg)
        val large = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
        if (large) {
            // Large text: one scrolling column, the gate (route name) first — nothing clips, order = priority.
            val sc = rememberScrollState()
            Column(Modifier.weight(1f).padding(top = 8.dp).scrollEdge(sc, VT.p.ground, VT.p.ruleStrong).verticalScroll(sc).passport("result.ledger")) {
                with(inst) { RouteGate(eval, pkg, ui.mode, Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).instrument(), large = true) }
                Spacer(Modifier.height(8.dp))
                ResultLedger(ui, eval, pkg)
                ResultActions(ui, eval, onConfirm, onEdit, onPpe, onInstructions, onDone, stacked = true)
            }
        } else {
        Row(Modifier.weight(1f).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp)) {
            with(inst) { RouteGate(eval, pkg, ui.mode, Modifier.weight(0.38f).fillMaxHeight().instrument()) }
            val ledgerScroll = rememberScrollState()
            Column(Modifier.weight(0.62f).fillMaxHeight().scrollEdge(ledgerScroll, VT.p.ground, VT.p.ruleStrong).verticalScroll(ledgerScroll).passport("result.ledger")) {
                ResultLedger(ui, eval, pkg)
            }
        }
        }
        if (!large) ResultActions(ui, eval, onConfirm, onEdit, onPpe, onInstructions, onDone)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ResultActions(ui: ScreeningUi, eval: Evaluation, onConfirm: () -> Unit, onEdit: () -> Unit, onPpe: () -> Unit, onInstructions: (RouteId) -> Unit, onDone: () -> Unit, stacked: Boolean = false) {
    val p = VT.p
    Spacer(Modifier.height(8.dp))
    // Large text: the action row wraps (FlowRow) instead of truncating labels.
    FlowRow(Modifier.fillMaxWidth().passport("result.actions"), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (ui.savedId == null) {
            Key(tr("تعديل الإجابات", "Edit answers"), onEdit, icon = Glyphs.edit, tone = KeyTone.GHOST)
            if (!stacked) Spacer(Modifier.weight(1f))
            if (eval.precautions.isNotEmpty()) Key(tr("الوقاية", "PPE"), onPpe, icon = Glyphs.ppe)
            eval.destination?.let { r -> Key(tr("تعليمات المراجع", "Patient instructions"), { onInstructions(r) }, icon = Glyphs.message) }
            Key(
                if (ui.mode == Mode.DEMO) tr("إنهاء وحفظ في سجل التدريب", "Finish · save to training log") else tr("تأكيد وحفظ الجلسة", "Confirm & save session"),
                onConfirm, Modifier.passport("result.confirm"), icon = Glyphs.check, tone = KeyTone.PRIMARY, enabled = !ui.saving,
                shape = ChamferShape(lab.vtriage.ui.theme.Geo.chamferSmall), height = 56.dp,
            )
        } else {
            Glyph(Glyphs.check, p.ok, 22.dp)
            T(if (ui.mode == Mode.DEMO) tr("حُفظ في سجل التدريب المنفصل", "Saved to the separate training log") else tr("حُفظت الجلسة · ", "Session saved · ") + ui.savedId.take(8),
                VT.type.bodyStrong, p.ink, (if (stacked) Modifier else Modifier.weight(1f)).semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 1)
            if (eval.precautions.isNotEmpty()) Key(tr("الوقاية", "PPE"), onPpe, icon = Glyphs.ppe)
            eval.destination?.let { r -> Key(tr("تعليمات المراجع", "Patient instructions"), { onInstructions(r) }, icon = Glyphs.message) }
            Key(tr("تم", "Done"), onDone, icon = Glyphs.forward, tone = KeyTone.PRIMARY)
        }
    }
}

@Composable
private fun ResultLedger(ui: ScreeningUi, eval: Evaluation, pkg: PolicyPackage) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val urgentText = when (eval.urgent) {
        UrgentStatus.ESCALATE -> tr("تصعيد فوري", "Escalate immediately")
        UrgentStatus.INDETERMINATE -> tr("غير محدد — إجابة غير معروفة؛ لا يُعدّ سلبيًا", "Indeterminate — unknown answer; not treated as negative")
        UrgentStatus.NONE_IDENTIFIED -> tr("لم تُحدَّد علامة خطر (ليس حكمًا بالسلامة)", "No red flag identified (not a safety verdict)")
    }
    LedgerRow(tr("الاستعجال", "Urgency"), urgentText, icon = Glyphs.critical, accent = if (eval.urgent == UrgentStatus.NONE_IDENTIFIED) p.inkMuted else p.routes.critical,
        valueColor = if (eval.urgent == UrgentStatus.ESCALATE) p.routes.critical else p.ink, modifier = Modifier.passport("result.urgency"))
    val prec = pkg.precautionDefs.filter { it.id in eval.precautions }.joinToString(" · ") { it.label.pick(isAr) }
    LedgerRow(tr("الاحتياطات", "Precautions"), prec.ifBlank { tr("لا توجد احتياطات مستخرجة من القواعد", "None derived by rules") },
        note = if (eval.precautionsIndeterminate) tr("بعض قواعد الاحتياطات غير محددة بسبب إجابات غير معروفة", "Some precaution rules indeterminate (unknown answers)") else null,
        icon = Glyphs.shield, modifier = Modifier.passport("result.precautions"))
    val c = eval.completeness
    LedgerRow(tr("الاكتمال", "Completeness"), if (c.complete) tr("مكتمل ${c.answered}/${c.applicable}", "Complete ${c.answered}/${c.applicable}") else tr("غير مكتمل — ناقص ${c.missing}، غير معروف ${c.unknown}", "Incomplete — missing ${c.missing}, unknown ${c.unknown}"),
        icon = if (c.complete) Glyphs.check else Glyphs.unknown, accent = if (c.complete) p.inkMuted else p.warn, modifier = Modifier.passport("result.completeness"))
    LedgerRow(tr("المؤشر", "Score"), eval.score?.let { s -> "$s" + (eval.threshold?.let { " / ${tr("الحد", "threshold")} $it" } ?: "") } ?: tr("غير محسوب (بيانات ناقصة)", "Not computed (incomplete data)"),
        icon = Glyphs.analytics, modifier = Modifier.passport("result.score"))
    val decisive = eval.trace.firstOrNull { it.kind == "destination" && it.outcome != lab.vtriage.domain.policy.Tri.FALSE }
    LedgerRow(tr("الدليل", "Evidence"), decisive?.let { "${it.ruleId}: ${it.inputs.joinToString(", ")} → ${triWord(it.outcome)}" } ?: tr("لا توجد قاعدة وجهة مطابقة", "No destination rule matched"),
        icon = Glyphs.node, modifier = Modifier.passport("result.evidence"))
    LedgerRow(tr("السياسة", "Policy"), "${eval.policyId} · v${pkg.version} · ${eval.policyHash.take(12)}",
        note = if (ui.mode == Mode.DEMO) tr("سياسة خيالية للعرض — لا تُستخدم مع المرضى", "Fictional demo policy — never for patients") else null,
        icon = Glyphs.reference, modifier = Modifier.passport("result.policy"))
}

@Composable
private fun triWord(t: lab.vtriage.domain.policy.Tri) = when (t) {
    lab.vtriage.domain.policy.Tri.TRUE -> tr("مطابِقة", "matched")
    lab.vtriage.domain.policy.Tri.FALSE -> tr("غير مطابِقة", "not matched")
    lab.vtriage.domain.policy.Tri.UNKNOWN -> tr("غير محددة", "indeterminate")
}

/**
 * ROUTE GATE — wayfinding sign for the single resolved destination. Content (name, glyph, status) is
 * present at t=0. Decorative layer per route passport: band draws along the logical start edge and the glyph
 * performs ONE route-specific transform (no loops). Critical: no decorative motion at all.
 * No destination → dashed "pending" gate with the policy's incomplete guidance (no default route).
 */
@Composable
private fun RouteGate(eval: Evaluation, pkg: PolicyPackage, mode: Mode, modifier: Modifier, large: Boolean = false) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val r = eval.destination
    val reduced = VT.reduced
    val band = remember(r) { Animatable(if (reduced || r == null || r == RouteId.CRITICAL) 1f else 0f) }
    val glyphT = remember(r) { Animatable(if (reduced || r == null || r == RouteId.CRITICAL) 1f else 0f) }
    LaunchedEffect(r) {
        if (r != null && r != RouteId.CRITICAL && !reduced) {
            val d = routeDuration(r)
            kotlinx.coroutines.coroutineScope {
                launch { band.animateTo(1f, tween(d, easing = Curve.precision)) }
                launch { glyphT.animateTo(1f, tween(d, easing = Curve.snap)) }
            }
        }
    }
    if (r == null) {
        val why = when (eval.destinationStatus) {
            DestinationStatus.INDETERMINATE -> tr("غير محدد", "Indeterminate")
            DestinationStatus.NO_RULE_MATCHED -> tr("لا توجد قاعدة مطابقة", "No rule matched")
            DestinationStatus.DETERMINED -> ""
        }
        // Unknown is not a route: dashed (pending) boundary in warn — no route colour, no hatch (hatch = demo only).
        val shape = ChamferShape()
        Box(modifier.clip(shape).background(p.warn.copy(alpha = if (p.isDark) 0.06f else 0.05f)).drawWithContent {
            drawContent()
            drawOutline(shape.createOutline(size, layoutDirection, this), p.warn, style = Stroke(1.5.dp.toPx(), pathEffect = PendingDash))
        }.passport("result.gate.none")) {
            Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Micro("S07 · ${tr("لا وجهة", "NO DESTINATION")}", p.warn)
                GateGlyphSlot(Modifier.weight(1f)) { size -> Glyph(Glyphs.unknown, p.warn, size) }  // decor here: status is in the title
                T(why, VT.type.title, p.ink, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                T(pkg.rules.incompleteGuidance.pick(isAr), VT.type.caption, p.inkMuted, maxLines = 4)
            }
        }
        return
    }
    val c = p.route(r)
    val rtlGate = isRtl()
    Plate(modifier.passport("result.gate.${r.key}"), ChamferShape(), p.raised, c.copy(alpha = 0.55f)) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(10.dp).fillMaxHeight()) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(band.value).background(c))
            }
            if (large) {
                // Large text: drop the glyph (decor), scale the name to the title step and let the plate scroll — the name never clips.
                Column(Modifier.padding(start = 16.dp, end = 18.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Micro("S07" + if (mode == Mode.DEMO) " · DEMO" else "", c)
                    T(routeName(r), VT.type.title, p.ink, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                    T(tr("تسمية مسار محلية مقترحة — ليست درجة خطورة", "Proposed local stream label — not a severity scale"), VT.type.caption, p.inkMuted)
                }
            } else
            Column(Modifier.padding(start = 16.dp, end = 18.dp, top = 16.dp, bottom = 14.dp).fillMaxHeight()) {
                Micro("S07 · ${tr("الوجهة", "DESTINATION")}" + if (mode == Mode.DEMO) " · DEMO" else "", c)
                // The name never yields; the glyph slot absorbs short heights (and disappears below 28dp).
                // The glyph is part of the route identity (lung for respiratory) and never disappears:
                // large slot when the plate is tall, otherwise inline at the name's start.
                var inline by remember { mutableStateOf(false) }
                val glyphMod = Modifier.graphicsLayer { routeTransform(r, glyphT.value, this, rtlGate) }
                GateGlyphSlot(Modifier.weight(1f), onTooSmall = { inline = it }) { size ->
                    Glyph(lab.vtriage.ui.icons.Glyphs.route(r), c, size, glyphMod, description = routeName(r))
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (inline) Glyph(lab.vtriage.ui.icons.Glyphs.route(r), c, 40.dp, glyphMod, description = routeName(r))
                        T(routeName(r), if (inline) VT.type.prompt else VT.type.display, p.ink, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, maxLines = 2)
                    }
                    T(tr("تسمية مسار محلية مقترحة — ليست درجة خطورة", "Proposed local stream label — not a severity scale"), VT.type.caption, p.inkMuted, maxLines = 3)
                }
            }
        }
    }
}

@Composable
private fun GateGlyphSlot(modifier: Modifier, onTooSmall: (Boolean) -> Unit = {}, content: @Composable (androidx.compose.ui.unit.Dp) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        val size = minOf(maxHeight - 8.dp, if (maxHeight > 320.dp) 120.dp else 76.dp)
        val small = size < 48.dp
        LaunchedEffect(small) { onTooSmall(small) }
        if (!small) content(size)
    }
}

fun routeDuration(r: RouteId) = when (r) {
    RouteId.GENERAL -> 320; RouteId.RESPIRATORY -> 420; RouteId.ISOLATION -> 380
    RouteId.FAST_TRACK -> 260; RouteId.CRITICAL -> 0; RouteId.MINOR_TRAUMA -> 340
}

/** One-shot, route-specific glyph transform (t: 0→1). All end at identity. */
fun routeTransform(r: RouteId, t: Float, g: androidx.compose.ui.graphics.GraphicsLayerScope, rtl: Boolean) {
    val u = 1f - t
    when (r) {
        RouteId.GENERAL -> g.translationY = u * 10f                                  // axial extension
        RouteId.RESPIRATORY -> { g.scaleX = 0.9f + 0.1f * t; g.scaleY = 0.97f + 0.03f * t } // bilateral expansion (once)
        RouteId.ISOLATION -> { g.scaleX = 1.08f - 0.08f * t; g.scaleY = 1.08f - 0.08f * t } // boundary closes in
        RouteId.FAST_TRACK -> g.translationX = -u * 14f * (if (rtl) -1 else 1)
        RouteId.MINOR_TRAUMA -> g.rotationZ = u * -10f                               // bandage settles
        RouteId.CRITICAL -> Unit
    }
}

// =====================================================================================  BLOCKED (clinical lock)

@Composable
private fun BlockedScene(reason: String?, onExit: () -> Unit, onOpenDemo: () -> Unit) {
    val p = VT.p
    val inset = bodyInset()
    Row(Modifier.fillMaxSize().padding(inset), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Box(Modifier.weight(0.3f).fillMaxHeight().clip(TightShape).border(1.dp, p.warn.copy(alpha = 0.6f), TightShape).clipToBounds().hatch(p.warn.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
            Glyph(Glyphs.lock, p.warn, 72.dp)
        }
        Column(Modifier.weight(0.7f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("blocked.body"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Micro("S06 · ${tr("قفل السلامة", "SAFETY LOCK")} · ${reason ?: ""}", p.warn)
            T(tr("لن يُصدر هذا الجهاز أي مسار أو مؤشر أو احتياطات.", "This device will not issue any route, score or precautions."), VT.type.title, p.ink, Modifier.semantics { heading() })
            T(tr("لا توجد سياسة سريرية معتمدة وموقّعة ومُتحقّق منها مثبتة على هذا الجهاز. اتبع إجراء الفرز المعتمد حاليًا في المستشفى.",
                "No approved, signed and validated clinical policy is installed on this device. Follow the hospital's current approved triage process."), VT.type.body, p.inkMuted)
            T(tr("للتصعيد الطارئ استخدم زر «تصعيد فوري» في الأعلى — متاح دائمًا.", "For emergencies use “Escalate now” at the top — always available."), VT.type.bodyStrong, p.ink)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Key(tr("العودة للرئيسية", "Back to home"), onExit, icon = Glyphs.back)
                Key(tr("فتح العرض التجريبي (بيانات خيالية)", "Open demo (fictional data)"), onOpenDemo, icon = Glyphs.training, tone = KeyTone.TRAINING)
            }
        }
    }
}
