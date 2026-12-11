# V-TRIAGE — Product & Engineering Master Specification
**Handoff revision 1.0 | based on Design Studio v0.5 | design and development brief, not an approved clinical product**

## Mission
A standalone visual screening and patient-routing support instrument at the emergency entrance of Al Hadithah General Hospital. It supports practitioners with brief branching questions, approved scoring (where applicable), destinations, infection precautions and immediate emergency escalation. It does not replace formal triage, CTAS, practitioner responsibility or emergency care. Target routine assessment under 30 seconds is a design hypothesis, not a performance claim or time limit. Never force a time limit. Use without internet and without identifying patients. Arabic and English, responsive landscape phone/tablet.

## Scope locked by owner
Smart visual screening; age applicability; exposure and symptoms; deterministic score; red-flag guidance; routes; PPE; patient instructions; manually updated room/area status; anonymous assessment history; local reports and metrics; outbreak mode; simulation/training; references; local administrator; draft policy editor, versioning, audit; settings; encrypted local backup/restore. No clinical override, handover, Supabase, sync, external DB, network/API, AI clinical decisions, sign-in service or cloud analytics. No patient name/ID/MRN. Six destination concepts, all pending local policy: General, Respiratory (lung), Isolation, Fast Track, Critical, Minor Trauma. These are local stream labels, not a severity scale. Urgency and infection risk may coexist. See clinical contract.

## Prior work inventory
Preserved `reference-v0.5` source files from the latest available local folder: 26 screen map, 39 element-family registry, 7 scene passports S01–S07, 9 screen/element passport sets S08–S16, 6 route passports/catalog, design tokens and landscape contract. Two active interactive HTML labs cover S01–S07 and S08–S16 independently, not a real integrated workflow. Prior screenshots and QA logs retained. Older portrait specimens retained as archival evidence only. Source assets preserved separately under assets; both official SVGs byte-identical to uploaded original. Janna LT Regular/Bold named but not bundled. Prior status is browser demo tests only; all Android/clinical QA pending. The new S17–S26 contract is authoring guidance, not completed prototype.

## Authority / freedom matrix
HARD: user scope, landscape-only clinical layout, offline/no Internet permission, identity preservation, six streams as proposed labels, no unsafe decision logic, no fake results, clinical policy approval gate, accessibility, data privacy. TARGET: timing ranges, visual DNA, geometry, custom symbols, motion narrative, light direction, dark/light palette, local app responsiveness, 26 scene IDs, report formats. FREE: final art direction, layout proportions per scene, original vector refinement, type hierarchy within licensed options, material rendering, animation implementation, native library choices, build system details, navigation flow respecting required functions. A design change must preserve meaning and improve usability; document changes rather than cloning initial samples. Do not treat arbitrary aesthetic tokens as clinical values.

## Visual DNA
Clinical Spatial Architecture / Clinical Precision Motion: screen geometry derives from screening→decision→branch→destination; use logical anchors and continuous visual lineage. Medical instrument precision, architectural wayfinding, premium industrial materials, restrained optical depth. No visual fake connections, generic Material cards everywhere, identical AI dashboards, neon/hologram gimmicks, or filler decoration. Brand lockup static and unmodified. Prefer Janna LT if licensing confirmed and owner supplies fonts; otherwise Arabic system sans or explicitly licensed alternative. Palette from original blue/cyan/green plus restrained graphite/optical surfaces, semantic route accents separate from brand. Dark and light require separate contrast validation. Lung and other route symbols recognizable, not only abstract geometric decoration. See design and motion contract.

## Scene inventory and workflow
| ID | Name | Function / composition |
|---|---|---|
| S01 | Opening | Optional single assembly, no forced wait; static brand |
| S02 | Home | Anchored action, operational navigation, real/empty local summary |
| S03 | Age | Age applicability and unknown, axis selector |
| S04 | Exposure | Approved branching, actual nodes only |
| S05 | Symptoms | Dominant readable prompt, stable answer positions |
| S06 | Score | Real score and completeness separated; blocked if missing policy |
| S07 | Result | Destination/urgency/precautions/evidence/approval; shared anchor |
| S08 | PPE | Anatomy-based visual reference, approved content only |
| S09 | Instructions | Language-specific large approved message plane |
| S10 | Room map | Configurable schematic, manual status only |
| S11 | Room detail | Footprint/focus, local update and audit |
| S12 | History | Chronological local session index, read-only |
| S13 | Detail | Reconstruct exact saved answers, result, version |
| S14 | Analytics | Derived actual local aggregates, filters, empty state |
| S15 | Export | Same filter snapshot; real PDF and XLSX via SAF |
| S16 | Outbreak | Verified protocol state and controlled activation |
| S17 | Training hub | Separate curriculum and fictional session catalog |
| S18 | Scenario | Synthetic training case and replayable decisions |
| S19 | Training result | Approved rubric or clearly synthetic feedback |
| S20 | References | Local document index, version and provenance |
| S21 | Reader | Offline approved document reading, search if text available |
| S22 | Admin | PIN-protected local control, status, no self-approval |
| S23 | Policy editor | Draft-only node graph, validation and accessible list alternative |
| S24 | Versions | Immutable snapshots, review and approval/import status |
| S25 | Settings | Language, theme, motion, audio, privacy, device configuration |
| S26 | Backup | Encrypted local export/import, verify before atomic restore |

Home should expose fast screening and clear auxiliary navigation, not a lab scene selector. Screening flows sequentially through applicable questions with correction/back before final confirmation; edit input is not Clinical Override. Critical guidance available immediately; no form completion dependency. Result confirmation stores an immutable session atomically only when operational mode valid; aborted/incomplete sessions handled distinctly. PPE/instructions are contextual; other sections reachable from home, no 26-step mandatory journey. Room detail preserves room ID; history detail preserves session ID; analytics/export preserve exact filter snapshot. Training never writes operational sessions. Admin reauth at sensitive action. Orientation changes preserve state; do not hide emergency guidance in an orientation guard. See screen-specific and safety contracts.

## Deliverables and evidence
Native Kotlin/Compose code, complete resources, motion registry, design decision log, 26 implemented scenes, testable local DB and policy validation, real PDF/XLSX, backup/restore, test fixtures, docs, gradle wrapper and APK with checksum. Full build/QA evidence. No actual hospital deployment is implied. APK should be test/demo only until local medical, infection-control, quality, IT/security and regulatory review as applicable. No invented approval.

## Reading map
- `docs/DESIGN-MOTION-CONTRACT.md`: art direction, element passports, motion grammar and acceptance.
- `docs/S17-S26-SCREEN-CONTRACTS.md`: new specifications for remaining ten scenes.
- `docs/CLINICAL-AND-POLICY.md`: verified-vs-unverified boundaries and policy activation gate.
- `docs/TECHNICAL-BLUEPRINT.md`: local architecture, persistence, security, export, build.
- `docs/QA-AND-DELIVERY.md`: measurable test and release plan.
- `docs/SOURCES-AND-ASSETS.md`: reference links, provenance and license gates.
- `reference-v0.5/`: raw previous material and prototypes; lower authority.
