package lab.vtriage.ui.passport

import lab.vtriage.ui.motion.Dur

/**
 * ELEMENT PASSPORT REGISTRY — the single source for every meaningful, test-tagged element.
 *
 * Shared data lives on [Family] (material, light, motion, reduced-motion, touch, RTL rule); an instance adds only
 * its scene, parent anchor, relationship and functional reason, plus overrides. `PassportRegistryTest` proves that
 * every `Modifier.passport(id)` in the source resolves here and every entry here is used in the source, and writes
 * the machine-readable export `design/passports.json`. Numbers are design values, NOT measurements.
 */
enum class Curve(val bezier: List<Double>) {
    PRECISION(listOf(0.2, 0.0, 0.0, 1.0)), SNAP(listOf(0.16, 1.0, 0.3, 1.0)), GLIDE(listOf(0.4, 0.0, 0.2, 1.0)), EXIT(listOf(0.4, 0.0, 1.0, 1.0)), NONE(emptyList())
}

data class Motion(
    val trigger: String,
    val durationMs: Int,
    val curve: Curve,
    val property: String,
    val from: String = "—",
    val to: String = "—",
    val pulseCount: Int = 0,
    val interruption: String = "retarget from current value",
    val reduced: String = "instant end state, same meaning",
) {
    init { require(pulseCount in 0..2) { "pulses are bounded" }; require(durationMs <= 900) { "no motion over the 900ms assembly ceiling" } }
    companion object { val STATIC = Motion("none", 0, Curve.NONE, "none", interruption = "n/a", reduced = "identical") }
}

enum class Family(
    val role: String,
    val material: String,
    val light: String,
    val minTouchDp: Int?,
    val rtl: String,
    val motion: Motion,
) {
    CHROME("persistent header/back/mode/emergency", "ground + 1dp rule", "edge light at the rule only", 48, "mirrors; logo and medical glyphs never mirrored",
        Motion.STATIC),
    EMERGENCY("never-gated escalation", "critical tint surface, 2dp critical outline", "none (no glow, no flash)", 48, "mirrors",
        Motion("tap", 0, Curve.NONE, "visibility", "hidden", "shown at t=0", interruption = "n/a", reduced = "identical (already instant)")),
    KEY("primary/secondary action", "raised plate, chamfer family", "upper logical-start edge light, 0.06→0.20", 48, "mirrors; icon on the logical start",
        Motion("press", Dur.PRESS, Curve.PRECISION, "scale+edge", "1.00 / glow .06", "0.97 / glow .20", interruption = "release recovers in ${Dur.RELEASE}ms", reduced = "no scale; colour state only")),
    CHOICE("answer / segment / filter", "sunk plate; selected = brand-soft fill + check glyph", "none", 48, "mirrors; order follows reading direction",
        Motion("select", Dur.CHOICE, Curve.PRECISION, "fill+border", "idle", "selected")),
    LEDGER("read-only label/value rows", "plane, hairline dividers", "none", null, "mirrors; Latin/number tokens are Unicode isolates",
        Motion.STATIC),
    INSTRUMENT("measurement or structure (gauge, rail, axis, bars, graph)", "drawn geometry on plane", "edge light only on the live datum", null, "geometry mirrors with reading direction",
        Motion("data change", Dur.RAIL, Curve.PRECISION, "geometry", "previous value", "new value", interruption = "retarget; never animates from a false value")),
    GATE("result destination gate", "route-tinted plane; none = dashed warn outline", "route colour edge", null, "mirrors; lung/route glyph never mirrored",
        Motion("result formed", Dur.RESULT, Curve.SNAP, "edge+glyph", "rule colour", "route colour", interruption = "content readable at t=0; only the edge animates")),
    FIGURE("explanatory figure (PPE body, room plan)", "line drawing, 1.5dp stroke", "none", 48, "figure mirrors; anchors follow",
        Motion("selection", Dur.FOCUS, Curve.PRECISION, "anchor emphasis", "rule", "brand")),
    CONTAINER("scrollable region / list / scene body", "ground", "none", null, "mirrors",
        Motion("scroll", 0, Curve.NONE, "scroll edge fade 18dp", interruption = "n/a", reduced = "identical")),
    TEXT("reading text", "none", "none", null, "direction of its own language", Motion.STATIC),
    FIELD("text input", "sunk plate, 1dp rule; warn border when invalid", "none", 48, "field direction follows the language being typed",
        Motion.STATIC),
    NOTICE("status chip / lock / provenance", "outlined chip; demo = neutral hatch", "none", null, "mirrors",
        Motion.STATIC),
    SCENE("whole-scene root", "ground", "none", null, "mirrors",
        Motion("navigate", Dur.SCENE, Curve.GLIDE, "alpha", "0", "1", interruption = "cancel/retarget on rapid back", reduced = "cut")),
}

data class Passport(
    val id: String,
    val scene: String,
    val family: Family,
    val parent: String,
    val relation: String,
    val reason: String,
    val semantics: String,
    val dynamic: Boolean = false,
    val motion: Motion? = null,
)

object Passports {
    private fun p(scene: String, id: String, f: Family, parent: String, relation: String, reason: String, sem: String, motion: Motion? = null) =
        Passport(id, scene, f, parent, relation, reason, sem, dynamic = id.endsWith("."), motion = motion)

    val all: List<Passport> = listOf(
        // ── chrome (every scene)
        p("ALL", "chrome.back", Family.CHROME, "header.start", "navigation", "Return to the previous scene, restoring its state", "button: back"),
        p("ALL", "chrome.title", Family.CHROME, "header.start", "label", "Scene code + name: where am I", "heading"),
        p("ALL", "chrome.mode-badge", Family.NOTICE, "header.end", "status", "Demo / training / clinical locked / admin: which data world this is", "status text"),
        p("ALL", "chrome.escalate", Family.EMERGENCY, "header.end", "action", "Immediate escalation reachable from every scene; never gated", "button: escalate now"),
        p("ALL", "emergency.overlay", Family.EMERGENCY, "root", "modal", "Static facility-procedure instruction at t=0", "dialog; live region"),
        p("ALL", "emergency.close", Family.KEY, "emergency.overlay", "action", "Dismiss the instruction", "button: close"),
        p("ALL", "guard.portrait", Family.SCENE, "root", "guard", "OS forced portrait: rotate guidance + escalate, session preserved", "text + button"),
        // ── S01 / S02
        p("S01", "opening.root", Family.SCENE, "root", "scene", "Opening identity; skippable assembly", "group"),
        p("S01", "opening.continue", Family.KEY, "opening.root", "action", "Continue to home at any time", "button",
            Motion("enter", Dur.ASSEMBLY, Curve.GLIDE, "alpha+translate", "0 / 12dp", "1 / 0", reduced = "shown immediately; usable at t=0")),
        p("S01", "brand.hospital-mark", Family.FIGURE, "opening.root", "identity", "Official hospital mark, unmodified geometry/colour; white on dark", "image: hospital logo"),
        p("S02", "home.start-gate", Family.SCENE, "home.datum", "composition", "Start threshold: the single next action", "group"),
        p("S02", "home.start-demo", Family.KEY, "home.start-gate", "action", "Begin a synthetic demonstration screening", "button"),
        p("S02", "home.start-clinical", Family.KEY, "home.start-gate", "action", "Begin clinical screening (only with a validated active policy)", "button"),
        p("S02", "home.clinical-locked", Family.NOTICE, "home.start-gate", "status", "Why clinical mode is locked; no self-approval path", "text"),
        p("S02", "home.datum", Family.INSTRUMENT, "home.start-gate", "preview", "The passage datum previewed before entering", "none (decorative preview, hidden from a11y)"),
        p("S02", "home.directory", Family.CONTAINER, "home", "navigation", "Directory of operational scenes", "list"),
        p("S02", "home.dir.", Family.KEY, "home.directory", "navigation", "One directory entry per destination scene", "button"),
        // ── S03–S07 screening (S04 exposure and S05 symptoms share the ask scene; S06 = score/review or blocked)
        p("S03", "rail.passage", Family.INSTRUMENT, "screening", "progress", "Passage rail: where the screening is, which steps remain", "progress description",
            Motion("step", Dur.RAIL, Curve.PRECISION, "datum position", "previous step", "current step")),
        p("S03", "screening.urgent-strip", Family.EMERGENCY, "screening", "status", "Urgent red flag answered: escalation instruction at t=0", "live region (assertive)"),
        p("S03", "age.axis", Family.INSTRUMENT, "screening", "answer", "Age bands from policy laid on one axis", "radio group"),
        p("S03", "age.band.", Family.CHOICE, "age.axis", "answer", "One policy age band", "radio button"),
        p("S03", "age.unknown", Family.CHOICE, "age.axis", "answer", "Unknown age, detached from the axis (unknown ≠ a band)", "radio button"),
        p("S04-S05", "ask.prompt", Family.TEXT, "ask.subject-well", "prompt", "The question being asked, in the UI language", "heading"),
        p("S04-S05", "ask.subject-well", Family.SCENE, "screening", "composition", "Question well: prompt + section context", "group"),
        p("S04-S05", "ask.answers", Family.CONTAINER, "ask.subject-well", "answers", "Yes / no / unknown answers", "radio group"),
        p("S04-S05", "ask.answer.", Family.CHOICE, "ask.answers", "answer", "One answer code", "radio button"),
        p("S04-S05", "ask.branch-map", Family.INSTRUMENT, "ask.subject-well", "structure", "Which questions this answer opens (real appliesWhen edges)", "text summary"),
        p("S06", "review.ledger", Family.LEDGER, "screening", "review", "All answers before result; tap to change", "list"),
        p("S06", "review.row.", Family.LEDGER, "review.ledger", "answer", "One recorded answer", "button: change"),
        p("S06", "review.score-gauge", Family.INSTRUMENT, "review.ledger", "measurement", "Policy score vs policy threshold; unknown hatched", "progress: value/threshold or not computed"),
        p("S06", "review.completeness", Family.NOTICE, "review.ledger", "status", "Missing/unknown answers named", "text"),
        p("S06", "review.show-result", Family.KEY, "review.ledger", "action", "Form the result", "button"),
        p("S06", "blocked.body", Family.SCENE, "screening", "guard", "Clinical policy absent/invalid: fail closed, no route", "text"),
        p("S07", "result.gate.", Family.GATE, "result", "outcome", "Proposed destination with its own glyph", "heading: destination"),
        p("S07", "result.gate.none", Family.GATE, "result", "outcome", "No destination proposed (indeterminate/incomplete): never a default", "heading"),
        p("S07", "result.ledger", Family.LEDGER, "result", "explanation", "Urgency, precautions, score and evidence as independent rows", "list"),
        p("S07", "result.urgency", Family.LEDGER, "result.ledger", "outcome", "Urgency status (independent of destination)", "text"),
        p("S07", "result.precautions", Family.LEDGER, "result.ledger", "outcome", "Infection precautions (independent of destination)", "text"),
        p("S07", "result.score", Family.LEDGER, "result.ledger", "measurement", "Score/threshold, or 'not computed'", "text"),
        p("S07", "result.completeness", Family.LEDGER, "result.ledger", "status", "Complete / incomplete", "text"),
        p("S07", "result.evidence", Family.LEDGER, "result.ledger", "trace", "Rules matched / not matched / indeterminate", "list"),
        p("S07", "result.policy", Family.LEDGER, "result.ledger", "provenance", "Policy id, version and hash used", "text"),
        p("S07", "result.actions", Family.CONTAINER, "result", "actions", "PPE, instructions, confirm", "group"),
        p("S07", "result.confirm", Family.KEY, "result.actions", "action", "Confirm and store the record (idempotent)", "button"),
        // ── S08 / S09
        p("S08", "ppe.figure", Family.FIGURE, "ppe.ledger", "explanation", "Body schematic with leader lines to each PPE zone", "image + selectable anchors"),
        p("S08", "ppe.ledger", Family.LEDGER, "S08", "content", "PPE items from the policy, filtered by precautions", "list"),
        p("S09", "instr.routes", Family.CONTAINER, "S09", "selection", "Destination whose instruction is shown", "radio group"),
        p("S09", "instr.plane", Family.SCENE, "S09", "presentation", "Patient-facing plane in the patient's language", "group"),
        p("S09", "instr.text", Family.TEXT, "instr.plane", "content", "Policy instruction text, scalable 85–160%", "text"),
        // ── S10 / S11
        p("S10", "rooms.plan", Family.FIGURE, "S10", "spatial", "Illustrative plan; status is manual and never changes screening", "group"),
        p("S10", "rooms.room.", Family.KEY, "rooms.plan", "spatial", "One area: id, name, state glyph", "button: name, state",
            Motion("state change", Dur.ROOM, Curve.PRECISION, "tone", "previous state tone", "new state tone")),
        p("S10", "rooms.legend", Family.LEDGER, "rooms.plan", "key", "State glyph key with counts", "list"),
        p("S11", "room.plate", Family.LEDGER, "S11", "identity", "Selected area, its route relation and state", "group"),
        p("S11", "room.set.", Family.CHOICE, "room.plate", "action", "Set a manual state (coded reason, audited)", "button"),
        p("S11", "room.events", Family.LEDGER, "S11", "history", "Last 30 state changes", "list"),
        // ── S12–S15
        p("S12", "records.dataset", Family.CHOICE, "S12", "filter", "Clinical vs training dataset (never mixed)", "radio group"),
        p("S12", "records.span", Family.CHOICE, "S12", "filter", "Time span", "radio group"),
        p("S12", "history.list", Family.CONTAINER, "S12", "list", "Records on a time datum", "list"),
        p("S13", "detail.summary", Family.LEDGER, "S13", "record", "Read-only record summary", "list"),
        p("S13", "detail.answers", Family.LEDGER, "S13", "record", "Recorded answers + rule trace", "list"),
        p("S14", "analytics.figures", Family.LEDGER, "S14", "counts", "Descriptive counts only", "list"),
        p("S14", "analytics.bars", Family.INSTRUMENT, "S14", "counts", "Counts by proposed destination", "list: label, count",
            Motion("data", Dur.CHART, Curve.PRECISION, "bar length", "0", "count/max")),
        p("S14", "analytics.export", Family.KEY, "S14", "navigation", "Export this exact snapshot", "button"),
        p("S15", "export.snapshot", Family.LEDGER, "S15", "provenance", "Filter snapshot written into the file", "list"),
        p("S15", "export.pdf", Family.KEY, "S15", "action", "Write a PDF via the system picker", "button"),
        p("S15", "export.xlsx", Family.KEY, "S15", "action", "Write an XLSX via the system picker", "button"),
        // ── S16
        p("S16", "outbreak.lock", Family.NOTICE, "S16", "guard", "Outbreak mode locked without an approved protocol", "text"),
        p("S16", "outbreak.protocol", Family.LEDGER, "S16", "content", "Outbreak protocol supplied by the active signed policy", "text"),
        // ── S17–S19 training
        p("S17", "training.scenarios", Family.CONTAINER, "S17", "list", "Fictional training scenarios", "list"),
        p("S17", "training.scenario.", Family.KEY, "training.scenarios", "navigation", "One scenario", "button"),
        p("S18", "scenario.card", Family.LEDGER, "S18", "content", "Fictional case card", "text"),
        p("S18", "scenario.questions", Family.CONTAINER, "S18", "answers", "Policy questions for the card", "radio groups"),
        p("S18", "scenario.finish", Family.KEY, "S18", "action", "Finish and review", "button"),
        p("S19", "debrief.score", Family.LEDGER, "S19", "outcome", "Synthetic training rubric (not competency)", "text"),
        p("S19", "debrief.answers", Family.LEDGER, "S19", "comparison", "Your answer → what the card shows", "list"),
        // ── S20 / S21
        p("S20", "refs.import", Family.KEY, "S20", "action", "Import a local PDF/text reference", "button"),
        p("S20", "refs.list", Family.CONTAINER, "S20", "list", "Local references (unverified unless in an approved policy)", "list"),
        p("S21", "reader.page", Family.TEXT, "S21", "content", "Rendered page or text", "image/text"),
        // ── S22–S26 admin
        p("S22", "admin.pin.pad", Family.CHOICE, "S22", "input", "PIN keypad (LTR digit rows)", "keypad"),
        p("S22", "admin.pin.cells", Family.INSTRUMENT, "admin.pin.pad", "progress", "Digits entered (non-colour cells)", "text: n of m"),
        p("S22", "admin.pin.enter", Family.KEY, "admin.pin.pad", "action", "Submit PIN", "button"),
        p("S22", "admin.versions", Family.KEY, "S22", "navigation", "Policy versions", "button"),
        p("S22", "admin.editor", Family.KEY, "S22", "navigation", "Draft editor", "button"),
        p("S22", "admin.backup", Family.KEY, "S22", "navigation", "Backup & restore", "button"),
        p("S22", "admin.clear-rooms", Family.KEY, "S22", "action", "Clear the illustrative room plan (audited)", "button"),
        p("S22", "admin.audit", Family.LEDGER, "S22", "history", "Local audit log", "list"),
        p("S23", "editor.new", Family.KEY, "S23", "action", "New draft from the demo policy", "button"),
        p("S23", "editor.view", Family.CHOICE, "S23", "filter", "Graph / list view", "radio group"),
        p("S23", "editor.graph", Family.INSTRUMENT, "S23", "structure", "Question dependency graph (real appliesWhen edges)", "group of buttons"),
        p("S23", "editor.list", Family.CONTAINER, "S23", "structure", "Question list with dependencies", "list"),
        p("S23", "validation.report", Family.LEDGER, "S23", "validation", "Validator report: kind, signature, dates, findings", "list"),
        p("S24", "versions.list", Family.LEDGER, "S24", "list", "Stored packages (immutable)", "list"),
        p("S24", "versions.activate", Family.KEY, "versions.list", "action", "Request activation (validator decides; refused without trust anchor)", "button"),
        p("S24", "versions.activation-result", Family.NOTICE, "versions.list", "status", "Why activation was refused/accepted", "live region"),
        p("S24", "versions.import", Family.KEY, "S24", "action", "Import a package file", "button"),
        p("S25", "settings.lang", Family.CHOICE, "settings.display", "setting", "UI language", "radio group"),
        p("S25", "settings.display", Family.CONTAINER, "S25", "group", "Language, theme, motion", "group"),
        p("S25", "settings.device", Family.CONTAINER, "S25", "group", "Device role, retention, network, version", "group"),
        p("S26", "backup.passphrase", Family.FIELD, "S26", "input", "Passphrase (never stored, ≥12 chars)", "password field"),
        p("S26", "backup.create", Family.KEY, "S26", "action", "Write an encrypted backup", "button"),
        p("S26", "backup.open", Family.KEY, "S26", "action", "Choose a backup to inspect", "button"),
        p("S26", "backup.restore", Family.KEY, "S26", "action", "Verify & restore (rollback on failure)", "button"),
    )

    fun resolve(tag: String): Passport? = all.firstOrNull { it.id == tag } ?: all.filter { it.dynamic && tag.startsWith(it.id) }.maxByOrNull { it.id.length }
}
