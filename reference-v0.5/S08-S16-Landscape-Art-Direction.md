# S08–S16 / Landscape operational architecture
All scenes use the active v0.4 landscape contract. Use independent composition; do not clone one card template. The scene selector is laboratory navigation only, not the proposed production navigation. The browser specimen covers interaction and optical composition, not native production transitions.

## S08 — PPE Anatomy
Human silhouette with anchored PPE highlights, text controls on opposite side.
Anchor: selected PPE anatomical region.
Safety / data: local illustrative selection only; approved policy supplies recommendations.
Elements: silhouette, ppe_selector, ppe_region, leader_line, ppe_label.

## S09 — Patient Communication
Large bilingual message plane with independent staff controls.
Anchor: message baseline.
Safety / data: only approved translated instructions in production.
Elements: language_choice, message_plane, message_heading, accent_rule.

## S10 — Spatial Room Map
Schematic floor-like diagram; doorway notches and corridor connect room regions.
Anchor: selected room footprint.
Safety / data: schematic only, replace with approved actual plan; availability is not clinical classification.
Elements: floor_grid, room_outline, room_status, corridor, availability_counter.

## S11 — Room Focus
Single room footprint and stable operational controls, anchored to selected room.
Anchor: room outline.
Safety / data: local status change audited; no clinical override.
Elements: room_focus, door_arc, status_selector, status_label.

## S12 — Session Timeline
Chronological rail with read-only session selection and count.
Anchor: timestamp anchor.
Safety / data: anonymous local IDs; distinguish production and training.
Elements: timeline_axis, session_row, route_label, record_count.

## S13 — Clinical Reconstruction
Read-only decision record, stage trace and immutable result metadata.
Anchor: selected session ID.
Safety / data: do not invent missing answers, audit fields or policy version.
Elements: session_anchor, metadata, decision_trace, return_control.

## S14 — Data Sculpture
Large actual aggregates and aligned proportional distributions.
Anchor: common data baseline.
Safety / data: all values derived from local filtered sessions; no fake metrics.
Elements: period_selector, total, duration, route_bar, route_count.

## S15 — Document Assembly
Report sheet with local format and period controls.
Anchor: report page bounds.
Safety / data: preview totals and export agree; production PDF/XLSX native; specimen CSV/print only.
Elements: paper, format_control, report_rows, export_feedback.

## S16 — Protocol Activation
Locked optical instrument and four-step approval sequence.
Anchor: approved version state.
Safety / data: never activate without signed local approval and test; current preview locked.
Elements: approval_rail, lock_symbol, activation_control, policy_status.

## Shared constraints
Use 640×360, 844×390, 1280×800 as reference bounds; safe insets; 48dp minimum touch; scroll content when necessary. Header 48–56dp, navigation 54–58dp in specimen. Maintain text contrast, no loops, no flash, reduced motion. Clinical content always immediate. Separate actual infection precautions and urgency from destinations. All data local. No override, handover, cloud or Supabase. No real room plan is available.
## Continuity targets
S08–S09 retain communication context. S10→S11 preserve room ID and geometry; S12→S13 preserve timestamp and record ID; S14→S15 preserve period and data source. Native shared-element implementations are design targets, not implemented in this HTML. Production export must support PDF and XLSX, locally via Storage Access Framework.
## Clinical gate
Approved local policies and approved translations required. Outbreak activation must remain locked without verified approval; audit local status changes. Do not treat sample records as actual results.