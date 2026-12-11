package lab.vtriage.domain.policy

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Typed, declarative policy package. NO executable code, NO eval: predicates are a closed
 * allow-listed set ([Pred]) with bounded depth, evaluated deterministically by [PolicyEngine].
 * Field list follows docs/CLINICAL-AND-POLICY.md "Policy package interface".
 */
const val SUPPORTED_SCHEMA = 1
const val MAX_PRED_DEPTH = 8

@Serializable
enum class PolicyKind {
    /** Facility clinical package. Activatable ONLY with valid signature from a provisioned trust anchor + approval metadata. */
    CLINICAL,
    /** Synthetic fixture with clearly fictional variables. Never activatable for clinical mode. */
    DEMO_FICTIONAL,
}

@Serializable
data class LText(val ar: String, val en: String) {
    fun pick(isAr: Boolean) = if (isAr) ar else en
}

@Serializable
enum class Section { AGE, RED_FLAG, EXPOSURE, SYMPTOM }

object Code {
    const val YES = "yes"
    const val NO = "no"
    const val UNKNOWN = "unknown"
}

/** The six proposed local stream labels. Labels only; eligibility comes from policy rules. */
enum class RouteId(val key: String) {
    GENERAL("general"), RESPIRATORY("respiratory"), ISOLATION("isolation"),
    FAST_TRACK("fast_track"), CRITICAL("critical"), MINOR_TRAUMA("minor_trauma");

    companion object {
        fun of(key: String?): RouteId? = entries.firstOrNull { it.key == key }
    }
}

@Serializable
data class SourceRef(
    val documentId: String,
    val title: String,
    val page: String? = null,
    val section: String? = null,
    val sha256: String? = null,
)

@Serializable
data class ApprovalMeta(
    val approvedBy: String,
    val role: String,
    val approvedOn: String,
    val committee: String? = null,
    val reference: String? = null,
)

@Serializable
data class AgeBand(val id: String, val label: LText)

@Serializable
data class Question(
    val id: String,
    val section: Section,
    val text: LText,
    val help: LText? = null,
    /** Allowed response codes. AGE questions use band ids (+ "unknown"). "not applicable" is never a user response. */
    val responses: List<String>,
    val required: Boolean = true,
    val appliesWhen: Pred? = null,
    val glyph: String? = null,
)

@Serializable
sealed class Pred {
    @Serializable @SerialName("answer")
    data class AnswerIs(val q: String, val anyOf: List<String>) : Pred()

    @Serializable @SerialName("all")
    data class All(val of: List<Pred>) : Pred()

    @Serializable @SerialName("any")
    data class AnyOf(val of: List<Pred>) : Pred()

    @Serializable @SerialName("not")
    data class Not(val p: Pred) : Pred()

    @Serializable @SerialName("scoreAtLeast")
    data class ScoreAtLeast(val value: Int) : Pred()
}

@Serializable
data class ScoreItem(val id: String, val questionId: String, val whenAnswer: String = Code.YES, val weight: Int = 0, val group: String? = null)

/** A group contributes its weight ONCE if any member item matches (grouped symptoms semantics). */
@Serializable
data class ScoreGroup(val id: String, val weight: Int, val label: LText)

@Serializable
data class Scoring(
    val label: LText,
    val items: List<ScoreItem>,
    val groups: List<ScoreGroup> = emptyList(),
    val threshold: Int? = null,
)

@Serializable
data class UrgentRule(val id: String, val `when`: Pred, val label: LText)

@Serializable
data class PrecautionRule(val id: String, val `when`: Pred, val precautions: List<String>)

@Serializable
data class DestinationRule(val id: String, val `when`: Pred, val route: String)

@Serializable
data class Rules(
    val scoring: Scoring? = null,
    val urgent: List<UrgentRule> = emptyList(),
    val precautions: List<PrecautionRule> = emptyList(),
    /** Ordered. First TRUE wins; an UNKNOWN before any TRUE stops evaluation (fail closed). No implicit default route. */
    val destinations: List<DestinationRule> = emptyList(),
    val incompleteGuidance: LText,
)

@Serializable
data class PrecautionDef(val id: String, val label: LText, val ppe: List<String> = emptyList())

@Serializable
enum class PpeZone { HEAD, EYES_FACE, RESPIRATORY, BODY, HANDS }

@Serializable
data class PpeItem(val id: String, val zone: PpeZone, val label: LText, val detail: LText)

@Serializable
data class PatientMessage(val route: String, val text: LText)

@Serializable
data class EmergencyGuidance(val title: LText, val steps: List<LText>)

@Serializable
data class OutbreakProtocol(val id: String, val title: LText, val summary: LText, val validUntil: String? = null)

@Serializable
data class ExpectedCase(
    val id: String,
    val answers: Map<String, String>,
    val urgent: String,
    val destination: String? = null,
    val score: Int? = null,
    val complete: Boolean,
)

@Serializable
data class PolicyPackage(
    val schemaVersion: Int,
    val policyId: String,
    val version: String,
    val kind: PolicyKind,
    val title: LText,
    val issuer: String,
    val facility: String,
    val effectiveFrom: String? = null,
    val expiresOn: String? = null,
    val sources: List<SourceRef> = emptyList(),
    val approval: ApprovalMeta? = null,
    val ageBands: List<AgeBand> = emptyList(),
    val questions: List<Question>,
    val rules: Rules,
    val precautionDefs: List<PrecautionDef> = emptyList(),
    val ppe: List<PpeItem> = emptyList(),
    val patientMessages: List<PatientMessage> = emptyList(),
    val emergency: EmergencyGuidance? = null,
    val outbreak: OutbreakProtocol? = null,
    val expectedCases: List<ExpectedCase> = emptyList(),
)

/** Envelope as imported from disk: payload + detached signature over the canonical payload. */
@Serializable
data class SignedEnvelope(
    val payload: kotlinx.serialization.json.JsonObject,
    val signature: SignatureBlock? = null,
)

@Serializable
data class SignatureBlock(val alg: String, val keyId: String, val value: String)
