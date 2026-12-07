# Document Intelligence & Synthetic OCR Stress Report (Sprint 03 Updated)

**Verification Level**: `Desktop synthetic proxy executed` ([doc_benchmark.py](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/experiments/doc_benchmark.py) \(\to\) [doc_intelligence_results_sprint03.json](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/doc_intelligence_results_sprint03.json)) + `JVM Unit Tests Passed` ([DocumentQualityTest.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/test/java/org/aarogya/edge/DocumentQualityTest.kt) `3/3`, [SpatialTableParserTest.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/test/java/org/aarogya/edge/SpatialTableParserTest.kt) `1/1`).  
**Explicit Hardware Scope**: `C:\Users\Sayoj\AppData\Local\Android\Sdk\emulator\emulator.exe` is absent and no physical handset is connected (`adb devices -l` -> `emulator-5554 offline`). Android-native ML Kit (`Latin` + `Devanagari`) measurements remain **BLOCKED**; WinRT (`en-US`) metrics are desktop proxy measurements only.

## 1. CV Quality Gate + Spatial Multi-Column Benchmark (`doc_intelligence_results_sprint03.json`)

| Case ID | Laplacian Blur Var | Contrast (`P99-min`) | CV Quality Decision | Flat WinRT CER | Spatial CER | Flat Rows | Spatial Rows | Expected |
| :--- | :---: | :---: | :--- | :---: | :---: | :---: | :---: | :---: |
| `S01_clean_en` | `935.43` | `220` | `SHARP` / `ADEQUATE` (`usable=True`) | `0.0114` | `0.0114` | `6` | `6` | `6` |
| `S02_rot4_en` | `1297.50` | `220` | `SHARP` / `ADEQUATE` (`usable=True`) | `0.0398` | `0.0398` | `4` | `4` | `6` |
| `S03_blur_en` | **`35.87`** | `169` | **`BLURRY` (`usable=False`)** | `0.0795` | `0.0795` | `0` | **`0`** | `6` |
| `S04_lowcontrast_en` | `113.70` | `76` | `SHARP` / `ADEQUATE` (`usable=True`) | `0.0227` | `0.0227` | `6` | `6` | `6` |
| `S05_partial_abstention` | `657.24` | `220` | `SHARP` / `ADEQUATE` (`usable=True`) | `0.0092` | `0.0092` | `2` | **`2`** | `2` |
| `S06_two_col_table` | `1795.27` | `220` | `SHARP` / `ADEQUATE` (`usable=True`) | **`0.5000`** | **`0.0250`** | `0` | **`2`** | `4` |
| `S07_devanagari_hi` | `56.74` | `220` | `MILD_BLUR` / `ADEQUATE` | `0.3607` | `0.3607` | `0` | `0` | `2` |

## 2. Sprint 03 CV & Table Understanding Findings

1. **Native-Scale Focus Patch Required for Blur Detection**: Downsampling a blurred `1100px` scan to `220px` originally erased blur signatures (`blur_variance` stayed `760.23`), and `P90 - P10` histogram spread falsely scored sparse white-paper scans as `LOW_CONTRAST`. Measuring discrete Laplacian variance on the **1:1 center patch** (`<= 360×240`) paired with **`P99 - min`** ink-to-paper spread accurately caught `S03_blur_en` (`35.87 < 45.0 -> BLURRY`, `usable=False`) before silent `0/6` extraction failure.
2. **Spatial Horizontal-Gutter Splitting Fixes Two-Column Reading Order (`S06`)**: `SpatialTableParser.reconstructLines(...)` grouped word bounding boxes by y-band overlap and split horizontal column gaps `>= max(44px, 2.2 * lineHeight)`, slashing CER from **`0.5000` -> `0.0250`** (`20×` improvement). The remaining `2/4` rows with OCR decimal spaces (`"13. 4"`, `"1. 1"`) are surfaced cleanly in order for human confirmation rather than silently auto-edited.
3. **Partial Rows Abstained Safely (`S05`)**: `2/2` complete rows extracted and `0` incomplete rows fabricated.

*Plot*: [cv_ocr_spatial_comparison.svg](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/plots/cv_ocr_spatial_comparison.svg)
