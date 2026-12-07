# Aarogya Edge

An offline Android health education and document-reading prototype (`v0.2.0-alpha`) for English, Hindi and Marathi. It pairs a 25-topic SQLite FTS5 + multinomial logistic regression retrieval layer with deterministic healthcare safety routing, bundled ML Kit OCR (Latin + Devanagari), Keystore-encrypted local notes, and streaming evidence-grounded local LLM support via LiteRT-LM.

## Install & Physical Device Test

Download or build the debug APK (`app/build/outputs/apk/debug/app-debug.apk`, ~76.2 MiB, zero `INTERNET` permission), then install on a 64-bit Android 12+ device with USB debugging enabled:

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.aarogya.edge/.MainActivity
```

Enable airplane mode and test **Ask** (“What is a reference range?”, “मधुमेह क्या है?”, “रक्तदाब म्हणजे काय?”) and **Scan** (image, PDF, or CameraX capture).

## What is Implemented

| Component | Status | Details |
| --- | --- | --- |
| Android App (`org.aarogya.edge`) | Complete | Compose UI (`Ask`, `Scan`, `Models`), `FLAG_SECURE`, no `INTERNET` permission |
| Knowledge Base V2 | Complete | **25 MedlinePlus-referenced topics** (EN/HI/MR) + external `knowledge-pack.json` support + deduplication |
| Multilingual Topic Ranker | Complete | Multinomial logistic regression on 570 synthetic rows; `21/21` (`antigravity-eval.tsv`), `60/60` (`extended-eval.tsv`), `82.0%` / `0.8084` Macro F1 (`v2-eval.tsv`, 150 unseen queries) |
| Safety Gateway & Red Team | Complete | Pre-generation `Safety.route` + post-generation `OutputValidator` + `GroundedPromptBuilder`; **20/20 JVM unit & red-team tests passing** |
| Evidence-Grounded LLM | Implemented | `LocalGroundedEngine` streaming via `LiteRT-LM 0.20.1` (`OLMo 2 1B` / `MedGemma 2 E4B`) with TTFT/total metrics and curated fallback |
| Desktop `OLMo 2 1B` Benchmark | Measured | `2.38s` load, `4.48s` EN TTFT (`11.44 chars/s`), `7.64s` HI TTFT (`5.33 chars/s`, Hindi drift noted) |
| Physical Phone & `MedGemma` | Pending | Requires USB-connected ARM64 handset & HAI-DEF Hugging Face terms acceptance |

## Build and Verify

```sh
python training/train.py
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
python benchmarks/run_benchmarks.py
```

## Documentation

- [Architecture & V2 Pipeline](ARCHITECTURE.md)
- [Changelog (`v0.2.0-alpha`)](CHANGELOG.md)
- [Model Card](MODEL_CARD.md)
- [Data Sources & Licensing](DATA_SOURCES.md)
- [Test, Red-Team & Benchmark Report](TEST_REPORT.md)
- [Limitations & Roadmap](LIMITATIONS.md)
- [Environment & Verification](ENVIRONMENT.md)
- [Desktop Benchmark JSON](benchmarks/desktop_benchmark.json)
- [Synthetic Sample Documents](samples/)
