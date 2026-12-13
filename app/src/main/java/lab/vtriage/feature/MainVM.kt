package lab.vtriage.feature

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lab.vtriage.AppContainer
import lab.vtriage.core.Evaluation
import lab.vtriage.core.Kind
import lab.vtriage.core.LText
import lab.vtriage.core.Protocol
import lab.vtriage.core.Reason
import lab.vtriage.core.RouteDef
import lab.vtriage.core.TriageEngine
import lab.vtriage.data.ActiveProtocol
import lab.vtriage.data.Appearance
import lab.vtriage.data.Lang
import lab.vtriage.data.RouteState
import lab.vtriage.data.TriageEntity
import lab.vtriage.data.TriageRepo

sealed interface Screen {
    data object Home : Screen
    data object Triage : Screen
    data object History : Screen
    data object Reports : Screen
    data object Admin : Screen
}

enum class Phase { QUESTIONS, RESULT, SAVED }

/** One triage in progress. Lives in the ViewModel so rotation / split-screen never loses it. */
data class Session(
    val id: String = TriageRepo.newId(),
    val startedUtc: Long = System.currentTimeMillis(),
    val startedMono: Long = SystemClock.elapsedRealtime(),
    val answers: Map<String, List<String>> = emptyMap(),
    /** Ticks on the visible question that are not committed yet (MULTI), or the previous answer when going back. */
    val pending: Map<String, List<String>> = emptyMap(),
    /** Set by the "critical now" button: skips questions entirely. */
    val forcedRoute: String? = null,
    val finalRoute: String? = null,
    val overrideReason: String? = null,
    val phase: Phase = Phase.QUESTIONS,
    /** +1 forward, -1 back: drives the direction of the question transition. */
    val direction: Int = 1,
    val saved: TriageEntity? = null,
)

class MainVM(private val c: AppContainer) : ViewModel() {
    val appearance: StateFlow<Appearance?> = c.prefs.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val lang: StateFlow<Lang> = c.prefs.lang.stateIn(viewModelScope, SharingStarted.Eagerly, Lang.AR)
    val active: StateFlow<ActiveProtocol?> = c.protocols.active.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val counts = c.triage.observeTodayCounts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val recent = c.triage.observeRecent(12).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val status = c.status.observe.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen = _screen.asStateFlow()
    private val _session = MutableStateFlow<Session?>(null)
    val session = _session.asStateFlow()

    init { viewModelScope.launch { c.protocols.ensureSeeded() } }

    val container get() = c

    fun go(s: Screen) { _screen.value = s }
    fun setLang(l: Lang) = viewModelScope.launch { c.prefs.setLang(l) }
    fun setStatus(route: String, s: RouteState) = viewModelScope.launch { c.status.set(route, s) }

    // ------------------------------------------------------------------ triage flow

    fun engine(): TriageEngine? = active.value?.protocol?.let { TriageEngine(it) }

    fun evaluate(s: Session, p: Protocol): Evaluation {
        val e = TriageEngine(p).evaluate(s.answers)
        val forced = s.forcedRoute?.let { p.route(it) } ?: return e
        return e.copy(
            route = forced, immediate = true, current = null, precautions = (forced.precautions + e.precautions).distinct(),
            reasons = listOf(Reason("", "", LText("زر الحالة الحرجة", "Critical button"), LText("استخدمه الممرض مباشرة", "Used directly by the nurse"), forced.id)) + e.reasons,
        )
    }

    fun startTriage() { _session.value = Session(); _screen.value = Screen.Triage }

    /** Emergency shortcut: no questions, straight to the highest-priority immediate route. */
    fun criticalNow() {
        val p = active.value?.protocol ?: return
        val r = p.routes.filter { it.enabled && it.immediate }.maxByOrNull { it.priority } ?: p.routes.maxByOrNull { it.priority } ?: return
        _session.value = Session(forcedRoute = r.id, phase = Phase.RESULT)
        _screen.value = Screen.Triage
    }

    /**
     * SINGLE: answer and move on. MULTI: toggle a tick in the pending selection; ticking an option that points to an
     * immediate route (e.g. critical) commits and finishes at once — urgent cases are never held by more questions.
     */
    fun choose(qid: String, oid: String) {
        val p = active.value?.protocol ?: return
        val eng = TriageEngine(p)
        val q = p.question(qid) ?: return
        val s = _session.value ?: return
        if (q.kind == Kind.SINGLE) return commit(qid, listOf(oid))
        val sel = eng.toggle(s.pending, qid, oid)
        val opt = q.options.firstOrNull { it.id == oid }
        val immediate = opt != null && oid in sel && p.route(opt.route)?.let { it.immediate && it.enabled } == true
        if (immediate) commit(qid, sel) else _session.value = s.copy(pending = s.pending + (qid to sel))
    }

    /** MULTI: confirm the ticked options. */
    fun commitMulti(qid: String) {
        val s = _session.value ?: return
        val sel = s.pending[qid].orEmpty()
        if (sel.isNotEmpty()) commit(qid, sel)
    }

    private fun commit(qid: String, sel: List<String>) {
        val p = active.value?.protocol ?: return
        val eng = TriageEngine(p)
        _session.update { s ->
            s ?: return@update null
            val answers = eng.prune(s.answers - qid + (qid to sel))
            val next = s.copy(answers = answers, pending = s.pending - qid, direction = 1, finalRoute = null, overrideReason = null)
            next.copy(phase = if (evaluate(next, p).complete) Phase.RESULT else Phase.QUESTIONS)
        }
    }

    /** Go back one question (or from the result to the last question). The previous answer stays highlighted. */
    fun back() {
        val p = active.value?.protocol ?: return
        val s = _session.value ?: return
        if (s.forcedRoute != null) { _session.value = s.copy(forcedRoute = null, phase = Phase.QUESTIONS, direction = -1); return }
        val e = TriageEngine(p).evaluate(s.answers)
        val target = e.path.lastOrNull { s.answers.containsKey(it) } ?: return cancelTriage()
        reopen(target)
    }

    /** Re-open any earlier question (breadcrumb). Answers after it are dropped; its own answer is kept as a highlight. */
    fun reopen(qid: String) {
        val p = active.value?.protocol ?: return
        _session.update { s ->
            s ?: return@update null
            val e = TriageEngine(p).evaluate(s.answers)
            val keep = e.path.takeWhile { it != qid }.toSet()
            s.copy(
                answers = s.answers.filterKeys { it in keep }, pending = s.answers[qid]?.let { mapOf(qid to it) } ?: emptyMap(),
                phase = Phase.QUESTIONS, direction = -1, forcedRoute = null, finalRoute = null, overrideReason = null,
            )
        }
    }

    fun overrideRoute(routeId: String, reason: String) { _session.update { it?.copy(finalRoute = routeId, overrideReason = reason) } }
    fun clearOverride() { _session.update { it?.copy(finalRoute = null, overrideReason = null) } }

    fun confirm() {
        val ap = active.value ?: return
        val s = _session.value ?: return
        if (s.phase == Phase.SAVED || s.saved != null) return
        val e = evaluate(s, ap.protocol)
        val final: RouteDef = s.finalRoute?.let { ap.protocol.route(it) } ?: e.route
        _session.value = s.copy(phase = Phase.SAVED)
        viewModelScope.launch {
            val rec = c.triage.save(s.id, s.startedUtc, SystemClock.elapsedRealtime() - s.startedMono, ap.version, ap.protocol, e, s.answers, final, s.overrideReason)
            _session.update { if (it?.id == s.id) it.copy(saved = rec) else it }
        }
    }

    fun cancelTriage() { _session.value = null; _screen.value = Screen.Home }
    fun newTriage() = startTriage()
    fun home() { if (_session.value?.phase == Phase.SAVED) _session.value = null; _screen.value = Screen.Home }

    class Factory(private val c: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainVM(c) as T
    }
}
