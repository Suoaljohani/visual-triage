# STATUS: V-TRIAGE 0.6.0-demo (2026-12-11)

Three readiness axes are reported separately and must not be read as one:

| Axis | State |
|---|---|
| **Implementation readiness** | All 26 scenes implemented natively and rendered. Debug and release (debug-signed) APKs built and signature-verified. 85/85 JVM tests pass. **Never installed or run on a device or emulator** (no KVM here) |
| **Measured design quality** | Evidence is native Robolectric renders (phone, compact, tablet, AR/EN, dark/light, 200% font) plus a computed contrast audit. There is no motion recording, frame timing or device screenshot |
| **Clinical authorization** | **NONE.** Clinical mode is locked by construction (empty trust store). All content is fictional demo/training content. No criteria, thresholds, room plan or approval came from the facility |

## Scenes
Legend: **IMPL** = implemented and wired into navigation · **CAP** = native capture exists (file in `design/captures/`) · **TEST** = behaviour asserted by a JVM test.

| Scene | Name | State | Evidence |
|---|---|---|---|
| S01 | Opening | IMPL · CAP | `slice/s01_opening_ar_dark` |
| S02 | Home | IMPL · CAP | `slice/s02_home_ar_dark`, `s02_home_en_light` |
| S03 | Age | IMPL · CAP · TEST | `slice/s03_age_ar`; PolicyTests (age bands, unknown) |
| S04 | Exposure (branching) | IMPL · CAP · TEST | `slice/s04_branch_ar`; PolicyTests (branch, stale answers) |
| S05 | Symptoms | IMPL · CAP | `slice/s05_question_ar`, `_compact`, `_en_light` |
| S06 | Score / review; blocked | IMPL · CAP · TEST | `slice/s06_review_ar`, `slice/s05_clinical_locked_ar`* ; PolicyTests (missing → no score) |
| S07 | Result | IMPL · CAP · TEST | 7 captures (respiratory, critical, unknown flag, incomplete, isolation at 200%, compact, tablet); PolicyTests (independent outputs, unknown → no route) |
| S08 | PPE | IMPL · CAP | `scenes/s08_ppe_ar`, `s08_ppe_en_light` |
| S09 | Instructions | IMPL · CAP | `scenes/s09_instructions_ar` |
| S10 | Room map | IMPL · CAP · TEST | `scenes/s10_rooms_ar`, `s10_rooms_empty_en`; RepoTests (room audit) |
| S11 | Room detail | IMPL · CAP | `scenes/s11_room_ar` |
| S12 | History | IMPL · CAP | `scenes/s12_history_ar` |
| S13 | Record detail | IMPL · CAP | `scenes/s13_detail_ar` |
| S14 | Analytics | IMPL · CAP | `scenes/s14_analytics_ar`, `_en_light` |
| S15 | Export (PDF/XLSX via SAF) | IMPL · CAP · TEST | `scenes/s15_export_ar`; ExporterTest (XLSX is a well-formed OOXML package; aggregates computed). PDF writer not unit-tested |
| S16 | Outbreak | IMPL (locked state) · CAP | `scenes/s16_outbreak_locked_ar`. The active-protocol branch is unreachable without an approved policy |
| S17 | Training hub | IMPL · CAP | `scenes/s17_training_ar` |
| S18 | Scenario | IMPL · CAP | `scenes/s18_scenario_ar` |
| S19 | Training result | IMPL · CAP | `scenes/s19_debrief_ar` |
| S20 | References | IMPL · CAP | `scenes/s20_references_ar` |
| S21 | Reader | IMPL · CAP | `scenes/s21_reader_text_en` (text path). The PDF path (PdfRenderer) is not captured |
| S22 | Admin | IMPL · CAP · TEST | `scenes/s22_admin_setpin_ar`, `s22_admin_open_ar`; RepoTests (PIN lockout) |
| S23 | Policy editor | IMPL · CAP | `scenes/s23_editor_graph_ar` |
| S24 | Versions | IMPL · CAP · TEST | `scenes/s24_versions_ar`; RepoTests (activation refused + audited) |
| S25 | Settings | IMPL · CAP | `scenes/s25_settings_ar`, `_en_light` |
| S26 | Backup | IMPL · CAP · TEST | `scenes/s26_backup_ar`; BackupCodecTest, RepoTests (round trip, wrong passphrase changes nothing) |
| — | Emergency overlay | IMPL · CAP | `slice/emergency_overlay_ar_tablet` |
| — | Portrait guard | IMPL · CAP | `slice/portrait_guard_ar` |

\* The capture file name predates the scene renumbering. It shows the S06 blocked state.

## Master-prompt phases
| Phase | State |
|---|---|
| P0 read and inventory | Done |
| P1 three studies + direction | Done (DESIGN-DIRECTION.md, `design/captures/studies/`) |
| P2 vertical slice S01–S07 | Done |
| P3 S08–S26 | Done (see gaps) |
| P4 data, export, backup, audit | Done (JVM-tested). On-device SAF flows NOT_RUN |
| P5 passports, transitions, QA | Registry + test + JSON done; TRANSITIONS.md done; device QA NOT_RUN |
| P6 APK + report | Done: two APKs built and verified (QA-REPORT.md) |

## Known gaps (not done)
- No emulator or device run of any kind: install, launch, navigation, TalkBack, rotation, process death, SAF pickers, PdfRenderer, haptics.
- No performance measurement (startup, jank, memory).
- S10→S11 footprint morph and S12→S13 shared element not implemented.
- No instrumented (androidTest) tests.
- SQLCipher / at-rest encryption beyond FBE pending facility IT review (D-009).
- Janna LT licence unconfirmed (D-013).
- Retention policy not configured (needs a local approved policy).
