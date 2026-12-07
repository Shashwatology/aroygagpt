# Future Care Monitor — Research Architecture Specification

> **Status: Future Research Only — Not Active in v0.2.0-alpha.**  
> Aarogya Edge currently performs **no** continuous video monitoring, **no** camera-derived vital signs, and **no** clinical observation diagnostics.

## 1. Purpose & Strict Clinical Boundaries
Future Care Monitor explores whether periodic, explicitly consented smartphone video or user-reported logs can help caregivers record structured context (e.g., posture discomfort or visible breathing effort trends) to share with a clinician.

- **Non-goals / Prohibited Claims**:
  - Must **never** report camera-derived SpO2, blood pressure, hemoglobin, or diagnostic disease labels without separate regulatory-grade clinical validation.
  - Must **never** run hidden background camera recording or upload raw video without explicit user export.

## 2. Proposed Modular Pipeline

```mermaid
flowchart LR
    Consent["Explicit Per-Session Consent<br/>Visible Recording Indicator"] --> Capture["Bounded CameraX Capture<br/>Short Window · On-Device Only"]
    Capture --> Quality["Video Quality Gate<br/>Lighting · Motion Blur · Framing Check"]
    Quality -->|Low Quality| Retry["Prompt User to Adjust Lighting/Angle"]
    Quality -->|Acceptable| Obs["On-Device Observation Research<br/>Posture · Gross Motion · Experimental Respiratory Effort"]
    Logs["User-Reported Symptom Journal<br/>Time · Severity · Triggers"] --> Store["Encrypted Longitudinal Store<br/>Android Keystore AES-256-GCM"]
    Obs --> Store
    Store --> Summary["Clinician-Visit Summary<br/>Non-Diagnostic · User-Verified Export"]
```

## 3. Core Components (Planned Research)
1. **Visible & Consent-Based Capture**: Hardware LED/on-screen recording banner, per-session opt-in, instant stop/discard, and automatic deletion of raw frames after feature extraction.
2. **Video Quality Assessment**: Pre-check frame luminance, exposure clipping, camera shake, and subject framing before running any downstream model; abstain transparently when quality is insufficient.
3. **Motion & Posture Observation**: Frame-to-frame optical flow / pose-keypoint stability for mobility or restlessness trends (non-diagnostic).
4. **Experimental Respiratory Motion Research**: Low-frequency chest-region motion tracking strictly gated as **experimental research**, requiring clinical gold-standard validation (capnography/spirometry/clinician count) before surfacing numeric rates.
5. **Longitudinal User-Reported Symptom Tracking**: Timestamped patient diary stored in Keystore-encrypted local storage (`noBackupFilesDir`) alongside verified lab/prescription notes.
