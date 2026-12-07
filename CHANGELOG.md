# Changelog

## [0.3.0-alpha] - 2026-12-07 (Phase III — Human-Centred Design, 14 Screens & Balanced Ranker)

### Added & Redesigned
- **Human-Centred Design System** (`ui/Theme.kt`, `ui/Graphics.kt`, `res/values/themes.xml`, `docs/DESIGN_SYSTEM.md`):
  - Warm ivory (`#FAF7F0`), deep forest green (`#164234`), and muted olive (`#5E6B47`) palette with dark mode, high-contrast accessibility mode, editorial serif headings, Devanagari-safe line height, custom `1.75dp` Canvas line icons, and restrained `BotanicalAccent` motif.
  - Native Android 12+ splash screen (`windowSplashScreenBackground` + updated `mark.xml`).
  - Responsive layouts (`BoxWithConstraints` + `FlowRow` + `NavigationBar` on compact screens, `NavigationRail` + centered `720.dp` column on `>= 600.dp`).
- **14 Complete Screens** (`MainActivity.kt`, `ui/ScreensPrimary.kt`, `ui/ScreensScanner.kt`, `ui/ScreensSettings.kt`, `AppModel.kt`):
  - Native splash, language-first onboarding, Home, Healthcare conversation, Document scanner, OCR verification, Document detail, Searchable 25-topic offline library, Opt-in Keystore-encrypted conversation history (`EncryptedHistoryStore`), Language settings, Privacy centre, Model management (with file deletion), Accessibility settings, and About & limitations.
  - Human-readable status and error copy (`"Reading your document…"`, `"The AI model couldn't start. You can still explore health information."`).
- **Intelligence Improvement** (`training/train_extra_topics.tsv`, `training/evaluation.json`):
  - Balanced all 25 topics to **30 training examples each** (`750` total: `250` EN, `250` HI, `250` MR, including Romanized/Hinglish and spelling variations).
  - 5-fold stratified CV improved from `63.51%` to **`72.13%`** (`541/750`); V2 held-out accuracy improved from `82.0%` (`0.8084` Macro F1) to **`86.67%` (`0.8675` Macro F1)**.
- **Developer-Only Gemini Research & Future Care Monitor** (`research/gemini_research.py`, `docs/GEMINI_RESEARCH.md`, `docs/FUTURE_CARE_MONITOR.md`, `docs/DEVICE_COMPATIBILITY.md`).
- **Flagship Documentation & Banner** (`README.md`, `docs/assets/aarogya-banner.svg`).

## [0.2.0-alpha] - 2026-12-07 (Phase II — Grounded Generation, 25 Topics & Red-Team Validation)
- Added streaming `LocalGroundedEngine`, `GroundedPromptBuilder`, `OutputValidator`, 25 MedlinePlus-referenced topics, `RedTeamTest` (catching and fixing an imaging-diagnosis bypass), and desktop `OLMo 2 1B` streaming benchmarks.

## [0.1.0] - 2026-12-04 (Initial Prototype)
- Initial offline Android Kotlin/Compose scaffold, SQLite FTS5 + trigram ranker, bundled ML Kit OCR v2, Keystore AES-GCM encrypted notes, and offline voice checks.
