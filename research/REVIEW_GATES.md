# Independent Review Gates — Sprint 03 (Updated Verification Levels)

> **Policy**: Gates use granular evidence tiers (`Desktop Experiment Executed`, `Compilation Verified`, `JVM Tests Passed`, vs `Blocked`). No gate is upgraded to `Independently Evaluated`, `Human Validated`, or `Clinically Validated` without external data, real Android hardware, authorized MedGemma weights, or human clinical participants.

| Gate | Scope | Highest Verified Level (Post-Sprint 03) | Remaining Requirements for Full Closure |
|---|---|---|---|
| **Gate 1** | Literature review, gap & failure taxonomy | **Desktop Experiment Executed + Taxonomy Published** ([RESEARCH_SPRINT03_FAILURE_AND_CALIBRATION.md](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/RESEARCH_SPRINT03_FAILURE_AND_CALIBRATION.md)) | Independent external peer review |
| **Gate 2** | Safety hardening & implementation audit | **Compilation Verified + JVM Tests Passed (`35/35`)** (`Safety.kt` clause-scoped negation `15/15` sensitivity, `0/10` FP) | Independent third-party code audit; physical Android runtime |
| **Gate 3** | Dataset integrity & calibration transfer | **Desktop Experiment Executed (`0` train overlap, `N=186` challenge, U-10 & Q-5 ECE by EN/HI/MR)** | Independently authored real-world patient/CHW corpus (`N >= 1,000`, [EXTERNAL_EVALUATION_PROTOCOL.md](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/EXTERNAL_EVALUATION_PROTOCOL.md)) |
| **Gate 4** | Multi-policy latency & selective inference | **Desktop Experiment Executed (`N=18`, `Mean/Median/P95` compute vs routing split)** | MedGemma 2 E4B (`BLOCKED` HTTP 401) + physical handset comparison |
| **Gate 5** | Flagship `Aarogya Lens` CV & spatial parsing | **Compilation Verified + JVM CV/Spatial Tests Passed (`7/7`) + WinRT Proxy Executed** | Physical Android CameraX + live ML Kit Latin/Devanagari execution |
| **Gate 6** | Physical device & accessibility validation | **Blocked (No AVD Binary; `emulator-5554 offline`; No USB Phone)** | Physical ARM64 handset screenshots, TalkBack/200% font, thermal/memory logs |
| **Gate 7** | Healthcare safety & human evaluation | **JVM Red-Team Passed (`11/11`) + Safety Matrix (`25/25`); Human/Clinical Blocked** | Licensed physician rubric grading + `MAUQ` usability study (`n = 15–30`) |
