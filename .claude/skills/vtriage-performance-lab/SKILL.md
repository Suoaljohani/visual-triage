---
name: vtriage-performance-lab
description: Measure native Compose rendering, startup and interaction performance, diagnose jank and optimize without deleting meaning; invoke before release.
---
# vtriage-performance-lab

## Workflow
Establish release-like benchmark config and record hardware/API/refresh/thermal state and build hash. Use Macrobenchmark FrameTimingMetric, startup metrics, trace and actual frame tails; compare p50/p90/p95/p99 and missed deadlines. Nominal budgets 16.67ms at 60Hz, 8.33ms at 120Hz, not promises. Test Home→screening→result, rapid interactions, room map, graph, chart and scrolling. Check unnecessary recompositions/layout, per-frame allocation, overdraw, expensive blur, main-thread disk I/O and animation cancellation. Optimize measured bottleneck; retain meaning, static fallback, compare before/after same device/config. Emulator and browser tests not physical evidence. Record commands and actual trace paths, PASS/FAIL/NOT_RUN. Never invent FPS.

## Project rule
Apply `CLAUDE.md` and master spec. Inspect existing files before changes; document deviations and test evidence. Do not make unsupported success claims.
