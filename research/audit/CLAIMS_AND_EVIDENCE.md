# Independent Technical Audit — Claims & Evidence (`v0.3.0-alpha`)

Audited December 7, 2026 directly against source files in `app/`, `training/`, `benchmarks/`, and `research/`.

## 1. Component Verification Matrix

| Advertised Capability | Classification | Supporting Files | Executed Verification | Known Gaps / Audit Findings |
|---|---|---|---|---|
| **Offline Android Manifest & Privacy** | Implemented; compiled & statically verified | `AndroidManifest.xml`, merged manifest, `MainActivity.kt` (`FLAG_SECURE`) | `OfflineTest.manifestDeniesNetwork...` compiled; merged manifest inspected | `OfflineTest` not yet executed on a physical Android phone |
| **Multilingual Topic Ranker (`ranker.json`)** | Implemented and independently tested | `training/train.py`, `Knowledge.kt` (`TopicRanker`), `CoreTest.kt` | `CoreTest` passes; Python 5-fold CV `72.13%` (`541/750`), V2 `86.67%` (`130/150`) | **Not a trained medical LLM**; synthetic corpus only; topic classification != clinical accuracy |
| **SQLite FTS5 + External Pack Retrieval** | Implemented; partially tested | `Knowledge.kt`, `topics.json` (25 topics), `RedTeamTest.kt` | `TopicParser.deduplicate` tested on JVM; SQLite FTS5 `OfflineTest` unexecuted locally | Inflected word recall depends on curated `aliases`; external pack loader untested on handset |
| **Deterministic Safety Gateway** | Implemented and independently tested | `Safety.kt`, `CoreTest.kt`, `RedTeamTest.kt` | `CoreTest` (10/10) + `RedTeamTest` passing | Keyword/regex rules can miss unseen symptom phrasing or semantic nuance |
| **Streaming Grounded Generation (`LocalGroundedEngine`)** | **Fixed during audit**; desktop baseline tested, Android unverified | `Inference.kt`, `Grounding.kt`, `AppModel.kt` | `OutputValidator` & `GroundedPromptBuilder` tested in `RedTeamTest`; OLMo 1B tested on desktop Python | **Audit catch**: prior `generateStream` emitted unvalidated raw tokens to UI before `OutputValidator`. Fixed to buffer/screen mid-stream and withhold prose until validated. MedGemma weights gated (HTTP 401). |
| **Document OCR (`ML Kit` Latin + Devanagari)** | Implemented; unexecuted on handset | `DocumentReader.kt`, `Capture.kt`, `OfflineTest.kt` | Compiled cleanly (`assembleDebug`, `assembleDebugAndroidTest`) | `OfflineTest` OCR tests unexecuted locally (`emulator-5554 offline`); handwriting accuracy unmeasured |
| **Lab & Document Section Parsers** | Implemented and independently tested | `Safety.kt` (`LabParser`), `DocumentSections.kt` | `CoreTest` + `DocumentSectionsTest` passing on JVM | Extracts only strict single-line lab rows and explicit headings; multi-column tables require manual review |
| **Encrypted Notes & Opt-In History** | Implemented; partially tested | `PrivateNote.kt`, `AppModel.kt` (`EncryptedHistoryStore`) | `PrivateNote` covered in `OfflineTest` (unexecuted locally); `EncryptedHistoryStore` compiled only | `EncryptedHistoryStore` has no unit/instrumentation round-trip test yet |
| **Offline Speech & TTS** | Implemented; unexecuted | `Voice.kt` | Compiled cleanly | Dependent on device-installed Android 13+ packs; not tested on handset |
| **BHASHINI & IndicTrans2** | Architectural placeholder | `BhashiniAdapter.kt` | `CoreTest.translationProvidersReportHonestOfflineState` | `BhashiniOnlineAdapter` is `OFFLINE_DISABLED`; `IndicTrans2Spec.VERIFIED_ON_ANDROID = false` |
| **14-Screen Human-Centred UI** | Implemented; compiled, layout unverified on handset | `ui/Theme.kt`, `ui/Graphics.kt`, `ui/Screens*.kt`, `MainActivity.kt` | Compiled cleanly (`assembleDebug`); `OfflineTest` UI test compiled | No physical device screenshots or usability study completed yet |
| **Developer Gemini Helper** | Isolated non-Android tool; unconfigured | `research/gemini_research.py` | `--check` verified (`credential_configured: false`) | Not part of Android runtime or offline research contribution |

## 2. Critical Audit Findings Requiring Action
1. **Unvalidated Stream Display Hazard (FIXED in this audit)**: `LocalGroundedEngine` previously emitted `raw.toString()` chunks on every token before `OutputValidator.validate()`. Fixed so `AppModel` only sees a static safety-check status while streaming, mid-stream unsafe patterns trigger immediate cancellation, and display text is released only after final validation.
2. **Test-Set Contamination Risk**: `antigravity-eval.tsv` (21) and `v2-eval.tsv` (150) were repeatedly inspected across V1 -> V2 -> V3 iterations. Workstream E establishes a strictly locked independent test set never used for prompt/hyperparameter tuning.
3. **Device Verification Blocker**: `adb devices` reports only `emulator-5554 offline`. All Android runtime claims remain unverified on physical silicon until a handset is attached.
