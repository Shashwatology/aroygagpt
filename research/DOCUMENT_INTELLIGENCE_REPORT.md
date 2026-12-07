# Document Intelligence & Synthetic OCR Stress Report

**Verification Level**: `Desktop synthetic proxy executed` ([doc_benchmark.py](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/experiments/doc_benchmark.py) \(\to\) [doc_intelligence_results.json](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/doc_intelligence_results.json)).  
**Explicit Hardware Scope**: Synthetic Pillow PNGs tested on Windows via local pixel-OCR (`Windows.Media.Ocr`, `en-US`) plus an exact Python port of the hardened Kotlin `LabParser.extract()` regex ([Safety.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/Safety.kt#L69-L74)). **Real smartphone camera ML Kit (`Latin` + `Devanagari`) runtime tests remain `BLOCKED` pending physical Android handset.**

## 1. Benchmark Matrix & Degradation Results (`doc_intelligence_results.json`)

| Case ID | Condition | CER | WER | Numeric Exact | Unit Preserved | Clean `LabParser` | OCR `LabParser` | Expected Rows |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `S01_clean_en` | Clean single-column EN panel | `0.0114` | `0.0769` | `6/6` | `5/6` | `6` | `6` | `6` |
| `S02_rot4_en` | Rotated `+4.5°` scan | `0.0398` | `0.1923` | `6/6` | `5/6` | `6` | `4` | `6` |
| `S03_blur_en` | Gaussian blur (`r=1.2`) | `0.0795` | `0.3846` | `5/6` | `4/6` | `6` | **`0`** | `6` |
| `S04_lowcontrast_en` | Low contrast (`0.35x`) | `0.0227` | `0.0769` | `6/6` | `5/6` | `6` | `6` | `6` |
| `S05_partial_abstention` | Missing unit / missing range | `0.0092` | `0.0667` | `2/2` | `1/2` | `2` | **`2`** | `2` |
| `S06_two_col_table` | Two-column merged lab sheet | **`0.5000`** | **`0.8125`** | `2/4` | `4/4` | `2` | **`0`** | `4` |
| `S07_devanagari_hi` | Devanagari HI + numeric panel (`en-US` proxy) | `0.3607` | `0.3750` | `2/2` | `1/2` | `2` | **`0`** | `2` |

## 2. Three Concrete Engineering Findings

1. **`LabParser` Bug Discovered & Fixed (`HbA1c` / `Vitamin B12` / Negative Values)**:
   - Before Sprint 02, `Safety.kt` `LabParser` excluded digits (`\p{N}`) inside test names and `-` inside numeric values, silently dropping `HbA1c 6.8 % (4.0-5.6)`, `Vitamin B12 310 pg/mL (200-900)`, and signed values like `Base Excess -1.2 mEq/L (-2.0 - +2.0)`.
   - After hardening (`Safety.kt` lines 69-74 + JVM regression test `labParserExtractsAlphanumericBiomarkersAndRejectsPartialRows`), clean single-column extraction reaches **`6/6`**, while partial rows (`Serum Glucose 142`, `Unknown Marker 99 (10-20)`) still abstain (`2/2`) with zero hallucinated units or ranges.
2. **Real Failure Modes Under OCR Noise (`S02`, `S03`, `S06`)**:
   - **Glyph confusion on clean/rotated images**: `Vitamin B12` read as `Vitamin 812`, `uIU/mL` as `ulU/mL`, `0` as `Ø` or `e` (`(4.Ø-5.6)`, `(-2.e-2.e)`). Rather than guessing corrupted bounds under rotation (`S02`) or blur (`S03`), `LabParser` safely drops unparseable rows (`4/6` on rotated, `0/6` on blurred) and relies on the user inspecting the cropped image in **Aarogya Lens** or **OCR Verify**.
   - **Multi-column reading-order collapse (`S06`)**: WinRT serialized left and right columns vertically (`Hemoglobin ... Creatinine ... Sodium ... Potassium` separated from their values), collapsing `LabParser` to **`0/4`** rows and spiking CER to `0.5000`. Multi-column table cell grouping remains an unresolved limitation requiring manual user confirmation or future geometric column clustering.
3. **Why Dual-Script Recognition Is Non-Negotiable (`S07`)**:
   - Running a Latin-only recognizer (`en-US`) on mixed Hindi/Marathi reports destroyed Devanagari test labels (`CER = 0.3607`, `0/2` extracted rows), directly motivating the dual-script `Devanagari + Latin` merge implemented in [LensScreen.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensScreen.kt).

## 3. Offline Image Files vs Real Smartphone Camera

- **Covered here**: Deterministic Pillow PNG generation + desktop WinRT pixel OCR + `LabParser` parity (`JVM` and Python).
- **Not yet tested (Blocked)**: Live autofocus, rolling-shutter motion blur, shadows, moiré patterns, and Android ML Kit (`Latin` + `Devanagari`) bounding-box behavior on a physical handset (`adb devices` currently shows no handset attached).
