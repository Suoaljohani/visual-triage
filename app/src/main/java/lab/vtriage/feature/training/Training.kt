package lab.vtriage.feature.training

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import lab.vtriage.AppContainer
import lab.vtriage.data.LoadedPolicy
import lab.vtriage.data.TrainingSessionEntity
import lab.vtriage.domain.policy.Code
import lab.vtriage.domain.policy.Evaluation
import lab.vtriage.domain.policy.LText
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.domain.policy.UrgentStatus
import lab.vtriage.feature.records.destinationWord
import lab.vtriage.feature.screening.answerWord
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.EmptyState
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyShape
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.StatusChip
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.route
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/**
 * Fictional training scenarios. Each is a set of OBSERVED fictional markers (the "truth" answers);
 * the expected outcome is NOT hand-written — it is computed by the demo policy engine at runtime,
 * so the module can never teach a rule that the engine does not implement. Nothing here is clinical.
 */
data class Scenario(val id: String, val title: LText, val vignette: List<LText>, val truth: Map<String, String>, val teaches: LText)

object Scenarios {
    private fun l(ar: String, en: String) = LText(ar, en)
    val all = listOf(
        Scenario("TR-01", l("البطاقة الزرقاء", "Blue card"), listOf(
            l("بطاقة تدريب لشخص بالغ (نطاق تجريبي).", "Training card for an adult (demo band)."),
            l("لا تظهر علامة «دلتا الحمراء».", "No 'Red Delta' marker is shown."),
            l("زارت الحالة منطقة «سيغما» ولم تخالط حالة موسومة.", "The case visited the 'Sigma' zone; no contact with a tagged case."),
            l("علامتا «أوميغا» و«زيتا» ظاهرتان؛ «كابا» و«لامدا» و«ثيتا» غير ظاهرة.", "'Omega' and 'Zeta' are visible; 'Kappa', 'Lambda' and 'Theta' are not."),
        ), mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "yes", "E2" to "no", "S1" to "yes", "S2" to "no", "S4" to "yes", "S3" to "no", "C1" to "no"),
            l("الدرجة المجمّعة تُحسب مرة واحدة للمجموعة.", "Grouped items count once per group.")),
        Scenario("TR-02", l("العلامة الحمراء", "Red marker"), listOf(
            l("بطاقة لشخص بالغ تحمل علامة «دلتا الحمراء».", "An adult card carrying the 'Red Delta' marker."),
            l("لا توجد علامات أخرى.", "No other markers."),
        ), mapOf("A1" to "demo_adult", "R1" to "yes", "E1" to "no", "S1" to "no", "S2" to "no", "S4" to "no", "S3" to "no", "C1" to "no"),
            l("التصعيد الفوري لا ينتظر بقية الأسئلة أو النتيجة.", "Escalation never waits for the remaining questions or the result.")),
        Scenario("TR-03", l("المخالطة", "Contact"), listOf(
            l("بطاقة لطفل (نطاق تجريبي).", "A child card (demo band)."),
            l("زار منطقة «سيغما» وخالط حالة موسومة «سيغما».", "Visited the 'Sigma' zone and was in contact with a 'Sigma'-tagged case."),
            l("لا علامات أعراض تدريبية.", "No training symptom markers."),
        ), mapOf("A1" to "demo_child", "R1" to "no", "E1" to "yes", "E2" to "yes", "S1" to "no", "S2" to "no", "S4" to "no", "S3" to "no"),
            l("السؤال المتفرّع لا يظهر إلا عند تحقق شرطه.", "A branch question appears only when its condition holds.")),
        Scenario("TR-04", l("علامة كابا", "Kappa only"), listOf(
            l("بطاقة لشخص بالغ؛ علامة «كابا» فقط ظاهرة.", "Adult card; only the 'Kappa' marker is visible."),
        ), mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "no", "S1" to "no", "S2" to "yes", "S4" to "no", "S3" to "no", "C1" to "no"),
            l("ترتيب قواعد الوجهة مهم: أول قاعدة صحيحة تُطبَّق.", "Destination rules are ordered: the first true rule applies.")),
        Scenario("TR-05", l("لامدا", "Lambda"), listOf(
            l("بطاقة لشخص بالغ؛ علامة «لامدا» ظاهرة.", "Adult card; the 'Lambda' marker is visible."),
        ), mapOf("A1" to "demo_adult", "R1" to "no", "E1" to "no", "S1" to "no", "S2" to "no", "S4" to "no", "S3" to "yes", "C1" to "no"),
            l("الوجهة مستقلة عن الاستعجال والاحتياطات.", "Destination is independent of urgency and precautions.")),
        Scenario("TR-06", l("بطاقة محجوبة", "Obscured card"), listOf(
            l("بطاقة لشخص بالغ؛ موضع علامة «دلتا الحمراء» محجوب ولا يمكن رؤيته.", "Adult card; the 'Red Delta' area is covered and cannot be seen."),
            l("لا علامات أخرى ظاهرة.", "No other markers are visible."),
        ), mapOf("A1" to "demo_adult", "R1" to "unknown", "E1" to "no", "S1" to "no", "S2" to "no", "S4" to "no", "S3" to "no", "C1" to "no"),
            l("«غير معروف» ليس «لا»: النتيجة غير محددة ولا وجهة افتراضية.", "Unknown is not 'no': the outcome is indeterminate with no default destination.")),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id }
}

@Composable
private fun demoPolicy(c: AppContainer) = produceState<LoadedPolicy?>(null) { value = c.policies.demo() }

// =====================================================================================  S17 TRAINING HOME

@Composable
fun TrainingScreen(c: AppContainer, onBack: () -> Unit, onScenario: (String) -> Unit) {
    val runs by c.training.training().observeScenarioRuns().collectAsState(initial = emptyList())
    Scene("S17", tr("التدريب", "Training"), onBack) {
        val p = VT.p
        val isAr = LocalLang.current == Lang.AR
        val inset = bodyInset()
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            val sc = rememberScrollState()
            Column(Modifier.weight(0.62f).fillMaxHeight().scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("training.scenarios")) {
                StatusChip(tr("حالات خيالية · متغيرات تدريبية · مخزن منفصل", "Fictional cases · training variables · separate store"), p.training, Glyphs.training)
                Spacer(Modifier.height(8.dp))
                Scenarios.all.forEach { s ->
                    val best = runs.filter { it.scenarioId == s.id }.maxByOrNull { it.rubricPoints ?: 0 }
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button) { onScenario(s.id) }.passport("training.scenario.${s.id}").padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Micro(s.id, p.training)
                        Column(Modifier.weight(1f)) {
                            T(s.title.pick(isAr), VT.type.heading, p.ink)
                            T(s.teaches.pick(isAr), VT.type.caption, p.inkMuted, maxLines = 2)
                        }
                        best?.let { T("${it.rubricPoints}/${it.rubricMax}", VT.type.label, p.inkMuted) }
                        Glyph(Glyphs.forward, p.inkFaint, 18.dp)
                    }
                    Rule()
                }
            }
            Column(Modifier.weight(0.38f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                Plate(Modifier.fillMaxWidth(), TightShape, p.plane, p.training) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        T(tr("كيف يعمل التدريب", "How training works"), VT.type.title, p.ink)
                        T(tr("اقرأ بطاقة الحالة الخيالية ثم أجب عن أسئلة السياسة التجريبية. تُقارن إجاباتك بما تُظهره البطاقة، ويحسب محرّك السياسة نفسه النتيجة المتوقعة.",
                            "Read the fictional case card, then answer the demo-policy questions. Your answers are compared with what the card shows; the same policy engine computes the expected outcome."), VT.type.body, p.inkMuted)
                        T(tr("سلّم التقييم تدريبي اصطناعي — ليس تقييمًا للكفاءة السريرية.", "The rubric is synthetic and for practice only — not a clinical competency assessment."), VT.type.caption, p.warn)
                    }
                }
                Spacer(Modifier.height(10.dp))
                T(tr("محاولات محفوظة: ${runs.size}", "Saved attempts: ${runs.size}"), VT.type.caption, p.inkMuted)
            }
        }
    }
}

// =====================================================================================  S18 SCENARIO RUN

/** S18 — the case card (start) and the policy's applicable questions (end), answered in place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenarioScreen(c: AppContainer, id: String, onBack: () -> Unit, onDone: (String) -> Unit) {
    val lp by demoPolicy(c)
    val s = remember(id) { Scenarios.byId(id) }
    val answers = remember { mutableStateMapOf<String, String>() }
    val started = rememberSaveable { System.currentTimeMillis() }
    val startedElapsed = rememberSaveable { SystemClock.elapsedRealtime() }
    val scope = rememberCoroutineScope()
    Scene("S18", tr("سيناريو تدريبي", "Training scenario"), onBack) {
        val pol = lp ?: return@Scene
        val p = VT.p
        val isAr = LocalLang.current == Lang.AR
        val inset = bodyInset()
        if (s == null) { EmptyState(tr("السيناريو غير موجود", "Scenario not found"), id, Glyphs.alert, Modifier.padding(inset)); return@Scene }
        val engine = remember(pol) { PolicyEngine(pol.pkg, pol.entity.hash) }
        val qs = engine.applicableQuestions(answers)
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Plate(Modifier.weight(0.4f).fillMaxHeight().passport("scenario.card"), ChamferShape(), p.plane, p.training) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Micro("${s.id} · ${tr("بطاقة حالة خيالية", "FICTIONAL CASE CARD")}", p.training)
                    T(s.title.pick(isAr), VT.type.title, p.ink)
                    s.vignette.forEach { line -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { T("•", VT.type.body, p.training); T(line.pick(isAr), VT.type.body, p.ink) } }
                }
            }
            Column(Modifier.weight(0.6f).fillMaxHeight()) {
                val sc = rememberScrollState()
                Column(Modifier.weight(1f).scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("scenario.questions")) {
                    qs.forEach { q ->
                        Column(Modifier.padding(vertical = 8.dp)) {
                            T("${q.id} · ${q.text.pick(isAr)}", VT.type.bodyStrong, p.ink)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                q.responses.forEach { code ->
                                    val on = answers[q.id] == code
                                    val label = pol.pkg.ageBands.firstOrNull { it.id == code }?.label?.pick(isAr) ?: answerWord(code, isAr)
                                    Box(Modifier.heightIn(min = Geo.touch).clip(KeyShape).background(if (on) p.brandSoft else p.raised)
                                        .border(if (on) 2.dp else 1.dp, if (on) p.brand else p.rule, KeyShape)
                                        .clickable(role = Role.RadioButton) { answers[q.id] = code }.semantics { selected = on }
                                        .padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (on) Glyph(Glyphs.check, p.brand, 16.dp)
                                            T(label, VT.type.label, p.ink)
                                        }
                                    }
                                }
                            }
                        }
                        Rule()
                    }
                }
                Spacer(Modifier.height(8.dp))
                val done = qs.all { answers[it.id] != null }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(tr("مُجاب ${qs.count { answers[it.id] != null }} من ${qs.size}", "Answered ${qs.count { answers[it.id] != null }} of ${qs.size}"), VT.type.caption, p.inkMuted, Modifier.weight(1f))
                    Key(tr("إنهاء ومراجعة", "Finish & debrief"), {
                        scope.launch {
                            val run = scoreRun(engine, s, answers.toMap())
                            val rid = UUID.randomUUID().toString()
                            val now = System.currentTimeMillis()
                            c.training.training().insert(TrainingSessionEntity(rid, "SCENARIO", s.id, started, now,
                                ZoneId.systemDefault().rules.getOffset(java.time.Instant.now()).totalSeconds / 60, SystemClock.elapsedRealtime() - startedElapsed,
                                Json.encodeToString(MapSerializer(String.serializer(), String.serializer()), answers.toMap()),
                                run.mine.urgent.name, run.mine.destination?.key, run.mine.score, run.mine.completeness.complete, run.points, run.max,
                                pol.pkg.policyId, pol.entity.hash, rid))
                            onDone(rid)
                        }
                    }, Modifier.passport("scenario.finish"), icon = Glyphs.check, tone = KeyTone.PRIMARY, enabled = done, shape = ChamferShape(Geo.chamferSmall), height = 56.dp)
                }
            }
        }
    }
}

data class RunScore(val mine: Evaluation, val truth: Evaluation, val perQuestion: List<Triple<String, String?, String?>>, val points: Int, val max: Int)

/** Synthetic rubric: 1 point per answer matching the card + 1 for the same destination + 1 for the same urgency. */
fun scoreRun(engine: PolicyEngine, s: Scenario, answers: Map<String, String>): RunScore {
    val mine = engine.evaluate(answers); val truth = engine.evaluate(s.truth)
    val qs = engine.applicableQuestions(s.truth).map { it.id }
    val per = qs.map { Triple(it, answers[it], s.truth[it]) }
    val pts = per.count { it.second == it.third } + (if (mine.destination == truth.destination) 1 else 0) + (if (mine.urgent == truth.urgent) 1 else 0)
    return RunScore(mine, truth, per, pts, qs.size + 2)
}

// =====================================================================================  S19 DEBRIEF

@Composable
fun TrainingResultScreen(c: AppContainer, runId: String, onBack: () -> Unit, onAgain: (String) -> Unit) {
    val lp by demoPolicy(c)
    val run by produceState<TrainingSessionEntity?>(null, runId) { value = c.training.training().byId(runId) }
    Scene("S19", tr("مراجعة التدريب", "Training debrief"), onBack) {
        val pol = lp ?: return@Scene
        val r = run ?: return@Scene
        val s = Scenarios.byId(r.scenarioId ?: "") ?: return@Scene
        val p = VT.p
        val isAr = LocalLang.current == Lang.AR
        val engine = remember(pol) { PolicyEngine(pol.pkg, pol.entity.hash) }
        val answers = remember(r) { lab.vtriage.data.ScreeningRepo.parseAnswers(r.answersJson) }
        val sc = remember(answers) { scoreRun(engine, s, answers) }
        val inset = bodyInset()
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Plate(Modifier.fillMaxWidth().passport("debrief.score"), ChamferShape(), p.plane, p.training) {
                    Column(Modifier.padding(18.dp)) {
                        Micro("${s.id} · ${tr("تقييم اصطناعي", "SYNTHETIC RUBRIC")}", p.training)
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            T("${sc.points}", VT.type.numeral, p.ink); T("/ ${sc.max}", VT.type.title, p.inkMuted)
                        }
                        T(s.teaches.pick(isAr), VT.type.body, p.ink)
                    }
                }
                Compare(tr("الوجهة", "Destination"), destinationWord(sc.mine.destination?.key), destinationWord(sc.truth.destination?.key), sc.mine.destination == sc.truth.destination, sc.truth.destination)
                Compare(tr("الاستعجال", "Urgency"), urgentWord(sc.mine.urgent), urgentWord(sc.truth.urgent), sc.mine.urgent == sc.truth.urgent, null)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Key(tr("إعادة المحاولة", "Try again"), { onAgain(s.id) }, icon = Glyphs.undo)
                    Key(tr("قائمة السيناريوهات", "Scenario list"), onBack, icon = Glyphs.training, tone = KeyTone.GHOST)
                }
            }
            val s2 = rememberScrollState()
            Column(Modifier.weight(0.58f).fillMaxHeight().scrollEdge(s2, p.ground, p.ruleStrong).verticalScroll(s2).passport("debrief.answers")) {
                Micro(tr("إجابتك ← ما تُظهره البطاقة", "YOUR ANSWER → WHAT THE CARD SHOWS"), p.inkMuted)
                sc.perQuestion.forEach { (q, mine, truth) ->
                    val ok = mine == truth
                    val word = { x: String? -> x?.let { code -> pol.pkg.ageBands.firstOrNull { it.id == code }?.label?.pick(isAr) ?: answerWord(code, isAr) } ?: "—" }
                    LedgerRow(q, "${word(mine)} → ${word(truth)}", icon = if (ok) Glyphs.check else Glyphs.close, accent = if (ok) p.ok else p.routes.critical,
                        note = if (ok) null else tr("غير مطابق", "Does not match"))
                }
            }
        }
    }
}

@Composable
fun urgentWord(u: UrgentStatus) = when (u) {
    UrgentStatus.ESCALATE -> tr("تصعيد فوري", "Escalate"); UrgentStatus.INDETERMINATE -> tr("غير محدد", "Indeterminate")
    UrgentStatus.NONE_IDENTIFIED -> tr("لم تُحدَّد علامة خطر", "None identified")
}

@Composable
private fun Compare(label: String, mine: String, truth: String, ok: Boolean, r: RouteId?) {
    val p = VT.p
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Glyph(if (ok) Glyphs.check else Glyphs.close, if (ok) p.ok else p.routes.critical, 22.dp)
        Column(Modifier.weight(1f)) {
            T(label, VT.type.caption, p.inkMuted)
            T(tr("إجابتك: ", "Yours: ") + mine, VT.type.bodyStrong, p.ink)
            T(tr("المتوقع من البطاقة: ", "Expected from card: ") + truth, VT.type.body, r?.let { p.route(it) } ?: p.inkMuted)
        }
    }
    Rule()
}

