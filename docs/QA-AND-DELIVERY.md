# Acceptance and release gates

## Evidence ledger
Use PASS/FAIL/NOT_RUN per test, exact command, build commit/hash, device/API/refresh, observed result, screenshot or trace path, defect/fix. Previous V0.5 QA logs are browser-only and must never count as Android proof. No self-certification of clinical approval. No fabricated screenshots, traces or APKs. Build/test with available tools; if blocked supply exact commands and partial state. Store synthetic QA data only.

| Area | Minimum acceptance |
|---|---|
| Scope | All 26 screens reachable in real nav; all controls functional or truthfully locked; excluded functions absent; six labeled route visualizations with lung icon |
| Art | Three composition studies, selected rationale, actual native screenshots and review cycle; distinct scene composition, semantic links, original geometry, no generic cloned grid |
| Motion | Instance registry coverage, state/timing/curve/cancel/reduced-motion, meaningful shared keys; no flash, fake loading, endless loops, numeric delay or hidden critical message; actual recording/trace |
| Layout | 640×360, 844×390, 1280×800 dp; both landscape orientations, forced portrait guard, safe insets, RTL/LTR, dark/light, 200% text scaling and touch targets |
| Accessibility | TalkBack labels/order, contrast actual composites, keyboard/switch if available, non-color cues, no motion-only meaning; no clipped text or blocked controls |
| Clinical safety | Invalid/missing/expired/tampered policy blocked; unknown not negative; critical signal immediate; no room-based downgrading; demo data isolated; no live routing without approved policy |
| Rule engine | Typed operators, grouped weights, boundary/unknown cases once real approved fixtures provided, cycle/conflict/unreachable detection, deterministic replay and policy hash; synthetic fixture tests clearly separate |
| Data | duplicate confirm, cancellation, restart/rotation, process death, transaction rollback, migrations, immutable results, audit and filter correctness, empty states, time-zone boundaries |
| Offline | merged manifest no INTERNET, no cloud SDK/backup, runtime in airplane mode, local refs/exports, offline voice fallback or local audio; inspect traffic when available |
| Security | PIN retry/lock/re-auth, unauthorized activation blocked, key/secret storage, encrypted backup wrong password/tamper/corruption/low storage and rollback, retention/exports |
| Reports | PDF opens and Arabic shapes/paginates correctly; XLSX opens as actual workbook, counts match filtered snapshot, no identity, local SAF save/cancel/error |
| Performance | Macrobenchmark frame timing on native release-like build; p50/p90/p95/p99 frame duration/overrun and jank; startup/interaction time; representative mid-tier physical device; 16.67ms/8.33ms nominal frame budgets, no unsupported sustained FPS claim |
| Release | reproducible Gradle build, APK exists, signature/manifest verified, checksum, install + smoke test; test/demo label; authorized clinical validation pending |

## Required native screenshot set
All S01–S26 at representative phone landscape; additional compact/tablet captures for main tasks; key state variants including unknown, blocked, urgent, invalid policy, no data, export failure, room unavailable, training label, PIN lock, graph error, backup error. Dark/light and RTL/LTR, large fonts. Compare captures with actual design intent, not archived portrait. Record visual defects and second-pass improvements. Visual assets should be rendered and inspected rather than assumed correct from SVG source.

## Build commands (adapt after Gradle discovery)
`./gradlew :app:assembleDebug`, `./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`, `./gradlew :app:connectedDebugAndroidTest` (device/emulator needed), benchmark module task as actually configured. Windows use `gradlew.bat`. `adb install -r <actual apk>` only on authorized test device. Use `apksigner verify --print-certs <apk>` and `apkanalyzer manifest print <apk>` or equivalent SDK tooling. Generate checksum. Record actual file path, not guessed output. Do not report PASS for commands not executed.

## Clinical release gate
All software gates above do not grant clinical use. Obtain local approved policy package and independent clinical verification using authorized test cases; approve operational workflow, PPE/translation, local plan, privacy/security/risk and deployment. Until then test/demo APK only. Never present a route visual mock as a patient recommendation.
