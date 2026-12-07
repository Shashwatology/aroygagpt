# Aarogya Edge Architecture (V2)

Aarogya Edge is an offline-first, privacy-preserving Android health education and document-reading prototype built in Kotlin and Jetpack Compose. The APK strips `INTERNET` and `ACCESS_NETWORK_STATE` permissions at manifest merge time (`tools:node="remove"`), so every shipped feature executes on-device.

## V2 End-to-End System Architecture

```mermaid
flowchart TD
    UI["Jetpack Compose UI (MainActivity)<br/>Ask · Scan · Models · EN / HI / MR"] --> VM["AppModel (AndroidViewModel)"]
    VM --> Safety["Deterministic Safety Gateway<br/>Emergency · Clinician / Imaging · Outside / Injection"]
    Safety -->|EMERGENCY / CLINICIAN / OUTSIDE| Fixed["Localized Safety / Guidance Message"]
    Safety -->|LIBRARY| Rag["Knowledge (SQLite FTS5 + TopicRanker)<br/>25 Bundled Topics + External knowledge-pack.json"]

    Rag -->|Top-3 Deduplicated Candidates| Engine{"InferenceEngine"}
    Engine -->|Default / Fallback| KOnly["KnowledgeOnlyEngine<br/>Curated Reference Text"]
    Engine -->|6 GB+ & Provisioned| Light["LightweightLocalEngine<br/>OLMo 2 1B (LiteRT-LM Streaming)"]
    Engine -->|12 GB+ & Provisioned| Med["LiteRtMedicalEngine<br/>MedGemma 2 E4B (LiteRT-LM Streaming)"]

    Light --> Prompt["GroundedPromptBuilder<br/>System Policy + Evidence + Untrusted Delimiters"]
    Med --> Prompt
    Prompt --> Valid["OutputValidator<br/>Dosing / Diagnosis / URL / Leak Checks"]
    Valid -->|Accepted| StreamOut["Grounded Response + Verified Citations + TTFT/Total Metrics"]
    Valid -->|Rejected / Empty| KOnly

    UI --> Doc["DocumentReader<br/>CameraX · ImageDecoder · PdfRenderer · MediaMetadataRetriever"]
    Doc --> OCR["Bundled ML Kit OCR v2<br/>Latin + Devanagari 16.0.1"]
    OCR --> Review["User Verification & LabParser<br/>Strict Printed-Field Extraction"]
    Review --> Keystore["PrivateNote<br/>Android Keystore AES-256-GCM"]
    Review --> VM

    UI --> Voice["OfflineVoice<br/>Android 13+ On-Device Speech & Local TTS"]
    UI --> Lang["TranslationProvider<br/>CuratedMultilingualProvider · BhashiniOnlineAdapter (Disabled)"]
```

## Multilingual & IndicTrans2 Assessment

- **Shipped & Verified Languages**: English (`en`), Hindi (`hi`), and Marathi (`mr`) UI localization, curated library cards, ML Kit OCR (Latin + Devanagari), and topic ranker evaluation.
- **Evaluated Future Targets (Not Yet Shipped)**: Gujarati (`gu`) and Bengali (`bn`) have zero bundled clinical cards, zero ranker training samples, and no bundled Bengali/Gujarati ML Kit OCR dependency; therefore they are explicitly not claimed as supported.
- **IndicTrans2 Feasibility**: Porting `ai4bharat/indictrans2-en-indic-dist-200M` / `indic-en-dist-200M` requires ~200M parameters (~800 MB FP32 / ~200–250 MB INT8 weights) plus SentencePiece tokenization and Indic script pre/post-processing not yet packaged in LiteRT-LM (`IndicTrans2Spec.VERIFIED_ON_ANDROID = false`).
- **BHASHINI**: Isolated behind `BhashiniOnlineAdapter` (`ProviderState.OFFLINE_DISABLED` when `INTERNET` permission is stripped).
