# Data Sources & Licensing Manifest

All bundled medical reference text in `app/src/main/assets/topics.json` is project-authored educational summaries inspired by public MedlinePlus pages, paired with explicit source URLs and an `edition` date (`2026-12-07`).

## Reference Library Topics (`app/src/main/assets/topics.json`)

| Topic ID | Source Organization | Verified Reference URL | Languages | Review Status |
| --- | --- | --- | --- | --- |
| `fever` | MedlinePlus (NLM) | https://medlineplus.gov/fever.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `hydration` | MedlinePlus (NLM) | https://medlineplus.gov/dehydration.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `diabetes` | MedlinePlus (NLM) | https://medlineplus.gov/diabetes.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `pressure` | MedlinePlus (NLM) | https://medlineplus.gov/lab-tests/measuring-blood-pressure/ | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `nutrition` | MedlinePlus (NLM) | https://medlineplus.gov/nutrition.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `firstaid` | MedlinePlus (NLM) | https://medlineplus.gov/firstaid.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `labs` | MedlinePlus (NLM) | https://medlineplus.gov/lab-tests/how-to-understand-your-lab-results/ | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `terminology` | MedlinePlus (NLM) | https://medlineplus.gov/medwords/ | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `preventive` | MedlinePlus (NLM) | https://medlineplus.gov/healthscreening.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |
| `careguidance` | MedlinePlus (NLM) | https://medlineplus.gov/talkingwithyourdoctor.html | `en`, `hi`, `mr` | Project-authored summary; awaits clinical & Indic linguistic review |

## Emergency Guidance Reference

- **India Emergency Response Support System (ERSS - 112)**: https://www.mha.gov.in/emergency-response-support-system-erss

## Training, Evaluation & Synthetic Fixtures

| File | Rows / Items | Provenance | Patient Data |
| --- | --- | --- | --- |
| `training/train.tsv` | 210 rows (7 core topics × 3 languages × 10) | Synthetic project-authored educational queries | None (100% synthetic) |
| `training/train_extra_topics.tsv` | 90 rows (3 additional topics × 3 languages × 10) | Synthetic project-authored queries (`terminology`, `preventive`, `careguidance`) | None (100% synthetic) |
| `fixtures/antigravity-eval.tsv` | 21 rows (7 core topics × 3 languages) | Synthetic held-out queries generated via Antigravity CLI | None (100% synthetic) |
| `fixtures/extended-eval.tsv` | 60 rows (10 topics × 3 languages × 2) | Synthetic held-out queries covering all 10 topics | None (100% synthetic) |
| `samples/` | 3 text documents | Synthetic lab report, prompt-injection report, and Marathi vitals note | None (100% synthetic) |

## Licensing Notes

- MedlinePlus text and reuse guidelines: https://medlineplus.gov/about/using/usingcontent/.
- No WHO, ICMR, or proprietary clinical datasets requiring separate redistribution clearance are redistributed in this repository.
- No real patient health records, photographs, or personally identifiable medical data exist in this repository.
