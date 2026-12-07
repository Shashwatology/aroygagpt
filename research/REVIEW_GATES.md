# Independent Review Gates — Sprint 02 (Updated After Verification)

> **Policy Change**: Gates 1–7 use granular verification levels rather than binary self-certified passes. Automated checks by the authoring system do **not** claim independent human evaluation or clinical validation.

| Gate | Scope | Highest Verified Level (Post-Sprint 02) | Remaining Requirements for Full Closure |
|---|---|---|---|
| **Gate 1** | Selective prediction & literature grounding | **Desktop Experiment Executed + Literature Verified** (`El-Yaniv & Wiener 2010`, `Geifman & El-Yaniv 2019`, `Guo et al. 2017`; [SELECTIVE_PREDICTION_REVIEW.md](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/SELECTIVE_PREDICTION_REVIEW.md)) | Independent external peer review |
| **Gate 2** | Technical implementation & safety hardening | **Compilation Verified + JVM Tests Passed (`31/31`)** (`Safety.kt`, `Grounding.kt`, `Inference.kt`, `LensGeometry.kt`) | Independent third-party code audit; physical Android execution |
| **Gate 3** | Dataset & evaluation integrity | **Desktop Experiment Executed (`locked_test` preserved, `prospective_dev` `N=78`, `prospective_challenge` `N=186`, `0` train overlap)** | Independently authored real-world patient/CHW corpus (`N >= 1,000`, [EXTERNAL_EVALUATION_PROTOCOL.md](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/EXTERNAL_EVALUATION_PROTOCOL.md)) |
| **Gate 4** | Calibration & model comparison | **Desktop Experiment Executed (`ECE: 0.4671 -> 0.0724`, OLMo 1B comparison)** | MedGemma 2 E4B weights (HTTP 401 blocked) + physical handset comparison |
| **Gate 5** | Flagship `Aarogya Lens` & doc intelligence | **Compilation Verified + `LensGeometryTest` Passed (`3/3`) + Synthetic OCR Proxy (`7` cases)** | Physical Android CameraX coordinate registration, freeze/crop UI & dual-script ML Kit verification |
| **Gate 6** | Physical device & accessibility validation | **Blocked (No Handset Connected; `emulator-5554 offline`)** | USB-connected ARM64 handset, real screenshots, TalkBack/200% scaling verification |
| **Gate 7** | Clinical & human usability evaluation | **JVM Red-Team Passed (`11/11`); Human/Clinical Blocked** | Licensed clinician rubric grading + `MAUQ` usability study (`n = 15–30`) |
