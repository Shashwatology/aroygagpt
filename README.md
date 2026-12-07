<div align="center">

<img src="docs/assets/aarogya-banner.svg" alt="Aarogya Edge — Healthcare intelligence, beyond connectivity" width="100%" />

# aarogya.

### Healthcare intelligence, beyond connectivity.

**An offline-first, resource-adaptive, multilingual healthcare AI research platform for Android.**

[![Android offline checks](https://github.com/Shashwatology/aroygagpt/actions/workflows/android.yml/badge.svg)](https://github.com/Shashwatology/aroygagpt/actions/workflows/android.yml)
![Android](https://img.shields.io/badge/Android-Native%20API%2031+-164234?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-164234?style=flat-square&logo=kotlin&logoColor=white)
![LiteRT](https://img.shields.io/badge/Inference-LiteRT--LM-5E6B47?style=flat-square)
![Offline](https://img.shields.io/badge/Architecture-Offline%20First-5E6B47?style=flat-square)
![Status](https://img.shields.io/badge/Status-Research%20Prototype-B58A4A?style=flat-square)

[Architecture](#system-architecture) · [Edge inference](#how-llm-inference-works-offline) · [Training](#training-and-evaluation) · [Benchmarks](#benchmarks) · [Getting started](#getting-started) · [Roadmap](#roadmap)

</div>

---

## Intelligence should not end where connectivity does.

Most conversational AI systems depend on a remote inference server. For users with unreliable connectivity, limited hardware or sensitive medical documents, this creates a fundamental access and privacy problem.

**Aarogya moves the intelligence pipeline onto the device itself.** It combines a locally trained multilingual topic ranker, offline medical knowledge retrieval, quantized language model inference, document OCR, a human-centred 14-screen Compose interface and deterministic safety routing in a native Android application.

The goal is not to build an autonomous doctor. It is to make health information and medical documents easier to understand, even without internet connectivity after setup and model provisioning.

> **Research prototype:** Aarogya is intended for healthcare education and document understanding. It is not a clinically validated diagnostic, prescribing or patient-monitoring system.

## Project at a glance

<div align="center">

| 25 | 750 | 82.17% (`84.8%` selective) | 35 / 35 |
| :---: | :---: | :---: | :---: |
| Referenced health topics | Balanced ranker phrases | Conservative OOD/challenge policy (`85.7%` OOD reject) | JVM unit, CV/spatial, Lens & red-team tests |

</div>

<sub>Reported development Sprint 03 update, 7 December 2026. Topic classification and desktop proxy metrics are not clinical accuracy or physical phone verification. Android hardware and clinical evaluations remain separate gates ([Review Gates](research/REVIEW_GATES.md)).</sub>

| Capability | Current engineering status |
|---|---|
| Offline healthcare knowledge | Implemented: SQLite FTS5 / BM25, 25 MedlinePlus-referenced topics, external `knowledge-pack.json` support |
| Grounded local generation | Implemented: post-validation gated `LocalGroundedEngine` (`validatedResponseMs`), `AdaptivePolicy`, `OutputValidator`; OLMo 2 1B desktop tested; handset pending |
| MedGemma 2 E4B | Provider and SHA-256 verification implemented; gated HAI-DEF weights (HTTP 401) and handset validation pending |
| Human-centred Android UI | Implemented: 14-screen Compose UI (warm ivory / forest green, dark & high-contrast modes, responsive `NavigationRail` / `NavigationBar`); handset verification pending |
| Multilingual access | English, Hindi, Marathi UI, curated reference cards, dual-script OCR and balanced topic ranker |
| Document intelligence | **Aarogya Lens** (`Point -> Recognize -> Verify -> Understand`: CV blur/contrast guidance, `FILL_CENTER` projection, `SpatialTableParser` column splitting, dual-script `Latin + Devanagari` & crop verification sheet); Android camera runtime pending |
| Selective prediction & safety | Temperature scaling transfer across `EN/HI/MR` (`ECE 0.4671 -> 0.0724`), clause-scoped emergency safety (`15/15` sensitivity, `0/10` FP); external `1,000`-query corpus & clinician grading pending |
| Speech | Capability-gated on-device recognition (Android 13+) and offline TTS voices |
| Privacy | Zero `INTERNET` / `ACCESS_NETWORK_STATE` permissions, `allowBackup=false`, `FLAG_SECURE`, Keystore AES-GCM notes & opt-in encrypted history |
| Clinical evaluation | Not completed |

## System architecture

The system is designed around a single trust boundary: the core Android runtime. Input processing, retrieval, generation and validation run locally. Internet access is not required for core workflows once required assets are provisioned.

```mermaid
flowchart TB
    subgraph DEVICE["ANDROID DEVICE · OFFLINE TRUST BOUNDARY"]
        direction TB
        subgraph INPUT["01 · Multimodal input"]
            T["Typed query"]
            V["Voice input · capability gated"]
            C["Camera / gallery"]
            D["PDF / video import"]
        end
        T --> N["Normalize input and language"]
        V --> ASR["On-device speech recognition"] --> N
        C --> OCR["Bundled ML Kit OCR"]
        D --> EX["PDF rendering / sampled video frames"] --> OCR
        OCR --> REVIEW["User review · preserve values and units"] --> N
        N --> SAFE{"02 · Healthcare safety gateway"}
        SAFE -->|Potential emergency| ALERT["Immediate emergency guidance"]
        SAFE -->|Personal diagnosis / dosing| CLIN["Refer to clinician"]
        SAFE -->|Outside scope / injection| REFUSE["Safe refusal"]
        SAFE -->|Eligible healthcare query| RET["03 · Local medical retrieval"]
        RANK["Trained multilingual character-trigram ranker"] --> RET
        KB[("SQLite FTS5 / BM25 · versioned knowledge pack")] --> RET
        RET --> GATE{"04 · Model readiness and capability"}
        GATE -->|No compatible model| K["KnowledgeOnlyEngine"]
        GATE -->|Compatible local model| P["GroundedPromptBuilder"]
        P --> LLM["LiteRT-LM · LocalGroundedEngine"]
        LLM --> CHECK{"05 · Output validation"}
        CHECK -->|Rejected| K
        CHECK -->|Accepted| OUT["06 · Educational response + retrieved sources"]
        K --> OUT
        OUT --> UI["Jetpack Compose · selected language"]
        UI --> TTS["Offline TTS · when available"]
        UI --> STORE[("Opt-in encrypted local note")]
    end
    WEIGHTS["One-time model provisioning · local file import"] -.-> GATE
    SOURCES["Versioned reference knowledge pack"] -.-> KB
    classDef input fill:#E7EFE8,stroke:#648573,color:#183D30
    classDef safety fill:#F9E9DC,stroke:#B9804C,color:#653819
    classDef engine fill:#214F40,stroke:#214F40,color:#FFFFFF
    classDef data fill:#E7EBF3,stroke:#7485A0,color:#26384E
    class T,V,C,D,N,ASR,OCR,EX,REVIEW input
    class SAFE,ALERT,CLIN,REFUSE,CHECK safety
    class RET,GATE,P,LLM,K,OUT,UI engine
    class KB,RANK,STORE,WEIGHTS,SOURCES data
```

**Design invariant:** a missing or incompatible generative model must not make the entire application unusable. Local knowledge retrieval remains available. The offline build does not need a backend server.

### Architecture layers

| Layer | Responsibility | Implementation |
|---|---|---|
| Experience | Native splash, onboarding, 14-screen responsive Compose UI, high-contrast & font scaling | Kotlin / Jetpack Compose (`ui/`) |
| Input | Camera capture, PDF rendering, video frame sampling | CameraX / `PdfRenderer` / `MediaMetadataRetriever` |
| OCR | Latin and Devanagari text recognition | Bundled ML Kit Text Recognition v2 (`16.0.1`) |
| Language | Query normalization and multilingual topic matching | EN / HI / MR aliases and trained ranker |
| Safety | Emergency screening, imaging/dosing redirection, prompt-injection defense | Deterministic Kotlin rules (`Safety.kt`) |
| Retrieval | Reference passage selection and deduplication | SQLite FTS5, BM25, learned ranking (`Knowledge.kt`) |
| Inference | Streaming grounded local language generation | LiteRT-LM `0.20.1` / `.litertlm` models (`Inference.kt`) |
| Validation | Output filtering and curated fallback | `GroundedPromptBuilder` & `OutputValidator` (`Grounding.kt`) |
| Persistence | Opt-in encrypted local notes & conversation history | Android Keystore / AES-256-GCM (`PrivateNote.kt`, `AppModel.kt`) |

## Interface status & screenshots

Phase III implements a warm ivory (`#FAF7F0`), deep forest green (`#164234`) and muted olive (`#5E6B47`) design system across 14 screens (Native Splash, Language Onboarding, Home, Conversation, Scanner, OCR Verification, Document Detail, 25-Topic Offline Library, Opt-In Encrypted History, Language Settings, Privacy Centre, Model Manager, Accessibility Settings, and About & Limitations). See [Design System](docs/DESIGN_SYSTEM.md).

> **Screenshots pending device capture:** No physical Android handset or local emulator image was attached during development (`adb devices` reported only `emulator-5554 offline`). Actual handset screenshots will be added in a 3-column showcase once captured on a real device or booted emulator.

## How LLM inference works offline

A conventional AI app sends requests to a cloud-hosted model. Aarogya instead loads compatible model weights into a local runtime. A provisioned model receives the query and retrieved reference context without a remote inference API.

```mermaid
flowchart LR
    subgraph CLOUD["Conventional cloud AI"]
        A["Phone"] -->|Network request| B["Remote model server"] -->|Network response| A
    end
    subgraph EDGE["Aarogya edge AI"]
        direction TB
        U["User query"] --> R["Local retrieval"]
        R --> P["Grounded context"]
        P --> M["Quantized local model"]
        M --> S["Safety validation"] --> O["Response"]
    end
    classDef local fill:#214F40,stroke:#214F40,color:#fff
    class U,R,P,M,S,O local
```

### Model stack

| Component | Technology / status |
|---|---|
| Preferred medical foundation model | MedGemma 2 E4B (`litert-community/medgemma-2-e4b-it-litert-lm`, `4.69 GB`; gated HAI-DEF access, handset verification pending) |
| Lightweight engineering baseline | OLMo 2 1B Instruct Q4 (`litert-community/OLMo-2-1B-Instruct`, `0.93 GB`; desktop CPU streaming tested) |
| Quantization | Mixed INT4/INT8 for MedGemma; Q4 block32 for OLMo baseline |
| Inference runtime | Google LiteRT-LM (`0.20.1`) |
| Weight format | `.litertlm` |
| Acceleration | GPU with automatic CPU fallback |
| Backend server | None required for offline core |
| Provisioning | Local Storage Access Framework import with exact byte-size and SHA-256 checks |

### Why quantization matters

Google documents approximately 16 GB of active memory for the BF16 MedGemma 2 E4B configuration versus approximately 4–5 GB for its mixed INT4/INT8 LiteRT-LM configuration. This corresponds to an estimated **69–75% reduction in active model memory**. These are upstream figures, not measurements of Aarogya on Android.

```text
Active model memory (approximate, Google reference figures)

BF16          |################|  16 GB
INT4 / INT8   |#####           |   4–5 GB

              0               16 GB
```

Google recommends 12 GB or more total RAM for shared-memory mobile devices running this configuration. Total device RAM is not equivalent to model memory: the operating system, runtime buffers, context cache and application need additional headroom. Quantization can affect model quality and must be evaluated for the actual checkpoint and tasks.

Source: [Google AI Edge — MedGemma 2 deployment and memory specifications](https://developers.google.com/edge/litert-lm/models/medgemma-2).

### Resource-adaptive inference

```mermaid
flowchart TD
    A["Inspect RAM, ABI, model readiness and runtime compatibility"] --> B{"Compatible medical model ready?"}
    B -->|Yes| M["MedGemma 2 E4B · target"]
    B -->|No| C{"Compatible lightweight model ready?"}
    C -->|Yes| L["OLMo 2 1B · local grounded generation"]
    C -->|No| K["Knowledge-only mode · curated reference content"]
    M --> V["Validate response"]
    L --> V
    V -->|Pass| O["Return response with source references"]
    V -->|Fail| K
    K --> O
```

| Mode | Intended hardware / condition | Experience |
|---|---|---|
| Knowledge-only | ARM64 Android 12+ device without model weights | Bundled OCR, 25-topic FTS5 retrieval and curated educational responses |
| Lightweight | Compatible ARM64 device (`>= 5.4 GB` RAM gate) | OLMo 2 1B streaming grounded generation with automatic curated fallback |
| Medical model | Compatible ARM64 device (`>= 11.0 GB` RAM gate; upstream recommendation 12 GB+ total RAM) | MedGemma 2 E4B grounded generation + research page classification |

Device thresholds are eligibility checks, not performance guarantees. See [Device Compatibility Matrix](docs/DEVICE_COMPATIBILITY.md).

## Multimodal document intelligence

```mermaid
flowchart LR
    A["Photo / PDF / sampled video"] --> B["Decode and render"] --> C["Offline OCR"]
    C --> D["Review and correct text"]
    D --> E["Extract complete printed lab rows"]
    E --> F["Retrieve reference material"] --> G["Educational explanation"]
    D --> F
```

- CameraX capture and gallery image import, plus `PdfRenderer` (bounded to the first 6 pages).
- Video import via `MediaMetadataRetriever` (3 sampled frames); not continuous medical video interpretation.
- Latin and Devanagari recognition using bundled ML Kit OCR v2 (`16.0.1`).
- Extraction of complete single-line printed laboratory rows (`LabParser`: test name, value, unit and printed reference range) and prescription/discharge sections (`DocumentSections`).
- Original text and units are preserved. Uncertain OCR must be reviewed rather than silently corrected by the model.

Clinical image interpretation and camera-derived vital signs are outside the current validated scope (see [Future Care Monitor](docs/FUTURE_CARE_MONITOR.md)).

## Training and evaluation

Aarogya's custom trained component is a character-trigram multinomial logistic regression **topic ranker**, not a newly pretrained medical LLM. The generative models are existing pretrained checkpoints.

```mermaid
flowchart LR
    A["750 balanced synthetic phrases"] --> B["Character trigram features"] --> C["Regularized multinomial logistic regression"]
    C --> D["5-fold stratified CV"] --> E["Export ranker.json"]
    E --> F["Android local topic ranking"]
    G["Isolated evaluation fixtures"] --> H["Accuracy / macro F1"]
    E --> H
```

| Dataset / method | Samples | Accuracy | Macro F1 |
|---|---:|---:|---:|
| Stratified 5-fold CV (25 topics) | 750 | 72.13% (541/750) | — |
| Initial held-out fixture (`antigravity-eval.tsv`) | 21 | 95.2% (20/21) | 0.9714 |
| Extended held-out fixture (`extended-eval.tsv`) | 60 | 98.3% (59/60) | 0.9909 |
| V2 held-out fixture (`v2-eval.tsv`, 25 topics) | 150 | 86.67% (130/150) | 0.8675 |

| Language (V2 test) | Correct | Accuracy | Macro F1 |
|---|---:|---:|---:|
| English | 41/50 | 82.0% | 0.8213 |
| Hindi | 45/50 | 90.0% | 0.9002 |
| Marathi | 44/50 | 88.0% | 0.8760 |

Training balance: **30 phrases per topic across all 25 topics** (`250` English, `250` Hindi, `250` Marathi, including Romanized/Hinglish and spelling variations). Selected regularization coefficient: `l2 = 0.0005`. Dataset audit confirmed zero exact training duplicates and zero train/test near-duplicates at Jaccard similarity >= 0.85.

**Interpretation:** synthetic fixtures are useful engineering checks, but their performance is not evidence of real-world clinical reliability. Clinician review and real-patient phrasing benchmarks remain required next steps.

## Multilingual design

| Feature | English | Hindi | Marathi | Gujarati / Bengali |
|---|:---:|:---:|:---:|:---:|
| UI localization | Yes | Yes | Yes | No |
| Curated reference content | Yes | Yes | Yes | No |
| Topic ranker | Yes | Yes | Yes | No |
| Bundled OCR script | Latin | Devanagari | Devanagari | No |
| Free-form LLM generation | Model dependent | Limited / fallback | Model dependent / unverified | No |
| Offline voice | Device dependent | Device dependent | Device dependent | No |

BHASHINI (`BhashiniOnlineAdapter`) is isolated and disabled in the offline APK (`OFFLINE_DISABLED`). IndicTrans2 (`ai4bharat/indictrans2-en-indic-dist-200M`) is a prospective local translation path, not a verified Android feature. Gemini developer research ([research/gemini_research.py](research/gemini_research.py)) is strictly isolated from the Android APK for synthetic/public-data workflows only; no Gemini key is configured or bundled in the app.

## Safety and privacy

Safety is a cross-cutting architectural requirement, not only a system prompt.

| Control | Intended behavior |
|---|---|
| Emergency routing | Immediate local guidance (`112` India ERSS) for detected urgent symptoms (including Hinglish/typos); not an exhaustive triage system |
| Domain boundary | Restrict ordinary answers to healthcare education |
| Clinical boundary | Route personal diagnosis, dosing and radiology imaging (`X-ray`, `MRI`, `CT`) requests to a clinician |
| Document isolation | Treat OCR and imported document text as untrusted data inside delimited prompt tags |
| Output checks | Reject unsafe clinical directives, fabricated URLs and prompt-delimiter leaks (`OutputValidator`) |
| Fallback | Return curated content or abstain when generation fails validation |
| Privacy | Offline manifest without `INTERNET` / `ACCESS_NETWORK_STATE`, `allowBackup=false`, `FLAG_SECURE`, opt-in AES-GCM encrypted notes & history |

Rule-based filters and grounding do **not** guarantee medical correctness, complete emergency detection or complete prompt-injection resistance. Independent clinical and security validation is required before any patient-facing deployment.

## Benchmarks

Reported baseline: **OLMo 2 1B Instruct Q4**, LiteRT-LM `0.20.1`, Windows 11 ARM64 desktop CPU (4 threads). These are desktop measurements, not phone performance.

| Metric | English prompt | Hindi prompt |
|---|---:|---:|
| Model load | 2,377.7 ms (shared run) | — |
| Time to first token | 4,482.8 ms | 7,637.3 ms |
| Total generation latency | 5,854.4 ms | 18,963.4 ms |
| Output throughput | 11.44 chars/s | 5.33 chars/s |

Hindi grammar drift was observed in the lightweight 1B model, supporting the need for curated fallback and improved language validation. Characters per second are not tokens per second.

| Build / verification | Reported result |
|---|---|
| JVM unit, CV, spatial & red-team tests | **35 passed** (`AdaptivePolicyTest`: 4, `CoreTest`: 10, `DocumentQualityTest`: 3, `DocumentSectionsTest`: 3, `LensGeometryTest`: 3, `RedTeamTest`: 11, `SpatialTableParserTest`: 1); 0 failures; 0 skipped |
| Debug APK | `80,139,276` bytes (~76.4 MiB / 80.1 MB decimal, SHA-256 `D728123A...49DFF`), excluding model weights |
| Failure taxonomy & calibration audit | `5/35` OOD & `23/129` in-domain error taxonomy; U-10 & Q-5 ECE verified across `EN/HI/MR` (`0.4671 -> 0.0724`); see [Sprint 03 Report](research/RESEARCH_SPRINT03_REPORT.md) |
| Clause-scoped safety matrix (`N = 25`) | `15/15` (`100%`) emergency sensitivity and `0/10` (`0%`) false lockouts vs `30%` FP on legacy string replacement |
| Multi-policy latency (`N = 18` desktop CPU) | `AdaptivePolicy` / Selective `F`: `5.71 ms` median (`0.0 ms` neural compute median), `5,376.16 ms` mean vs Fixed-OLMo `12,263.15 ms` median / `15,946.94 ms` mean |
| CV quality & spatial OCR proxy | WinRT `en-US` proxy: caught `S03_blur_en` (`35.87 -> BLURRY`); `SpatialTableParser` cut `S06` two-column CER `0.5000 -> 0.0250` (Android ML Kit blocked) |
| Physical Android / Emulator testing | Pending / blocked (`emulator.exe` absent, `adb devices -l` shows `emulator-5554 offline`, no handset connected) |
| MedGemma inference | Pending / blocked (gated HAI-DEF model access, HTTP 401 anonymous) |
| Emulator instrumentation / CI | Compiled cleanly (`assembleDebugAndroidTest`); CI emulator result pending |
| External `1,000+` corpus & Clinical evaluation | Pending / protocol only ([External Evaluation Protocol](research/EXTERNAL_EVALUATION_PROTOCOL.md)) |

See [Test Report](TEST_REPORT.md), [Model Card](MODEL_CARD.md), and [Limitations](LIMITATIONS.md).

## Getting started

### Option A — Download the prebuilt APK
Download `app-debug.apk` from the [GitHub Releases](https://github.com/Shashwatology/aroygagpt/releases) page onto a 64-bit Android 12+ (`arm64-v8a`) device and install it directly.

### Option B — Build from source

Prerequisites: **JDK 17**, **Android SDK Platform 37.0**, **Build Tools 36.0.0**, Python 3, and the repository Gradle wrapper. Set `ANDROID_HOME` or generate `local.properties`.

```bash
git clone https://github.com/Shashwatology/aroygagpt.git
cd aroygagpt
python3 training/train.py
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows PowerShell:

```powershell
python training/train.py
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

### Install via ADB

Enable USB debugging, connect a phone and authorize the ADB connection:

```bash
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.aarogya.edge/.MainActivity
```

### Provision a compatible model (optional)

Knowledge-only mode works immediately without model weights. For generative inference, obtain a supported `.litertlm` checkpoint, accept applicable model license terms, and import it through **More -> On-device AI models** (verified against expected byte length and SHA-256).

- [MedGemma 2 LiteRT-LM checkpoint](https://huggingface.co/litert-community/medgemma-2-e4b-it-litert-lm)
- [Google Health AI Developer Foundations](https://developers.google.com/health-ai-developer-foundations/medgemma/)
- [LiteRT-LM runtime](https://github.com/google-ai-edge/LiteRT-LM)

Do not commit model weights, access tokens or patient records to Git.

### Validate offline operation

Enable airplane mode and disable Wi-Fi. Ask a supported health question, import a synthetic report (`samples/`), verify OCR text, request an explanation, and check that the app accurately identifies its processing mode. Repeat with and without a compatible local model installed.

## Engineering documentation

| Document | Contents |
|---|---|
| [Architecture](ARCHITECTURE.md) | V2/V3 component architecture and multilingual feasibility |
| [Design System](docs/DESIGN_SYSTEM.md) | Warm ivory / forest green visual identity, typography and responsive layout |
| [Device Compatibility](docs/DEVICE_COMPATIBILITY.md) | Supported Android versions, RAM tiers and unsupported targets |
| [Model Card](MODEL_CARD.md) | Models, balanced ranker metrics, scope and limitations |
| [Data Sources](DATA_SOURCES.md) | 25 MedlinePlus-referenced topics and synthetic dataset manifest |
| [Test Report](TEST_REPORT.md) | JVM unit/red-team tests, ranker metrics and desktop benchmarks |
| [Limitations](LIMITATIONS.md) | Hardware, safety, language and validation gaps |
| [Gemini Research](docs/GEMINI_RESEARCH.md) | Isolated developer-only research helper & API terms audit |
| [Future Care Monitor](docs/FUTURE_CARE_MONITOR.md) | Future camera-observation research specification (not active) |
| [Environment](ENVIRONMENT.md) | Development toolchain and verification notes |
| [Changelog](CHANGELOG.md) | Release and milestone history |
| [Literature Review](research/literature/LITERATURE_REVIEW.md) | 32 verified citations (`literature_matrix.csv`, `references.bib`) |
| [Technical Audit](research/audit/CLAIMS_AND_EVIDENCE.md) | Independent code-to-claim verification matrix & audit catches |
| [Research Proposal & Hypotheses](research/RESEARCH_PROPOSAL.md) | Problem statement, gap analysis, variables and falsifiable hypotheses |
| [Sprint 03 Validation Report](research/RESEARCH_SPRINT03_REPORT.md) | Failure taxonomy, language ECE, `N=18` compute/routing split & CV summary |
| [Artifact Manifest](research/ARTIFACT_MANIFEST.json) | Reproducible SHA-256 dataset/script hashes & environment inventory |
| [Experiments & Locked Eval](research/experiments/EXPERIMENTS_MATRIX.md) | E1–E9 results (`locked_test.tsv`, Wilson CIs, raw outputs) |
| [Selective Prediction & Calibration](research/SELECTIVE_PREDICTION_REVIEW.md) | Risk–coverage curves, AURC, ECE (`0.4671 -> 0.0724`), paired bootstrap CIs & plots |
| [Adaptive Routing Comparison](research/ADAPTIVE_ROUTING_COMPARISON.md) | Desktop `OLMo 2 1B` fixed vs `AdaptivePolicy` trial table & latency split |
| [Document Intelligence & Lens Audit](research/DOCUMENT_INTELLIGENCE_REPORT.md) | Synthetic OCR degradation, `LabParser` fixes & [Aarogya Lens audit](research/LENS_ENGINEERING_AUDIT.md) |
| [Calibration & External Protocols](research/CALIBRATION_PROTOCOL.md) | Split-isolated calibration & pending `1,000`-query external [evaluation plan](research/EXTERNAL_EVALUATION_PROTOCOL.md) |
| [Safety Risk Register](research/safety/RISK_REGISTER.md) | Hazard taxonomy, [Sprint 02 failure analysis](research/safety/FAILURE_ANALYSIS.md) and [response evaluation](research/safety/MEDICAL_RESPONSE_EVALUATION.md) |
| [Human-Centred Research & Lens](design/PRODUCT_RESEARCH.md) | Target users, JTBD, user journeys and pending MAUQ usability protocol |
| [Evidence Register & Gates](research/EVIDENCE_REGISTER.md) | Granular artifact verification register and reopened [Gates 1–7](research/REVIEW_GATES.md) |

## Roadmap

| Milestone | Scope | Status |
|---|---|---|
| Edge foundation | Android app, local retrieval, OCR, safety gateway | Implemented |
| Grounded intelligence | Streaming local generation, 25-topic corpus, balanced ranker (`86.7%` V2) | Implemented; mobile verification pending |
| Product experience | Human-centred 14-screen Compose UI, adaptive navigation, accessibility | Implemented; handset verification pending |
| Device validation | Real handset testing, screenshots, memory, latency, battery and thermal benchmarks | Pending |
| Multilingual expansion | Natural code-switching, IndicTrans2 porting and speech evaluation | Research |
| Live Vision | Real-time document OCR overlay and verified extraction | Planned |
| Personal health timeline | Private, user-controlled longitudinal records | Implemented opt-in history; timeline planned |
| Care Monitor | Consent-based camera observation research; no unvalidated medical measurements | Research spec only |
| Clinical validation | Independent safety, accuracy, bias and usability assessment | Pending |

## References

- [MedGemma — Google Health AI Developer Foundations](https://developers.google.com/health-ai-developer-foundations/medgemma/)
- [MedGemma 2 — LiteRT-LM deployment guidance](https://developers.google.com/edge/litert-lm/models/medgemma-2)
- [Google LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM)
- [ML Kit Text Recognition v2](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)
- [MedlinePlus](https://medlineplus.gov/)
- [AI4Bharat IndicTrans2](https://github.com/AI4Bharat/IndicTrans2)

Model and source-content licenses apply independently. Consult the model cards and repository data-source documentation before redistributing any assets.

---

<div align="center">

**aarogya.**  
Built around a simple idea: health information should be accessible even when the network is not.

[Shashwatology](https://github.com/Shashwatology)

</div>
