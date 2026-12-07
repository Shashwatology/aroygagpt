# Device Compatibility & Support Matrix

## Compile & Target Baseline
- `minSdk = 31` (Android 12)
- `targetSdk = 37` / `compileSdk = 37`
- Native ABI filter (release APK): `arm64-v8a` (`testAbi=x86_64` supported for CI emulator builds)

## Tiered Runtime Capabilities

| Device Class | Hardware Requirement | Supported Capabilities | Verification Status |
| --- | --- | --- | --- |
| **Entry ARM64 Phone** | Android 12+, 3–4 GB RAM | Offline 25-topic FTS5 library, Ranker V2, CameraX/ML Kit OCR (EN/HI/MR), PDF/Video bounded scan, Keystore AES-GCM notes, Safety gateway | Built (`app-debug.apk`); JVM tests pass; **physical handset pending** |
| **Mid-Tier Phone** | Android 12+, 6–8 GB RAM (`>= 5.4 GB`), `arm64-v8a` | All entry features + `OLMo 2 1B` Q4 LiteRT-LM streaming grounded generation | Desktop LiteRT-LM verified; **physical phone pending** |
| **High-Memory Phone** | Android 12+, 12 GB+ RAM (`>= 11.0 GB`), `arm64-v8a` | All entry features + `MedGemma 2 E4B` multimodal LiteRT-LM + research page classification | Metadata/hash verified; **weights & handset test pending HAI-DEF acceptance** |
| **Tablets / Foldables (`>= 600dp`)** | Android 12+, `arm64-v8a` | Adaptive `NavigationRail` + centered `720.dp` reading column, landscape support | Compiled & layout-verified in Compose; **hardware verification pending** |

## Explicitly Unsupported / Out-of-Scope Configurations
- **Android 11 and below (`API <= 30`)**: Not supported (`minSdk = 31`, required for Android 12+ splash/keystore/CameraX/LiteRT-LM baseline).
- **32-bit `armeabi-v7a` devices**: Not packaged in the default `arm64-v8a` APK.
- **Gujarati (`gu`) and Bengali (`bn`)**: Not yet shipped (no bundled ML Kit scripts or medical cards).
