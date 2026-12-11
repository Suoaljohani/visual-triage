# Claude Code skills playbook
Nine original project skills are in `.claude/skills/<name>/SKILL.md` following the documented Claude Code format. They are instructions/workflows, not installed binaries, third-party services, or guarantees. No permissions are pre-approved; no network execution scripts are injected. Extract `.claude` intact; use `/vtriage-art-director` etc. Claude may load relevant skills automatically based on description. Root CLAUDE.md keeps non-negotiable constraints always visible. Do not install generic frontend skills indiscriminately; native Android and clinical context are central. These custom skills are meant to complement verified built-in debugging/review tooling where available, not replace it. Their invocation has not been tested in an actual Claude Code environment.

| Skill | When |
|---|---|
| vtriage-art-director | first, then each new composition |
| vtriage-motion-director | state transitions, every element |
| vtriage-vector-optics | assets, light, material, logo fidelity |
| vtriage-native-android | architecture, implementation and build |
| vtriage-clinical-safety | any policy, route or decision change |
| vtriage-local-data | local DB, privacy, exports, recovery |
| vtriage-human-factors | every clinical and administrative screen |
| vtriage-performance-lab | native profiling and motion optimization |
| vtriage-release-critic | independent phase gates and final APK |

Suggested flow: art + vector → motion + native → clinical + local data continuously → human factors + performance → release critic. Use one or several as appropriate. If skill is not recognized, inspect `.claude/skills` and invoke manually; do not assume installed globally. Review changes with actual screenshots and logs. Source: https://code.claude.com/docs/en/skills
