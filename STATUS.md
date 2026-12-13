# STATUS: Visual Triage 1.0.1 (2026-12-13)

Two builds of 1.0.1:
- **Visual Triage** (`app.vtriage.triage`): the main app, Android 6.0+ (minSdk 23, v1+v2; D-111).
- **Visual Triage 4.4** (`app.vtriage.triage.kitkat`): a bridge build for the facility's current Android 4.4.2 tablet (RK3188). Framework Views, same engine and protocol format, lighter admin (D-112 to D-118).

| Axis | State |
|---|---|
| **Implementation** | Complete native app: Home board, smart triage (questions → result → saved), history, reports with PDF/Excel export, and full Admin (questions tree, routes, precautions and reasons, look, screens, texts, approval and versions, data, security). Debug and release APKs built and signature-verified. 47/47 JVM tests pass. **Never installed on a device here** (no KVM or emulator) |
| **Design evidence** | 25 native Robolectric renders (phone 860×400 and tablet 1280×800; AR/EN; dark/light/emerald; motion frames) in `design/captures/`. No device recording or frame timing |
| **Clinical approval** | **Not recorded.** The starter protocol is a template built from public streaming/IPC principles (README). The facility must review, edit and record its approval in Admin → Approval. The amber notice stays until it does |

## Screens and evidence
| Area | Captures | Tests |
|---|---|---|
| Home board (start, critical now, route tiles with counts and status, recent) | 01 phone, 02 tablet, 03 EN light, 04 empty emerald, 31 motion frames | DataTest (counts, sequence) |
| Questions (smart follow-ups, multi-select, exclusive "none", live proposed route, answer trail) | 10, 11, 12, 13, 30 motion frames | EngineTest (20) |
| Result (route hero, instructions, precautions, why, change route with reason) | 20 isolation, 21 critical phone, 22 respiratory EN | EngineTest; DataTest (override audited) |
| Saved | 23 | ScreenShots asserts the record was saved |
| History / Reports | 40, 41 | DataTest (XLSX package, stats) |
| Admin: PIN, questions, routes, look, approval, phone | 50–55 | DataTest (publish/approve/restore, backup round trip) |

## Android 4.4 bridge build (`:legacy`)
| Area | Captures (`design/captures/legacy/`, 1024×600 dp) | Tests |
|---|---|---|
| Home board (start, critical now, route tiles with today's counts and manual status, latest strip, approval notice) | L01 AR dark, L08 EN light | LegacyTest.store_roundtrip |
| Questions (8 danger signs + pinned "none" bar on one screen, live proposed route, answer trail) | L02, L03 | core FlowTest, EngineTest |
| Result (hero, do-now steps, precautions, why, confirm, change route with a reason, edit answers) | L04 critical (button), L09 EN light, L13 one danger tap → critical | store_roundtrip (override audited, double save ignored) |
| History / Reports (span filter, detail, KPIs, by route, by hour, Excel export) | L05, L06 | store_roundtrip (XLSX written) |
| Admin (PIN gate, protocol and approval, look, question texts) | L07, L10, L11, L12 | store_roundtrip (publish, approve, broken protocol rejected, restore, PIN) |

## Open items (need the facility or a device)
- Install the 4.4 build on the RK3188 tablet; check Janna rendering, touch, the file picker for Excel/JSON, and speed with motion on and off.
- Clinical review of every question, route instruction and precaution; recording the approval (D-102, D-104).
- Real-device checks: install, TalkBack, touch, rotation/process death, SAF export/import, PDF rendering, performance (QA-REPORT: NOT_RUN).
- Janna LT licence confirmation before distributing outside the facility (D-013). The APKs in `dist/` embed the owner-provided font.
- Release signing with a facility key (the current release APK is debug-signed).
