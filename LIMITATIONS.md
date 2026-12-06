# Known Limitations & Production Roadmap

## Current Prototype Limitations

1. **Not Clinically Validated**: Aarogya Edge is an educational and document-reading prototype. It must not be used for autonomous patient diagnosis, triage replacement, or medication dosing.
2. **MedGemma 2 E4B Access & Runtime Verification**: The official `litert-community/medgemma-2-e4b-it-litert-lm` artifact requires accepting Google HAI-DEF terms on Hugging Face (anonymous access returns HTTP 401). Therefore, `LiteRtMedicalEngine` has not been executed against real MedGemma weights in this environment.
3. **Free-Form Generation Disabled by Design**: `LocalSelector` restricts `OLMo 2 1B` and `MedGemma 2 E4B` to selecting one supplied topic ID (or abstaining) so unsupported claims and fabricated citations cannot reach users.
4. **Offline Voice Dependency**: Android on-device `SpeechRecognizer` (API 33+) and offline `TextToSpeech` depend on language packs installed on the user's device; typed input and reading remain the guaranteed fallback.
5. **Handwriting & Complex Tables**: Bundled ML Kit OCR v2 targets printed Latin and Devanagari text. `LabParser` only extracts single-line rows containing a test name, numeric value, unit, and printed reference range; multi-column tables and cursive handwriting require manual user review.
6. **PDF & Video Bounds**: `DocumentReader` processes up to 6 PDF pages and 3 sampled video frames (`15%`, `50%`, `85%` duration) to bound memory and latency.
7. **BHASHINI & IndicTrans2**: Online BHASHINI APIs require internet connectivity and credentials, so `BhashiniOnlineAdapter` is disabled in this offline APK. AI4Bharat `IndicTrans2` mobile conversion is not yet ported or verified.
8. **Indic Content Review**: Hindi and Marathi summaries were authored during prototype development and require native medical-linguist review before wider distribution.

## Production Roadmap

- **Phase 1**: Clinician and bilingual medical review of expanded MedlinePlus/MoHFW/ICMR-aligned reference passages.
- **Phase 2**: Benchmark `MedGemma 2 E4B` on physical 12 GB+ ARM64 Android handsets (load time, TTFT, tokens/sec, peak RSS, and quantized medical QA accuracy).
- **Phase 3**: Integrate an on-device embedding index for semantic passage retrieval alongside SQLite FTS5 + `TopicRanker`.
- **Phase 4**: Port and validate quantized `IndicTrans2` (200M) or add an opt-in online build flavor for BHASHINI ASR/NMT/TTS with explicit consent.
- **Phase 5**: Conduct human-factors evaluation on real-world noisy lab reports and prescriptions with community health workers.
