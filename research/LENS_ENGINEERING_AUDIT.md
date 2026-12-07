# Aarogya Lens Engineering Audit & Upgrade Report

**Verification Level**: `Implementation complete`, `Compilation verified`, and `Geometry/merge unit tests passed on JVM`.  
**Android live camera UI verification**: `BLOCKED` (no physical Android handset connected).

## 1. Original Defect Audit (Pre-Sprint 02 `LensScreen.kt`)

Inspecting the initial `AarogyaLensPane` implementation ([LensScreen.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensScreen.kt)) surfaced five concrete engineering weaknesses:

1. **Broken Aspect-Ratio Coordinate Mapping**: Bounding boxes were projected with naive `box.left / uprightW * size.width`. Because CameraX `PreviewView` defaults to `ScaleType.FILL_CENTER`, any mismatch between sensor image aspect ratio (e.g., `1080×1920`) and the `340.dp` Compose preview container introduced silent vertical/horizontal misalignment.
2. **Non-Clickable Camera Overlay**: Users could tap extracted blocks only in the text list underneath the camera preview, not directly on highlighted regions over the document frame.
3. **No Cropped Image Verification**: Tapping a region showed only raw OCR text—never the actual cropped ink region from the camera frame—preventing users from spotting `8`/`B` or `0`/`Ø` misreads before asking a clinical question.
4. **Single-Script Lockout on Bilingual Indian Reports**: Choosing Hindi or Marathi ran only `devanagariRecognizer`, risking missed Latin units (`g/dL`, `mg/dL`, `µIU/mL`) and English lab titles co-printed on bilingual reports.
5. **No In-Place Editing, Language Switcher, or Read-Aloud**: Users could not correct OCR numbers or hear plain-language explanations without leaving the Lens flow.

## 2. Hardened Architecture Implemented in Sprint 02

- **Exact `FILL_CENTER` Projection & Tap Hit-Testing ([LensGeometry.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensGeometry.kt))**:
  - `LensGeometry.mapToViewport(...)` computes `scale = max(viewW / uprightW, viewH / uprightH)`, `dx = (viewW - uprightW * scale) / 2f`, `dy = (viewH - uprightH * scale) / 2f`.
  - `LensGeometry.hitTest(...)` projects candidate boxes into viewport coordinates with `12f` px touch slop and selects the smallest-area containing box.
  - `Canvas` overlay in [LensScreen.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensScreen.kt) uses `pointerInput(blocks) { detectTapGestures { ... } }` to tap directly on any detected bounding box, pausing live scanning (`paused = true`) so the target does not jitter away under inspection.
- **Safe Upright Frame Snapshot & Cropping ([LensScreen.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensScreen.kt))**:
  - `rotateUprightDownsampled(proxy)` converts `ImageProxy` to a rotated upright `Bitmap` bounded to `1280px` max edge and explicitly recycles stale frames/crops on replacement and `onDispose`.
  - `cropRegion(bitmap, blk)` extracts the exact padded region `ImageBitmap` for visual verification inside a Material 3 `ModalBottomSheet`.
- **Dual-Script Devanagari + Latin Merging ([LensScreen.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensScreen.kt), [LensGeometry.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/LensGeometry.kt))**:
  - For Hindi and Marathi modes, both ML Kit recognizers run via `Tasks.whenAllSuccess(...)` and merge through `LensGeometry.mergeDualScript(...)`, suppressing duplicate boxes (`>= 0.55` IoU or identical text) while sorting top-to-bottom.
- **Contextual `ModalBottomSheet` Verification Workflow**:
  - Displays the cropped `ImageBitmap` above an editable `OutlinedTextField` so users fix OCR characters before parsing or prompting.
  - Runs hardened `LabParser.extract(editedText)` + `Knowledge` topic lookup live.
  - Provides inline `EN / HI / MR` language chips (`vm.setLang(...)`), `OfflineVoice.speak(...)` read-aloud wired from [MainActivity.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/MainActivity.kt) via [ScreensScanner.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/ui/ScreensScanner.kt), `"Explain offline"`, and `"Verify full page"`.

## 3. Verified vs Pending Checks

- **Passed on JVM ([LensGeometryTest.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/test/java/org/aarogya/edge/LensGeometryTest.kt))**: `fillCenterMappingAppliesUniformScaleAndCenterCropOffset`, `hitTestPrefersSmallerInnerRegionWhenBoxesOverlap`, `mergeDualScriptDeduplicatesOverlappingBoxesAndKeepsDistinctOnes`.
- **Pending physical Android device**: Live CameraX `ImageProxy.toBitmap()` + `PreviewView` overlay registration accuracy, thermal throttling under sustained ML Kit analysis, and real camera lighting/focus tests.
