# V-TRIAGE: visual screening instrument (synthetic demonstration build)

A native Android (Kotlin + Jetpack Compose) landscape app for **visual screening at the emergency-department entrance**. It proposes one of six physical destinations, with urgency and infection precautions as independent outputs.

> **Not a clinical device.** This build is a clearly marked synthetic demonstration. Clinical mode is locked: no facility policy, signature or approval exists, and the app cannot approve itself. It is not CTAS, diagnosis or treatment.

- **Offline by construction:** no INTERNET permission, no network SDK, no telemetry, no patient identifiers.
- **Status and evidence:** [STATUS.md](STATUS.md) · [QA-REPORT.md](QA-REPORT.md) · [DECISIONS.md](DECISIONS.md) · [DESIGN-DIRECTION.md](DESIGN-DIRECTION.md) · [ASSET-REGISTER.md](ASSET-REGISTER.md) · [design/TRANSITIONS.md](design/TRANSITIONS.md)
- **Project rules:** [CLAUDE.md](CLAUDE.md), [MASTER-PROMPT.md](MASTER-PROMPT.md), [PROJECT-MASTER-SPEC.md](PROJECT-MASTER-SPEC.md), `docs/`

## Build
Requirements: JDK 17+ (21 used here), Android SDK platform 36 and build-tools 36. Gradle downloads its dependencies at **build time only**.

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:testDebugUnitTest                         # 85 JVM tests (policy, data, passports, contrast, screenshots)
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true   # also re-render design/captures/
./gradlew :app:lintDebug
./gradlew :app:assembleDebug :app:assembleRelease        # release is R8-minified and signed with the DEBUG key, for testing only
```

**Optional licensed typeface.** Place the owner-provided `JannaLT-Regular.ttf` and `JannaLT-Bold.ttf` in `app/src/main/assets/licensed-fonts/`. They are never committed. Without them the app uses the system font. Read the licence note in ASSET-REGISTER.md before distributing any APK that contains them.

**Verify an APK.**
```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep uses-permission   # no INTERNET
sha256sum dist/*.apk && cat dist/SHA256SUMS
```

## Layout
```
app/src/main/java/lab/vtriage/
  domain/policy/   policy model, Kleene-logic engine, validator (empty trust store)
  data/            Room (ops + isolated training DB), repos, export (PDF/XLSX), encrypted backup, admin PIN, audit
  feature/         scenes S01–S26
  ui/              theme tokens, motion grammar, glyphs, kit, chrome, passport registry
app/src/test/      policy/data tests, screenshot tests, passport and contrast audits
design/            captures, passports.json (generated), contrast-audit.md (generated), TRANSITIONS.md
tools/             demo-policy generator, SVG→VectorDrawable converter
```
