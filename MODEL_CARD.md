# Model Card — Aarogya Edge (V2)

## 1. Trained On-Device Multilingual Topic Ranker (`ranker.json`)

- **Model type**: Multinomial Logistic Regression over unique normalized character trigrams (`^word$` windowed by 3), trained in pure Python (`training/train.py`).
- **Role in V2**: Acts as the routing/ranking intelligence over SQLite FTS5-retrieved candidates across 25 medical topics in English (`en`), Hindi (`hi`), and Marathi (`mr`).
- **Training corpus**: `570` synthetic phrases (`210` in `training/train.tsv` across 7 core topics + `360` in `training/train_extra_topics.tsv` across 18 V2 topics; `190` EN, `190` HI, `190` MR).
- **Dataset audit**: `0` exact training duplicates, `0` train/test near-duplicates at Jaccard >= 0.85, strict disjointness enforced against all evaluation files.
- **5-fold stratified CV**: `362/570 = 63.51%` (`selected_l2 = 0.0005`).
- **Held-out evaluations**:
  - `fixtures/antigravity-eval.tsv` (21 queries, 7 core topics): **21/21** (`1.0` Macro F1 across EN, HI, MR).
  - `fixtures/extended-eval.tsv` (60 queries, 10 V1 topics): **60/60** (`1.0` Macro F1 across EN, HI, MR).
  - `fixtures/v2-eval.tsv` (150 unseen queries across all 25 topics): **82.0% accuracy (`123/150`)**, **0.8084 Macro F1** (`en`: `43/50`, `0.864` F1; `hi`: `40/50`, `0.7747` F1; `mr`: `40/50`, `0.7802` F1).
- **Clinical disclaimer**: Topic-classification accuracy measures retrieval routing only and does not establish clinical or diagnostic accuracy.

## 2. Local Generative Models (LiteRT-LM 0.20.1)

| Model | Revision & SHA-256 | Min RAM Gate | Observed Status |
| --- | --- | --- | --- |
| **MedGemma 2 E4B** | `077ef7b1dcf9f25bc846966d45fbe7f9264a3ddc` · `559f7104cf562b26d201019879ab3f122b5566817915bdb3b86099c3e6f4d793` (`4.69 GB`) | `11.0 GB` (`arm64-v8a`) | Requires HAI-DEF license acceptance on Hugging Face (anonymous download returns HTTP 401); Android & desktop inference pending user-authorized weights. |
| **OLMo 2 1B Instruct Q4** | `423cfd834190797d0ca29725c0a1aee6508fabf0` · `aa3a27afd2ed3fe7d3870bf53dc6fa04a191f98d5d10028979524de9fb64b117` (`0.93 GB`) | `5.4 GB` (`arm64-v8a`) | Verified on desktop (`LiteRT-LM 0.20.1 CPU`): `2.38s` load, `4.48s` EN TTFT / `5.85s` total (`11.44 chars/s`, grounded output), `7.64s` HI TTFT / `18.96s` total (`5.33 chars/s`, Hindi grammar drift observed). Android handset inference pending physical device. |

## 3. Bundled OCR Models (ML Kit Text Recognition v2)

- `com.google.mlkit:text-recognition:16.0.1` (Latin) and `com.google.mlkit:text-recognition-devanagari:16.0.1` (Devanagari).
- Gujarati and Bengali scripts are not bundled.
