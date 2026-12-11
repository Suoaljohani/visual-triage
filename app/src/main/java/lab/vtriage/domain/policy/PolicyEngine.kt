package lab.vtriage.domain.policy

/**
 * Deterministic, side-effect-free evaluation of a [PolicyPackage] against recorded answers.
 *
 * Safety semantics (docs/CLINICAL-AND-POLICY.md):
 *  - three-valued logic: an "unknown" or missing answer is UNKNOWN, never FALSE (unknown ≠ negative);
 *  - urgency, precautions, destination and completeness are independent outputs;
 *  - destination rules are ordered; an UNKNOWN encountered before a TRUE stops evaluation (INDETERMINATE);
 *  - there is no default destination; nothing matched = NO_RULE_MATCHED;
 *  - score is null whenever any applicable scoring input is missing/unknown (never a partial number);
 *  - room status is not an input of this engine and cannot alter any output.
 */
enum class Tri { TRUE, FALSE, UNKNOWN }

enum class UrgentStatus { ESCALATE, NONE_IDENTIFIED, INDETERMINATE }
enum class DestinationStatus { DETERMINED, INDETERMINATE, NO_RULE_MATCHED }

data class Completeness(val applicable: Int, val answered: Int, val unknown: Int, val missing: Int) {
    val complete get() = missing == 0 && unknown == 0
}

data class TraceStep(val ruleId: String, val kind: String, val outcome: Tri, val inputs: List<String>)

data class Evaluation(
    val policyId: String,
    val policyVersion: String,
    val policyHash: String,
    val urgent: UrgentStatus,
    val urgentRuleIds: List<String>,
    val score: Int?,
    val threshold: Int?,
    val scoreIncompleteItems: List<String>,
    val precautions: List<String>,
    val precautionsIndeterminate: Boolean,
    val destination: RouteId?,
    val destinationStatus: DestinationStatus,
    val completeness: Completeness,
    val trace: List<TraceStep>,
)

class PolicyEngine(private val policy: PolicyPackage, private val policyHash: String) {

    private val byId = policy.questions.associateBy { it.id }

    /** Questions that apply given current answers, in policy order. A question with UNKNOWN applicability is shown (fail safe). */
    fun applicableQuestions(answers: Map<String, String>): List<Question> {
        // Walk in policy order using only answers of questions already found applicable, so a stale
        // answer on a branch the user has since closed can never open a later branch.
        // (Validator guarantees appliesWhen only references EARLIER questions.)
        val effective = mutableMapOf<String, String>()
        val out = mutableListOf<Question>()
        for (q in policy.questions) {
            val applies = q.appliesWhen?.let { eval(it, effective, null) != Tri.FALSE } ?: true
            if (applies) { out += q; answers[q.id]?.let { effective[q.id] = it } }
        }
        return out
    }

    fun evaluate(answers: Map<String, String>): Evaluation {
        val applicable = applicableQuestions(answers)
        val applicableIds = applicable.map { it.id }.toSet()
        // Answers recorded for questions that are no longer applicable (user changed a branch) are ignored.
        // Non-applicable questions are RULE-DERIVED "not_applicable" (never a user response): a positive
        // match on them is FALSE, not UNKNOWN. Applicable-but-unanswered stays missing → UNKNOWN.
        val effective = answers.filterKeys { it in applicableIds } +
            policy.questions.map { it.id }.filter { it !in applicableIds }.associateWith { NOT_APPLICABLE }
        val required = applicable.filter { it.required }
        val answered = required.count { effective[it.id] != null && effective[it.id] != Code.UNKNOWN }
        val unknown = required.count { effective[it.id] == Code.UNKNOWN }
        val missing = required.count { effective[it.id] == null }
        val completeness = Completeness(required.size, answered, unknown, missing)
        val trace = mutableListOf<TraceStep>()

        // ---- score (nullable) ----
        val (score, incompleteItems) = score(effective, applicableIds)
        policy.rules.scoring?.let { trace += TraceStep("score", "score", if (score == null) Tri.UNKNOWN else Tri.TRUE, it.items.map { i -> i.questionId }.distinct()) }

        // ---- urgent (independent) ----
        val urgentOutcomes = policy.rules.urgent.map { r ->
            val o = eval(r.`when`, effective, score); trace += TraceStep(r.id, "urgent", o, refs(r.`when`)); r to o
        }
        val urgentIds = urgentOutcomes.filter { it.second == Tri.TRUE }.map { it.first.id }
        val urgent = when {
            urgentIds.isNotEmpty() -> UrgentStatus.ESCALATE
            urgentOutcomes.any { it.second == Tri.UNKNOWN } -> UrgentStatus.INDETERMINATE
            else -> UrgentStatus.NONE_IDENTIFIED
        }

        // ---- precautions (independent; union of TRUE rules; any UNKNOWN flags indeterminate) ----
        val precautions = linkedSetOf<String>()
        var precIndeterminate = false
        policy.rules.precautions.forEach { r ->
            val o = eval(r.`when`, effective, score); trace += TraceStep(r.id, "precaution", o, refs(r.`when`))
            when (o) { Tri.TRUE -> precautions += r.precautions; Tri.UNKNOWN -> precIndeterminate = true; Tri.FALSE -> Unit }
        }

        // ---- destination (ordered, fail closed) ----
        var destination: RouteId? = null
        var dStatus = DestinationStatus.NO_RULE_MATCHED
        for (r in policy.rules.destinations) {
            val o = eval(r.`when`, effective, score); trace += TraceStep(r.id, "destination", o, refs(r.`when`))
            if (o == Tri.TRUE) { destination = RouteId.of(r.route); dStatus = if (destination != null) DestinationStatus.DETERMINED else DestinationStatus.INDETERMINATE; break }
            if (o == Tri.UNKNOWN) { dStatus = DestinationStatus.INDETERMINATE; break }
        }

        return Evaluation(
            policy.policyId, policy.version, policyHash, urgent, urgentIds, score, policy.rules.scoring?.threshold,
            incompleteItems, precautions.toList(), precIndeterminate, destination, dStatus, completeness, trace,
        )
    }

    private fun score(answers: Map<String, String>, applicable: Set<String>): Pair<Int?, List<String>> {
        val s = policy.rules.scoring ?: return null to emptyList()
        val incomplete = s.items.filter { it.questionId in applicable && (answers[it.questionId] == null || answers[it.questionId] == Code.UNKNOWN) }.map { it.id }
        if (incomplete.isNotEmpty()) return null to incomplete
        var total = 0
        val groupsHit = mutableSetOf<String>()
        s.items.forEach { item ->
            if (item.questionId !in applicable) return@forEach
            if (answers[item.questionId] == item.whenAnswer) {
                if (item.group != null) groupsHit += item.group else total += item.weight
            }
        }
        total += s.groups.filter { it.id in groupsHit }.sumOf { it.weight }
        return total to emptyList()
    }

    fun eval(p: Pred, answers: Map<String, String>, score: Int?, depth: Int = 0): Tri {
        if (depth > MAX_PRED_DEPTH) return Tri.UNKNOWN
        return when (p) {
            is Pred.AnswerIs -> {
                val a = answers[p.q] ?: return Tri.UNKNOWN
                when {
                    a in p.anyOf -> Tri.TRUE
                    a == Code.UNKNOWN -> Tri.UNKNOWN
                    else -> Tri.FALSE
                }
            }
            is Pred.All -> {
                val r = p.of.map { eval(it, answers, score, depth + 1) }
                when { Tri.FALSE in r -> Tri.FALSE; Tri.UNKNOWN in r -> Tri.UNKNOWN; else -> Tri.TRUE }
            }
            is Pred.AnyOf -> {
                val r = p.of.map { eval(it, answers, score, depth + 1) }
                when { Tri.TRUE in r -> Tri.TRUE; Tri.UNKNOWN in r -> Tri.UNKNOWN; else -> Tri.FALSE }
            }
            is Pred.Not -> when (eval(p.p, answers, score, depth + 1)) { Tri.TRUE -> Tri.FALSE; Tri.FALSE -> Tri.TRUE; Tri.UNKNOWN -> Tri.UNKNOWN }
            is Pred.ScoreAtLeast -> if (score == null) Tri.UNKNOWN else if (score >= p.value) Tri.TRUE else Tri.FALSE
        }
    }

    companion object {
        const val NOT_APPLICABLE = "not_applicable"

        fun refs(p: Pred): List<String> = when (p) {
            is Pred.AnswerIs -> listOf(p.q)
            is Pred.All -> p.of.flatMap(::refs)
            is Pred.AnyOf -> p.of.flatMap(::refs)
            is Pred.Not -> refs(p.p)
            is Pred.ScoreAtLeast -> listOf("score")
        }.distinct()

        fun depth(p: Pred): Int = when (p) {
            is Pred.AnswerIs, is Pred.ScoreAtLeast -> 1
            is Pred.All -> 1 + (p.of.maxOfOrNull(::depth) ?: 0)
            is Pred.AnyOf -> 1 + (p.of.maxOfOrNull(::depth) ?: 0)
            is Pred.Not -> 1 + depth(p.p)
        }
    }
}
