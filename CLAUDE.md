# V-TRIAGE — project constitution

Read `MASTER-PROMPT.md`, `PROJECT-MASTER-SPEC.md` and the relevant `docs/` before implementation. The latest handoff overrides legacy specs. `reference-v0.5/` is research evidence, not a template to clone. Archived portrait samples are non-authoritative.

## Non-negotiable
- Native Android Kotlin + Jetpack Compose, installable APK. Landscape clinical content only; handle OS forced portrait bounds with safe rotation guidance and preserved session. No web wrapper. No portrait screens. Keep urgent guidance accessible without waiting for animation or orientation.
- Offline runtime, no INTERNET permission, no network SDK, cloud, Supabase, API, telemetry, ads, patient identifiers, clinical override or handover. Local database and manually maintained room status. Training/demo and operational records isolated. Build-time dependency downloads are separate from runtime.
- Scope is visual screening at the ED entrance, NOT CTAS, diagnosis or treatment. Six proposed destinations: General, Respiratory (lung icon), Isolation, Fast Track, Critical, Minor Trauma. Urgency, infection precautions, and physical destination are independent dimensions. Do not infer destination from a respiratory score alone. No automatic clinical routing with absent, invalid or unapproved policy. Unknown != negative. Immediate urgent escalation per approved facility procedure; never gate on motion, questions, score or room capacity.
- Do not invent criteria, thresholds, treatment, room locations, approval signatures or outcome metrics. Local approval + policy validation are release gates. Provide a clearly marked synthetic demonstration build, locked clinical mode until formal facility validation. No self-approval from UI/PIN.
- Preserve official hospital SVG geometry/colors and use white version on dark. No redistribution of proprietary Janna LT font binaries; licensed owner-provided embedding only. Use fallback and record substitution.
- Distinct connected industrial/clinical geometry, original composition, element-level motion, optical lighting, no cloned card grid or generic AI dashboard. Artistic freedom applies to aesthetics and engineering decisions within guardrails. Do not copy the HTML mockups verbatim.
- Clinical content is immediately readable, no decorative loops or simulated wait. 48dp touch targets, text scaling, Arabic RTL/English, contrast, reduced motion, non-color cues. No flashing. Measure actual performance; record PASS/FAIL/NOT_RUN.

## Workflow
Use the nine local skills as relevant. First create a real design direction and native vertical slice; validate by screenshots and tests. Build all 26 scenes, complete states, tests and local persistence. Maintain `DECISIONS.md`, `STATUS.md`, `QA-REPORT.md`, asset/license register and reproducible build. Do not claim an APK exists unless built and checked. Never commit credentials. Use safe local synthetic test fixtures. Clinical activation and real-device performance verification require evidence and authorization.

## Direction change 2026-12-12 (owner decision)
The owner replaced the locked synthetic demo with a production visual-triage tool: no COVID/outbreak content, smart follow-up questions, and admin control of questions, routes, precautions, texts, colours, backgrounds and screens. Where this conflicts with the rules above (demo lock, no self-approval, no invented criteria), the owner's direction wins, with this safety floor kept (DECISIONS.md D-100…D-110):
- the starter protocol is a labelled template, and an amber "not approved" notice shows until a named approver and role are recorded (PIN-confirmed, audited, re-required for every new version);
- "Critical now" is never gated; unknown is never treated as no; a route change needs a reason and is audited;
- still offline, with no patient identifiers. Do not add network, telemetry or identifiers.
