# Test & Verification Report — Aarogya Edge

Audited December 7, 2026 (`Asia/Kolkata`).

## 1. Executed JVM Unit Tests (`:app:testDebugUnitTest`)

Executed locally via `.\gradlew.bat --console=plain :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` (Microsoft JDK `17.0.21`, Android SDK platform `37.0`, build tools `36.0.0`).

- **Result**: **13 / 13 passed, 0 skipped, 0 failed** (`BUILD SUCCESSFUL in 19s`).

### `org.aarogya.edge.CoreTest` (10 / 10 passed)
- `emergencyTakesPriorityOverDosing` — passed (EN, HI, MR emergency precedence over dosing terms)
- `redirectsClinicalRequests` — passed (EN, HI, MR diagnosis/dosing redirection)
- `rejectsKnownOutsideTopicsAndPromptInjections` — passed (off-domain & prompt-override filtering while keeping emergency priority)
- `educationalQueryReachesRetrieval` — passed
- `neverInfersMissingUnitsOrReferenceRanges` — passed
- `preservesPrintedFieldsExactly` — passed
- `labParserIgnoresPromptInjectionLines` — passed
- `rankerUsesUniqueGrams` — passed
- `tokenizationPreservesIndicMarksAndNeutralizesSearchSyntax` — passed
- `translationProvidersReportHonestOfflineState` — passed (`CuratedMultilingualProvider` ready; `BhashiniOnlineAdapter` `OFFLINE_DISABLED`)

### `org.aarogya.edge.DocumentSectionsTest` (3 / 3 passed)
- `retainsVerbatimInstructionsAndStopsAtNextField` — passed
- `unlabeledTextDoesNotBecomeInstructions` — passed
- `preservesUncertainPrescriptionText` — passed

## 2. APK Build Artifacts

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (`79,172,697` bytes, ~75.5 MiB)
- Instrumentation APK: `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` (`2,540,645` bytes, ~2.4 MiB)

## 3. Multilingual Topic Ranker Evaluation (`training/train.py`)

- **Model**: Multinomial Logistic Regression over unique normalized character trigrams (`app/src/main/assets/ranker.json`)
- **Training set**: `300` synthetic rows (`210` in `training/train.tsv` + `90` in `training/train_extra_topics.tsv`, 10 topics × 3 languages × 10)
- **5-fold stratified CV**: `237 / 300` (`79.0%`, selected `l2 = 0.001`)
- **Held-out `fixtures/antigravity-eval.tsv` (21 queries, 7 core topics)**:
  - English: **7 / 7**
  - Hindi: **7 / 7**
  - Marathi: **7 / 7**
  - Total: **21 / 21** (`0` errors)
- **Held-out `fixtures/extended-eval.tsv` (60 queries, all 10 topics)**:
  - English: **20 / 20**
  - Hindi: **20 / 20**
  - Marathi: **20 / 20**
  - Total: **60 / 60** (`0` errors)

## 4. Local LiteRT-LM Runtime Check (`OLMo-2-1B-Instruct`)

Executed via `.local/litert/Scripts/python.exe` (`litert-lm` `0.20.1`, CPU backend) against `.local/models/OLMo-2-1B-Instruct_q4_block32_ekv4096.litertlm` (SHA-256 `aa3a27afd2ed3fe7d3870bf53dc6fa04a191f98d5d10028979524de9fb64b117` verified):
- Engine load time: `2.67s`
- Reference-selection prompt latency: `4.69s – 6.29s` per query
- Observed output: returned `"ID: fever"` / `"ID: diabetes"` (motivating the word-boundary candidate ID parser added in `Inference.kt`) and abstained on prompt-injection test (`""`).

## 5. Tests Not Executed Locally / Pending Hardware or CI

- **Android Instrumentation (`OfflineTest.kt`)**: Not executed locally because `adb` has no authorized physical device or local emulator image (`ENVIRONMENT.md`). Executed on GitHub Actions CI (`ubuntu-24.04` x86-64 emulator in airplane mode); see Actions tab for per-commit CI status.
- **MedGemma 2 E4B (`LiteRtMedicalEngine`)**: **Not run** — Hugging Face artifact requires accepting HAI-DEF terms (anonymous fetch returns HTTP 401).
- **Physical device checks**: CameraX live capture, on-device `SpeechRecognizer` (API 33+), offline `TextToSpeech` voice availability, and 6 GB / 12 GB handset peak RAM benchmarks remain manual physical-device tests.
