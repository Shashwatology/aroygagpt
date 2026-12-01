# Development environment

Audited December 7, 2026, India time.

| Component | Observed |
| --- | --- |
| Host | Windows 11 Home Single Language, build 26200, ARM64 |
| CPU / GPU | Qualcomm Snapdragon X X1-26-100 / Adreno X1-45 |
| Memory / disk | About 15.6 GiB OS-visible RAM and 283 GiB free disk at initial audit |
| Toolchain | Microsoft JDK 17.0.21, Gradle wrapper 9.6.0, Android Gradle Plugin 9.5.0, Kotlin 2.4.0 |
| SDK | Platform 37.0, build tools 36.0.0, ADB present |
| Local Android target | ADB reported emulator-5554 offline. No authorized physical device, configured AVD or local Android emulator package was present. |
| Network | Google Maven, Maven Central, GitHub, Hugging Face model metadata and PyPI reachable |
| Antigravity | Existing IDE opened the project. Its installed agy CLI generated the synthetic held-out TSV. |
| Medical model | Public metadata and portable file hash verified. Anonymous artifact access returned HTTP 401. There was no provisioned copy for inference or training. |
| App inference | Bundled SQLite FTS5, character-trigram ranker, optional LiteRT-LM 0.20.1 providers |
| Android OCR | Bundled ML Kit Latin and Devanagari 16.0.1 |

## Verification

See GitHub Actions for emulator and JVM test execution at a specific commit. The app's main deliverable targets ARM64. CI selects x86-64 only for emulator testing. Retail handset memory use, camera quality, installed offline voice availability and the MedGemma model require hardware validation.

The initial Git author date was explicitly requested as December 4, 2026. The development, commit creation and initial publication took place December 7, 2026.
