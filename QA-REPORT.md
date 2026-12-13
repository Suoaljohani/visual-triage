# QA report: Visual Triage 1.0.1

Date: 2026-12-13. Environment: Linux cloud container, JDK 21, Gradle 8.14.3, AGP 8.13.2, Kotlin 2.2.21, SDK 36 / build-tools 36.0.0. **No KVM, so no emulator.** Every PASS below came from a command run here.

## Summary
| Gate | Result |
|---|---|
| Kotlin compile | PASS |
| JVM + Robolectric tests | **PASS: 47 tests, 0 failures** (EngineTest 20, DataTest 5, ScreenShots 22) |
| Android Lint (debug) | PASS: 0 errors, 36 warnings, mostly newer-version notices for dependencies and Gradle; also VectorPath (long paths in the official logo, kept unchanged), DiscouragedApi (fixed landscape), ObsoleteSdkInt and UseKtx. A BidiSpoofing error was fixed by writing the isolate characters as escapes |
| `assembleDebug`, `assembleRelease` (R8 + resource shrink) | PASS |
| `apksigner verify` | PASS (v1 + v2), both APKs; release is signed with the debug key |
| Package / version | `app.vtriage.triage` 1.0.1 (11), label الفرز البصري / Visual Triage, **minSdk 23** (Android 6.0+), target 36 |
| Signature schemes for old Android (`apksigner verify --min-sdk-version 23`) | PASS: v1 (JAR) + v2 on both APKs. In 1.0.0 the APK was v2-only with minSdk 26, which gave "problem parsing the package" on a facility tablet |
| Launcher icon below API 26 | PASS: `mipmap/ic_launcher` (default config) plus `anydpi-v26` adaptive icon present in both APKs |
| Lint NewApi with minSdk 23 (`java.time` via desugaring) | PASS: no NewApi/InlinedApi findings |
| Install on Android 6/7 | **NOT_RUN** (no device here) |
| No INTERNET / network permission (aapt2 badging) | PASS: only VIBRATE (plus the AndroidX dynamic-receiver permission) |
| R8 keeps serializers (dexdump) | PASS: Protocol, RouteDef, QuestionDef, OptionDef, Appearance, BackupContent, TriageEntity … `$$serializer` present |
| COVID/MERS/travel content absent from the starter | PASS (EngineTest) |
| PDF export | **NOT_RUN** (`PdfDocument` has no host implementation under Robolectric) |
| Install, launch, real touch, TalkBack, rotation, process death | **NOT_RUN** (no device) |
| Performance: startup, frame timing, memory | **NOT_RUN** (no device) |
| Motion on device (including battery saver with animations off) | **NOT_RUN**. Mid-animation frames are captured in Robolectric (30_*, 31_*) |
| Clinical validation / facility approval | **NOT_RUN**. This is the facility's responsibility (Admin → Approval) |

## Android 4.4 build (`:legacy`, `app.vtriage.triage.kitkat` 1.0.1-kitkat, versionCode 11)
| Gate | Result |
|---|---|
| Kotlin compile, `assembleDebug`, `assembleRelease` (R8 + resource shrink) | PASS |
| Tests | **PASS: core 25 (EngineTest 20, FlowTest 5); legacy 3 (store round trip, AR scenes, EN light + admin scenes); main app 28** |
| Lint (debug) | PASS: **0 errors**, 9 warnings (fixed orientation, `getIdentifier` for protocol icon keys, duplicate icon PNGs for alias keys, custom view constructor, string concatenation). **No NewApi with minSdk 19** |
| `aapt2 dump badging` | PASS: minSdkVersion 19, targetSdk 36, only VIBRATE (no INTERNET), label الفرز البصري |
| `apksigner verify --min-sdk-version 19` | PASS: v1 (JAR) + v2 on debug and release; release is debug-key signed |
| Icons kept in release | PASS: 88 `drawable/g_*` entries; logo PNGs generated for mdpi to xxhdpi |
| Logo vector normalization | PASS: Chromium renders of original and normalized paths are byte-identical screenshots |
| Install and use on Android 4.4.2 (RK3188) | **NOT_RUN** (no device or emulator here) |
| Performance on RK3188 | **NOT_RUN** |

## What the tests prove
- **EngineTest:** the starter is valid and contains no COVID terms; danger signs route immediately to Critical; follow-ups appear only for the answers that trigger them; stale answers are pruned; exclusive options clear the others; disabled routes are skipped; highest priority wins; the validator catches loops, missing references and a missing fallback; protocol JSON round-trips.
- **DataTest:** seeding is idempotent and unapproved; publish creates a new version that needs approval again; broken protocols are rejected; restore works; saving gives daily sequence numbers and today's counts; a route override is audited; a session id cannot create two records; the encrypted backup round-trips and rejects a wrong passphrase; XLSX is a valid package.
- **ScreenShots:** every main screen renders on phone and tablet without crashing, including AR/EN, light/dark, an empty state and mid-animation frames.

## Commands
```
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true :app:lintDebug :app:assembleDebug :app:assembleRelease
apksigner verify --verbose <apk> ; aapt2 dump badging <apk> ; dexdump classes*.dex | grep '$$serializer'
./gradlew :core:test :legacy:testDebugUnitTest :legacy:lintDebug :legacy:assembleDebug :legacy:assembleRelease
apksigner verify --min-sdk-version 19 -v legacy/build/outputs/apk/release/legacy-release.apk
sha256sum dist/*.apk   # matches dist/SHA256SUMS
```
