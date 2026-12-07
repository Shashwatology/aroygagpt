# Core User Journeys

## Journey 1 — Aarogya Lens (Report-First Intention)
1. User taps **Scan / Lens** -> grants Camera permission (or falls back to photo/PDF picker if denied).
2. Live CameraX preview overlays detected text bounding regions in real time using bundled ML Kit OCR.
3. User taps a highlighted region (e.g., `"Hemoglobin 12.9 g/dL (12.0-15.5)"` or `"Glucose"`) to inspect it, verify/correct OCR text, view matched library cards (`labs`, `anemia`, `diabetes`), or freeze the frame into **OCR Verify** & **Document Detail**.
4. User optionally saves the verified text to Keystore-encrypted storage or asks a follow-up question in **Ask**.

## Journey 2 — Safe Offline Health Question
1. User selects English, Hindi, or Marathi -> types or dictates a question.
2. `Safety.route()` screens urgently for emergencies (showing immediate 112 guidance if triggered) or personal dosing/imaging boundaries.
3. For educational queries, `Knowledge` + `AdaptivePolicy` selects the safest available pathway (`CURATED_KNOWLEDGE`, `LIGHTWEIGHT_GROUNDED`, or `MEDICAL_GROUNDED`) with buffered `OutputValidator` checks before displaying prose.
