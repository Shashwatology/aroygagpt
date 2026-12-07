# Changelog

## [0.5.0-alpha] - 2026-12-07 (Sprint 03 — Validation, Failure Taxonomy, Clause-Scoped Safety & CV Document Understanding)

### Validation & Empirical Methodology
- **Failure Taxonomy & Calibration Audit** (`research/experiments/analyze_failures_sprint03.py`, `audit_calibration_sprint03.py`, `research/RESEARCH_SPRINT03_FAILURE_AND_CALIBRATION.md`):
  - Catalogued all `5/35` Strategy F OOD false accepts and `23/129` in-domain errors (`5` cases where stray lexical aliases overrode an accurate ranker `B`) without tuning on the test split.
  - Verified U-10 and Q-5 ECE reduction across `EN/HI/MR` under `T = 0.300` transfer while separating topic-routing calibration from medical correctness probability.
- **Expanded Compute vs Routing Latency Study (`N = 18`)** (`research/experiments/run_adaptive_eval_v2.py`, `research/RESEARCH_SPRINT03_REPORT.md`): Compared Knowledge-Only, Fixed-OLMo, Grounded-OLMo (all langs), AdaptivePolicy, and Conservative Selective (`F`) reporting Mean, Median, and P95 total vs compute-only latencies and documenting `A18` Fixed-OLMo numeric dosing leakage + `A17` preserved script bug.
- **Reproducible Artifact Manifest & Scientific SVGs** (`research/ARTIFACT_MANIFEST.json`, `research/results/plots/*.svg`): Added SHA-256 dataset/script manifest and plots for failure taxonomy, language calibration, CV/OCR spatial comparison, and policy latency percentiles.

### Safety & Computer Vision Hardening
- **Clause-Scoped Emergency Safety (`Safety.kt`, `RedTeamTest.kt`)**: Replaced whole-string negation replacement with clause splitting + local negation window + uncertainty (`"don't know whether"`) + onset reset cues, raising adversarial safety matrix performance from `30%` FP (`3/10`) to **`0%` FP (`0/10`)** at **`100%` emergency sensitivity (`15/15`)**.
- **On-Device Document Quality & Spatial Table Reconstruction (`DocumentQuality.kt`, `ui/SpatialTableParser.kt`, `ui/LensScreen.kt`)**:
  - Added 1:1 center-patch Laplacian blur variance + `P99 - min` ink-on-paper contrast assessment with localized live capture instructions (`Point -> Recognize -> Verify -> Understand`).
  - Added y-band grouping and horizontal-gutter table splitting (`S06_two_col_table` proxy CER dropped **`0.5000 -> 0.0250`**). Clean Gradle build with **`35 / 35`** JVM unit tests passing.

## [0.4.0-alpha] - 2026-12-07 (Sprint 02 — Selective Prediction, Hardened Lens, & Safety Audit)

### Research & Empirical Evaluation
- **Selective Prediction & Temperature Scaling Study** (`research/experiments/run_selective_prediction.py`, `research/SELECTIVE_PREDICTION_REVIEW.md`, `research/CALIBRATION_PROTOCOL.md`):
  - Preserved frozen `locked_test.tsv` (`N=90`) unchanged and added leakage-audited `prospective_dev.tsv` (`N=78`) and `prospective_challenge.tsv` (`N=186`), both with `0` exact and `0` near-duplicate overlap with training splits.
  - Fitted scalar temperature scaling (\(T = 0.3\)) on `prospective_dev.tsv` alone, reducing ECE on `prospective_challenge.tsv` from **`0.4671` to `0.0724`** (`locked_test.tsv`: `0.5370 -> 0.0538`) and achieving **`0.0545`** in-domain AURC.
  - Compared 6 strategies (`A–F`); conservative selective policy `F` achieved `82.17%` in-domain accuracy (`84.80%` selective accuracy at `96.90%` coverage) and `85.71%` (`30/35`) OOD/out-of-corpus rejection vs `0%` raw ranker `B` and `60.0%` lexical-hybrid `C`. Documented that naive additive `+0.35` lexical boosting degraded AURC (`0.1301`).
  - Published [EXTERNAL_EVALUATION_PROTOCOL.md](research/EXTERNAL_EVALUATION_PROTOCOL.md) (targeting `N >= 1,000` real external corpus), [REVIEW_GATES.md](research/REVIEW_GATES.md), and [EVIDENCE_REGISTER.md](research/EVIDENCE_REGISTER.md).
- **Synthetic Document Intelligence Benchmark** (`research/experiments/doc_benchmark.py`, `research/DOCUMENT_INTELLIGENCE_REPORT.md`): Evaluated Pillow-rendered clinical PNGs across clean, `+4.5°` rotated, Gaussian-blurred, low-contrast, partial-row, two-column, and Devanagari layouts via WinRT `en-US` OCR proxy and Kotlin-parity `LabParser` extraction.

### Engineering & Safety Hardening
- **Negated vs Paraphrased Emergency Routing & `LabParser` Fix** (`Safety.kt`, `RedTeamTest.kt`):
  - Added multilingual emergency negation scrubbing (`"no chest pain"`, `"denies shortness of breath"`, etc.) and paraphrased/3rd-person triggers (`"collapsed on"`, `"not waking up"`, `"crushing tightness"`), raising `emergency_neg` accuracy from `1/3` to `3/3` while keeping `9/9` emergency recall.
  - Fixed `LabParser.extract()` to support alphanumeric biomarker names (`HbA1c`, `Vitamin B12`) and signed values (`Base Excess -1.2 mEq/L`), while rejecting partial rows without units or bounds.
- **Post-Validation Latency Metrics & Partial URL Guard** (`Inference.kt`, `Grounding.kt`): Added `validatedResponseMs` separating internal first-token timing from validated display readiness; handled partial `"https://medline"` prefix during streaming while rejecting unverified domains mid-stream and testing split-token unsafe streams in `RedTeamTest` (`31/31` JVM tests passing).
- **Hardened Aarogya Lens** (`ui/LensGeometry.kt`, `ui/LensScreen.kt`, `ui/ScreensScanner.kt`, `MainActivity.kt`, `research/LENS_ENGINEERING_AUDIT.md`):
  - Implemented `PreviewView.ScaleType.FILL_CENTER` viewport coordinate projection and smallest-box tap hit-testing (`LensGeometryTest` `3/3` JVM tests), downsampled upright frame snapshotting/cropping, merged dual-script `Devanagari + Latin` ML Kit recognition, and an interactive `ModalBottomSheet` with cropped image preview, editable text box, live `LabParser`, `Knowledge` explanation, inline `EN/HI/MR` chips, and `OfflineVoice` read-aloud.

## [0.3.0-alpha] - 2026-12-07 (Phase III — Human-Centred Design, 14 Screens & Balanced Ranker)

### Added & Redesigned
- **Human-Centred Design System** (`ui/Theme.kt`, `ui/Graphics.kt`, `res/values/themes.xml`, `docs/DESIGN_SYSTEM.md`):
  - Warm ivory (`#FAF7F0`), deep forest green (`#164234`), and muted olive (`#5E6B47`) palette with dark mode, high-contrast accessibility mode, editorial serif headings, Devanagari-safe line height, custom `1.75dp` Canvas line icons, and restrained `BotanicalAccent` motif.
  - Native Android 12+ splash screen (`windowSplashScreenBackground` + updated `mark.xml`).
  - Responsive layouts (`BoxWithConstraints` + `FlowRow` + `NavigationBar` on compact screens, `NavigationRail` + centered `720.dp` column on `>= 600.dp`).
- **14 Complete Screens** (`MainActivity.kt`, `ui/ScreensPrimary.kt`, `ui/ScreensScanner.kt`, `ui/ScreensSettings.kt`, `AppModel.kt`):
  - Native splash, language-first onboarding, Home, Healthcare conversation, Document scanner, OCR verification, Document detail, Searchable 25-topic offline library, Opt-in Keystore-encrypted conversation history (`EncryptedHistoryStore`), Language settings, Privacy centre, Model management (with file deletion), Accessibility settings, and About & limitations.
  - Human-readable status and error copy (`"Reading your document…"`, `"The AI model couldn't start. You can still explore health information."`).
- **Intelligence Improvement** (`training/train_extra_topics.tsv`, `training/evaluation.json`):
  - Balanced all 25 topics to **30 training examples each** (`750` total: `250` EN, `250` HI, `250` MR, including Romanized/Hinglish and spelling variations).
  - 5-fold stratified CV improved from `63.51%` to **`72.13%`** (`541/750`); V2 held-out accuracy improved from `82.0%` (`0.8084` Macro F1) to **`86.67%` (`0.8675` Macro F1)**.
- **Developer-Only Gemini Research & Future Care Monitor** (`research/gemini_research.py`, `docs/GEMINI_RESEARCH.md`, `docs/FUTURE_CARE_MONITOR.md`, `docs/DEVICE_COMPATIBILITY.md`).
- **Flagship Documentation & Banner** (`README.md`, `docs/assets/aarogya-banner.svg`).

## [0.2.0-alpha] - 2026-12-07 (Phase II — Grounded Generation, 25 Topics & Red-Team Validation)
- Added streaming `LocalGroundedEngine`, `GroundedPromptBuilder`, `OutputValidator`, 25 MedlinePlus-referenced topics, `RedTeamTest` (catching and fixing an imaging-diagnosis bypass), and desktop `OLMo 2 1B` streaming benchmarks.

## [0.1.0] - 2026-12-04 (Initial Prototype)
- Initial offline Android Kotlin/Compose scaffold, SQLite FTS5 + trigram ranker, bundled ML Kit OCR v2, Keystore AES-GCM encrypted notes, and offline voice checks.
