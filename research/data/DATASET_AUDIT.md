# Dataset Quality & Leakage Audit

Audited programmatically via [audit_and_split.py](../experiments/audit_and_split.py) -> raw output in [dataset_audit.json](../results/dataset_audit.json).

## 1. Corpus Composition & Balance
- **Training set** (`training/train.tsv` + `training/train_extra_topics.tsv`): **750 rows** across **25 topics** (`30` rows per topic, `250` English, `250` Hindi, `250` Marathi).
- **Exact duplicates inside training**: `0`.
- **Near-duplicates inside training (word Jaccard >= 0.85)**: `0`.

## 2. Independent Split & Leakage Audit
| Split | Count | Exact Overlap with Train | Near-Overlap (Jaccard >= 0.75) | Role |
|---|---:|---:|---:|---|
| `fixtures/antigravity-eval.tsv` | 21 | 0 | 0 | Legacy 7-topic baseline |
| `fixtures/extended-eval.tsv` | 60 | 0 | 0 | Legacy 10-topic fixture |
| `fixtures/v2-eval.tsv` | 150 | 0 | 0 | Iterative V2 development/eval set (not locked against prior tuning) |
| `research/data/locked_test.tsv` | **90** | **0** | **0** | **Locked independent test set** (`75` unseen medical queries + `15` OOD queries; never tuned against) |

## 3. Known Limitations
- All corpora are synthetic; none represent real patient-authored clinical queries or clinician-adjudicated rubrics (`HealthBench` standard).
- Current scale is `750` training / `90` locked test rows (versus the proposed future study target of `10,000` training / `1,000` locked evaluation queries).
