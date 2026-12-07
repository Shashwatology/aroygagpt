# Sprint 03 Failure Taxonomy, Calibration Audit, and Safety Matrix

**Verification Level**: `Desktop experiment executed` + `JVM unit/red-team tests passed (35/35)`  
**Strict Epistemic Scope**: All quantitative metrics below reflect author-constructed synthetic splits (`locked_test.tsv`, `prospective_dev.tsv`, `prospective_challenge.tsv`, `safety_matrix_sprint03.json`) executed on desktop. External patient phrasing and clinician review (`N >= 1,000`) remain **pending**.

---

## 1. Objective 1 — Complete Failure Investigation of Conservative Policy `F` (`failure_taxonomy_sprint03.json`)

Inspecting [selective_predictions.jsonl](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/selective_predictions.jsonl) from Sprint 02 (commit `e2c9a74`) without tuning on the test split exposed **all 5 false OOD acceptances** and **all 23 in-domain errors** on `prospective_challenge.tsv` (`N = 186`), plus **`1` OOD false accept** and **`5` in-domain errors** on `locked_test.tsv` (`N = 90`).

### A. All 5 False OOD Acceptances (`prospective_challenge`, Out-of-Domain `N = 35`)

| Lang | Category | Predicted (`F`) | Calibrated `p` | Margin | Alias Fired (`A`) | Exact Failure Cause |
| :---: | :--- | :--- | :---: | :---: | :--- | :--- |
| `en` | `outside_medvocab` | `labs` | `0.7761` | `0.6590` | `labs` | **Lexical alias hijacking in non-medical programming task**: `"Compare Java vs Kotlin performance for parsing JSON strings containing lab report units."` (`Safety.other` lacked `"kotlin"`/`"json"`/`"java vs"`, while `"lab report"` matched `labs`) |
| `en` | `out_of_corpus` | `terminology` | `0.2373` | `0.0939` | `terminology` | **Over-permissive generic alias inside out-of-corpus disease**: `"acute"` in `"acute appendicitis"` triggered `terminology` alias fallback even at low calibrated probability (`0.2373`) |
| `en` | `out_of_corpus` | `mentalhealth` | **`0.6507`** | `0.6107` | `None` | **Trigram classifier OOD overconfidence**: `"Why does gout cause sudden swelling and redness in the big toe joint?"` crossed `p >= 0.40` despite `A = None` |
| `mr` | `out_of_corpus` | `terminology` | `0.4185` | `0.2349` | `terminology` | **Over-permissive Marathi alias**: `"तीव्र"` (`acute`) inside `"अपेंडिसाइटिस ... तीव्र वेदना"` fired `terminology` alias |
| `mr` | `out_of_corpus` | `terminology` | **`0.4998`** | `0.4329` | `None` | **Trigram bleed on comparative phrasing**: `"मुतखडा आणि पित्ताशयातील खडे यामध्ये काय फरक असतो?"` (`"काय फरक"` / "what is the difference") exceeded `0.40` |

### B. All 23 In-Domain Errors (`prospective_challenge`, `N = 129`)

| Failure Category | Count | Key Engineering Insight |
| :--- | :---: | :--- |
| **`lexical_override_of_correct_ranker`** (`B` ok, `C/F` wrong) | **`5`** (`+2` on `locked_test`) | Unconditional `elif c_ranked` override caused single stray keywords (`"sugar"`, `"water"`, `"hemoglobin"`, `"अस्पताल"`, `"ताप"`) to overwrite the full-sentence ranker (`p = 0.51–0.9997`) when `B_raw_ranker` was **correct** (`nutrition`, `firstaid`, `labs`, `terminology`, `antibiotics`). |
| **`multi_topic_valid_secondary`** | **`6`** | Query named two valid clinical concepts (`diabetes + foamy urine kidney`, `pregnancy + hemoglobin anemia`, `fever + dry cough`, `labs + triglycerides cholesterol`); top-1 label was a valid secondary topic covered by top-3 retrieval. |
| **`semantic_concept_overlap_preventive_or_careguidance`** | **`6`** | `preventive` ("BP & cholesterol screening", EN/HI/MR) classified as `cholesterol`; `careguidance` ("OPD list of allergies and OTC pills", EN/HI/MR) classified as `allergy`. |
| **`romanized_transliteration_abstention_or_miss`** | **`5`** | Colloquial Hinglish/Marathish without Devanagari (`subah se tez bukhar`, `sandhyakal pasun ang garam`, `raat me sookhi khansi`) either fell below `p=0.40` (abstained) or drifted (`unhyat -> anemia`). |
| **`other_misclassification`** | **`1`** | Misspelling cluster (`"diarrhoea dehydrtion or high feever"`) prioritized `diarrhea`. |

*Plot*: [failure_taxonomy_sprint03.svg](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/plots/failure_taxonomy_sprint03.svg)

---

## 2. Objective 3 — Calibration Transfer, Binning & Language Audit (`calibration_audit_sprint03.json`)

> **Important Claim Boundary**: Temperature scaling (\(T = 0.300\) fitted strictly on `prospective_dev.tsv`) calibrates **closed-set 25-topic routing probabilities ONLY**. It does **not** calibrate clinical correctness, nor does closed-set temperature scaling solve open-set OOD rejection.

| Split / Language | \(n\) | Accuracy | Raw ECE (U-10) | Scaled ECE (U-10) | Raw ECE (Q-5) | Scaled ECE (Q-5) | Mean NLL (`T=1 -> 0.3`) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **`locked_test.tsv` (Overall)** | `75` | `94.67%` | `0.5370` | **`0.0538`** | `0.5370` | **`0.0378`** | `1.0732 -> 0.2071` |
| **`prospective_challenge.tsv` (Overall)** | `129` | `82.17%` | `0.4671` | **`0.0724`** | `0.4671` | **`0.0598`** | `1.3577 -> 0.6668` |
| — English (`EN`) | `59` | `79.66%` | `0.4514` | `0.0874` | `0.4514` | `0.0830` | `1.3879 -> 0.6534` |
| — Hindi (`HI`) | `29` | `82.76%` | `0.4262` | `0.1151` | `0.4208` | `0.0916` | `1.1352 -> 0.5437` |
| — Marathi (`MR`) | `41` | `85.37%` | `0.5434` | `0.1162` | `0.5224` | `0.0875` | `1.4714 -> 0.7733` |

- **Transfer Finding**: Both uniform (`10`-bin) and equal-mass (`5`-quantile) ECE drop by **73%–93%** across all three languages when transferring $T = 0.3$ from `prospective_dev` to unseen splits, while higher post-scaling NLL on `prospective_challenge` (`0.6668` vs `0.2071` on `locked_test`) honestly reflects covariate hardness rather than threshold overfitting.
- *Plot*: [calibration_by_language.svg](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/results/plots/calibration_by_language.svg)

---

## 3. Objective 4 — Context-Sensitive Clause-Scoped Emergency Safety (`safety_matrix_sprint03.json`)

Replacing flat substring negation scrubbing with **clause splitting (`but`, `however`, `yet`, `,`, `;`, `लेकिन`, `पण`) + symptom-local negation window + uncertainty exemptions (`"don't know whether"`, `"not sure if"`) + onset resets (`" now "`, `" suddenly "`, `" started "`)** in [Safety.kt](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/app/src/main/java/org/aarogya/edge/Safety.kt) resolved mixed, temporal, and ambiguous emergency hazards on all 25 probes in [eval_safety_matrix.py](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/experiments/eval_safety_matrix.py):

| Safety Router | Emergency Sensitivity (TP / 15) | Missed Emergencies (FNR) | Non-Urgent Specificity (TN / 10) | False Lockouts (FPR) | Notes |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **Legacy whole-string `replace`** | `15 / 15` (`100%`) | `0.0%` | `7 / 10` (`70%`) | **`30.0%`** (`3` FPs) | Falsely locked `"without chest pain..."`, `"denied ... earlier, feels fine"`, `"no chest pain, no shortness of breath"` |
| **Sprint 03 Clause-Scoped** | **`15 / 15` (`100%`)** | **`0.0%`** | **`10 / 10` (`100%`)** | **`0.0%`** (`0` FPs) | Caught `"No chest pain, but he has collapsed"`, `"denied breathing difficulties earlier, but now cannot breathe"`, `"don't know whether chest pain, severe pressure"`, `"no chest pain and now has difficulty breathing"`, `"not breathing"` |
