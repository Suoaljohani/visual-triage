---
name: vtriage-native-android
description: Implement maintainable Kotlin/Jetpack Compose APK, landscape architecture, navigation and native interactions; invoke when coding or building.
---
# vtriage-native-android

## Workflow
Read technical blueprint and scene contracts. Inventory SDK/JDK/Gradle and choose compatible pinned versions; build with wrapper. Native Compose, pure domain, unidirectional state, explicit ViewModels, repository interfaces, local Room/DataStore, proper saved state. Separate clinical engine from UI. Landscape request + bounds guard, safe insets, RTL and font scale; no portrait clinical workflow, emergency guidance remains accessible. Build vertical slice first, then all scenes with real navigation and complete states. Use stable semantic keys, cancel motion safely, idempotent confirm, no I/O on draw. No runtime INTERNET, WebView primary UI, Supabase or remote SDK. Run unit/lint/instrumentation where available, inspect merged manifest, build actual APK and verify. Document dependency/architecture decisions, actual path and blockers. Do not claim release or clinical readiness without evidence.

## Project rule
Apply `CLAUDE.md` and master spec. Inspect existing files before changes; document deviations and test evidence. Do not make unsupported success claims.
