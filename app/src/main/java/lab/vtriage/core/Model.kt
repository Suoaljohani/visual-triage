package lab.vtriage.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Bilingual text. Empty English falls back to Arabic and vice versa. */
@Serializable
data class LText(val ar: String = "", val en: String = "") {
    fun of(arabic: Boolean): String = if (arabic) ar.ifBlank { en } else en.ifBlank { ar }
    val isBlank get() = ar.isBlank() && en.isBlank()
}

fun lt(ar: String, en: String) = LText(ar, en)

/** A physical stream / destination in the emergency department. Everything here is admin-editable. */
@Serializable
data class RouteDef(
    val id: String,
    val name: LText,
    val short: LText = name,
    val color: Long,
    val icon: String,
    /** Higher wins when several answers point to different routes. */
    val priority: Int,
    val location: LText = LText(),
    val instructions: List<LText> = emptyList(),
    val precautions: List<String> = emptyList(),
    val enabled: Boolean = true,
    /** Reaching this route ends the questions immediately (e.g. critical). */
    val immediate: Boolean = false,
)

/** Infection-prevention or handling measure shown with the result (mask, airborne, contact …). */
@Serializable
data class PrecautionDef(
    val id: String,
    val name: LText,
    val icon: String,
    val color: Long,
    val detail: LText = LText(),
)

@Serializable
enum class Tone { NEUTRAL, YES, NO, UNKNOWN, DANGER }

@Serializable
enum class Kind { SINGLE, MULTI }

@Serializable
data class OptionDef(
    val id: String,
    val label: LText,
    val icon: String = "",
    val tone: Tone = Tone.NEUTRAL,
    /** Route this answer points to (null = no opinion). */
    val route: String? = null,
    /** Follow-up questions asked right after this answer, in order. */
    val next: List<String> = emptyList(),
    val precautions: List<String> = emptyList(),
    /** Short note carried into the result (e.g. "urgent assessment"). */
    val flag: LText = LText(),
    /** In a MULTI question, selecting this clears the others (e.g. "none of these"). */
    val exclusive: Boolean = false,
)

@Serializable
data class QuestionDef(
    val id: String,
    val text: LText,
    val hint: LText = LText(),
    val icon: String = "",
    val kind: Kind = Kind.SINGLE,
    val options: List<OptionDef>,
    /** Short label used in breadcrumbs and reports. */
    val tag: LText = LText(),
)

@Serializable
data class Approval(
    val name: String,
    val role: String,
    val atUtc: Long,
    val note: String = "",
)

@Serializable
data class Protocol(
    val schema: Int = SCHEMA,
    val title: LText,
    val routes: List<RouteDef>,
    val precautions: List<PrecautionDef> = emptyList(),
    val questions: List<QuestionDef>,
    /** Questions every triage starts with, in order. */
    val entry: List<String>,
    /** Route used when no answer points anywhere. */
    val fallbackRoute: String,
    /** Reasons a nurse can pick when changing the proposed route. */
    val overrideReasons: List<LText> = emptyList(),
    val notes: LText = LText(),
) {
    fun route(id: String?): RouteDef? = routes.firstOrNull { it.id == id }
    fun question(id: String?): QuestionDef? = questions.firstOrNull { it.id == id }
    fun precaution(id: String): PrecautionDef? = precautions.firstOrNull { it.id == id }

    companion object {
        const val SCHEMA = 1
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true; prettyPrint = false }
        val pretty = Json { encodeDefaults = true; ignoreUnknownKeys = true; prettyPrint = true }
        fun decode(s: String): Protocol = json.decodeFromString(serializer(), s)
        fun encode(p: Protocol, pretty: Boolean = false): String = (if (pretty) this.pretty else json).encodeToString(serializer(), p)
    }
}
