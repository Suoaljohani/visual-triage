---
name: vtriage-release-critic
description: Perform independent quality gates, anti-template critique, test evidence audit and APK release preparation; invoke at each phase and final delivery.
---
# vtriage-release-critic

## Workflow
Read QA-and-delivery and scope. Audit all 26 screens, instance registry, six routes, local data, clinical lock, no prohibited features. Inspect actual screenshots for card clones, meaningless decor, optical misalignment, Arabic issues, unreadable labels, clipped or dead controls. Compare against chosen design study and document revisions. Verify functional, safety, accessibility, offline, backup, report and performance tests from logs, not self-attestation. Check build exists, actual path/signature/checksum, merged manifest, license register, reproducible commands. Use PASS/FAIL/NOT_RUN; do not substitute HTML for APK or debug build for clinical release. Deliver STATUS.md, DECISIONS.md, QA-REPORT.md, APK if actually built, known blockers and independent clinical acceptance gate. Never publish/deploy or expose secrets without authorization.

## Project rule
Apply `CLAUDE.md` and master spec. Inspect existing files before changes; document deviations and test evidence. Do not make unsupported success claims.
