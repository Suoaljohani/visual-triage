# Landscape art direction — S01–S07 / V0.4

Landscape only; this supersedes all 390dp portrait composition references. Do not stretch a portrait layout. A 43:57 anchored composition is the default, not a mandatory template: vary geometry and information density by clinical function; allow critical content to take most of the available space.

## S01 — Optical Assembly

**Composition:** Static logo; instrument frame assembles once, no forced splash delay. Start button accessible immediately.

**Choreography:** Core 0.86→1; ring stroke reveal 0–240ms; brand fixed; optional skip at 0ms.

**Clinical boundary:** Not a clinical screen.

## S02 — Central Instrument

**Composition:** Anchor instrument at 22% screen width; active action on right; auxiliary functions as text navigation along edge, never a card matrix.

**Choreography:** Press 1→.97 at 70ms; release 120ms; shared core 360ms; connector extends 8dp.

**Clinical boundary:** Start assessment explicitly.

## S03 — Spatial Selector

**Composition:** Two aligned age options plus unknown; same anchor becomes age symbol; selection axis connects to next stage.

**Choreography:** Core .9→1 within 220ms; selected edge 140ms; options stay readable and enabled.

**Clinical boundary:** Age boundaries come only from approved version; unknown remains unknown.

## S04 — Connected Nodes

**Composition:** Branch node geometry encodes actual approved question dependencies; work region shows active prompt and yes/no/unknown; no fake branches.

**Choreography:** Nodes expand outward 6dp/220ms; path stroke 0→1 over 240ms; non-selected nodes stable.

**Clinical boundary:** Question text, applicability, aggregation and weights from approved policy.

## S05 — Focused Instrument

**Composition:** Question as dominant typographic hierarchy, stable answer positions, left symbol contextual; no unnecessary dashboard.

**Choreography:** Icon scale .92→1 over 220ms; text translate 6dp→0 over 180ms; answer pressed .98/70ms.

**Clinical boundary:** Critical escalation and unknown semantics independent of score; no hidden question content.

## S06 — Precision Gauge

**Composition:** Score readout and completeness distinct; use ring only for real known score; missing policy or data gives incomplete state, never a number.

**Choreography:** Numeral visible immediately; ring traces final value over 220ms only after calculation; no delayed count-up or invented loading.

**Clinical boundary:** Display verified rules and provenance only.

## S07 — Pathway Formation

**Composition:** Shared instrument becomes route symbol. Right region prioritizes actual route, reasons, precautions and actions; no route selection by practitioner.

**Choreography:** Per route-passports.json; meaningful content t=0; Critical static immediately, optional 300ms edge cue; reduced motion immediate.

**Clinical boundary:** Six destinations are draft operational labels; urgency and infection precautions are separate dimensions.

## Native production rules
Use stable component IDs and shared transition keys. Keep the logo static. Meaningful text and inputs appear immediately; motion never gates actions. Distinct compositions for S08–S26 also use landscape only. S07 separate destination, urgent flag, precautions, evidence, completeness and version. Design lab manual route choices and stage jumping must not exist in clinical mode. RTL text, meaningful semantic mirroring, preserve medical symbols. Support font scaling to 200% using reflow/scroll; no horizontal clipping; 48dp controls. No external network or Supabase. All clinical rules await local approval.
