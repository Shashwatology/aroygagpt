# Aarogya Lens Engineering Audit & Upgrade Report (Sprint 03 Updated)

**Verification Level**: `Implementation complete`, `Compilation verified`, `JVM Tests Passed` (`LensGeometryTest` `3/3`, `DocumentQualityTest` `3/3`, `SpatialTableParserTest` `1/1`), `Desktop WinRT proxy executed`.  
**Android live camera verification**: `BLOCKED` (no AVD binary or physical handset attached).

## 1. Document Understanding Pipeline (`Point -> Recognize -> Verify -> Understand`)

1. **On-Device Quality Gate ([DocumentQuality.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/DocumentQuality.kt))**:
   - Evaluates live camera `ImageProxy` frames (`rotateUprightDownsampled`) on a 1:1 center patch (`<=360×240`) using discrete Laplacian variance (`BLURRY < 45`, `MILD_BLUR < 110`, `SHARP`), mean luminance (`TOO_DARK < 58`), and ink-to-paper spread (`P99 - min < 50 -> LOW_CONTRAST`).
   - Displays concise localized guidance above controls (`"Looks blurry — hold phone steady"`, `"Too dark — move toward brighter light"`, `"Clear frame — tap any box to verify"`) without decorative scanning overlays or invented OCR confidence percentages.
2. **Exact Viewport Mapping & Tap-to-Freeze ([LensGeometry.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensGeometry.kt))**:
   - `FILL_CENTER` sensor-to-viewport transform + `hitTest` smallest enclosing box selection + frame bitmap snapshot & cropped `ImageBitmap` verification sheet in [LensScreen.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensScreen.kt).
3. **Dual-Script Recognition & Spatial Table Reconstruction ([SpatialTableParser.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/SpatialTableParser.kt))**:
   - Runs `Devanagari + Latin` ML Kit recognizers on non-English settings via `Tasks.whenAllSuccess` and extracts line boxes (`blk.lines`) through `SpatialTableParser.reconstructLines(...)` so multi-column tables split cleanly on horizontal gutters before `LabParser.extract(...)`.
4. **Contextual Inspection Sheet**: Shows actual cropped image patch beside an editable `OutlinedTextField` (requiring human edit on uncertain digits), parsed lab rows, `Knowledge` topic explanation, `EN/HI/MR` switcher, and `OfflineVoice` read-aloud wired from `MainActivity.kt`.
