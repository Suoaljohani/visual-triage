package lab.vtriage.feature.screening

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lab.vtriage.AppContainer
import lab.vtriage.data.LoadedPolicy
import lab.vtriage.domain.policy.Evaluation
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.screening.Draft
import lab.vtriage.domain.screening.Mode
import lab.vtriage.domain.screening.Phase
import lab.vtriage.domain.screening.Stage
import lab.vtriage.domain.screening.StageFlow

data class ScreeningUi(
    val mode: Mode,
    val phase: Phase = Phase.DRAFT,
    val loading: Boolean = true,
    val policy: LoadedPolicy? = null,
    val draft: Draft? = null,
    val stage: Stage = Stage.Review,
    val eval: Evaluation? = null,
    val saving: Boolean = false,
    val savedId: String? = null,
    val notice: String? = null,
    val blockedReason: String? = null,
)

/**
 * Screening state machine. Policy evaluation runs here (pure, fast, off the draw path), never in UI or
 * animation code. Non-sensitive anonymous draft state (answers, token, times, policy hash) is kept in
 * SavedStateHandle so rotation / process death resume the SAME draft against the SAME policy hash;
 * if the policy changed, the draft is discarded with an explicit notice (never silently re-evaluated).
 */
class ScreeningVM(private val c: AppContainer, private val saved: SavedStateHandle, mode: Mode) : ViewModel() {
    private val _ui = MutableStateFlow(ScreeningUi(mode))
    val ui: StateFlow<ScreeningUi> = _ui
    private var engine: PolicyEngine? = null

    init { viewModelScope.launch { load(mode) } }

    private suspend fun load(mode: Mode) {
        val policy: LoadedPolicy? = when (mode) {
            Mode.DEMO -> c.policies.demo()
            Mode.CLINICAL -> c.policies.activeClinicalNow()
        }
        if (policy == null || !policy.report.structurallyValid) {
            _ui.update { it.copy(loading = false, phase = Phase.BLOCKED, blockedReason = if (policy == null) "NO_APPROVED_POLICY" else "POLICY_INVALID") }
            return
        }
        val e = PolicyEngine(policy.pkg, policy.entity.hash).also { engine = it }
        val restored = restore(policy, mode)
        val draft = restored ?: Draft(
            token = UUID.randomUUID().toString(), mode = mode, policyId = policy.pkg.policyId, policyHash = policy.entity.hash,
            startedUtc = System.currentTimeMillis(), startedElapsedMs = SystemClock.elapsedRealtime(),
            zoneOffsetMin = ZoneId.systemDefault().rules.getOffset(java.time.Instant.now()).totalSeconds / 60,
        )
        val stage = saved.get<String>(K_STAGE)?.let(::decodeStage) ?: StageFlow.next(e, draft.answers)
        val notice = if (saved.get<String>(K_TOKEN) != null && restored == null) "POLICY_CHANGED_DRAFT_DISCARDED" else null
        _ui.update { it.copy(loading = false, policy = policy, draft = draft, stage = stage, eval = e.evaluate(draft.answers), notice = notice, savedId = saved[K_SAVED]) }
        persist()
    }

    fun answer(questionId: String, code: String) {
        val e = engine ?: return
        val s = _ui.value
        val d = s.draft ?: return
        if (s.savedId != null) return // immutable after confirmation
        val q = e.applicableQuestions(d.answers).firstOrNull { it.id == questionId } ?: return
        if (code !in q.responses) return
        val answers = d.answers + (questionId to code)
        val nd = d.copy(answers = answers, recordedUtc = d.recordedUtc + (questionId to System.currentTimeMillis()))
        val next = StageFlow.next(e, answers)
        _ui.update { it.copy(draft = nd, eval = e.evaluate(answers), stage = next) }
        persist()
    }

    fun goTo(stage: Stage) {
        if (_ui.value.savedId != null && stage !is Stage.Result) return
        _ui.update { it.copy(stage = stage) }; persist()
    }

    /** Returns false when there is nothing to go back to (caller exits the scene). */
    fun back(): Boolean {
        val e = engine ?: return false
        val s = _ui.value
        if (s.savedId != null) return false
        val prev = StageFlow.previous(e, s.draft?.answers.orEmpty(), s.stage) ?: return false
        _ui.update { it.copy(stage = prev) }; persist(); return true
    }

    fun questions() = engine?.applicableQuestions(_ui.value.draft?.answers.orEmpty()).orEmpty()

    /** Idempotent confirmation: repeated taps / re-entry with the same token never create a second record. */
    fun confirm() {
        val s = _ui.value
        val d = s.draft ?: return; val ev = s.eval ?: return; val pol = s.policy ?: return
        if (s.saving || s.savedId != null) return
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = runCatching { c.screening.finalize(d, ev, SystemClock.elapsedRealtime(), pol.entity) }
            _ui.update { it.copy(saving = false, savedId = id.getOrNull(), phase = if (id.isSuccess) Phase.CONFIRMED else it.phase, notice = id.exceptionOrNull()?.let { e -> "SAVE_FAILED:${e.message}" }) }
            saved[K_SAVED] = id.getOrNull()
        }
    }

    fun abort() {
        val d = _ui.value.draft ?: return
        if (_ui.value.savedId == null) viewModelScope.launch { c.screening.recordAbort(d) }
        _ui.update { it.copy(phase = Phase.ABORTED) }
        clearSaved()
    }

    fun dismissNotice() = _ui.update { it.copy(notice = null) }

    // ---------------------------------------------------------------- saved state
    private fun persist() {
        val s = _ui.value; val d = s.draft ?: return
        saved[K_TOKEN] = d.token; saved[K_HASH] = d.policyHash; saved[K_MODE] = d.mode.name
        saved[K_START] = d.startedUtc; saved[K_ELAPSED] = d.startedElapsedMs; saved[K_ZONE] = d.zoneOffsetMin
        saved[K_ANSWERS] = ArrayList(d.answers.map { (k, v) -> "$k=$v=${d.recordedUtc[k] ?: 0}" })
        saved[K_STAGE] = encodeStage(s.stage)
    }

    private fun restore(policy: LoadedPolicy, mode: Mode): Draft? {
        val token = saved.get<String>(K_TOKEN) ?: return null
        if (saved.get<String>(K_HASH) != policy.entity.hash || saved.get<String>(K_MODE) != mode.name) { clearSaved(); return null }
        val rows = saved.get<ArrayList<String>>(K_ANSWERS).orEmpty().mapNotNull { r -> r.split('=').takeIf { it.size == 3 } }
        return Draft(token, mode, policy.pkg.policyId, policy.entity.hash, saved[K_START] ?: return null, saved[K_ELAPSED] ?: 0L, saved[K_ZONE] ?: 0,
            rows.associate { it[0] to it[1] }, rows.associate { it[0] to (it[2].toLongOrNull() ?: 0L) })
    }

    private fun clearSaved() = listOf(K_TOKEN, K_HASH, K_MODE, K_START, K_ELAPSED, K_ZONE, K_ANSWERS, K_STAGE, K_SAVED).forEach { saved.remove<Any>(it) }

    companion object {
        private const val K_TOKEN = "s.token"; private const val K_HASH = "s.hash"; private const val K_MODE = "s.mode"
        private const val K_START = "s.start"; private const val K_ELAPSED = "s.elapsed"; private const val K_ZONE = "s.zone"
        private const val K_ANSWERS = "s.answers"; private const val K_STAGE = "s.stage"; private const val K_SAVED = "s.saved"
        fun encodeStage(s: Stage) = when (s) { is Stage.Ask -> "ask:${s.questionId}"; Stage.Review -> "review"; Stage.Result -> "result" }
        fun decodeStage(s: String): Stage? = when {
            s.startsWith("ask:") -> Stage.Ask(s.removePrefix("ask:")); s == "review" -> Stage.Review; s == "result" -> Stage.Result; else -> null
        }
    }
}
