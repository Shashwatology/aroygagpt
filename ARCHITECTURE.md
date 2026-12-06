# Aarogya Edge Architecture

Aarogya Edge is an offline-first, privacy-preserving Android health education and document-reading prototype built in Kotlin and Jetpack Compose. The APK strips `INTERNET` and `ACCESS_NETWORK_STATE` permissions at manifest merge time (`tools:node="remove"`), so every shipped feature executes on-device.

## End-to-End System Architecture

```mermaid
flowchart TD
    UI["Jetpack Compose UI (MainActivity)<br/>Ask · Scan · Models · EN / HI / MR"] --> VM["AppModel (AndroidViewModel)"]
    VM --> Safety["Deterministic Safety Gateway<br/>Emergency · Clinician · Outside/Injection"]
    Safety -->|EMERGENCY / CLINICIAN / OUTSIDE| Fixed["Localized Safety / Guidance Message"]
    Safety -->|LIBRARY| Rag["Knowledge (SQLite FTS5 + BM25 + TopicRanker)<br/>10 Curated Topics · ranker.json"]

    Rag -->|Top-3 Candidates| Engine{"InferenceEngine"}
    Engine -->|Default / Fallback| KOnly["KnowledgeOnlyEngine<br/>Retrieved Reference Text"]
    Engine -->|6 GB+ & Provisioned| Light["LightweightLocalEngine<br/>OLMo 2 1B (LiteRT-LM)"]
    Engine -->|12 GB+ & Provisioned| Med["LiteRtMedicalEngine<br/>MedGemma 2 E4B (LiteRT-LM)"]

    UI --> Doc["DocumentReader<br/>CameraX · ImageDecoder · PdfRenderer · MediaMetadataRetriever"]
    Doc --> OCR["Bundled ML Kit OCR v2<br/>Latin + Devanagari 16.0.1"]
    OCR --> Review["User Verification & LabParser<br/>Strict Printed-Field Extraction"]
    Review --> Keystore["PrivateNote<br/>Android Keystore AES-256-GCM"]
    Review --> VM

    UI --> Voice["OfflineVoice<br/>Android 13+ On-Device Speech & Local TTS"]
    UI --> Lang["TranslationProvider<br/>CuratedMultilingualProvider · BhashiniOnlineAdapter (Disabled)"]
```

## Safety & Retrieval Pipeline

```mermaid
sequenceDiagram
    participant U as User / Verified Scan
    participant S as Safety.route()
    participant K as Knowledge (FTS5 + TopicRanker)
    participant E as InferenceEngine

    U->>S: Query or confirmed OCR text
    alt Urgent symptom phrase matched
        S-->>U: Immediate Route.EMERGENCY + 112 ERSS guidance
    else Personal diagnosis or dosing request
        S-->>U: Route.CLINICIAN redirection
    else Outside domain or prompt-override phrase
        S-->>U: Route.OUTSIDE safe refusal
    else Health education query
        S->>K: Retrieve up to 3 alias-matched candidates ranked by TopicRanker
        alt No candidate matched
            K-->>U: Localized no-reference message
        else Candidates found
            K->>E: Select one supplied Topic.id (or NONE)
            E-->>U: Localized reference card + source URL + mode label
        end
    end
```

## Adaptive Hardware Tiers

| Device RAM / ABI | Engine | Behavior |
| --- | --- | --- |
| Any ARM64, 3–4 GB class | `KnowledgeOnlyEngine` | SQLite FTS5 + `TopicRanker` + bundled ML Kit OCR |
| 6 GB+ (`minRam = 5.4 GB`, ARM64) | `LightweightLocalEngine` | Portable `OLMo-2-1B-Instruct` Q4 (`0.93 GB`) over LiteRT-LM GPU/CPU |
| 12 GB+ (`minRam = 11.0 GB`, ARM64) | `LiteRtMedicalEngine` | Portable `MedGemma 2 E4B` (`4.69 GB`) over LiteRT-LM GPU/CPU + experimental page-type classifier (`LAB` / `PRESCRIPTION` / `OTHER`) |

## Multilingual & BHASHINI Extension Path

- **Offline build (shipped)**: English, Hindi, and Marathi UI strings, `CuratedMultilingualProvider`, bundled Latin + Devanagari ML Kit OCR, and explicit checks for Android on-device `SpeechRecognizer` (API 33+) and offline `TextToSpeech` voices.
- **Optional online BHASHINI adapter (`BhashiniAdapter.kt`)**: Isolates `BhashiniOnlineAdapter` behind `TranslationProvider` so it reports `OFFLINE_DISABLED` when `INTERNET` permission is stripped and `UNCONFIGURED` without runtime credentials.
- **Future IndicTrans2 path**: `IndicTrans2Spec` tracks `ai4bharat/indictrans2-en-indic-dist-200M` and `ai4bharat/indictrans2-indic-en-dist-200M`, marked `VERIFIED_ON_ANDROID = false` until mobile conversion and tokenizer parity are validated.
