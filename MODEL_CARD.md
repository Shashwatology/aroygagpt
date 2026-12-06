# Model Card — Aarogya Edge

## 1. Trained On-Device Multilingual Topic Ranker (`ranker.json`)

- **Model type**: Multinomial Logistic Regression over unique normalized character trigrams (`^word$` windowed by 3), trained in pure Python (`training/train.py`).
- **Role in app**: Scores FTS5-retrieved health topic candidates across English (`en`), Hindi (`hi`), and Marathi (`mr`) inside `TopicRanker` (`Knowledge.kt`).
- **Training corpus**: `training/train.tsv` — 300 synthetic labeled phrases balanced across 10 topics × 3 languages × 10 examples (`fever`, `hydration`, `diabetes`, `pressure`, `nutrition`, `firstaid`, `labs`, `terminology`, `preventive`, `careguidance`).
- **Hyperparameter selection**: 5-fold stratified cross-validation (`seed = 20261204`) over L2 decay grid `(0.001, 0.003, 0.01)` selected `l2 = 0.001` (`237/300 = 79.0%` 5-fold CV accuracy).
- **Held-out evaluations** (strictly disjoint from `train.tsv`):
  - `fixtures/antigravity-eval.tsv` (21 queries across 7 core topics): **21/21** (`en`: 7/7, `hi`: 7/7, `mr`: 7/7).
  - `fixtures/extended-eval.tsv` (60 queries across all 10 topics): **60/60** (`en`: 20/20, `hi`: 20/20, `mr`: 20/20).
- **Guardrail**: `TopicRanker` only orders eligible FTS5 candidates; it never generates free-form clinical text.

## 2. Provisioned Local Generative Models (LiteRT-LM 0.20.1)

| Model | Repository & Revision | Expected Size & SHA-256 | Min RAM Gate | Capabilities & Status |
| --- | --- | --- | --- | --- |
| **MedGemma 2 E4B** | `litert-community/medgemma-2-e4b-it-litert-lm` (`077ef7b1dcf9f25bc846966d45fbe7f9264a3ddc`) | `4,692,606,976` bytes · `559f7104cf562b26d201019879ab3f122b5566817915bdb3b86099c3e6f4d793` | `11.0 GB` (`arm64-v8a`) | Reference selection + research-only image classification (`LAB` / `PRESCRIPTION` / `OTHER`). Requires HAI-DEF license acceptance on Hugging Face (anonymous download returns HTTP 401); not tested locally. |
| **OLMo 2 1B Instruct Q4** | `litert-community/OLMo-2-1B-Instruct` (`423cfd834190797d0ca29725c0a1aee6508fabf0`) | `933,543,936` bytes · `aa3a27afd2ed3fe7d3870bf53dc6fa04a191f98d5d10028979524de9fb64b117` | `5.4 GB` (`arm64-v8a`) | Reference selection only. Downloaded and SHA-256 verified locally; CPU inference verified via `litert_lm` 0.20.1 Python runtime (`2.67s` load, `4.69s–6.29s` per short prompt). |

## 3. Bundled OCR Models (Google ML Kit Text Recognition v2)

- `com.google.mlkit:text-recognition:16.0.1` (Latin)
- `com.google.mlkit:text-recognition-devanagari:16.0.1` (Devanagari — Hindi and Marathi)
- Bundled inside the APK; no first-use model download required.

## 4. Safety & Output Constraints

- Generative model output is constrained to selecting one supplied `Topic.id` (exact match or unique whole-word boundary match) or abstaining; free-form generative prose never reaches the user without a curated source card.
- Neither the topic ranker nor the optional LiteRT-LM models are clinically validated or approved for diagnosis or dosing.
