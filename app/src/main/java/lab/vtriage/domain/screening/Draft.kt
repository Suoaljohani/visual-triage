package lab.vtriage.domain.screening

import lab.vtriage.domain.policy.Code
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.policy.Question
import lab.vtriage.domain.policy.Section

enum class Mode { DEMO, CLINICAL }

/**
 * Explicit screening lifecycle (TECHNICAL-BLUEPRINT): Idle→Draft→(Incomplete|Ready|Blocked)→Confirmed|Aborted.
 * Urgent guidance is NOT part of this machine: it is always reachable, independent of state.
 */
enum class Phase { BLOCKED, DRAFT, REVIEW, CONFIRMED, ABORTED }

/** Anonymous in-progress assessment. No identifiers. [token] makes confirmation idempotent. */
data class Draft(
    val token: String,
    val mode: Mode,
    val policyId: String,
    val policyHash: String,
    val startedUtc: Long,
    val startedElapsedMs: Long,
    val zoneOffsetMin: Int,
    val answers: Map<String, String> = emptyMap(),
    val recordedUtc: Map<String, Long> = emptyMap(),
)

/** Stage of the single connected screening instrument (S03–S07 are stages of one scene graph). */
sealed interface Stage {
    data class Ask(val questionId: String) : Stage
    data object Review : Stage   // S06
    data object Result : Stage   // S07
}

object StageFlow {
    /** Next unanswered applicable question in policy order, else Review. */
    fun next(engine: PolicyEngine, answers: Map<String, String>): Stage =
        engine.applicableQuestions(answers).firstOrNull { answers[it.id] == null }?.let { Stage.Ask(it.id) } ?: Stage.Review

    fun previous(engine: PolicyEngine, answers: Map<String, String>, current: Stage): Stage? {
        val qs = engine.applicableQuestions(answers)
        return when (current) {
            is Stage.Ask -> qs.indexOfFirst { it.id == current.questionId }.let { i -> if (i > 0) Stage.Ask(qs[i - 1].id) else null }
            Stage.Review -> qs.lastOrNull()?.let { Stage.Ask(it.id) }
            Stage.Result -> Stage.Review
        }
    }

    fun sceneOf(q: Question) = when (q.section) { Section.AGE -> "S03"; Section.EXPOSURE -> "S04"; Section.RED_FLAG, Section.SYMPTOM -> "S05" }

    fun isAnswered(code: String?) = code != null
    fun isUnknown(code: String?) = code == Code.UNKNOWN
}
