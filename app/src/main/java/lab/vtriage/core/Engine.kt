package lab.vtriage.core

/** Why the proposed route is what it is: one line per answer that pointed somewhere. */
data class Reason(val questionId: String, val optionId: String, val question: LText, val option: LText, val route: String?)

data class Evaluation(
    /** Questions asked so far, in order (answered ones, then the current one if any). */
    val path: List<String>,
    /** The question waiting for an answer, or null when triage is complete. */
    val current: String?,
    val route: RouteDef,
    /** True when an immediate route (e.g. critical) ended the questions early. */
    val immediate: Boolean,
    val reasons: List<Reason>,
    val precautions: List<String>,
    val flags: List<LText>,
    /** Rough count of questions still expected on the current branch (for progress). */
    val remaining: Int,
) {
    val complete get() = current == null
}

/**
 * Smart-driven question flow.
 *
 * Starts from [Protocol.entry]. Each chosen option inserts its follow-up questions immediately after the current one
 * (depth first), so the next question always depends on the last answer. Answers to questions that are no longer on
 * the path (because an earlier answer changed) are ignored, and [prune] drops them.
 *
 * Proposed route = the enabled route with the highest priority among all chosen options, else the fallback route.
 * If a chosen option points to an immediate route the flow stops at once: urgent cases are never held by questions.
 */
class TriageEngine(val protocol: Protocol) {

    fun evaluate(answers: Map<String, List<String>>): Evaluation {
        val queue = ArrayDeque(protocol.entry)
        val visited = LinkedHashSet<String>()
        val reasons = mutableListOf<Reason>()
        val precautions = LinkedHashSet<String>()
        val flags = mutableListOf<LText>()
        val candidates = mutableListOf<RouteDef>()
        var current: String? = null
        var immediate = false

        while (queue.isNotEmpty()) {
            val qid = queue.removeFirst()
            if (qid in visited) continue
            val q = protocol.question(qid) ?: continue
            visited += qid
            val chosen = answers[qid]?.mapNotNull { id -> q.options.firstOrNull { it.id == id } }.orEmpty()
            if (chosen.isEmpty()) { current = qid; break }
            val follow = mutableListOf<String>()
            for (o in chosen) {
                val r = protocol.route(o.route)?.takeIf { it.enabled }
                if (r != null) candidates += r
                if (o.route != null || !o.flag.isBlank) reasons += Reason(qid, o.id, q.tag.takeUnless { it.isBlank } ?: q.text, o.label, r?.id)
                precautions += o.precautions
                if (!o.flag.isBlank) flags += o.flag
                follow += o.next
                if (r?.immediate == true) immediate = true
            }
            if (immediate) break
            follow.asReversed().forEach { queue.addFirst(it) }
        }

        val fallback = protocol.route(protocol.fallbackRoute) ?: protocol.routes.first()
        val route = candidates.maxByOrNull { it.priority } ?: fallback
        precautions += route.precautions
        val remaining = if (current == null) 0 else 1 + queue.count { it !in visited && protocol.question(it) != null }
        return Evaluation(
            path = visited.toList(), current = if (immediate) null else current, route = route, immediate = immediate,
            reasons = reasons, precautions = precautions.filter { protocol.precaution(it) != null }, flags = flags, remaining = remaining,
        )
    }

    /** Drops answers to questions that are no longer reachable from the current answers. */
    fun prune(answers: Map<String, List<String>>): Map<String, List<String>> {
        val path = evaluate(answers).path.toSet()
        return answers.filterKeys { it in path }
    }

    /** Applies a selection for one question; for MULTI, exclusive options clear the rest and vice versa. */
    fun toggle(answers: Map<String, List<String>>, questionId: String, optionId: String): List<String> {
        val q = protocol.question(questionId) ?: return emptyList()
        val o = q.options.firstOrNull { it.id == optionId } ?: return emptyList()
        if (q.kind == Kind.SINGLE) return listOf(optionId)
        val cur = answers[questionId].orEmpty()
        return when {
            optionId in cur -> cur - optionId
            o.exclusive -> listOf(optionId)
            else -> cur.filter { id -> q.options.firstOrNull { it.id == id }?.exclusive != true } + optionId
        }
    }
}
