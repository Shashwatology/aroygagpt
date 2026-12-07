# Structured Literature Review

**Search Date**: December 7, 2026  
**Databases & Sources Queried**: arXiv, ACL Anthology, PubMed / PMC / JAMIA / JMIR, BMJ, Nature Medicine / Nature Communications, ACM CHI, TMLR, WHO, Google AI Edge / ML Kit, AI4Bharat, OpenAI HealthBench.  
**Search Terms**: `"MedMobile" on-device medical LLM`, `"Medicine on the Edge" clinical reasoning`, `"MIRAGE" medical RAG`, `"HealthBench"`, `"DECIDE-AI" "TRIPOD+AI" "CONSORT-AI"`, `"IndicTrans2" mHealth ASHA rural India`, `"RouteLLM" "FrugalGPT" adaptive inference edge`, `"Zikmund-Fisher" lab results`, `"Greshake" indirect prompt injection`, `"MAUQ" Zhou 2019`.  
**Inclusion Criteria**: Directly verified sources (peer-reviewed articles, clinical reporting standards, public benchmarks, arXiv preprints, or official runtime/model documentation) relevant to edge medical LLMs, medical RAG, Indic multilingual NLP, safety/prompt-injection, OCR/lab comprehension, and mHealth HCI.  
**Exclusion Criteria**: Unverified citations, marketing blogs without methodology, or non-retrieved references. All **32** entries below were directly retrieved and verified in this review; we deliberately avoid padding with unverified citations.

## Synthesis Across Research Themes

### 1. On-Device & Compact Medical LLMs (Preprints & Vendor Docs)
- **Vishwanath et al. (2024, arXiv:2410.09019 — MedMobile)** and **Nissen et al. (2025, arXiv:2502.08954 — Medicine on the Edge)** show that 3B–4B quantized medical models can run on mobile hardware and outperform general small models, **but** mobile memory bandwidth and thermal throttling remain major bottlenecks.
- **Sellergren et al. (2025/2026 — MedGemma)** and **Google AI Edge MedGemma 2 docs** provide multimodal medical checkpoints (`INT4/INT8`, ~4–5 GB active memory), explicitly cautioning that out-of-the-box weights are **not clinical-grade** without adaptation and evaluation.
- **Tan et al. (2024, arXiv:2408.13933 — MobileQuant)** demonstrates hardware-aware 8-bit activation quantization for NPUs.
- **Implication for Aarogya**: Running an offline medical LLM alone is **not novel**. Novelty must come from *how* an edge system adapts across hardware, language fluency, evidence availability, and safety gates.

### 2. Medical RAG & Clinical Evaluation Benchmarks (Peer-Reviewed & Benchmarks)
- **Xiong et al. (2024, ACL Findings — MIRAGE / MedRAG)** establishes standardized evaluation of medical RAG across 7,663 questions from **MedQA (Jin et al., 2021)**, **PubMedQA (Jin et al., 2019)**, and **MedMCQA (Pal et al., 2022)**.
- **Arora et al. (2025, arXiv:2505.08775 — HealthBench)** and **Singhal et al. (2025, Nature Medicine — Med-PaLM 2)** prove that multiple-choice exam accuracy or topic classification **cannot** establish patient-facing safety; physician-authored multi-turn rubrics and claim-level harm checks are required.

### 3. Adaptive Inference Routing (Preprints & Peer-Reviewed)
- **Chen et al. (2023/2024, TMLR — FrugalGPT)** and **Ong et al. (2024, arXiv:2406.18665 — RouteLLM)** introduce cost/preference-driven LLM routing in cloud API settings.
- **Gap**: Cloud API routers optimize dollar cost between remote endpoints and assume English fluency and unrestricted generation; they do **not** integrate on-device memory/thermal gates, Indic script fluency degradation, retrieval evidence coverage, and healthcare safety abstention.

### 4. Multilingual Indian Healthcare NLP & mHealth HCI (Peer-Reviewed)
- **Gala et al. (2023, TMLR — IndicTrans2)** enables translation across 22 scheduled Indian languages, while **Qiu et al. (2024 — MMedLM)** and **Labrak et al. (2024 — BioMistral)** expose the severe English bias of medical LLMs.
- **Ramachandran et al. (2010, ACM CHI)**, **Zhou et al. (2019, JMIR — MAUQ)**, and **Zikmund-Fisher et al. (2017, JAMIA)** show that frontline workers and patients struggle with uncontextualized numeric lab results, dense terminology, and text-heavy UIs.

### 5. Safety, Governance & Clinical Reporting (Peer-Reviewed & WHO)
- **WHO (2024, ISBN 9789240084759)**, **DECIDE-AI (Vasey et al., 2022, BMJ)**, **TRIPOD+AI (Collins et al., 2024, BMJ)**, and **CONSORT-AI (Liu et al., 2020)** mandate early-stage human factors, transparency, and explicit clinical boundaries before deployment.
- **Greshake et al. (2023, arXiv:2302.12173)** demonstrates indirect prompt injection inside retrieved/scanned documents, directly validating why OCR text must be isolated as untrusted data.

See [literature_matrix.csv](literature_matrix.csv) and [references.bib](references.bib) for the full structured catalog.
