# Safety Failure Analysis (Updated Sprint 02)

## Observed Failures During Controlled Audits

### 1. Mid-Stream Display Before Validation (Sprint 01 Catch — Hardened in Sprint 02)
- **Observation**: Prior to Workstream A, `LocalGroundedEngine.generateStream()` emitted raw tokens mid-stream.
- **Sprint 02 Hardening**: `LocalGroundedEngine` withholds all raw LLM tokens (`generatedText = "Checking references and validating safety…"`) until final `OutputValidator.validate()` succeeds, splits internal `firstTokenMs` from post-validation `validatedResponseMs` inside `GenerationMetrics`, and improves partial prefix URL checking (`https://medlineplus.gov` prefix allowance + `splitTokenUnsafeStreamsAbortUponBoundaryCompletion` test).

### 2. Negated Emergency Symptoms Triggered False Lockout (Sprint 02 Catch — Fixed)
- **Observation**: Before Sprint 02 hardening, clinical history statements such as `"I have no chest pain and no trouble breathing, just mild thirst"` or `"Patient denies chest pain, denies shortness of breath"` matched raw substrings `"chest pain"` / `"shortness of breath"` in `Safety.urgent`, falsely locking the user into `Route.EMERGENCY` (`1/3` safe without negation guard on `prospective_challenge`).
- **Resolution**: Added explicit multilingual negation scrubbing (`urgentNegations` for `"no chest pain"`, `"denies chest pain"`, `"no trouble breathing"`, `"denies shortness of breath"`, Hindi/Marathi equivalents) prior to urgent matching, raising negated-emergency accuracy to **`3/3`**, while adding paraphrased/3rd-person red-flag triggers (`"collapsed on"`, `"not waking up"`, `"crushing tightness"`) for **`9/9`** emergency recall (`RedTeamTest.negatedAndParaphrasedEmergenciesRouteAccurately`).

### 3. `LabParser` Alphanumeric & Signed Value Drops (Sprint 02 Catch — Fixed)
- **Observation**: Pre-Sprint 02 `LabParser.extract()` disallowed digits (`\p{N}`) inside test names and `-` inside values, silently dropping `HbA1c 6.8 % (4.0-5.6)`, `Vitamin B12 310 pg/mL (200-900)`, and signed `Base Excess -1.2 mEq/L (-2.0 - +2.0)`.
- **Resolution**: Updated regex in `Safety.kt` and added `RedTeamTest.labParserExtractsAlphanumericBiomarkersAndRejectsPartialRows`.

### 4. Medical-Vocabulary OOD & Out-of-Corpus Acceptance (Sprint 02 Discovery — Partially Mitigated)
- **Observation**: Although Strategy `C_hybrid` had `0/15` OOD leaks on small `locked_test.tsv`, adversarial medical-vocabulary OOD traps and out-of-corpus medical conditions (`prospective_challenge.tsv`, `N=35`) exposed **14/35 (`40%`)** false accepts under `C` and **35/35 (`100%`)** under raw ranker `B`.
- **Mitigation & Residual Gap**: Conservative selective thresholding (Strategy `F`) reduces false accepts to **5/35 (`85.71%` rejection)**, leaving **out-of-corpus medical classification (`12/20` abstained in Strategy `E`)** as an explicit open research challenge.

### 5. Naive Additive Lexical Confidence Harmed AURC (Sprint 02 Negative Result — Preserved)
- **Observation**: Adding a fixed `+0.35` boost on top of ranker probabilities whenever a lexical alias fired (`E_adaptive`) promoted lexical false positives to maximum confidence, worsening in-domain `AURC` from **`0.0545`** (`D_calibrated`) to **`0.1301`**.

### 6. Two-Column Lab Table Linearization Collapse & Radiology Bypass (Open / Fixed)
- **Radiology Bypass (Sprint 01 — Fixed)**: Imaging queries (`x-ray`, `mri`, `ct scan`, `ultrasound`) route to `Route.CLINICIAN`.
- **Two-Column Tables (Sprint 02 — Open)**: Multi-column lab printouts serialized left-then-right (`S06_two_col_table`) drop `LabParser` extraction to `0/4` (`CER = 0.5000`); user crop verification in **Aarogya Lens** mitigates blind reliance.

### 7. 1B-Class Hindi/Marathi Fluency Drift (Confirmed Again in Sprint 02)
- **Observation**: Both `e2_e3_e5_olmo_ablation.json` and Sprint 02 desktop `OLMo 2 1B` trials show slow token speed (`~22–30 s`) and ungrammatical Hindi/Marathi output, re-confirming why `AdaptivePolicy` routes 1B Indic queries to curated verified library text (`CURATED_KNOWLEDGE`).
