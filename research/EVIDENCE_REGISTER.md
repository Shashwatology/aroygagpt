# Evidence Register — Aarogya (Sprint 02 Updated)

Every technical and scientific claim is mapped to its exact artifact path, verification level, and reproducible command.

## Evidence Taxonomy
1. `Implementation complete` — source code written in repository.
2. `Compilation verified` — built cleanly via Gradle/Kotlin compiler.
3. `JVM tests passed` — deterministic JUnit 4 tests executed on JVM (`31 / 31`).
4. `Desktop experiment executed` — reproducible Python/WinRT-OCR/LiteRT-LM script executed on Windows 11 ARM64 host.
5. `Android runtime verified` — executed on Android emulator or physical device.
6. `Independently evaluated` — evaluated on external/independent data or by an independent reviewer.
7. `Human validated` — empirical usability study with human participants.
8. `Clinically validated` — prospective clinical evaluation with licensed clinicians.

## Verified Sprint 02 Artifact Register

| Artifact / Component | Path | Highest Verified Level | Exact Verification Command / Observed Metric |
|---|---|---|---|
| Android App & Upgraded Aarogya Lens UI | `app/src/main/java/org/aarogya/edge/` | `Compilation verified` | `.\gradlew.bat --console=plain --rerun-tasks :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` |
| Debug APK (`arm64-v8a`) | `app/build/outputs/apk/debug/app-debug.apk` | `Compilation verified` (`80,106,508` B, SHA-256 `F98748FA...EFA7`) | `.\gradlew.bat :app:assembleDebug` |
| Unit, Policy, Lens Geometry & Red-Team Suite | `app/src/test/java/org/aarogya/edge/` | `JVM tests passed` (**`31/31`**, `0` fail, `0` skip) | `AdaptivePolicyTest` (4), `CoreTest` (10), `DocumentSectionsTest` (3), `LensGeometryTest` (3), `RedTeamTest` (11) |
| Instrumentation Suite (`OfflineTest.kt`) | `app/src/androidTest/java/org/aarogya/edge/OfflineTest.kt` | `Compilation verified` (`Android runtime verified` **PENDING**) | `.\gradlew.bat :app:assembleDebugAndroidTest` |
| Selective Prediction & Temperature Scaling | `research/experiments/run_selective_prediction.py` | `Desktop experiment executed` | `python research/experiments/run_selective_prediction.py` (`ECE 0.4671->0.0724`, `F` OOD reject `30/35`) |
| Adaptive vs Fixed OLMo 2 1B Evaluation | `research/experiments/run_adaptive_eval.py` | `Desktop experiment executed` | `.local\litert\Scripts\python.exe research/experiments/run_adaptive_eval.py` |
| Synthetic Document Intelligence Proxy | `research/experiments/doc_benchmark.py` | `Desktop experiment executed` (WinRT `en-US` proxy) | `python research/experiments/doc_benchmark.py` (`6/6` clean `LabParser`, `2/2` partial abstention) |
| Bundled `ranker.json` (750 rows, 25 topics) | `app/src/main/assets/ranker.json` | `Desktop experiment executed` | `python training/train.py` (`72.13%` 5-fold CV, `86.67%` V2 eval) |
| Locked 90-query Test Set (`locked_test.tsv`) | `research/data/locked_test.tsv` | `Desktop experiment executed` (preserved unchanged) | Verified byte-identical with `0` train overlap |
| `MedGemma 2 E4B` | `Inference.kt` (`LiteRtMedicalEngine`) | `Implementation complete` (**BLOCKED** HTTP 401 gated weights) | — |
| Physical Handset & Live ML Kit Camera | `AarogyaLensPane` (`LensScreen.kt`) | `Compilation verified` + `JVM LensGeometryTest` (**BLOCKED** no phone) | `adb devices -l` -> `emulator-5554 offline` |
| Human Usability (`MAUQ`) & Clinical Review | `design/USABILITY_PROTOCOL.md`, `EXTERNAL_EVALUATION_PROTOCOL.md` | `Implementation complete` (protocol only; `0` participants) | — |
