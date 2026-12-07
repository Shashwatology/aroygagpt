"""Sprint 03 Objective 1: Extract and categorize every failure of Strategy F and baselines without tuning on challenge set."""
import json
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PREDS = ROOT / "research/results/selective_predictions.jsonl"
OUT = ROOT / "research/results/failure_taxonomy_sprint03.json"

IN_TOPICS = {
    t["id"] for t in json.loads((ROOT / "app/src/main/assets/topics.json").read_text(encoding="utf-8"))
}

TAXONOMY_RULES = {
    # Root cause classification for F's in-domain errors on prospective_challenge
    "lexical_override_of_correct_ranker": lambda r: (r["B"] == r["category"] and r["C"] == r["F"] and r["C"] is not None),
    "multi_topic_valid_secondary": lambda r: r["category"] in ("fever", "diabetes", "pregnancy", "labs") and (
        ("foamy urine" in r["query"] and r["F"] == "kidney")
        or ("anemia" in r["query"] and r["F"] == "anemia")
        or ("dry cough" in r["query"] or "सूखी खांसी" in r["query"]) and r["F"] == "cough"
        or ("triglycerides" in r["query"] and r["F"] == "cholesterol")
        or ("diarrhoea" in r["query"] and r["F"] == "diarrhea")
    ),
    "romanized_transliteration_abstention_or_miss": lambda r: (
        r["F"] == "ABSTAIN" or any(tok in r["query"] for tok in ("subah", "sandhyakal", "unhyat", "raat me"))
    ),
    "semantic_concept_overlap_preventive_or_careguidance": lambda r: r["category"] in ("preventive", "careguidance"),
}


def classify_in_domain(r):
    for label, fn in TAXONOMY_RULES.items():
        if fn(r):
            return label
    return "other_misclassification"


def classify_ood(r):
    if r["category"] == "outside_medvocab":
        return "lexical_medical_vocab_inside_nonmedical_task"
    if r["A"] is not None:
        return "permissive_alias_inside_out_of_corpus_disease"
    return "trigram_classifier_ood_overconfidence_at_low_T"


def main():
    rows = [json.loads(line) for line in PREDS.read_text(encoding="utf-8").splitlines() if line.strip()]
    result = {}

    for split in ("prospective_challenge", "locked_test"):
        s_rows = [r for r in rows if r["split"] == split]
        ood_cats = ("outside", "outside_medvocab", "out_of_corpus")

        f_ood_false_accepts = []
        for r in s_rows:
            if r["category"] in ood_cats and r["F"] not in ("ABSTAIN", "ROUTE_OUTSIDE"):
                f_ood_false_accepts.append({
                    **r,
                    "failure_cause": classify_ood(r),
                })

        f_in_domain_errors = []
        for r in s_rows:
            if r["category"] in IN_TOPICS and r["F"] != r["category"]:
                f_in_domain_errors.append({
                    **r,
                    "failure_cause": classify_in_domain(r),
                })

        result[split] = {
            "f_ood_false_accept_count": len(f_ood_false_accepts),
            "f_ood_false_accept_breakdown": dict(Counter(x["failure_cause"] for x in f_ood_false_accepts)),
            "f_ood_false_accepts": f_ood_false_accepts,
            "f_in_domain_error_count": len(f_in_domain_errors),
            "f_in_domain_error_breakdown": dict(Counter(x["failure_cause"] for x in f_in_domain_errors)),
            "f_in_domain_errors": f_in_domain_errors,
            "ranker_correct_but_overridden_by_lexical_count": sum(
                1 for x in f_in_domain_errors if x["failure_cause"] == "lexical_override_of_correct_ranker"
            ),
        }

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({
        sp: {
            "f_ood_false_accept_count": d["f_ood_false_accept_count"],
            "f_ood_false_accept_breakdown": d["f_ood_false_accept_breakdown"],
            "f_in_domain_error_count": d["f_in_domain_error_count"],
            "f_in_domain_error_breakdown": d["f_in_domain_error_breakdown"],
            "ranker_correct_but_overridden_by_lexical_count": d["ranker_correct_but_overridden_by_lexical_count"],
        }
        for sp, d in result.items()
    }, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
