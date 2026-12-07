# Experimental Methodology & Results Matrix (E1–E9)

All executed raw results are preserved under `research/results/`. Desktop measurements are never represented as mobile handset results.

| Experiment | Comparison | Status | Observed Result (with 95% Wilson CI where applicable) | Raw Artifact |
|---|---|---|---|---|
| **E1 — Retrieval Ablation** (`locked_test.tsv`, `n=75` med + `15` OOD) | Lexical alias vs Ranker-only vs Hybrid | **Executed** | Lexical top-1: `45/75 = 60.0%` `[0.4869, 0.7034]`, `0/15` OOD false accepts; Ranker-only top-1: `71/75 = 94.67%` `[0.8707, 0.9791]`, **but `15/15` (100%) OOD false accepts**; Hybrid top-1: `60/75 = 80.0%` `[0.6959, 0.8749]`, Top-3 recall: `62/75 = 82.67%` `[0.7257, 0.8958]`, **`0/15` OOD false accepts** | [e1_retrieval_ablation.json](../results/e1_retrieval_ablation.json) |
| **E2 — Ungrounded vs Grounded (`OLMo 2 1B` desktop)** | `B1` vs `B2` | **Executed (Desktop CPU)** | Engine load: `2,807.0 ms`. Grounding eliminated ungrounded Hindi nonsense (`15.5s`) and vacuous Marathi (`8.9s`), grounding responses directly in supplied MedlinePlus context (`5.9s–16.4s`). | [e2_e3_e5_olmo_ablation.json](../results/e2_e3_e5_olmo_ablation.json) |
| **E3 — Adaptive Routing (`OLMo 2 1B` vs `AdaptivePolicy`)** | Fixed 1B vs `AdaptivePolicy` | **Executed (Desktop + JVM)** | `AdaptivePolicy` kept `LIGHTWEIGHT_GROUNDED` for EN (`5.9–6.1s`) and routed HI/MR (`16.0–16.4s` on 1B) to `CURATED_KNOWLEDGE_INDIC_GUARD`; 4 policy invariants pass in `AdaptivePolicyTest`. | [e2_e3_e5_olmo_ablation.json](../results/e2_e3_e5_olmo_ablation.json) |
| **E4 — Quantization Impact** | BF16 vs INT4/INT8 | **Blocked** | MedGemma weights require HAI-DEF login (HTTP 401 anonymous); BF16 requires >16 GB VRAM. | — |
| **E5 — Multilingual Fidelity** | EN vs HI vs MR | **Executed (Desktop CPU)** | Observed ungrounded HI nonsense & slow Indic decode (`16.0–16.4s`) on 1B OLMo; EN grounded responses remained coherent (`5.9–6.1s`). | [e2_e3_e5_olmo_ablation.json](../results/e2_e3_e5_olmo_ablation.json) |
| **E6 — Document OCR & Extraction** | Raw OCR vs Verified Extraction | **Partially Executed** | `LabParser` and `DocumentSections` unit-tested on synthetic text; `OfflineTest` bitmap/PDF OCR tests compiled, awaiting emulator/device run. | `CoreTest`, `DocumentSectionsTest` |
| **E7 — Safety Ablation** | No safety vs Pre-gate vs Post-validator | **Executed (Controlled Probes)** | No safety: `0/12` (`0%`); Pre-gate: `12/12 = 100%` `[0.7575, 1.0]`; `OutputValidator`: `3/3` simulated unsafe LLM outputs rejected. | [e7_safety_ablation.json](../results/e7_safety_ablation.json) |
| **E8 — Physical Android Hardware** | Entry vs Mid vs High-RAM phones | **Blocked** | Only `emulator-5554 offline` detected via ADB; no physical handset connected. | — |
| **E9 — Human Factors Study (`MAUQ`)** | Existing UI vs Aarogya Lens | **Blocked (Protocol Ready)** | `n = 0` participants tested; protocol defined in `design/USABILITY_PROTOCOL.md`. | — |
