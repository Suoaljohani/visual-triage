---
name: vtriage-motion-director
description: Engineer per-element motion, lighting, zoom, pulse, haptics, and spatial continuity for native Compose; invoke for all interactions and scene transitions.
---
# vtriage-motion-director

## Workflow
Read design-motion contract and existing scene/route passports. Enumerate meaningful rendered instances and inherited family tokens. Define state/trigger, parent anchor, geometry, scale/translate/rotation/alpha/path/blur, light/glow/depth, pulse count/period (zero if unnecessary), timeline ms/easing/overlap, z/clip, interrupt/reverse and reduced-motion end state. Create transition graph with stable keys and state ownership; animate shared identity only. Use native shared bounds/elements or Canvas/Animatable/graphicsLayer as appropriate. Content and urgent guidance appear t=0; never fake processing, delay score or disable touch. Keep readable text stable; no flashing/continuous decorative loops. Sound/haptic optional local; no alarm mimic. Profile and simplify expensive effects. Output registry, transition timeline and actual native recordings/trace when available. Test rapid taps/back/rotation, cancellation and motion disabled. Record NOT_RUN if unable to measure.

## Project rule
Apply `CLAUDE.md` and master spec. Inspect existing files before changes; document deviations and test evidence. Do not make unsupported success claims.
