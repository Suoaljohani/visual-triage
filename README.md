# الفرز البصري · Visual Triage (v1.0.1)

Runs on **Android 6.0 (API 23) or later**, landscape.
A second build, **Visual Triage 4.4** (`:legacy`, package `app.vtriage.triage.kitkat`), runs on **Android 4.4 (API 19)** as a bridge for older entrance tablets. It uses the same engine and protocol format, and protocols move between the two builds with Admin → Export/Import JSON (DECISIONS D-112 to D-118).

A native Android app (Kotlin + Jetpack Compose, landscape) for the **visual-triage nurse at the emergency-department entrance**. It asks a few smart questions, where every answer decides which questions come next, and proposes one of the routes: **Critical, Isolation, Respiratory, Minor trauma, Fast track, General**. Precautions such as masks or airborne/contact isolation are shown separately from the route.

- **Ready on first launch** with a starter protocol (a template). The facility reviews it, edits it in **Admin**, and records its approval there. Until an approval is recorded, an amber notice stays visible.
- **"Critical now"** is one tap from Home and from every question. It is never gated by questions or capacity.
- **Admin (PIN)** can edit everything:
  - questions, answers and follow-ups (a question tree);
  - routes: name, colour, icon, priority, location, instructions, precautions;
  - precautions and route-change reasons;
  - look: theme presets, light/dark, colours, background colour, gradient or image, logo, corner radius, text size, density, motion level and speed, haptics;
  - Home blocks and option columns;
  - every interface text.
  
  Every change goes through **validation, then Publish (a new version)**, and any earlier version can be restored. Admin also has approval, encrypted backup/restore, retention, PIN and audit log.
- **History and reports:** the record of each case (answers, route, any change and its reason, duration), plus counts by route and by hour, with PDF/Excel export.
- **Offline by construction:** no INTERNET permission, no network SDK, no telemetry, no patient identifiers.

Not CTAS, diagnosis or treatment. The app supports the nurse's decision and does not replace clinical judgement.

Evidence and decisions: [STATUS.md](STATUS.md) · [QA-REPORT.md](QA-REPORT.md) · [DECISIONS.md](DECISIONS.md) (D-100+) · [DESIGN-DIRECTION.md](DESIGN-DIRECTION.md) · [ASSET-REGISTER.md](ASSET-REGISTER.md) · captures in `design/captures/`.

## Build
JDK 17+ (21 used), Android SDK 36. Gradle downloads dependencies at **build time only**.
```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true   # engine/data tests + screenshots into design/captures/
./gradlew :app:lintDebug :app:assembleDebug :app:assembleRelease
./gradlew :core:test :legacy:testDebugUnitTest :legacy:assembleRelease          # Android 4.4 build
```
The release build is R8-minified and signed with the **debug key** for direct installation. A facility release key is never stored in this repository.

**Optional licensed typeface:** put the owner-provided `JannaLT-Regular.ttf` and `JannaLT-Bold.ttf` in `app/src/main/assets/licensed-fonts/` (the 4.4 build reads the same folder). They are never committed; without them the system font is used.

## Layout
```
core/src/main/kotlin/lab/vtriage/core/   protocol model, smart engine, flow state machine, starter, validator (shared)
legacy/src/main/java/lab/vtriage/legacy/ Android 4.4 build: Views UI, SQLite store, settings/PIN, Excel export
app/src/main/java/lab/vtriage/
  data/      Room (records, protocol versions, route status, audit), prefs/appearance, backup, export, PIN
  feature/   home, triage (questions → result → saved), history, reports, admin (editors, look, governance)
  ui/        theme (presets, palette, type), kit (components, motion, haptics), icons
app/src/test/  DataTest, ScreenShots (Robolectric + Roborazzi), GlyphExport (icons for the 4.4 build)
core/src/test/ EngineTest, FlowTest · legacy/src/test/ LegacyTest
```

## Sources used for the starter template and the workflow
- Victoria DH, *Optimising the fast track model* (2025): https://health.vic.gov.au/sites/default/files/2025-04/optimising-the-fast-track-model.pdf
- NHS England, *Guidance for emergency departments: initial assessment*: https://www.england.nhs.uk/guidance-for-emergency-departments-initial-assessment/
- NHS England, *Principles for clinical streaming in A&E*: https://www.england.nhs.uk/wp-content/uploads/2017/07/principles-for-clinical-streaming-ae-department.pdf
- NYC DOHMH, *Job action sheet: triage*: https://www.nyc.gov/assets/doh/downloads/pdf/em/job-action-triage.pdf
- HSE Ireland, *Infection prevention and control at triage*: https://www.hse.ie/eng/services/publications/clinical-strategy-and-programmes/emp-hcai-infection-prevention-and-control-at-triage.pdf
- JMIR 2025, article e69528: https://www.jmir.org/2025/1/e69528/PDF

They informed the structure (danger signs first, streaming to fast track and minor injuries, an IPC screen at the door). **No thresholds or criteria in the template are facility-approved.**
