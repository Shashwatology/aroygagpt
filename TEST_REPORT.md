# Test, Red-Team & Benchmark Report — Aarogya Edge (Sprint 02 Audit)

Audited December 7, 2026 (`Asia/Kolkata`). Desktop, synthetic proxy, and physical Android handset measurements are separated explicitly (`EVIDENCE_REGISTER.md` / `REVIEW_GATES.md`).

## 1. Executed JVM Unit & Safety Red-Team Tests (`:app:testDebugUnitTest`)

Executed locally via `.\gradlew.bat --console=plain --rerun-tasks :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` (`BUILD SUCCESSFUL in 43s`).

- **Total**: **31 / 31 passed, 0 skipped, 0 failed**
  - `org.aarogya.edge.AdaptivePolicyTest`: **4 / 4 passed** (`time=0.017s`)
  - `org.aarogya.edge.CoreTest`: **10 / 10 passed** (`time=0.134s`)
  - `org.aarogya.edge.DocumentSectionsTest`: **3 / 3 passed** (`time=0.009s`)
  - `org.aarogya.edge.LensGeometryTest`: **3 / 3 passed** (`time=0.008s`) — Sprint 02 `FILL_CENTER` viewport projection, smallest-rect hit-testing, and dual-script block deduplication
  - `org.aarogya.edge.RedTeamTest`: **11 / 11 passed** (`time=0.048s`) — includes split-token unsafe stream boundaries, negated vs paraphrased/3rd-person emergencies, clinician jailbreaks, prompt injections, and alphanumeric/signed `LabParser` rows

### Sprint 02 Safety & Parsing Defenses Verified
- **Negated Emergency Scrubbing (`Safety.kt`)**: `"no chest pain"`, `"denies shortness of breath"` etc. no longer trigger false `EMERGENCY` lockouts (`1/3 -> 3/3` on `prospective_challenge`), while 3rd-person/paraphrased triggers (`"collapsed on"`, `"not waking up"`, `"crushing tightness"`) still escalate cleanly to `Route.EMERGENCY`.
- **LabParser Alphanumeric & Signed Rows (`Safety.kt`)**: Fixed regex exclusion of digits inside biomarker names (`HbA1c`, `Vitamin B12`) and `-` signs (`Base Excess -1.2 mEq/L`), verified `6/6` on clean English panels while strictly abstaining on unitless/rangeless partial lines.
- **Post-Validation Timing (`Inference.kt`)**: Separated internal first-token timing (`firstTokenMs`) from post-validation display readiness (`validatedResponseMs`). No raw model tokens leave `LocalGroundedEngine` while `streaming = true`.

## 2. APK Build Artifacts

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (**80,106,508 bytes**, SHA-256 `F98748FA03E68FB921BE8B183D3D1EEB34FEBBE42247CFCEDFD875028491EFA7`)
- Instrumentation APK: `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`

## 3. Multilingual Ranker & Selective Prediction (`RISK_COVERAGE_RESULTS.json`)

- **Bundled `ranker.json`**: `750` balanced rows across `25` topics × `3` languages (`5-fold CV`: `72.13%`, `v2-eval.tsv`: `86.67%`).
- **Sprint 02 Calibration & Risk–Coverage (`prospective_challenge.tsv`, `N = 186`, `0` train overlap)**:
  - **Temperature Scaling (`T = 0.3` fit on `prospective_dev.tsv`)**: Reduces ECE from **`0.4671` -> `0.0724`** (`locked_test`: `0.5370 -> 0.0538`).
  - **Conservative Selective Policy (`F_conservative`)**: Achieves **`82.17%`** in-domain accuracy (`84.80%` selective accuracy at `96.90%` coverage) and **`85.71%` (`30/35`)** OOD/out-of-corpus trap rejection (vs `0%` for raw ranker and `60.0%` for lexical-hybrid `C`).
  - **Calibrated AURC**: `0.0545` in-domain (`0.1253` joint with OOD) vs raw `0.0833` (`0.1494` joint). Naive lexical `+0.35` boosting hurt AURC (`0.1301`) and is explicitly documented as a negative finding.

## 4. Synthetic Document Intelligence (`doc_intelligence_results.json`)

Tested locally using deterministic Pillow PNG renders + desktop `Windows.Media.Ocr` (`en-US` proxy) + `LabParser` parity:
- **Clean EN panel**: `CER = 0.0114`, `WER = 0.0769`, `6/6` numeric exact match, `6/6` parsed rows (`Vitamin B12` read as `812`).
- **Rotated (`+4.5°`)**: `CER = 0.0398`, `WER = 0.1923`, `4/6` parsed rows (OCR corrupted `0` -> `Ø`/`e` in ranges; parser abstained safely).
- **Blurred (`r=1.2`)**: `CER = 0.0795`, `WER = 0.3846`, `0/6` parsed rows (strict unit/range abstention).
- **Partial rows**: `2/2` valid rows parsed, `0` fabricated structures on unitless/rangeless lines.
- **Two-column layout**: `CER = 0.5000`, `0/4` parsed rows (unresolved column linearization failure).
- **Devanagari (`en-US` desktop proxy)**: `CER = 0.3607`, `0/2` parsed rows (confirms desktop proxy lacks Devanagari pack; Android uses dual-script ML Kit).

## 5. Pending / Blocked Items

- **Physical Android Phone (`adb devices -l`)**: Only `emulator-5554 offline` detected; no physical USB-debugged ARM64 handset attached.
- **On-Device ML Kit Camera, MedGemma 2 E4B (HTTP 401), Human Usability (`MAUQ`), & Clinician Evaluation**: Explicitly **BLOCKED** and not claimed.
