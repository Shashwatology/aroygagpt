# Research Gap Analysis

## 1. What Prior Art Already Establishes
- **Offline medical SLMs**: `MedMobile` (3.8B, arXiv:2410.09019) and `MedGemma 2` establish that compact medical models can execute on edge devices.
- **Mobile LLM benchmarking**: `Medicine on the Edge` (arXiv:2502.08954) benchmarks clinical reasoning latency, RAM, and thermal throttling on mobile devices.
- **Medical RAG**: `MIRAGE / MedRAG` (ACL 2024) evaluates medical RAG across 7,663 English exam questions.
- **Cost-based LLM routing**: `FrugalGPT` and `RouteLLM` optimize API cost/quality trade-offs between cloud models.
- **Indic NMT**: `IndicTrans2` (TMLR 2023) covers 22 scheduled Indian languages.

## 2. Unresolved Research Gaps Identified
1. **Multilingual Indic Edge Degradation**: Small 1B–4B open checkpoints (confirmed empirically in our `OLMo-2-1B` Hindi benchmark: `5.33 chars/s` with grammar drift) degrade sharply in non-English Indic prose, yet existing edge routers route solely by RAM or query difficulty rather than **language fluency readiness**.
2. **Evidence-Aware & Safety-First Routing Under Offline Fallback**: Cloud routers (`RouteLLM`, `FrugalGPT`) do not combine deterministic pre-generation emergency triage, retrieval evidence coverage (`FTS5` + ranker score margin), device thermal/memory pressure, and post-generation claim/URL validation into a unified offline fallback hierarchy (`Medical LLM -> Lightweight LLM -> Curated Source -> Safe Abstention`).
3. **Interactive Document-First Health Understanding**: Existing patient portal research (Zikmund-Fisher et al., 2017) and ASHA mHealth studies (Ramachandran et al., 2010) highlight barriers in numeric lab comprehension and text-heavy workflows, yet few offline architectures combine live camera OCR bounding overlays with tap-to-inspect verified reference grounding.
