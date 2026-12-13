package lab.vtriage.core

enum class Stage { QUESTIONS, RESULT, SAVED }

/** One triage in progress, as plain data (the legacy app keeps it in memory; it holds no patient identifiers). */
data class TriageState(
    val id: String,
    val startedUtc: Long,
    val answers: Map<String, List<String>> = emptyMap(),
    /** Ticks on the visible question that are not committed yet (MULTI), or the previous answer when going back. */
    val pending: Map<String, List<String>> = emptyMap(),
    /** Set by "critical now": no questions. */
    val forcedRoute: String? = null,
    val finalRoute: String? = null,
    val overrideReason: String? = null,
    val stage: Stage = Stage.QUESTIONS,
    /** +1 forward, -1 back. */
    val direction: Int = 1,
)

/**
 * The nurse-facing state machine on top of [TriageEngine]. Pure and platform-free so both apps behave the same:
 * SINGLE answers commit at once, MULTI ticks wait for "continue", an option pointing to an immediate route commits and
 * ends at once, going back keeps the previous answer highlighted, and "critical now" skips every question.
 */
class TriageFlow(val protocol: Protocol) {
    val engine = TriageEngine(protocol)

    fun evaluate(s: TriageState): Evaluation {
        val e = engine.evaluate(s.answers)
        val forced = s.forcedRoute?.let { protocol.route(it) } ?: return e
        return e.copy(
            route = forced, immediate = true, current = null, precautions = (forced.precautions + e.precautions).distinct(),
            reasons = listOf(Reason("", "", LText("زر الحالة الحرجة", "Critical button"), LText("استخدمه الممرض مباشرة", "Used directly by the nurse"), forced.id)) + e.reasons,
        )
    }

    fun start(id: String, now: Long) = TriageState(id, now)

    /** Highest-priority enabled immediate route, else the highest-priority route. */
    fun criticalRoute(): RouteDef? =
        protocol.routes.filter { it.enabled && it.immediate }.maxByOrNull { it.priority } ?: protocol.routes.maxByOrNull { it.priority }

    fun criticalNow(id: String, now: Long): TriageState? = criticalRoute()?.let { TriageState(id, now, forcedRoute = it.id, stage = Stage.RESULT) }

    fun choose(s: TriageState, qid: String, oid: String): TriageState {
        val q = protocol.question(qid) ?: return s
        if (q.kind == Kind.SINGLE) return commit(s, qid, listOf(oid))
        val sel = engine.toggle(s.pending, qid, oid)
        val opt = q.options.firstOrNull { it.id == oid }
        val immediate = opt != null && oid in sel && protocol.route(opt.route)?.let { it.immediate && it.enabled } == true
        return if (immediate) commit(s, qid, sel) else s.copy(pending = s.pending + (qid to sel))
    }

    fun commitMulti(s: TriageState, qid: String): TriageState {
        val sel = s.pending[qid].orEmpty()
        return if (sel.isEmpty()) s else commit(s, qid, sel)
    }

    private fun commit(s: TriageState, qid: String, sel: List<String>): TriageState {
        val answers = engine.prune(s.answers - qid + (qid to sel))
        val next = s.copy(answers = answers, pending = s.pending - qid, direction = 1, finalRoute = null, overrideReason = null)
        return next.copy(stage = if (evaluate(next).complete) Stage.RESULT else Stage.QUESTIONS)
    }

    /** One step back; null means "leave triage" (nothing answered yet). */
    fun back(s: TriageState): TriageState? {
        if (s.forcedRoute != null) return s.copy(forcedRoute = null, stage = Stage.QUESTIONS, direction = -1)
        val target = engine.evaluate(s.answers).path.lastOrNull { s.answers.containsKey(it) } ?: return null
        return reopen(s, target)
    }

    fun reopen(s: TriageState, qid: String): TriageState {
        val keep = engine.evaluate(s.answers).path.takeWhile { it != qid }.toSet()
        return s.copy(
            answers = s.answers.filterKeys { it in keep }, pending = s.answers[qid]?.let { mapOf(qid to it) } ?: emptyMap(),
            stage = Stage.QUESTIONS, direction = -1, forcedRoute = null, finalRoute = null, overrideReason = null,
        )
    }

    fun override(s: TriageState, routeId: String, reason: String) = s.copy(finalRoute = routeId, overrideReason = reason)
    fun clearOverride(s: TriageState) = s.copy(finalRoute = null, overrideReason = null)
    fun finalRoute(s: TriageState): RouteDef = s.finalRoute?.let { protocol.route(it) } ?: evaluate(s).route
}
