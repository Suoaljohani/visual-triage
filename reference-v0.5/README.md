# V-TRIAGE V0.5 — Operational Studio
Active: S01–S07 landscape-console.html; S08–S16 operations-console.html, S08-S16-element-passports.json and CLAUDE-OPERATIONS-PROMPT.md. S17–S26 remain planned. Both HTML files are separate design laboratories, not one integrated clinical workflow. The design targets are more complete than the browser animations.

# V-TRIAGE V0.4 — Landscape-only authority

Current orientation and composition specifications supersede all earlier portrait examples. Start with `landscape-contract.json`, `S01-S07-Landscape-Art-Direction.md`, `S01-S07-scene-passports.json`, `CLAUDE-LANDSCAPE-PROMPT.md` and `landscape-console.html`. `archive-portrait-specimens/` is historical only. Browser specimen is design lab, not a clinical engine or Android APK. Six routes remain pending local approval. Sixteen scenes now have specimens in two labs; S17–S26 remain planned landscape.

## Previous design foundation (orientation superseded)
# V-TRIAGE — Design engineering foundation / v0.3

## Intent
Native Android, fully local. This is an original visual direction and motion specimen, not the APK or a clinically approved tool. No network, Supabase, clinical override, or handover. Do not introduce real clinical rules from the preview.

## Identity
Hospital SVGs are unmodified copies of the supplied assets. The independent app mark and 20 line symbols are new draft vectors: scan brackets, continuous branching, terminal nodes, consistent 24-unit grid. The hospital logo is a signature, not an interactive control. Do not animate, distort, recolor or crop it. Never use logos as decorative textures. Use official white logo on dark, full color on light.

## Typography
Janna LT Regular/Bold are the supplied typefaces. Their embedded license notice restricts copying/distribution absent additional rights. No font binaries are included. Before embedding in an APK or distributing, confirm appropriate application embedding rights; otherwise use a licensed Arabic typeface/system fallback. Preview attempts local Janna LT only. Do not fetch fonts remotely.

## Composition rules
Use an anchored instrument, directional relationships, optical alignment and consistent material light. Every element must trace to a functional parent. Branching geometry is reserved for actual relationships; do not draw fake clinical links. Different screen composition per purpose; do not replicate card grids. Use solid high-contrast clinical surfaces for text; glass is secondary, not a blanket theme. No decorative loops, fake processing, animated numerical score delay, motion blocking interaction, fast flashing, or automatic camera movement while reading. Critical content immediate and persistent. Arabic RTL: mirror layout direction where semantic, never medical symbols/logo. Light/dark tokens defined. Text contrast target 4.5:1 for normal text, 3:1 for large text and essential non-text controls; measure actual composited colors. Minimum touch target 48dp.

## Handoff
- design-tokens.json: draft palette, geometry, lighting, timing, curves.
- element-registry.json: baseline passports for 31 element families; expand to per-instance passports and all states before implementation.
- screen-map.json: 26 planned screens; not full mockups.
- assets/: hospital vectors and original draft app symbols, including lung, fast-track, critical and minor-trauma route icons.
- route-catalog.json: proposed routing families, bilingual labels, icon bindings and semantic colors.
- motion-preview.html: offline interactive HTML specimen (three states, reduced motion). Not Android performance evidence, not clinical logic, and not a full prototype.

## Claude Code implementation gate
Read these files first. Create actual Kotlin/Compose components with stable IDs and centralized motion tokens. Build a preview for each screen and per-instance registry with geometry, parent anchor, state, keyframes, clipping, typography, accessibility, sound/haptic events, and fallback. Explicitly map transitions, test interruption, RTL and font scaling. Do not implement the medical scoring engine until the locally approved, versioned policy is provided; missing or unknown inputs must never silently become negative. No fake metrics. Store data locally only; no INTERNET permission for runtime. Test on physical Android hardware using frame timing, screenshot comparisons, and accessibility checks. Record PASS/FAIL/NOT_RUN; do not claim performance based on HTML. Final clinical activation requires approved rules and validation. 


## Route additions / v0.2
Respiratory route symbol updated to an explicit lung icon. Added operational route families: Fast Track, Critical and Minor Trauma as proposed design/system routes. These are design-engineering assets only and do not constitute locally approved clinical routing rules.

## Route laboratory / v0.3
- route-passports.json: six independent visual and motion passports.
- S07-Routing-Result.md: composition, layout and safety contract.
- routing-result-preview.html: standalone interactive design gallery; six routes, replay and reduced motion. Not clinical software.
- CLAUDE-S07-PROMPT.md: scoped implementation handoff.
- QA.md: actual browser checks; Android and clinical validation remain NOT_RUN.
