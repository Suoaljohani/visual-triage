package lab.vtriage.domain.policy

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class Severity { ERROR, WARNING }

data class Finding(val severity: Severity, val code: String, val where: String, val detail: String)

enum class TrustStatus {
    /** Signature verified against a facility-provisioned trust anchor. */
    VERIFIED,
    /** No trust anchor has been provisioned on this device: nothing can be trusted (this build's state). */
    NO_TRUST_ANCHOR,
    UNSIGNED,
    BAD_SIGNATURE,
    UNKNOWN_KEY,
    NOT_APPLICABLE_DEMO,
}

enum class DateStatus { VALID, NOT_YET_EFFECTIVE, EXPIRED, INVALID, UNSPECIFIED }

data class ValidationReport(
    val policyId: String?,
    val version: String?,
    val kind: PolicyKind?,
    val hash: String?,
    val findings: List<Finding>,
    val trust: TrustStatus,
    val dates: DateStatus,
) {
    val errors get() = findings.filter { it.severity == Severity.ERROR }
    val structurallyValid get() = errors.isEmpty() && dates != DateStatus.INVALID
    /**
     * Clinical activation gate. ALL must hold; anything else fails closed.
     * A local admin PIN is NOT part of this gate (it can't approve anything).
     */
    val clinicallyActivatable get() = kind == PolicyKind.CLINICAL && structurallyValid &&
        trust == TrustStatus.VERIFIED && dates == DateStatus.VALID
}

/** Facility-provisioned public keys (X.509 SubjectPublicKeyInfo, EC P-256). Empty in this build by design. */
class TrustStore(private val anchors: Map<String, ByteArray>) {
    val isEmpty get() = anchors.isEmpty()
    fun key(id: String) = anchors[id]
    companion object { val NONE = TrustStore(emptyMap()) }
}

object Canonical {
    /** Deterministic JSON: object keys sorted recursively, no insignificant whitespace. */
    fun encode(e: JsonElement): String = when (e) {
        is JsonObject -> e.entries.sortedBy { it.key }.joinToString(",", "{", "}") { (k, v) -> JsonPrimitive(k).toString() + ":" + encode(v) }
        is JsonArray -> e.joinToString(",", "[", "]") { encode(it) }
        is JsonPrimitive -> e.toString()
        JsonNull -> "null"
    }

    fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

class PolicyValidator(private val trust: TrustStore = TrustStore.NONE, private val today: () -> LocalDate = { LocalDate.now() }) {

    val json = Json { ignoreUnknownKeys = false; classDiscriminator = "op"; explicitNulls = false }

    /** Validate raw file content. Never throws: malformed input yields an ERROR report (fail closed). */
    fun validateEnvelopeText(text: String): Pair<ValidationReport, PolicyPackage?> {
        val env = runCatching { json.decodeFromString(SignedEnvelope.serializer(), text) }.getOrElse {
            return ValidationReport(null, null, null, null, listOf(Finding(Severity.ERROR, "MALFORMED", "file", it.message?.take(160) ?: "parse error")), TrustStatus.UNSIGNED, DateStatus.INVALID) to null
        }
        val canonical = Canonical.encode(env.payload)
        val hash = Canonical.sha256(canonical)
        val pkg = runCatching { json.decodeFromJsonElement(PolicyPackage.serializer(), env.payload) }.getOrElse {
            return ValidationReport(null, null, null, hash, listOf(Finding(Severity.ERROR, "SCHEMA", "payload", it.message?.take(160) ?: "schema error")), TrustStatus.UNSIGNED, DateStatus.INVALID) to null
        }
        val trustStatus = verify(pkg, env, canonical)
        return validate(pkg, hash, trustStatus) to pkg
    }

    private fun verify(pkg: PolicyPackage, env: SignedEnvelope, canonical: String): TrustStatus {
        if (pkg.kind == PolicyKind.DEMO_FICTIONAL) return TrustStatus.NOT_APPLICABLE_DEMO
        val sig = env.signature ?: return TrustStatus.UNSIGNED
        if (trust.isEmpty) return TrustStatus.NO_TRUST_ANCHOR
        val keyBytes = trust.key(sig.keyId) ?: return TrustStatus.UNKNOWN_KEY
        if (sig.alg != "ES256") return TrustStatus.BAD_SIGNATURE
        return runCatching {
            val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
            val v = Signature.getInstance("SHA256withECDSA").apply { initVerify(pub); update(canonical.toByteArray(Charsets.UTF_8)) }
            if (v.verify(Base64.getDecoder().decode(sig.value))) TrustStatus.VERIFIED else TrustStatus.BAD_SIGNATURE
        }.getOrDefault(TrustStatus.BAD_SIGNATURE)
    }

    fun validate(p: PolicyPackage, hash: String, trustStatus: TrustStatus): ValidationReport {
        val f = mutableListOf<Finding>()
        fun err(code: String, where: String, d: String) { f += Finding(Severity.ERROR, code, where, d) }
        fun warn(code: String, where: String, d: String) { f += Finding(Severity.WARNING, code, where, d) }

        if (p.schemaVersion != SUPPORTED_SCHEMA) err("SCHEMA_VERSION", "schemaVersion", "unsupported ${p.schemaVersion}")
        if (p.policyId.isBlank() || p.version.isBlank()) err("IDENTITY", "policyId/version", "missing")
        if (p.questions.isEmpty()) err("EMPTY", "questions", "no questions")

        // ---- uniqueness ----
        p.questions.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { err("DUPLICATE_ID", "question:$it", "duplicate question id") }
        p.precautionDefs.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { err("DUPLICATE_ID", "precaution:$it", "duplicate") }
        val ruleIds = p.rules.urgent.map { it.id } + p.rules.precautions.map { it.id } + p.rules.destinations.map { it.id } + (p.rules.scoring?.items?.map { it.id } ?: emptyList())
        ruleIds.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { err("DUPLICATE_ID", "rule:$it", "duplicate rule id") }

        // ---- translations ----
        fun lt(t: LText?, where: String) { if (t != null && (t.ar.isBlank() || t.en.isBlank())) err("TRANSLATION", where, "missing ar/en text") }
        lt(p.title, "title"); lt(p.rules.incompleteGuidance, "rules.incompleteGuidance")
        p.questions.forEach { lt(it.text, "question:${it.id}"); lt(it.help, "question:${it.id}.help") }
        p.ageBands.forEach { lt(it.label, "ageBand:${it.id}") }
        p.precautionDefs.forEach { lt(it.label, "precaution:${it.id}") }
        p.ppe.forEach { lt(it.label, "ppe:${it.id}"); lt(it.detail, "ppe:${it.id}.detail") }
        p.patientMessages.forEach { lt(it.text, "message:${it.route}") }
        p.rules.urgent.forEach { lt(it.label, "urgent:${it.id}") }
        p.emergency?.let { e -> lt(e.title, "emergency.title"); e.steps.forEachIndexed { i, s -> lt(s, "emergency.step$i") } }

        // ---- responses ----
        val index = p.questions.withIndex().associate { it.value.id to it.index }
        val bandIds = p.ageBands.map { it.id }.toSet()
        p.questions.forEach { q ->
            if (q.responses.isEmpty()) err("RESPONSES", "question:${q.id}", "no responses")
            if (Code.UNKNOWN !in q.responses) err("UNKNOWN_REQUIRED", "question:${q.id}", "every question must allow 'unknown'")
            if ("not_applicable" in q.responses) err("NA_NOT_USER", "question:${q.id}", "not-applicable is rule-derived only")
            if (q.section == Section.AGE) q.responses.filter { it != Code.UNKNOWN && it !in bandIds }.forEach { err("AGE_BAND", "question:${q.id}", "unknown band $it") }
        }

        // ---- predicates: references, answer codes, depth, backward-only (=> acyclic) ----
        fun checkPred(pr: Pred, where: String, ownerIndex: Int?) {
            if (PolicyEngine.depth(pr) > MAX_PRED_DEPTH) err("DEPTH", where, "predicate deeper than $MAX_PRED_DEPTH")
            fun walk(x: Pred) {
                when (x) {
                    is Pred.AnswerIs -> {
                        val qi = index[x.q]
                        if (qi == null) { err("REF", where, "unknown question ${x.q}"); return }
                        if (ownerIndex != null && qi >= ownerIndex) err("CYCLE_OR_FORWARD", where, "depends on ${x.q} which is not earlier (cycle/forward dependency)")
                        val allowed = p.questions[qi].responses
                        x.anyOf.filter { it !in allowed }.forEach { err("ANSWER_CODE", where, "'$it' not a response of ${x.q}") }
                        if (x.anyOf.isEmpty()) err("EMPTY_SET", where, "empty answer set (unreachable)")
                    }
                    is Pred.All -> { if (x.of.isEmpty()) err("EMPTY_SET", where, "empty all()"); x.of.forEach(::walk) }
                    is Pred.AnyOf -> { if (x.of.isEmpty()) err("EMPTY_SET", where, "empty any()"); x.of.forEach(::walk) }
                    is Pred.Not -> walk(x.p)
                    is Pred.ScoreAtLeast -> {
                        if (p.rules.scoring == null) err("REF", where, "score used but policy has no scoring")
                        if (ownerIndex != null) err("SCORE_IN_BRANCH", where, "applicability may not depend on score")
                    }
                }
            }
            walk(pr)
        }
        p.questions.forEachIndexed { i, q -> q.appliesWhen?.let { checkPred(it, "question:${q.id}.appliesWhen", i) } }
        p.rules.urgent.forEach { checkPred(it.`when`, "urgent:${it.id}", null) }
        p.rules.precautions.forEach { r ->
            checkPred(r.`when`, "precautionRule:${r.id}", null)
            r.precautions.filter { id -> p.precautionDefs.none { it.id == id } }.forEach { err("REF", "precautionRule:${r.id}", "unknown precaution $it") }
        }
        p.rules.destinations.forEach { r ->
            checkPred(r.`when`, "destination:${r.id}", null)
            if (RouteId.of(r.route) == null) err("ROUTE", "destination:${r.id}", "unknown route '${r.route}'")
        }
        // Conflicts: identical predicate mapped to different routes.
        p.rules.destinations.groupBy { it.`when` }.values.filter { g -> g.map { it.route }.distinct().size > 1 }
            .forEach { g -> err("CONFLICT", "destination:${g.joinToString("/") { it.id }}", "same condition, different routes") }
        // Unreachable destination rule: an earlier rule with identical condition always wins.
        p.rules.destinations.forEachIndexed { i, r -> if (p.rules.destinations.take(i).any { it.`when` == r.`when` && it.route == r.route }) warn("UNREACHABLE", "destination:${r.id}", "shadowed by an earlier identical rule") }

        // ---- scoring ----
        p.rules.scoring?.let { s ->
            lt(s.label, "scoring.label")
            val groups = s.groups.map { it.id }.toSet()
            s.items.forEach { item ->
                if (item.questionId !in index) err("REF", "score:${item.id}", "unknown question ${item.questionId}")
                if (item.group != null && item.group !in groups) err("REF", "score:${item.id}", "unknown group ${item.group}")
                if (item.group == null && item.weight !in 1..100) err("WEIGHT", "score:${item.id}", "weight must be 1..100")
                if (item.group != null && item.weight != 0) warn("WEIGHT", "score:${item.id}", "grouped item weight ignored; group weight applies once")
                index[item.questionId]?.let { qi -> if (item.whenAnswer !in p.questions[qi].responses) err("ANSWER_CODE", "score:${item.id}", "'${item.whenAnswer}' invalid") }
            }
            s.groups.forEach { g -> lt(g.label, "group:${g.id}"); if (g.weight !in 1..100) err("WEIGHT", "group:${g.id}", "weight must be 1..100"); if (s.items.none { it.group == g.id }) warn("UNUSED", "group:${g.id}", "no items") }
            if (s.threshold != null && s.threshold < 0) err("THRESHOLD", "scoring.threshold", "negative")
        }

        // ---- PPE references ----
        p.precautionDefs.forEach { d -> d.ppe.filter { id -> p.ppe.none { it.id == id } }.forEach { err("REF", "precaution:${d.id}", "unknown PPE $it") } }
        p.patientMessages.forEach { if (RouteId.of(it.route) == null) err("ROUTE", "message:${it.route}", "unknown route") }

        // ---- provenance / approval (clinical only) ----
        if (p.kind == PolicyKind.CLINICAL) {
            if (p.sources.isEmpty()) err("PROVENANCE", "sources", "clinical package must cite official source documents")
            p.sources.forEach { if (it.sha256.isNullOrBlank()) warn("PROVENANCE", "source:${it.documentId}", "source document hash missing") }
            if (p.approval == null) err("APPROVAL", "approval", "external approval metadata missing")
            if (p.emergency == null) err("EMERGENCY", "emergency", "approved emergency guidance missing")
            if (p.expectedCases.isEmpty()) err("TEST_CASES", "expectedCases", "versioned expected-output cases required")
        }

        // ---- dates ----
        val dates = dateStatus(p, f)

        // ---- expected-output replay (deterministic) ----
        if (f.none { it.severity == Severity.ERROR }) {
            val engine = PolicyEngine(p, hash)
            p.expectedCases.forEach { c ->
                val e = engine.evaluate(c.answers)
                if (e.urgent.name != c.urgent) err("CASE_MISMATCH", "case:${c.id}", "urgent ${e.urgent} != ${c.urgent}")
                if (e.destination?.key != c.destination) err("CASE_MISMATCH", "case:${c.id}", "destination ${e.destination?.key} != ${c.destination}")
                if (e.score != c.score) err("CASE_MISMATCH", "case:${c.id}", "score ${e.score} != ${c.score}")
                if (e.completeness.complete != c.complete) err("CASE_MISMATCH", "case:${c.id}", "complete ${e.completeness.complete} != ${c.complete}")
            }
        }
        return ValidationReport(p.policyId, p.version, p.kind, hash, f, trustStatus, dates)
    }

    private fun dateStatus(p: PolicyPackage, f: MutableList<Finding>): DateStatus {
        val from = p.effectiveFrom?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: run { f += Finding(Severity.ERROR, "DATE", "effectiveFrom", "unparseable"); return DateStatus.INVALID } }
        val to = p.expiresOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: run { f += Finding(Severity.ERROR, "DATE", "expiresOn", "unparseable"); return DateStatus.INVALID } }
        if (from != null && to != null && to.isBefore(from)) { f += Finding(Severity.ERROR, "DATE", "expiresOn", "before effectiveFrom"); return DateStatus.INVALID }
        val now = today()
        return when {
            from == null && to == null -> if (p.kind == PolicyKind.CLINICAL) { f += Finding(Severity.ERROR, "DATE", "dates", "clinical package must define effective dates"); DateStatus.INVALID } else DateStatus.UNSPECIFIED
            from != null && now.isBefore(from) -> DateStatus.NOT_YET_EFFECTIVE
            to != null && now.isAfter(to) -> DateStatus.EXPIRED
            else -> DateStatus.VALID
        }
    }
}
