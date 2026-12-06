# Aarogya Edge

An offline Android health education and document-reading prototype for English, Hindi and Marathi. It ships with ten searchable healthcare topics. Each result includes its verified source URL and identifies how the app selected it.

## Install

Download the ARM64 debug APK from this repository’s Releases or build it locally (`app/build/outputs/apk/debug/app-debug.apk`), then open it on a 64-bit Android 12 or later device. Open **Ask** and try “What is a reference range?”, “मधुमेह क्या है?” or “रक्तदाब म्हणजे काय?”. Core features work without an account. The APK strips `INTERNET` and `ACCESS_NETWORK_STATE` permissions at manifest merge time.

## What you can do

| Screen | Behaviour |
| --- | --- |
| Ask | Browse ten curated topics or ask a question. Emergency phrases, personal dosing/diagnosis queries and off-domain or prompt-override requests take separate safety routes. |
| Scan | Photograph a page with CameraX or select an image, PDF or video. Bundled ML Kit OCR reads Latin and Devanagari (up to 6 PDF pages or 3 sampled video frames) and reports how much it read. |
| Review | Correct the OCR before confirming it. A complete printed lab row must contain a test name, value, unit and printed range. Send verified text directly to **Ask** or save an encrypted note. |
| Save | Chat and scanned text stay in memory by default. Explicitly saving a confirmed note encrypts it with an Android Keystore AES-256-GCM key. |
| Voice | Dictation requires Android 13+, an on-device speech service and an installed language pack. Read-aloud requires an installed offline TTS voice. |
| Models | View device RAM and ABI tier, import a compatible LiteRT-LM file via Android Storage Access Framework (verified by exact byte length and SHA-256), and switch between library mode and local model selection. |

## Local model provisioning

The app accepts the portable variants below. Keep a copy of the model file on the phone and allow the same amount of free private storage plus 256 MiB for import. All model modes return curated localized text selected from retrieved sources. MedGemma also offers an experimental document-type label (`LAB`, `PRESCRIPTION`, `OTHER`) for imported photographs.

| Mode | Suggested device | File |
| --- | --- | --- |
| Reference library | ARM64, Android 12+ | Bundled with the app |
| OLMo 2 1B | 6 GB class and above | [Portable Q4 checkpoint, 0.93 GB](https://huggingface.co/litert-community/OLMo-2-1B-Instruct/blob/423cfd834190797d0ca29725c0a1aee6508fabf0/OLMo-2-1B-Instruct_q4_block32_ekv4096.litertlm) |
| MedGemma 2 E4B | 12 GB class and above | [Portable checkpoint, 4.69 GB, HAI-DEF access terms](https://huggingface.co/litert-community/medgemma-2-e4b-it-litert-lm/blob/077ef7b1dcf9f25bc846966d45fbe7f9264a3ddc/medgemma-2-e4b-it.litertlm) |

RAM tiers are eligibility checks. Available memory, drivers and the model format affect whether initialization succeeds. [Google’s MedGemma deployment notes](https://developers.google.com/edge/litert-lm/models/medgemma-2)

## Build and verify

Install JDK 17 and Android SDK platform 37.0 with build tools 36.0.0. Set `ANDROID_HOME` to the SDK, or use Android Studio’s generated `local.properties`.

```sh
python training/train.py
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

Use `gradlew.bat` on Windows. The debug APK is written to `app/build/outputs/apk/debug/`. Instrumentation needs an authorized Android device. The GitHub Actions workflow uses an x86-64 emulator build and enables airplane mode before instrumentation.

## Models and evaluation

The shipped topic ranker (`app/src/main/assets/ranker.json`) is a multinomial logistic regression classifier trained in pure Python (`training/train.py`) over normalized character trigrams on 300 balanced synthetic phrases across 10 topics and 3 languages (`en`, `hi`, `mr`), with 5-fold stratified cross-validation (`237/300 = 79.0%` CV accuracy, selected `l2 = 0.001`). SQLite FTS5 first filters explicit vocabulary matches (`topics.json`), and the learned ranker weights order eligible candidates.

- `fixtures/antigravity-eval.tsv` (21 held-out queries across 7 core topics): **21/21** (7/7 EN, 7/7 HI, 7/7 MR).
- `fixtures/extended-eval.tsv` (60 held-out queries across all 10 topics): **60/60** (20/20 EN, 20/20 HI, 20/20 MR).

Native generation (`LiteRtMedicalEngine` / `LightweightLocalEngine`) may select a supplied topic ID or abstain; all other native output is discarded before display. See [Model Card](MODEL_CARD.md) and [Training data and evaluation](training/).

## Source material and privacy

Courtesy of MedlinePlus from the National Library of Medicine. The project wrote short summaries and Hindi/Marathi adaptations of health-topic and medical-test information. Each card records its source URL and edition date. Translations await independent clinical and language review. [MedlinePlus reuse guidelines](https://medlineplus.gov/about/using/usingcontent/) · [Local reference cards](app/src/main/assets/topics.json) · [India emergency reference](https://www.mha.gov.in/emergency-response-support-system-erss)

The app uses no remote AI or translation service. Android backup is disabled (`android:allowBackup="false"`), `FLAG_SECURE` prevents screen capture of sensitive screens, camera captures are read from private cache and deleted after OCR, and online BHASHINI (`BhashiniOnlineAdapter`) remains disabled in this offline build.

## Project Documentation

- [Architecture & Diagrams](ARCHITECTURE.md)
- [Model Card](MODEL_CARD.md)
- [Data Sources & Licensing](DATA_SOURCES.md)
- [Test Report](TEST_REPORT.md)
- [Limitations & Roadmap](LIMITATIONS.md)
- [Environment & Verification](ENVIRONMENT.md)
- [Synthetic Sample Documents](samples/)
