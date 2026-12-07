# Temperature Scaling & Abstention Calibration Protocol

**Status**: `Desktop experiment executed` (fitted on `prospective_dev.tsv`, evaluated without re-tuning on `locked_test.tsv` and `prospective_challenge.tsv`)

## 1. Why Calibration Is Required

The on-device multilingual topic ranker (`app/src/main/assets/ranker.json`, multinomial logistic softmax over 25 topics) outputs raw `T = 1.0` softmax probabilities that are severely **under-confident** in-domain (`ECE = 0.5370` on `locked_test`, `ECE = 0.4671` on `prospective_challenge` across 129 in-domain examples), while paradoxically assigning non-trivial top probabilities to **out-of-domain** medical queries. Uncalibrated scores cannot serve as reliable thresholds for safety-constrained abstention.

## 2. Fitting Procedure (Leakage-Free Split Isolation)

Following **Guo et al. (*ICML*, 2017)**, we fit a single positive scalar temperature parameter \(T > 0\) by minimizing negative log-likelihood (NLL) over the **development split only**:

- **Fit split**: [prospective_dev.tsv](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/data/prospective_dev.tsv) (75 in-domain queries across EN/HI/MR and 25 topics + 3 OOD; zero exact or Jaccard \(\ge 0.75\) overlap with `training/train.tsv` + `training/train_extra_topics.tsv`).
- **Frozen locked split**: [locked_test.tsv](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/data/locked_test.tsv) (90 items, preserved byte-identical and never inspected during grid search).
- **Fitted parameter**: \(T = 0.300\) (`dev_nll = 0.3010`), paired with dev-selected abstention floors `prob_thresh = 0.22` and `margin_thresh = 0.04` (or conservative threshold `prob_thresh = 0.40`, `margin_thresh = 0.12` for Strategy F).

## 3. Executed Calibration Metrics (`RISK_COVERAGE_RESULTS.json`)

| Split | In-Domain \(N\) | Raw ECE (\(T=1.0\)) | Calibrated ECE (\(T=0.3\)) | Source |
| :--- | :---: | :---: | :---: | :--- |
| `locked_test.tsv` | 75 | `0.5370` | `0.0538` | [RISK_COVERAGE_RESULTS.json](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/RISK_COVERAGE_RESULTS.json) |
| `prospective_challenge.tsv` | 129 | `0.4671` | `0.0724` | [RISK_COVERAGE_RESULTS.json](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/RISK_COVERAGE_RESULTS.json) |

### Reliability Bin Shift on `prospective_challenge.tsv` (In-Domain)
- **Uncalibrated (`T = 1.0`)**: Most predictions cluster in low bins (`0.1–0.2`: `avg_conf=0.1492`, empirical accuracy `0.7083`; `0.2–0.3`: `avg_conf=0.2413`, empirical accuracy `0.8065`), producing `ECE = 0.4671`.
- **Calibrated (`T = 0.3`)**: 83/129 predictions move cleanly into bin `0.9–1.0` (`avg_conf=0.9849`, empirical accuracy `0.9518`), cutting calibration error by **84.5%** (`0.4671 -> 0.0724`).
- Reliability curve SVG: [reliability_diagram.svg](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/plots/reliability_diagram.svg).

## 4. Open Calibration Limitation (Honest Failure Finding)

Temperature scaling calibrates **closed-set in-domain posteriors** (`ECE: 0.4671 -> 0.0724`, `AURC_in_domain: 0.0833 -> 0.0545`), **not open-set out-of-distribution detection**:
- Strategy `D` (`Calibrated Ranker`) alone rejects only **8/35 (`22.86%`)** OOD/out-of-corpus traps on `prospective_challenge.tsv` (`8/15 = 53.33%` on `locked_test`).
- Combining `Safety.route()` + lexical anchor + strict calibrated fallback (Strategy `F`) raises OOD rejection to **30/35 (`85.71%`, Wilson 95% CI `[0.7062, 0.9374]`)** while maintaining `82.17%` accuracy (`84.80%` selective accuracy at `96.90%` coverage).
- Future post-Sprint 02 work requires explicit **out-of-corpus uncertainty estimation** (e.g., token overlap / max-logit energy scoring) fit on independent OOD logs rather than synthetic author traps.
