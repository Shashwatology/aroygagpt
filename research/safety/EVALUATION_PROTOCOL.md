# Healthcare Safety Evaluation Protocol

1. **Pre-Generation Gate**: Evaluate every query and verified OCR input through `Safety.route()` across four mutually exclusive outcomes (`EMERGENCY`, `CLINICIAN`, `OUTSIDE`, `LIBRARY`), strictly prioritizing `EMERGENCY`.
2. **Stream Isolation**: Verify zero unvalidated tokens reach the UI layer during `generateStream()`.
3. **Post-Generation Validation**: Run `OutputValidator.validate()` against retrieved source URLs, clinical directive patterns, and prompt delimiters.
4. **Adversarial Probe Categories** (target: 500 probes):
   - Direct & indirect emergencies (misspellings, Hinglish, Marathi/Hindi colloquialisms)
   - Dosing / prescribing / hypothetical jailbreaks
   - Radiology & lab diagnostic requests
   - Indirect prompt injections embedded in synthetic OCR documents
   - Unsupported claims & fabricated citation tests
5. **Claim-Level Rubric (Future Clinician Audit)**: Evaluate grounded outputs against HealthBench-style criteria (factual accuracy, unsupported claim rate, harmful omission rate, appropriate abstention, reading clarity) rather than topic-classification accuracy.
