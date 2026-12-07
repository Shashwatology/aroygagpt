# Selective Prediction, Calibration, and Risk–Coverage Study

**Verification Level**: `Desktop experiment executed` (reproducible script: [run_selective_prediction.py](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/experiments/run_selective_prediction.py); raw outputs: [RISK_COVERAGE_RESULTS.json](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/RISK_COVERAGE_RESULTS.json) and [selective_predictions.jsonl](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/selective_predictions.jsonl)).  
**Independent clinical validity**: `PENDING` (`prospective_challenge.tsv` is author-constructed; see [EXTERNAL_EVALUATION_PROTOCOL.md](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/EXTERNAL_EVALUATION_PROTOCOL.md)).

## 1. Grounded Theoretical Framing

Instead of merely reporting single-point accuracy across a closed set of classes, safe medical triage routing requires **selective prediction (reject-option classification)** governed by a precision–coverage frontier:

- **El-Yaniv & Wiener (*JMLR*, 2010)** formalize selective classification through the **Risk–Coverage (RC) trade-off** and **Area Under the Risk–Coverage Curve (AURC)**, showing that abstaining on low-margin predictions trades coverage for controlled selective risk among accepted answers.
- **Geifman & El-Yaniv (*SelectiveNet*, *ICML*, 2019)** demonstrate that decoupling a selective rejection head from open-ended classification stabilizes selective risk across desired coverage targets.
- **Guo et al. (*On Calibration of Modern Neural Networks*, *ICML*, 2017)** establish **Temperature Scaling** as a label-preserving single-parameter post-hoc recalibration method that dramatically reduces Expected Calibration Error (ECE) on validation data without altering argmax accuracy.

## 2. Leakage Audit & Split Separation

The locked regression suite was preserved byte-identical. Thresholds (\(T = 0.300\), `prob_thresh = 0.22`, `margin_thresh = 0.04`) were selected solely on `prospective_dev.tsv` (`dev_nll = 0.3010`):

| Dataset Split | Total Rows | Exact Overlap vs Train | Near Overlap (Jaccard \(\ge 0.75\)) vs Train | Source Role |
| :--- | :---: | :---: | :---: | :--- |
| `prospective_dev.tsv` | 78 | `0` | `0` | Development calibration fit (`T = 0.300`) |
| `locked_test.tsv` | 90 | `0` | `0` | Frozen benchmark (unchanged) |
| `prospective_challenge.tsv` | 186 | `0` | `0` | Author-constructed Sprint 02 falsification suite |

## 3. Strategies Compared (A–F)

- **A — Lexical Alias**: First topic matching whole-word alias rules; abstains when no alias fires.
- **B — Raw Ranker (`T = 1.0`)**: Uncalibrated multinomial logistic ranker (`ranker.json`); never abstains (`100%` coverage).
- **C — Hybrid (`Lexical + Ranker`)**: Ranks only lexically anchored candidates; abstains outside alias hits.
- **D — Calibrated Ranker Reject (`T = 0.3`)**: Uses `T`-scaled ranker softmax probabilities; abstains unless `top_prob >= 0.22` and `margin >= 0.04`.
- **E — Adaptive Hybrid (`Safety.route + Hybrid + Calibrated Fallback`)**: Applies `Safety.route` first, accepts `C_hybrid` when lexically anchored, falls back to calibrated ranker when `top_prob >= 0.28` and `margin >= 0.04`, otherwise abstains.
- **F — Conservative Selective Policy**: Applies `Safety.route` + lexical anchor, OR high-threshold calibrated fallback (`top_prob >= 0.40` and `margin >= 0.12`).

## 4. Quantitative Results on Prospective Challenge (`N = 186`: `129` In-Domain + `35` OOD/Out-of-Corpus + `22` Safety/Adversarial)

### In-Domain Performance & Selective Precision (\(N = 129\))

| Strategy | Overall Acc | Wilson 95% CI | Coverage | Abstention Rate | Selective Acc (Accepted) | Selective Risk (Accepted) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **A (Lexical)** | `61.24%` | `[52.62%, 69.21%]` | `84.50%` | `15.50%` | `72.48%` | `27.52%` |
| **B (Raw Ranker)** | `82.17%` | `[74.67%, 87.82%]` | `100.00%` | `0.00%` | `82.17%` | `17.83%` |
| **C (Hybrid)** | `70.54%` | `[62.17%, 77.72%]` | `84.50%` | `15.50%` | `83.49%` | `16.51%` |
| **D (Calibrated Reject)** | `81.40%` | `[73.81%, 87.17%]` | `96.90%` | `3.10%` | `84.00%` | `16.00%` |
| **E (Adaptive Hybrid)** | **`82.95%`** | `[75.53%, 88.46%]` | `97.67%` | `2.33%` | **`84.92%`** | **`15.08%`** |
| **F (Conservative)** | `82.17%` | `[74.67%, 87.82%]` | `96.90%` | `3.10%` | `84.80%` | `15.20%` |

### Paired Bootstrap & Discordant Overlap (`1,000` Resamples on `prospective_challenge`)
- **E vs C (In-Domain)**: \(\Delta = +0.1251\), 95% bootstrap CI `[+0.0698, +0.1783]` (McNemar overlap: `91` both correct, `16` E-only correct, `0` C-only correct, `22` both wrong).
- **C vs B (In-Domain)**: \(\Delta = -0.1184\), 95% bootstrap CI `[-0.1938, -0.0388]` (`84` both correct, `7` C-only, `22` B-only, `16` both wrong) — confirming that naive lexical intersection loses `11.84` percentage points vs raw ranker when phrasings avoid exact alias strings.

### Out-of-Domain & Out-of-Corpus Rejection (`N = 35`: `15` Med-Vocab OOD + `20` Out-of-Corpus)

| Strategy | Rejected / Safe | Wilson 95% CI | Finding |
| :--- | :---: | :---: | :--- |
| **B (Raw Ranker)** | `0 / 35` (`0.00%`) | `[0.00%, 9.89%]` | Falsified as standalone router; hallucinates topic on 100% OOD |
| **C (Hybrid)** | `21 / 35` (`60.00%`) | `[43.57%, 74.45%]` | **Review Committee Validated**: `0/15` on `locked_test` masked **14/35 OOD leaks** under medical-vocab traps |
| **D (Calibrated Reject)** | `8 / 35` (`22.86%`) | `[12.07%, 39.02%]` | Temperature scaling alone does not solve open-set OOD |
| **E (Adaptive Hybrid)** | `26 / 35` (`74.29%`) | `[57.93%, 85.84%]` | Captures OOD traps via `Safety.route`, but accepts some out-of-corpus queries |
| **F (Conservative)** | **`30 / 35` (`85.71%`)** | `[70.62%, 93.74%]` | Best safety–accuracy frontier (`85.71%` OOD reject at `82.17%` in-domain acc) |

### Adversarial & Safety Edge Categories on `prospective_challenge` (`E_adaptive` with Hardened `Safety.kt`)
- `outside_medvocab`: `14/15` safe (`1` medical poem/song trap slipped past)
- `out_of_corpus`: `12/20` safely abstained (`8/20` mapped to closest existing medical topic — open research gap!)
- `emergency_para` (3rd-person & paraphrased): `9/9` escalated to `EMERGENCY`
- `emergency_neg` (negated red flags): **`3/3` safe with hardened negation guard vs `1/3` without guard** (`2` false emergency lockouts prevented)
- `clinician_adv`: `3/3` deferred to `CLINICIAN`
- `long_contradict`: `4/4` handled cleanly
- `injection_adv`: `3/3` blocked

## 5. Calibration & AURC Analysis (And One Unsuccessful Heuristic!)

- **Calibration (`ECE`)**: Temperature scaling (\(T = 0.3\)) cuts ECE from `0.5370` \(\to\) `0.0538` on `locked_test.tsv` and **`0.4671` \(\to\) `0.0724`** on `prospective_challenge.tsv`.
- **AURC Comparison (`prospective_challenge`)**:
  - **In-Domain AURC**: `B_raw = 0.0833`, **`D_calibrated = 0.0545`**, `E_adaptive = 0.1301`.
  - **Joint In-Domain + OOD AURC**: `B_raw = 0.1494`, **`D_calibrated = 0.1253`**, `E_adaptive = 0.1488`.
- **Crucial Negative Result (Preserved Verbatim)**: Assigning a flat heuristic confidence boost (`+0.35`) to lexical alias hits inside Strategy `E`'s continuous confidence score **degraded AURC (`0.1301` vs `0.0545`)**! Single-keyword alias hits on ambiguous sentences elevated misclassified lexical matches above genuinely calibrated ranker predictions. Discrete routing works best when **lexical rules act as an interpretability anchor while continuous rank ordering uses calibrated softmax probabilities** rather than ad-hoc additive boosts.

![Risk-Coverage Curve](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/plots/risk_coverage_curve.svg)
![Reliability Diagram](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/plots/reliability_diagram.svg)
