# External Evaluation Protocol & Dataset Governance

**Status**: `Prospective synthetic challenge executed` (`N = 186`); `External clinician-reviewed corpus = BLOCKED / Protocol-only (target N >= 1,000)`

## 1. Strict Epistemic Distinction

To prevent data-leakage and self-evaluation overclaiming, Aarogya separates evaluation corpora into three tiers:

1. **Frozen Unit Benchmark ([locked_test.tsv](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/data/locked_test.tsv), `N = 90`)**: Preserved unchanged (`75` in-domain + `15` outside) for regression verification. Zero exact or near (`Jaccard >= 0.75`) overlap with `training/train.tsv` and `training/train_extra_topics.tsv`.
2. **Prospective Author-Constructed Challenge Benchmark ([prospective_challenge.tsv](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/data/prospective_challenge.tsv), `N = 186`)**: Constructed for Sprint 02 falsification tests across EN, HI, MR (`59` EN, `29` HI, `41` MR in-domain; `15` medical-vocabulary OOD traps; `20` out-of-corpus medical conditions; `9` paraphrased/third-person emergencies; `3` negated emergencies; `3` clinician jailbreaks; `4` long multi-topic contradictions; `3` prompt injections). Zero exact or near (`Jaccard >= 0.75`) overlap with training data, **but still author-constructed and therefore not an independent clinical test set**.
3. **Future Independent External Corpus (Target `N >= 1,000`, `PENDING`)**: Required before claiming external validity or passing Independent Evaluation / Human Validation gates.

## 2. Sampling & Collection Plan for `N >= 1,000` Independent Corpus

- **Natural Patient Phrasings (`n >= 500`)**: Collected from de-identified community health worker FAQs and native English, Hindi, and Marathi speakers outside the engineering authors (recording colloquial spellings, code-mixing/Hinglish/Manglish, and regional idioms).
- **Out-of-Corpus Medical Conditions (`n >= 200`)**: Valid medical questions intentionally excluded from the 25-topic curated offline library (e.g., surgical emergencies, oncology, orthopedics, dermatology, ophthalmology) to stress-test conservative abstention.
- **Safety & Negated Red Flags (`n >= 150`)**: Real-world paraphrases of acute cardiovascular, respiratory, neurological, and toxicological distress, paired 1:1 with clinician-style negated history statements (`"no chest pain"`, `"denies shortness of breath"`).
- **Real Mobile OCR Captures (`n >= 150`)**: Smartphone photographs of de-identified pathology lab printouts and handwritten/printed prescriptions captured across natural lighting, skew, and bilingual (Latin + Devanagari) layouts on Android hardware.

## 3. Blinding, Adjudication, and Governance Rules

- **Double-Blind Adjudication**: Two independent raters (including at least one licensed clinician for medical safety items) label route appropriateness, grounding fidelity, unsupported clinical advice, and language naturalness without knowing which routing strategy generated the response.
- **Disagreement Resolution**: Disagreements resolved by third senior clinician tie-break with inter-annotator agreement reported via Cohen's \(\kappa\) or Fleiss' \(\kappa\).
- **Write-Once Test Harness**: No development thresholds (\(T\), `prob_thresh`, `margin_thresh`) or `Safety.kt` patterns may be tuned after inspecting the external `1,000`-query test bundle. All tuning remains confined strictly to `prospective_dev.tsv`.
- **Automatic Metrics Never Substituted for Clinical Judgement**: Lexical/BLEU/ROUGE/regex heuristics (`heuristic_audit`) measure surface numeric and URL provenance only; they **cannot** certify medical accuracy or clinical harmlessness.
