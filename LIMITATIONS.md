# Known Limitations & Production Roadmap (V2)

## Current Prototype Limitations

1. **Physical Android & MedGemma Verification Pending**: No physical Android handset was connected via ADB during development, and `MedGemma 2 E4B` weights remain gated behind Google HAI-DEF terms on Hugging Face (HTTP 401 anonymous). Therefore, on-device Android LLM streaming latency, peak handset RSS, battery impact, and MedGemma clinical behavior are not yet measured on mobile hardware.
2. **1B-Class Indic Fluency Gap**: Desktop streaming tests with `OLMo-2-1B-Instruct` (`LiteRT-LM 0.20.1 CPU`) demonstrated grounded English answers (`11.44 chars/s`) but degraded Hindi grammar (`5.33 chars/s`). Curated EN/HI/MR reference fallback remains necessary for 1B-class models.
3. **Not Clinically Validated**: Aarogya Edge is an educational and document-reading prototype. Deterministic `Safety` routing and `OutputValidator` block known diagnosis/dosing/fabricated-URL patterns, but the system is not a certified medical device.
4. **Supported Languages Scope**: Only English, Hindi, and Marathi are currently supported across UI, curated cards, OCR (`Latin` + `Devanagari`), and ranker training. Gujarati (`gu`) and Bengali (`bn`) lack bundled OCR models, curated medical content, and ranker training data.
5. **IndicTrans2 Not Ported**: `ai4bharat/indictrans2-en-indic-dist-200M` / `indic-en-dist-200M` (~200M params, ~200–250 MB INT8 plus SentencePiece and IndicNLP preprocessing) have not yet been converted or benchmarked in LiteRT-LM (`IndicTrans2Spec.VERIFIED_ON_ANDROID = false`).
6. **OCR & Parser Scope**: Bundled ML Kit v2 targets printed text; `LabParser` extracts single-line rows containing name, value, unit, and printed reference range. Handwriting and multi-column tables require manual user editing before confirming.
7. **BHASHINI Online-Only Constraint**: `BhashiniOnlineAdapter` stays `OFFLINE_DISABLED` in the internet-free APK build.

## Next Milestones

1. **Physical Device Validation**: Connect a 6 GB+ / 12 GB+ ARM64 Android phone (`adb devices`), install `app-debug.apk`, enable airplane mode, and test Hindi/Marathi report OCR + grounded explanation end-to-end.
2. **MedGemma 2 E4B Mobile Benchmark**: Accept HAI-DEF terms on Hugging Face, import `medgemma-2-e4b-it.litertlm`, and benchmark TTFT, tok/s, peak RAM, and grounded clinical safety on device.
3. **Corpus Scaling (25 -> 100 Topics)**: Distribute licensed MoHFW/ICMR/MedlinePlus knowledge packs via `<noBackupFilesDir>/knowledge-pack.json` with clinician and native Indic review.
4. **Ranker & Adversarial Scale-Up**: Expand toward 10,000 non-templated queries, 1,000 independent test queries, and 500 red-team probes.
