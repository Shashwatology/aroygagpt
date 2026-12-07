# Evidence Register — Aarogya (Sprint 03 Updated)

Reproducible artifact hashes and environment metadata are recorded in [ARTIFACT_MANIFEST.json](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/ARTIFACT_MANIFEST.json).

## Verified Sprint 03 Artifact Matrix

| Artifact / Component | Path | Highest Verified Level | Exact Verification Command / Observed Metric |
|---|---|---|---|
| Android App, CV Quality & Spatial Table Lens | `app/src/main/java/org/aarogya/edge/` | `Compilation verified` | `.\gradlew.bat --console=plain --rerun-tasks :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` |
| Debug APK (`arm64-v8a`) | `app/build/outputs/apk/debug/app-debug.apk` | `Compilation verified` (`80,139,276` B, SHA-256 `D728123A...49DFF`) | `.\gradlew.bat :app:assembleDebug` |
| JVM Unit, CV, Spatial, Geometry & Red-Team Suite | `app/src/test/java/org/aarogya/edge/` | `JVM tests passed` (**`35/35`**, `0` fail, `0` skip) | `AdaptivePolicyTest` (4), `CoreTest` (10), `DocumentQualityTest` (3), `DocumentSectionsTest` (3), `LensGeometryTest` (3), `RedTeamTest` (11), `SpatialTableParserTest` (1) |
| Failure Taxonomy & Calibration Audit | `research/experiments/analyze_failures_sprint03.py`, `audit_calibration_sprint03.py` | `Desktop experiment executed` | `5/35` OOD & `23/129` error taxonomy; U-10 & Q-5 ECE by `EN/HI/MR` |
| Clause-Scoped Emergency Safety Matrix | `research/experiments/eval_safety_matrix.py`, `Safety.kt` | `Desktop experiment executed` + `JVM passed` | `15/15` sensitivity (`0%` FN), `10/10` non-urgent specificity (`0%` FP) |
| Expanded Adaptive vs Fixed Policy (`N=18`) | `research/experiments/run_adaptive_eval_v2.py` | `Desktop experiment executed` | Compute median `0.0 ms` vs `12,262.95 ms`; total mean `5,376.16 ms` vs `15,946.94 ms` |
| CV Blur/Contrast + Spatial Table Proxy | `research/experiments/doc_benchmark.py`, `DocumentQuality.kt`, `SpatialTableParser.kt` | `Desktop experiment executed` (`WinRT en-US` proxy) | `S03_blur_en`: `35.87` (`BLURRY`, `usable=False`); `S06` CER `0.5000 -> 0.0250` |
| Android Live Camera & ML Kit Runtime | `AarogyaLensPane`, `OfflineTest.kt` | **BLOCKED** (`emulator.exe` absent, `emulator-5554 offline`, no handset) | `.\gradlew.bat :app:assembleDebugAndroidTest` (compiled only) |
| `MedGemma 2 E4B` | `Inference.kt` (`LiteRtMedicalEngine`) | `Implementation complete` (**BLOCKED** HTTP 401 gated weights) | — |
| Human Usability (`MAUQ`) & Clinical Review | `design/USABILITY_PROTOCOL.md`, `EXTERNAL_EVALUATION_PROTOCOL.md` | `Implementation complete` (protocol only; `0` participants) | — |
