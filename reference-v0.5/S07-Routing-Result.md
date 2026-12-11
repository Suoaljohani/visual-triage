# S07 — Routing Result / implementation specification

Design-only, not a clinical routing algorithm. Six destinations are configurable and pending local policy approval. A clinical result has separate dimensions: destination, urgency flag, infection precautions, evidence, policy version and completeness. Critical presentation supersedes motion, not infection precautions. No patient identifiers. No override or handover. No network.

## Composition (390dp reference, responsive)
- Header: 16dp inset, 56dp brand zone, original hospital logo static; no morph or recolor.
- Status strip: 16dp top margin, 12sp, explicit training/draft/approved policy state.
- Hero: 252dp composition height, origin centered horizontally, route connector ends on outer ring (not decorative branches implying actual clinical options). One destination symbol only, 104dp target instrument, radius 28dp. Outer rail and brackets reference the same center and shared geometry. All meaningful text independent of graphics.
- Route name: 25sp bold Arabic, 12sp English optional; both available instantly; no animation delay. Use route accent as supporting cue, not sole signal. Critical alert and actions above fold immediately; hero may collapse to make room.
- Evidence: concise reasons from approved rule evaluation only; 16sp body in production. Never invent reasons. Missing/incomplete policy or answers: explicit incomplete state, no normal-route default.
- Precautions and actions: separate block, approved policy references, accessible and independent of destination; no hidden details under visual effects.
- Actions in production: confirm completion (not override), start next assessment, open reference. Critical cannot be gated by confirmation or animation. Minimum 48dp touch targets.
- Occupancy: if unavailable show approved contingency only; never silently redirect to lower priority. Room status device-local.

## Choreography
Each route references route-passports.json. Label, evidence and action availability at t=0; only line, icon geometry and edge illumination animate. No fake processing. One shot only; cancel previous animation when route changes. Reduced motion: same static final state at t=0; no loops, no flashes or camera motion. Critical shows immediate persistent result; optional one-shot 300ms edge emphasis, no audio in specimen. Respiratory peak 1.035 applies to lung lobes in preview, not text or camera. Minor trauma brackets converge; icon remains legible. All motions must be validated on Android.

## Layout adaptations
Arabic RTL text, semantic mirroring only; do not mirror medical symbols or official logo. 320dp to tablet widths; text scaling to 200%, allow scrolling, no truncated action content. Light theme requires independent contrast validation. Keep focus and accessibility reading order independent of illustration. Do not use a grid of cards for production results. Preview has a separate six-option design laboratory; these selectors must never be shipped as clinical route selectors.

## Acceptance
Six route IDs and icon bindings; every result immediate and readable; rapid selection cancels motion; reduced-motion final state equivalent; no network dependency; no fabricated patient data. Clinical tests, physical device frame timings, font license, accessibility contrast and screen-reader audit required before release.
