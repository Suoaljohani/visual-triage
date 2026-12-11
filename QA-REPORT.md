# QA report: V-TRIAGE 0.6.0-demo

Date: 2026-12-11.
Environment: Linux cloud container, JDK 21, Gradle 8.14.3, AGP 8.13.2, Kotlin 2.2.21, Android SDK platform 36 / build-tools 36.0.0. **No KVM, so no emulator.**
Every result below was produced by a command run in this environment. NOT_RUN means not executed, with the reason given.

## Summary
| Gate | Result |
|---|---|
| Kotlin compile | PASS |
| JVM unit + Robolectric tests | **PASS: 85 tests, 0 failures, 0 errors** |
| Android Lint (debug) | PASS (0 errors; warnings listed below) |
| `assembleDebug` | PASS |
| `assembleRelease` (R8 minify + resource shrink, debug-signed) | PASS |
| APK signature (`apksigner verify`) | PASS (v2), both APKs |
| No INTERNET / network permission in the merged manifest | PASS |
| Cleartext traffic disabled; backup disabled; data extraction excludes everything | PASS |
| R8 keeps kotlinx-serialization serializers | PASS (dexdump shows `PolicyPackage$$serializer`, `BackupContent$$serializer`, …) |
| Install / launch / navigation on device or emulator | **NOT_RUN** (no KVM, no device attached) |
| Instrumented tests (androidTest) | **NOT_RUN** (none written; no device) |
| TalkBack, Switch Access, real touch | **NOT_RUN** |
| Performance: startup, frame timing, jank, memory | **NOT_RUN** (no device; Macrobenchmark needs one) |
| Motion recording | **NOT_RUN** |
| Process death / rotation on device | **NOT_RUN** (state is in SavedStateHandle; untested on device) |
| SAF export/import, PdfRenderer reader on device | **NOT_RUN** |
| Clinical validation, facility approval | **NOT_RUN / NOT AUTHORIZED** (out of scope for software QA) |

## Commands
```
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true :app:lintDebug :app:assembleDebug :app:assembleRelease
apksigner verify --verbose --print-certs <apk>
aapt2 dump badging <apk> ; aapt2 dump xmltree --file AndroidManifest.xml <apk>
dexdump classes*.dex | grep '$$serializer'
sha256sum dist/*.apk
```

## Test suites (JUnit XML in `app/build/test-results/testDebugUnitTest/`)
| Suite | Tests | Result | What it proves |
|---|---|---|---|
| domain.PolicyTests | 14 | PASS | Demo fixture valid but never clinical; expected cases replay through the engine; unknown red flag ≠ no; missing answers → no route, no score; branch applicability and stale answers ignored; grouped items count once; urgency, destination and precautions independent; malformed, unknown-field, cyclic and forward-reference packages rejected; unsigned or no trust anchor → cannot activate; expiry flagged; tamper changes hash; historical candidate weights absent from the build |
| data.RepoTests | 6 | PASS | Demo confirm idempotent and never reaches the clinical store; clinical finalize refuses a demo policy; activation refused (demo, no re-auth) and audited; room changes audited; backup round trip, with nothing changed after a wrong passphrase; PIN lockout bounded and persisted |
| data.BackupCodecTest | 6 | PASS | Round trip; wrong passphrase; tampered ciphertext; tampered manifest; not-a-backup; weak passphrase |
| data.ExporterTest | 2 | PASS | XLSX is a well-formed OOXML package; aggregates computed from rows. (The PDF writer is not unit-tested) |
| design.PassportRegistryTest | 5 | PASS | Every `Modifier.passport` tag resolves; every passport is used; unique ids; parents resolve; motion ≤ 900 ms, pulses ≤ 2, emergency 0 ms; writes `design/passports.json` (102 elements, 13 families) |
| design.ContrastAudit | 1 | PASS | 92 token pairs, both themes, WCAG ≥ 4.5 text / ≥ 3 non-text → `design/contrast-audit.md`. The first run FAILED 3 pairs, which were fixed (DECISIONS D-021) |
| slice.SliceShots / Compact / Tablet / PortraitGuard | 20 | PASS | S01–S07 states rendered at 844×390, 640×360 and 1280×800; AR/EN; dark/light; 200% font; emergency overlay; portrait guard |
| slice.SceneShots | 24 | PASS | S08–S26 rendered from seeded synthetic data; asserts each scene's passport tags exist |
| studies.CompositionStudies | 7 | PASS | P1 design studies A/B/C rendered |

## Screenshot critique → fixes (iterations recorded in this build)
| Capture | Defect found | Fix |
|---|---|---|
| s23 editor | Graph nodes squeezed; second line clipped; section repeated in every node | Fixed 68dp rows with scroll, section headers once, id + 2-line text, curved real edges |
| s10 rooms | Narrow rooms: state word overlapped the name | Stacked column; narrow rooms keep the state glyph only (semantics keep the word) |
| s14 analytics | Bars captured mid-animation | Captures settle the clock (2 s) before recording |
| s13 detail | Raw ISO timestamp, `NONE_IDENTIFIED`, raw `demo_adult`, "43 s" in Arabic | Localized stamp with recorded zone, urgency words, policy age-band labels in policy order, "43 ث" |
| s15 export | "All" span wrote a year-292278994 end bound | Open span ends at now |
| s20 / s24 / s25 | Bidi-scrambled tokens ("demo ·-0.6.0", "0 KB") | Unicode isolates; byte sizes under 1 KB |
| s08 / s09 | Provenance id truncated to "DEMO…" | Id moved beneath the chip |
| s09 | Size keys had no visible meaning | "Text size 100%" readout between the keys |
| s11 / s12 / s22 | Mixed English/Arabic date formats | One `Stamp` formatter that follows the app language |

## Lint (debug), final run
0 errors. Warnings: GradleDependency 11, NewerVersionAvailable 10, VectorPath 8 (official logo path length; geometry intentionally not simplified), ModifierParameter 4, AndroidGradlePluginVersion 2, UseKtx 2, DiscouragedApi 1 (fixed landscape orientation; see D-001), ObsoleteSdkInt 1 (false positive; see D-024). Hints: AutoboxingStateCreation 4.

Fixed from the earlier lint run:
- `UnusedContentLambdaTargetStateParameter`: a real bug. The question prompt's AnimatedContent rendered the outer question instead of its own target state.
- `SuspiciousIndentation`.
- `InlinedApi`: `HapticFeedbackConstants.CONFIRM` on API < 30 now falls back to `VIRTUAL_KEY`.
- `ComposableNaming`.

## APK artifacts (not committed; `dist/` is git-ignored except SHA256SUMS)
| File | Size | SHA-256 |
|---|---|---|
| `dist/vtriage-0.6.0-demo-debug.apk` | 14,693,542 B | `d80a2b3f48c83e1b1459b0bb04c4b215246871f130bc142a019db3da761929d9` |
| `dist/vtriage-0.6.0-demo-release-debugsigned.apk` | 2,050,211 B | `fbe90027c8391055b5b294747fab9bab2a70bb1213fe51804ec737ee34f04e41` |

- **Both APKs:** package `lab.vtriage.instrument.test`, versionName 0.6.0-demo, minSdk 26, targetSdk 36.
- **Signing:** the Android **debug** certificate, SHA-256 `26edd6ee…08587`. This is a test signature, not a release key.
- **Permissions:** `VIBRATE`, plus the AndroidX-generated `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature-level, app-internal). No INTERNET or network-state permission. The `android.permission.DUMP` attribute belongs to the AndroidX ProfileInstaller receiver.
- **Locales:** ar and en only.
- **Fonts:** both APKs embed the owner-provided Janna LT files. Keep them internal until the licence is confirmed (D-013).

## Risks the green gates do not cover
- The R8 release build has never been executed. Minification problems would only appear at runtime.
- The Robolectric renderer is close to, but not identical to, device Skia/HWUI. Arabic shaping looked correct in captures, but this is unverified on a device.
- Accessibility semantics exist (content descriptions, live regions, headings, 48dp targets), but there has been no TalkBack walkthrough.
