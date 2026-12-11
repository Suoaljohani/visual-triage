# Design direction: THRESHOLD

**Status:** chosen direction, implemented natively in Compose. All evidence below is actual Robolectric-native renders in `design/captures/`, not mockups.

## The idea
The app lives at the ED **entrance**, a threshold where a person is sorted into a physical place. The visual system is built from three architectural elements of such a doorway:

1. **The passage datum.** One horizontal line runs along the top of every screening scene (the *passage rail*). Each question is a node on it, and the node's shape encodes the answer (filled = yes, bar = no, dashed ring = unknown, small dot = not yet asked). The large ring is the current position. The same datum reappears as the corridor line in the room plan (S10), the time datum in history (S12) and the section datums in the policy graph (S23). It is a real relationship (sequence, place, time or dependency) in each case, never decoration.
2. **Signage.** Destinations are shown the way wayfinding signage is: a chamfered plate (one cut corner, `Geo.chamfer` 14dp), a route glyph, the route name in display weight, and a route-colour edge bar on the logical-start side. The no-destination state is the same plate with a **dashed warn outline and no fill**, so it reads as "nothing proposed" rather than as a seventh route.
3. **Edge light.** Depth comes from a single upper-logical-start edge illumination on raised plates (0.06→0.20 on press), not from shadows, blur or glass. Critical content never glows or pulses.

## Three studies (P1), compared on native captures
| Study | Spatial system | Captures | Verdict |
|---|---|---|---|
| **A · Threshold** | Passage datum + signage gate + ledger; split stage (instrument / ledger) | `design/captures/studies/A-threshold-*.png` | **Chosen.** Best glanceability: destination, urgency and precautions sit in separate, fixed regions, so independence is spatial. The datum gives continuity across S03→S07 |
| B · Clinical ledger | Editorial typographic grid on paper, no instrument | `B-ledger-*.png` | Calm and very legible, but the destination is a word among words. Weak at-a-glance separation of the six routes, and no spatial anchor for motion |
| C · Wayfinding wall | Full-bleed route-colour block occupying half the screen | `C-wayfinding-*.png` | Strongest single-glance colour, but colour dominates meaning (the route colours are provisional, not standards) and colour-blind separation leans too hard on hue. Rejected; its glyph-first signage was folded into A's gate |

## Grammar (implemented in `ui/theme/Tokens.kt`, `ui/kit/Shapes.kt`)
- **Grid:** 4dp unit. Body inset 20dp (compact 14dp). Header 52dp (compact 44dp); it grows at large font.
- **Corner families:** signage chamfer 14/8dp (gates, the start gate, primary actions); key radius 8dp (answers, controls); tight 4dp (rooms, strips). Nothing is fully rounded except state dots.
- **Strokes:** hair 1dp (rules), 1.5dp (glyphs, figures), 2.5dp (active). The glyph family is drawn on a 24-unit grid with round caps.
- **Type:** Janna LT (owner-provided; licence pending, see ASSET-REGISTER) with a system fallback. Western digits in both languages. The display face is used only for the route name and real numerals, never for counting animations.
- **Palette:** Night ward (dark) and Day ward (light) are authored separately, not inverted. Route colours are provisional labels. Every text/surface pair is checked by `ContrastAudit` (`design/contrast-audit.md`).
- **Hatch semantics:** a neutral diagonal hatch means *synthetic/demo content* (mode badge, demo chips). A warn dash means *unknown/indeterminate* (rail node, gauge segment, no-destination gate, unknown room). Hatch is never decoration.
- **Training signature:** a lime rule under the header and lime-outlined case cards. Training never borrows route colours for its frame.

## Scene derivation (each composition comes from its task)
- **S02 Home:** the start gate is a threshold plate with the datum previewed beneath it. The directory is a quiet secondary column. A locked clinical key states *why* it is locked.
- **S03 Age:** bands from the policy lie on one horizontal axis. "Unknown" is detached and dashed because it is not a band.
- **S04 Exposure / S05 Symptoms:** the prompt is anchored at the start, answers at the hand position, and answer positions stay fixed between questions. Exposure shows a branch map with real `appliesWhen` edges.
- **S06 Score / review:** a ledger of answers plus a score gauge against the policy threshold. Unknown answers are hatched segments, not zeros.
- **S07 Result:** split stage: signage gate (instrument) and an independent ledger (urgency, precautions, completeness, score, evidence, policy). It shares bounds with the S03–S06 subject well.
- **S08 PPE:** body schematic with leader lines to the ledger, mirrored in RTL; tapping an anchor selects its row.
- **S10 Rooms:** a plan, not a card grid: footprints with a corridor datum, state as outline style + glyph + word (dashed = unknown, diagonal = unavailable).
- **S12 History:** a time datum with one node per record, filled in the route colour when a destination was proposed, hollow warn ring when none was.
- **S23 Editor:** a section-column dependency graph whose edges are the policy's real references.

## Large font / small screen rules (verified at 200% font and 640×360)
Decoration yields first. The header wordmark line and rail labels hide; the S07 split stage becomes one scrolling column (gate, ledger, wrapping actions). The route glyph never disappears: when the gate is short it moves inline beside the route name. Clinical text is never shrunk below its scale.

## Known gaps (honest)
- S10→S11 footprint morph and S12→S13 shared-element continuity are not implemented (fade only). See `design/TRANSITIONS.md`.
- There are no per-scene composition boards beyond the captures themselves.
- Motion has been reviewed only as code and end-state captures. No motion recording or device trace exists (no emulator in this environment).
