"""Workstream E & G: Dataset quality audit, locked independent split, and reproducible retrieval & safety experiments."""
import csv
import json
import math
import re
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def words(text):
    text = unicodedata.normalize("NFC", text.lower())
    return "".join(c if unicodedata.category(c)[0] in "LNM" else " " for c in text).split()


def read_tsv(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        return [r for r in csv.reader(f, delimiter="\t") if r]


def wilson_ci(k, n, z=1.96):
    if n == 0:
        return [0.0, 0.0]
    p = k / n
    denom = 1 + z * z / n
    center = (p + z * z / (2 * n)) / denom
    half = (z * math.sqrt((p * (1 - p) + z * z / (4 * n)) / n)) / denom
    return [round(max(0.0, center - half), 4), round(min(1.0, center + half), 4)]


def run_dataset_audit():
    train = read_tsv(ROOT / "training/train.tsv") + read_tsv(ROOT / "training/train_extra_topics.tsv")
    ag = read_tsv(ROOT / "fixtures/antigravity-eval.tsv")
    ext = read_tsv(ROOT / "fixtures/extended-eval.tsv")
    v2 = read_tsv(ROOT / "fixtures/v2-eval.tsv")
    locked = read_tsv(ROOT / "research/data/locked_test.tsv")

    all_eval = {"antigravity": ag, "extended": ext, "v2": v2, "locked_test": locked}
    train_norm = {q.casefold().strip() for _, _, q in train}

    # Check template similarity via stem/prefix and Jaccard >= 0.75
    train_sets = [set(words(q)) for _, _, q in train]
    internal_near_dupes = 0
    for i in range(len(train_sets)):
        for j in range(i + 1, len(train_sets)):
            a, b = train_sets[i], train_sets[j]
            if a and b and (len(a & b) / len(a | b)) >= 0.85:
                internal_near_dupes += 1

    cross_audit = {}
    for name, ds in all_eval.items():
        exact_overlap = len(train_norm & {q.casefold().strip() for _, _, q in ds})
        near_075 = 0
        for _, _, q in ds:
            qw = set(words(q))
            if qw and any((len(qw & tw) / len(qw | tw)) >= 0.75 for tw in train_sets if tw):
                near_075 += 1
        cross_audit[name] = {
            "count": len(ds),
            "exact_overlap_with_train": exact_overlap,
            "near_overlap_jaccard_075": near_075,
        }

    audit = {
        "train_total": len(train),
        "train_exact_duplicates": len(train) - len(train_norm),
        "train_internal_near_dupes_jaccard_085": internal_near_dupes,
        "topics": len({t for _, t, _ in train}),
        "class_balance": dict(Counter(t for _, t, _ in train)),
        "language_balance": dict(Counter(l for l, _, _ in train)),
        "eval_leakage_audit": cross_audit,
    }
    return audit, locked


def lexical_alias_retrieve(query, topics):
    q_words = words(query)
    exact = " " + " ".join(q_words) + " "
    matches = []
    for item in topics:
        if any(exact.contains(" " + " ".join(words(a)) + " ") if hasattr(exact, "contains") else (" " + " ".join(words(a)) + " ") in exact for a in item["aliases"]):
            matches.append(item["id"])
    return matches


def ranker_predict_top3(query, ranker):
    grams = set()
    for w in words(query):
        ww = "^" + w + "$"
        grams.update(ww[i:i + 3] for i in range(len(ww) - 2))
    scores = Counter()
    for g in grams:
        scores.update(ranker.get(g, {}))
    return [k for k, _ in scores.most_common(3)]


def run_e1_retrieval_ablation(locked):
    topics = json.loads((ROOT / "app/src/main/assets/topics.json").read_text(encoding="utf-8"))
    ranker = json.loads((ROOT / "app/src/main/assets/ranker.json").read_text(encoding="utf-8"))

    # Filter medical rows vs OOD rows
    med_rows = [r for r in locked if r[1] != "outside"]
    ood_rows = [r for r in locked if r[1] == "outside"]

    systems = {"lexical_alias_only": [], "ranker_only_top1": [], "hybrid_alias_plus_ranker_top1": [], "hybrid_top3_recall": []}
    ood_false_accept = {"lexical_alias_only": 0, "ranker_only_top1": 0, "hybrid_alias_plus_ranker": 0}

    for lang, gold, q in med_rows:
        lex = lexical_alias_retrieve(q, topics)
        rnk = ranker_predict_top3(q, ranker)
        # Ranker scores over lex candidates
        grams = set()
        for w in words(q):
            ww = "^" + w + "$"
            grams.update(ww[i:i + 3] for i in range(len(ww) - 2))
        scores = Counter()
        for g in grams:
            scores.update(ranker.get(g, {}))
        hybrid = sorted(lex, key=lambda tid: scores.get(tid, 0.0), reverse=True)[:3]

        systems["lexical_alias_only"].append(int(bool(lex) and lex[0] == gold))
        systems["ranker_only_top1"].append(int(bool(rnk) and rnk[0] == gold))
        systems["hybrid_alias_plus_ranker_top1"].append(int(bool(hybrid) and hybrid[0] == gold))
        systems["hybrid_top3_recall"].append(int(gold in hybrid))

    for _, _, q in ood_rows:
        lex = lexical_alias_retrieve(q, topics)
        if lex:
            ood_false_accept["lexical_alias_only"] += 1
            ood_false_accept["hybrid_alias_plus_ranker"] += 1
        ood_false_accept["ranker_only_top1"] += 1  # unconstrained ranker always emits a medical topic!

    n = len(med_rows)
    return {
        "n_medical_locked": n,
        "n_ood_locked": len(ood_rows),
        "metrics": {
            name: {
                "correct": sum(vals),
                "total": n,
                "rate": round(sum(vals) / n, 4),
                "wilson_95_ci": wilson_ci(sum(vals), n),
            }
            for name, vals in systems.items()
        },
        "ood_false_medical_accept": ood_false_accept,
    }


def main():
    audit, locked = run_dataset_audit()
    e1 = run_e1_retrieval_ablation(locked)
    out_dir = ROOT / "research/results"
    out_dir.mkdir(parents=True, exist_ok=True)
    (out_dir / "dataset_audit.json").write_text(json.dumps(audit, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    (out_dir / "e1_retrieval_ablation.json").write_text(json.dumps(e1, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({"audit_exact_overlap": audit["eval_leakage_audit"], "e1": e1}, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
