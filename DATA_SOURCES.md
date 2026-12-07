# Data Sources & Licensing Manifest (Phase III)

All 25 bundled medical reference topics in `app/src/main/assets/topics.json` contain project-authored educational summaries inspired by public MedlinePlus pages, paired with explicit source URLs and `edition = 2026-12-07`.

## Bundled Reference Topics (`app/src/main/assets/topics.json`)

| Topic ID | Verified Reference URL | Languages |
| --- | --- | --- |
| `fever` | https://medlineplus.gov/fever.html | `en`, `hi`, `mr` |
| `hydration` | https://medlineplus.gov/dehydration.html | `en`, `hi`, `mr` |
| `diabetes` | https://medlineplus.gov/diabetes.html | `en`, `hi`, `mr` |
| `pressure` | https://medlineplus.gov/lab-tests/measuring-blood-pressure/ | `en`, `hi`, `mr` |
| `nutrition` | https://medlineplus.gov/nutrition.html | `en`, `hi`, `mr` |
| `firstaid` | https://medlineplus.gov/firstaid.html | `en`, `hi`, `mr` |
| `labs` | https://medlineplus.gov/lab-tests/how-to-understand-your-lab-results/ | `en`, `hi`, `mr` |
| `terminology` | https://medlineplus.gov/medwords/ | `en`, `hi`, `mr` |
| `preventive` | https://medlineplus.gov/healthscreening.html | `en`, `hi`, `mr` |
| `careguidance` | https://medlineplus.gov/talkingwithyourdoctor.html | `en`, `hi`, `mr` |
| `cough` | https://medlineplus.gov/cough.html | `en`, `hi`, `mr` |
| `headache` | https://medlineplus.gov/headache.html | `en`, `hi`, `mr` |
| `asthma` | https://medlineplus.gov/asthma.html | `en`, `hi`, `mr` |
| `anemia` | https://medlineplus.gov/anemia.html | `en`, `hi`, `mr` |
| `thyroid` | https://medlineplus.gov/thyroiddiseases.html | `en`, `hi`, `mr` |
| `cholesterol` | https://medlineplus.gov/cholesterol.html | `en`, `hi`, `mr` |
| `kidney` | https://medlineplus.gov/kidneydiseases.html | `en`, `hi`, `mr` |
| `liver` | https://medlineplus.gov/liverdiseases.html | `en`, `hi`, `mr` |
| `antibiotics` | https://medlineplus.gov/antibiotics.html | `en`, `hi`, `mr` |
| `allergy` | https://medlineplus.gov/allergy.html | `en`, `hi`, `mr` |
| `sleep` | https://medlineplus.gov/healthysleep.html | `en`, `hi`, `mr` |
| `mentalhealth` | https://medlineplus.gov/mentalhealth.html | `en`, `hi`, `mr` |
| `pregnancy` | https://medlineplus.gov/pregnancy.html | `en`, `hi`, `mr` |
| `diarrhea` | https://medlineplus.gov/diarrhea.html | `en`, `hi`, `mr` |
| `vitalsigns` | https://medlineplus.gov/vitalsigns.html | `en`, `hi`, `mr` |

External expansion packs can be loaded at runtime from `<noBackupFilesDir>/knowledge-pack.json` and deduplicated by `id` and `url` without rebuilding the APK.

## Training, Evaluation & Synthetic Fixtures

| File | Rows / Items | Provenance | Patient Data |
| --- | --- | --- | --- |
| `training/train.tsv` | 210 rows (7 core topics × 3 langs × 10) | Synthetic project-authored educational queries | None |
| `training/train_extra_topics.tsv` | 540 rows (18 V2 topics × 3 langs × 10) | Synthetic, Hinglish, Romanized, and typo-variant queries | None |
| `fixtures/antigravity-eval.tsv` | 21 rows (7 core topics × 3 langs) | Synthetic held-out queries generated via Antigravity CLI | None |
| `fixtures/extended-eval.tsv` | 60 rows (10 V1 topics × 3 langs × 2) | Synthetic held-out queries | None |
| `fixtures/v2-eval.tsv` | 150 rows (25 V2 topics × 3 langs × 2) | Synthetic held-out queries | None |
| `samples/` | 3 text documents | Synthetic lab report, prompt-injection report, and Marathi vitals note | None |

All Hindi and Marathi adaptations await independent clinical and linguistic review.
