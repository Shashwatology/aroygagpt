# Model Card — Aarogya Edge (Phase III)

## 1. Trained On-Device Multilingual Topic Ranker (`ranker.json`)

- **Model type**: Multinomial Logistic Regression over unique normalized character trigrams (`^word$` windowed by 3), trained in pure Python (`training/train.py`).
- **Role in V2/V3**: Acts as the routing/ranking intelligence over SQLite FTS5-retrieved candidates across 25 medical topics in English (`en`), Hindi (`hi`), and Marathi (`mr`).
- **Training corpus**: `750` balanced synthetic phrases (`210` in `training/train.tsv` across 7 core topics + `540` in `training/train_extra_topics.tsv` across 18 V2 topics; `30` per class, `250` EN, `250` HI, `250` MR, including Romanized/Hinglish and spelling variations).
- **Dataset audit**: `0` exact training duplicates, `0` train/test near-duplicates at Jaccard >= 0.85, strict disjointness enforced against all evaluation files.
- **5-fold stratified CV**: `541/750 = 72.13%` (`selected_l2 = 0.0005`, up from `63.51%`).
- **Held-out evaluations**:
  - `fixtures/antigravity-eval.tsv` (21 queries, 7 core topics): **20/21** (`0.9714` Macro F1; `en`: `6/7`, `hi`: `7/7`, `mr`: `7/7`).
  - `fixtures/extended-eval.tsv` (60 queries, 10 V1 topics): **59/60** (`0.9909` Macro F1; `en`: `20/20`, `hi`: `19/20`, `mr`: `20/20`).
  - `fixtures/v2-eval.tsv` (150 unseen queries across all 25 topics): **86.67% accuracy (`130/150`)**, **0.8675 Macro F1** (`en`: `41/50`, `0.8213` F1; `hi`: `45/50`, `0.9002` F1; `mr`: `44/50`, `0.8760` F1).
- **Clinical disclaimer**: Topic-classification accuracy measures retrieval routing only and does not establish clinical or diagnostic accuracy.

## 2. Local Generative Models (LiteRT-LM 0.20.1)

| Model | Revision & SHA-256 | Min RAM Gate | Observed Status |
| --- | --- | --- | --- |
| **MedGemma 2 E4B** | `077ef7b1dcf9f25bc846966d45fbe7f9264a3ddc` · `559f7104cf562b26d201019879ab3f122b5566817915bdb3b86099c3e6f4d793` (`4.69 GB`) | `11.0 GB` (`arm64-v8a`) | Requires HAI-DEF license acceptance on Hugging Face (anonymous download returns HTTP 401); Android & desktop inference pending user-authorized weights. |
| **OLMo 2 1B Instruct Q4** | `423cfd834190797d0ca29725c0a1aee6508fabf0` · `aa3a27afd2ed3fe7d3870bf53dc6fa04a191f98d5d10028979524de9fb64b117` (`0.93 GB`) | `5.4 GB` (`arm64-v8a`) | Verified on desktop (`LiteRT-LM 0.20.1 CPU`): `2.38s` load, `4.48s` EN TTFT / `5.85s` total (`11.44 chars/s`, grounded output), `7.64s` HI TTFT / `18.96s` total (`5.33 chars/s`, Hindi grammar drift observed). Android handset inference pending physical device. |

## 3. Bundled OCR Models (ML Kit Text Recognition v2)

- `com.google.mlkit:text-recognition:16.0.1` (Latin) and `com.google.mlkit:text-recognition-devanagari:16.0.1` (Devanagari).
- Gujarati and Bengali scripts are not bundled.
