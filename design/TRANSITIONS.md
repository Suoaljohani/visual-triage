# Transition graph: V-TRIAGE THRESHOLD

Source of truth: `AppRoot.kt` (S01–S07 and the NavHost), `feature/Graph.kt` (S08–S26) and `ui/motion/Motion.kt` (durations and curves).
Per-element motion is in `design/passports.json`, which `PassportRegistryTest` generates.
Every number below is a design value, not a measurement. No transition here has been profiled on a real device (see QA-REPORT: performance NOT_RUN).

## Global rules (all edges)
| Rule | Implementation |
|---|---|
| Scene enter | `fadeIn` from alpha 0.4, `Dur.SCENE` 340 ms, precision curve (.2,0,0,1) |
| Scene exit | `fadeOut` `Dur.FOCUS` 200 ms, exit curve (.4,0,1,1) |
| Reduced motion (setting, or system animator scale 0) | `EnterTransition.None` / `ExitTransition.None`: a cut with the same end state |
| Emergency overlay | Not a navigation edge. It is drawn over any scene at t=0, with no animation and no gating, and is reachable from every header |
| Rapid back / re-tap | NavHost cancels in-flight transitions. Screening stage changes go through `ScreeningVM` (SavedStateHandle), so a double tap cannot commit twice; `finalize` is idempotent per confirm token |
| Process death | Screening draft survives via SavedStateHandle (`s.*` keys). Other scenes reload from Room |
| OS forced portrait | `OrientationGuard` overlays guidance and escalation; the scene underneath stays composed, so session state is kept |

## Graph
```
S01 Opening ──continue──▶ S02 Home   (opening popped; skipped on later launches)
S02 Home ──start demo──▶ S03..S07 screening/DEMO
S02 Home ──start clinical (only if a validated policy is active)──▶ S03..S07 screening/CLINICAL, else S06 blocked
S02 Home ──directory──▶ S10 Rooms · S12 History · S14 Analytics · S16 Outbreak · S17 Training · S20 References · S22 Admin · S25 Settings

Screening (one NavHost destination, inner AnimatedContent keyed by section):
  S03 Age ─▶ S04 Exposure / red flag ─▶ S05 Symptoms (question by question) ─▶ S06 Score/review ─▶ S07 Result
  S06 ─tap row─▶ that question (S03–S05)       S07 ─edit─▶ S06
  CLINICAL mode without a validated active policy ─▶ S06 blocked (fail closed, no route)
  S07 ─PPE─▶ S08 (precautions + demo flag passed as args)   S07 ─instructions─▶ S09 (route + demo)
  S07 ─done─▶ S02 (popUpTo HOME)

S10 Rooms ─room─▶ S11 Room detail
S12 History ─row─▶ S13 Record detail (dataset + id)      S12 ─analytics─▶ S14
S14 Analytics ─export─▶ S15 Export (dataset, from, to: the same snapshot)
S17 Training ─scenario─▶ S18 Scenario ─finish─▶ S19 Debrief (popUpTo S17) ─again─▶ S18
S20 References ─open─▶ S21 Reader
S22 Admin (PIN gate) ─▶ S24 Versions · S23 Editor (draft list or draft id) · S26 Backup
```

## Element continuity actually implemented
| Edge | Continuity | Status |
|---|---|---|
| S03–S06 → S07 | `sharedBounds("instrument")`: the subject well becomes the destination gate (`Dur.SCENE`, glide curve). The prompt and answer area stay anchored | IMPLEMENTED (cut under reduced motion) |
| S04 question → question | Prompt cross-fades (alpha 0.6→1) with a 1/60-width slide in the reading direction, `Dur.QUESTION` 220 ms. Answers stay in place and are usable at t=0 | IMPLEMENTED |
| Passage rail step | The datum moves to the current step, `Dur.RAIL` 240 ms | IMPLEMENTED |
| S07 gate formation | Only the route edge and glyph animate (`Dur.RESULT` 420 ms, snap). Name, urgency and precautions are readable at t=0 | IMPLEMENTED |
| S10 room state change | Tone animates `Dur.ROOM` 280 ms | IMPLEMENTED |
| S14 bars | Grow from 0 to value once per data change, `Dur.CHART` 560 ms. They never animate from a false value | IMPLEMENTED |
| S10 → S11 footprint morph | Contract asks for footprint preservation. The current edge is the global fade; the room id/name/state are repeated on the S11 plate | NOT IMPLEMENTED (documented gap) |
| S12 → S13 session identity | Identity is preserved by data (dataset + id) and the time-datum colour; there is no shared-element morph | PARTIAL |
| S14 → S15 snapshot | Exact filter (dataset, from, to) passed and written into the file | IMPLEMENTED (data continuity) |
| Policy editor | Graph edges are real `appliesWhen` references (`PolicyEngine.refs`). Selecting a node highlights its real edges, with no animation | IMPLEMENTED (static) |

## Explicit no-ops
- No camera zoom or parallax anywhere: the contract allows them only "when meaningful, never while reading", and no scene needed one.
- No permanent pulse, glow loop, countdown or simulated wait. `Pulse` is bounded to at most 2 in code and every passport uses 0.
- Haptic confirm/tick is on by default and can be switched off in S25. Sound is off by default; when enabled it is only the system click on confirm, never an alarm or monitor tone, and nothing clinical depends on it.
