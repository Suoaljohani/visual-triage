# Transitions and motion v1.0

Source of truth: `AppRoot.kt` (screen transitions), `ui/kit/Motion.kt` (easing, `enter()` stagger, press scale, haptics), and each feature file. Durations are design values multiplied by the admin motion-speed token. Frames captured mid-animation are in `design/captures/30_*` and `31_*`. Device frame timing: NOT_RUN.

| Element | Motion |
|---|---|
| Screen change | fade 320 ms + scale 0.96→1 (Ease.enter) |
| Home entrance | header, hero, critical button, then tiles; staggered rise 34–40dp + fade, about 45 ms per item; one light sweep across the Start hero (once, no loop) |
| Counts | `Count`: the old number slides up and out while the new one slides in |
| Route status | colour cross-fade 300 ms; tap scale 0.92 |
| Question → question | horizontal slide in reading direction (RTL-aware; back reverses), 420 ms in / 260 ms out |
| Option tiles | staggered rise; selection animates background and border 220 ms; check badge springs in (damping 0.45); press scale 0.95 + haptic tick |
| Progress | segment widths spring; colour 300 ms |
| Live proposed route | background colour morph 450 ms; route name and icon spring in from 0.6 scale |
| Result hero | circular colour reveal from the icon, 700 ms; icon ring springs from 0.3 (damping 0.42); precaution chips stagger in; concentric rings fade with the reveal |
| Confirm | modal dim; the check path draws 520 ms; haptic confirm (heavy for immediate routes); optional auto-return after N seconds (admin; default off) |
| Admin | section cross-fade + 1/14 slide; nav highlight colour 220 ms; modals spring-scale in |

Rules: no infinite or decorative loops; no flashing; clinical content is composed at t=0, so nothing waits on an animation; "Critical now" is never delayed. Reduced mode replaces all of these with cuts.
