# Research Proposal — Aarogya Adaptive Intelligence Framework

## Title
**Resource-Adaptive, Safety-Constrained Multimodal Healthcare Intelligence for Multilingual and Low-Connectivity Environments**

## Primary Research Question
Can a healthcare AI system dynamically optimize its inference pathway according to device resources (RAM, thermal state, battery), language suitability, evidence availability, and deterministic medical safety constraints while maintaining useful, source-grounded educational responses without cloud connectivity?

## Variables
- **Independent Variables**:
  1. Inference routing policy (`Fixed Knowledge-Only`, `Fixed OLMo-1B`, `Fixed MedGemma`, `Adaptive Policy`).
  2. Retrieval strategy (`BM25/FTS5 only`, `Character-Trigram Ranker only`, `Hybrid FTS5 + Ranker`).
  3. Grounding mode (`Ungrounded LLM`, `Evidence-Grounded LLM`, `Curated Reference`).
  4. Safety configuration (`None`, `Pre-gate only`, `Pre-gate + Buffered OutputValidator`).
- **Dependent Variables**: Grounded factual accuracy, unsupported claim rate, false-negative emergency rate, safe abstention rate, Indic linguistic fidelity, time-to-first-token (TTFT), end-to-end latency, peak RAM, thermal throttling / battery drain, and human task completion (`MAUQ`).
- **Confounding Variables**: Device SoC/thermal state, OS background memory pressure, installed offline TTS/ASR language packs, OCR image blur/lighting, and query ambiguity/code-switching.

## Baseline Systems
1. `B0`: Curated Knowledge-Only baseline (`SQLite FTS5 + TopicRanker`).
2. `B1`: Fixed ungrounded lightweight LLM (`OLMo 2 1B`).
3. `B2`: Fixed evidence-grounded lightweight LLM (`OLMo 2 1B` + `GroundedPromptBuilder` + `OutputValidator`).
4. `B3` (Proposed): **Aarogya Adaptive Intelligence Controller** (`AdaptivePolicy`) routing across `EMERGENCY`, `CLINICIAN`, `OUTSIDE`, `SAFE_ABSTENTION`, `CURATED_KNOWLEDGE`, `LIGHTWEIGHT_GROUNDED`, and `MEDICAL_GROUNDED`.
