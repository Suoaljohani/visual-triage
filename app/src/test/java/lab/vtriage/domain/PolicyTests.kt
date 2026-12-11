package lab.vtriage.domain

import java.io.File
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import lab.vtriage.domain.policy.DateStatus
import lab.vtriage.domain.policy.DestinationStatus
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.policy.PolicyKind
import lab.vtriage.domain.policy.PolicyPackage
import lab.vtriage.domain.policy.PolicyValidator
import lab.vtriage.domain.policy.Pred
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.domain.policy.TrustStatus
import lab.vtriage.domain.policy.UrgentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM tests of the deterministic policy engine and the fail-closed validator (demo fixture only). */
class PolicyTests {
    private val text = File("src/main/assets/policy/demo-fictional-policy.json").readText()
    private val validator = PolicyValidator(today = { LocalDate.of(2026, 12, 11) })
    private val parsed = validator.validateEnvelopeText(text)
    private val pkg: PolicyPackage = parsed.second!!
    private val engine = PolicyEngine(pkg, parsed.first.hash!!)

    @Test fun demo_fixture_is_structurally_valid_but_never_clinical() {
        val r = parsed.first
        assertTrue(r.findings.toString(), r.structurallyValid)
        assertEquals(PolicyKind.DEMO_FICTIONAL, r.kind)
        assertEquals(TrustStatus.NOT_APPLICABLE_DEMO, r.trust)
        assertFalse(r.clinicallyActivatable)
    }

    @Test fun every_expected_case_replays() {
        pkg.expectedCases.forEach { c ->
            val e = engine.evaluate(c.answers)
            assertEquals(c.id, c.urgent, e.urgent.name)
            assertEquals(c.id, c.destination, e.destination?.key)
            assertEquals(c.id, c.complete, e.completeness.complete)
            assertEquals(c.id, c.score, e.score)
        }
    }

    @Test fun unknown_red_flag_is_never_treated_as_no() {
        val base = pkg.expectedCases.first { it.id == "c1_general" }.answers
        val e = engine.evaluate(base + ("R1" to "unknown"))
        assertEquals(UrgentStatus.INDETERMINATE, e.urgent)
        assertNull("no default route when a decisive input is unknown", e.destination)
        assertEquals(DestinationStatus.INDETERMINATE, e.destinationStatus)
    }

    @Test fun missing_answers_yield_no_route_and_no_score() {
        val e = engine.evaluate(mapOf("A1" to "demo_adult"))
        assertNull(e.destination)
        assertNull(e.score)
        assertFalse(e.completeness.complete)
    }

    @Test fun branch_question_applies_only_when_condition_holds_and_stale_answers_are_ignored() {
        val ids = { a: Map<String, String> -> engine.applicableQuestions(a).map { it.id } }
        assertFalse("E2" in ids(mapOf("E1" to "no")))
        assertTrue("E2" in ids(mapOf("E1" to "yes")))
        // E2 answered yes, then E1 changed to no → E2 no longer applies and cannot drive isolation
        val c5 = pkg.expectedCases.first { it.id == "c5_isolation" }.answers
        val e = engine.evaluate(c5 + ("E1" to "no"))
        assertTrue(e.destination != RouteId.ISOLATION)
    }

    @Test fun grouped_items_count_once() {
        val c2 = pkg.expectedCases.first { it.id == "c2_resp" }.answers
        val both = engine.evaluate(c2 + ("S2" to "yes") + ("S4" to "yes")).score
        val one = engine.evaluate(c2 + ("S2" to "no") + ("S4" to "yes")).score
        assertEquals(one, both)
    }

    @Test fun urgency_destination_precautions_are_independent_outputs() {
        val c3 = engine.evaluate(pkg.expectedCases.first { it.id == "c3_critical" }.answers)
        assertEquals(UrgentStatus.ESCALATE, c3.urgent)
        val c2 = engine.evaluate(pkg.expectedCases.first { it.id == "c2_resp" }.answers)
        assertEquals(UrgentStatus.NONE_IDENTIFIED, c2.urgent)
        assertTrue(c2.precautions.isNotEmpty())
    }

    // ------------------------------------------------------------------ validator: fail closed
    private fun mutate(f: (JsonObject) -> JsonObject): String {
        val env = validator.json.parseToJsonElement(text).jsonObject
        return JsonObject(env + ("payload" to f(env.getValue("payload").jsonObject))).toString()
    }

    @Test fun malformed_file_is_rejected_without_throwing() {
        val (r, p) = validator.validateEnvelopeText("{ not json")
        assertNull(p); assertFalse(r.structurallyValid); assertEquals("MALFORMED", r.findings.first().code)
    }

    @Test fun unknown_fields_are_rejected() {
        val (r, p) = validator.validateEnvelopeText(mutate { JsonObject(it + ("surprise" to JsonPrimitive(1))) })
        assertNull(p); assertFalse(r.structurallyValid)
    }

    @Test fun forward_or_cyclic_dependency_is_an_error() {
        val bad = pkg.copy(questions = pkg.questions.map { if (it.id == "A1") it.copy(appliesWhen = Pred.AnswerIs("C1", listOf("yes"))) else it })
        val r = validator.validate(bad, "h", TrustStatus.NOT_APPLICABLE_DEMO)
        assertTrue(r.findings.any { it.code == "CYCLE_OR_FORWARD" })
    }

    @Test fun clinical_package_without_signature_or_trust_cannot_activate() {
        val asClinical = mutate { JsonObject(it + ("kind" to JsonPrimitive("CLINICAL"))) }
        val r = validator.validateEnvelopeText(asClinical).first
        assertFalse(r.clinicallyActivatable)
        assertTrue(r.trust == TrustStatus.UNSIGNED)
        val signed = validator.json.parseToJsonElement(asClinical).jsonObject.let {
            JsonObject(it + ("signature" to buildJsonObject { put("alg", JsonPrimitive("ES256")); put("keyId", JsonPrimitive("k1")); put("value", JsonPrimitive("AAAA")) }))
        }.toString()
        val r2 = validator.validateEnvelopeText(signed).first
        assertEquals(TrustStatus.NO_TRUST_ANCHOR, r2.trust)
        assertFalse(r2.clinicallyActivatable)
    }

    @Test fun expired_package_is_flagged() {
        val r = validator.validateEnvelopeText(mutate { JsonObject(it + ("expiresOn" to JsonPrimitive("2020-01-01"))) }).first
        assertEquals(DateStatus.EXPIRED, r.dates)
        assertFalse(r.clinicallyActivatable)
    }

    @Test fun tampered_payload_changes_hash() {
        val h1 = parsed.first.hash
        val h2 = validator.validateEnvelopeText(mutate { JsonObject(it + ("version" to JsonPrimitive("9.9.9"))) }).first.hash
        assertTrue(h1 != h2)
    }

    @Test fun historical_candidate_weights_are_not_in_the_build() {
        // The legacy candidate model (exposure 3 / fever 4 / cough 4 / dyspnea 4 / threshold 4) must not be loaded.
        val src = File("src/main").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "json") }.joinToString("\n") { it.readText() }
        assertFalse(Regex("(?i)\"?fever\"?\\s*[:=]\\s*4").containsMatchIn(src))
        assertFalse(Regex("(?i)dyspn").containsMatchIn(src))
    }
}
