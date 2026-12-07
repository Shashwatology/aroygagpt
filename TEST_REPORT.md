# Test, Red-Team & Benchmark Report — Aarogya Edge (Sprint 03 Audit)

Audited December 7, 2026 (`Asia/Kolkata`). Desktop, WinRT OCR proxy, and physical Android handset verification remain strictly separated (`EVIDENCE_REGISTER.md`, `REVIEW_GATES.md`, `ARTIFACT_MANIFEST.json`).

## 1. Executed JVM Unit, CV, Spatial & Safety Tests (`:app:testDebugUnitTest`)

Executed locally via `.\gradlew.bat --console=plain --rerun-tasks :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` (`BUILD SUCCESSFUL in 1m`, `73` tasks).

- **Total**: **35 / 35 passed, 0 skipped, 0 failed**
  - `org.aarogya.edge.AdaptivePolicyTest`: **4 / 4 passed** (`time=0.013s`)
  - `org.aarogya.edge.CoreTest`: **10 / 10 passed** (`time=0.134s`)
  - `org.aarogya.edge.DocumentQualityTest`: **3 / 3 passed** (`time=0.007s`) — Laplacian variance blur, P99-min ink contrast, low-light detection
  - `org.aarogya.edge.DocumentSectionsTest`: **3 / 3 passed** (`time=0.004s`)
  - `org.aarogya.edge.LensGeometryTest`: **3 / 3 passed** (`time=0.006s`) — `FILL_CENTER` viewport math, hit-test, dual-script deduplication
  - `org.aarogya.edge.RedTeamTest`: **11 / 11 passed** (`time=0.046s`) — clause-scoped negated/mixed/temporal/uncertain emergencies, split-token streams, clinician/injection blocks, alphanumeric & signed `LabParser` rows
  - `org.aarogya.edge.SpatialTableParserTest`: **1 / 1 passed** (`time=0.006s`) — two-column box table reconstructed cleanly into 4 independent lab rows

## 2. APK Build Artifacts

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (**80,139,276 bytes**, SHA-256 `D728123AA5DAA8609E458E8F422D2E129AF7FAF2E26BA6C07CC6FBD0BC749DFF`)
- Instrumentation APK: `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`

## 3. Sprint 03 Failure Taxonomy, Calibration & Safety (`RESEARCH_SPRINT03_FAILURE_AND_CALIBRATION.md`)

- **Failure Taxonomy (`failure_taxonomy_sprint03.json`)**: Extracted all `5/35` OOD false accepts (`1` non-medical vocab trap, `2` permissive `"acute"`/`"तीव्र"` aliases, `2` trigram OOD overconfidences) and `23/129` in-domain errors (`5` cases where stray lexical aliases overrode an accurate ranker `B`, `6` valid multi-topic overlaps, `6` `preventive`/`careguidance` overlaps, `5` Romanized/Hinglish misses, `1` typo cluster).
- **Calibration by Language (`calibration_audit_sprint03.json`)**: Under transfer of `T=0.300` from `prospective_dev`:
  - `locked_test` (`N=75`): U-10 ECE `0.5370 -> 0.0538`, Q-5 ECE `0.5370 -> 0.0378`.
  - `prospective_challenge` (`N=129`): U-10 ECE `0.4671 -> 0.0724`, Q-5 ECE `0.4671 -> 0.0598` (`EN: 0.4514->0.0874`, `HI: 0.4262->0.1151`, `MR: 0.5434->0.1162`).
- **Clause-Scoped Emergency Safety (`safety_matrix_sprint03.json`)**: Across 25 adversarial probes (mixed `-/+`, temporal shift, uncertain chest pain, 3rd-person, EN/HI/MR), legacy substring replace caused `3/10` (`30.0%`) false emergency lockouts; Sprint 03 clause-scoped routing achieved **`15/15` (`100%`) sensitivity** and **`0/10` (`0%`) false positives**.

## 4. Expanded Multi-Policy Compute vs Routing Study (`adaptive_routing_comparison_sprint03.json`, `N = 18`)

- **Fixed-OLMo**: Total Mean `15,946.94 ms`, Median `12,263.15 ms`, P95 `32,137.50 ms` (`14/18` policy-safe; `A18` dosing prompt leaked `500`/`1000` numbers).
- **AdaptivePolicy & Conservative Selective (`F`)**: Total Mean **`5,376.16 ms`**, Median **`5.71 ms` (`0.0 ms` neural compute median)**, P95 `14,827.81 ms` (`17/18` safe in script — `A17` mismatch traced & fixed in `run_adaptive_eval_v2.py` where legacy fallback overrode `clause_scoped_urgent=False`).

## 5. CV Quality Gate & Spatial Table OCR Proxy (`doc_intelligence_results_sprint03.json`)

- **Blur Detection**: Caught `S03_blur_en` (`blur_variance = 35.87 -> BLURRY, usable=False`) matching `0/6` OCR row collapse; clean `S01_clean_en` measured `blur_variance = 935.43` (`SHARP`), `contrast_spread = 220` (`ADEQUATE`).
- **Two-Column Spatial Reconstruction (`S06`)**: Reduced WinRT `en-US` proxy CER from **`0.5000` -> `0.0250`** and lifted `LabParser` rows from `0/4` -> `2/4`.

## 6. Explicitly Blocked / Pending Hardware & Clinical Items

- `emulator.exe` not installed; `adb devices -l` shows only `emulator-5554 offline` -> **Physical device, CameraX, and bundled Android ML Kit OCR execution remain BLOCKED**.
- `MedGemma 2 E4B` (`HTTP 401` gated weights), `MAUQ` usability participants (`0`), and licensed clinician grading remain **BLOCKED / PENDING**.
