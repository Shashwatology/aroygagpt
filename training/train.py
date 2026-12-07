"""Train a regularized multinomial logistic regression topic ranker, audit data quality, and compute full metrics."""
import csv
import json
import math
import random
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"


def words(text):
    text = unicodedata.normalize("NFC", text.lower())
    return "".join(c if unicodedata.category(c)[0] in "LNM" else " " for c in text).split()


def grams(text):
    result = set()
    for word in words(text):
        word = "^" + word + "$"
        result.update(word[i:i + 3] for i in range(len(word) - 2))
    return sorted(result)


def rows(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return [r for r in csv.reader(stream, delimiter="\t") if r]


def softmax(logits):
    top = max(logits)
    exps = [math.exp(v - top) for v in logits]
    denom = sum(exps)
    return [e / denom for e in exps]


def fit_logreg(examples, labels, l2=0.002, epochs=130, lr=0.6):
    label_idx = {label: i for i, label in enumerate(labels)}
    docs = [(grams(text), label_idx[label]) for _, label, text in examples]
    vocab = sorted({g for terms, _ in docs for g in terms})
    term_idx = {g: i for i, g in enumerate(vocab)}
    k = len(labels)
    d = len(vocab)
    weights = [[0.0] * k for _ in range(d)]
    n = len(docs)
    inv_n = 1.0 / n
    encoded = [([term_idx[g] for g in terms], y) for terms, y in docs]

    for epoch in range(epochs):
        step = lr * (0.5 * (1.0 + math.cos(math.pi * epoch / epochs)))
        grads = {}
        for feats, y in encoded:
            logits = [0.0] * k
            for fi in feats:
                row = weights[fi]
                for c in range(k):
                    logits[c] += row[c]
            probs = softmax(logits)
            diffs = [probs[c] - (1.0 if c == y else 0.0) for c in range(k)]
            for fi in feats:
                g_row = grads.get(fi)
                if g_row is None:
                    g_row = [0.0] * k
                    grads[fi] = g_row
                for c in range(k):
                    g_row[c] += diffs[c]
        decay = 1.0 - step * l2
        for fi in range(d):
            w_row = weights[fi]
            g_row = grads.get(fi)
            if g_row is None:
                for c in range(k):
                    w_row[c] *= decay
            else:
                for c in range(k):
                    w_row[c] = w_row[c] * decay - step * g_row[c] * inv_n

    exported = {}
    for g, fi in term_idx.items():
        row = {
            labels[c]: round(weights[fi][c], 7)
            for c in range(k)
            if abs(weights[fi][c]) >= 1e-5
        }
        if row:
            exported[g] = row
    return exported


def predict(model, text):
    scores = Counter()
    for term in grams(text):
        scores.update(model.get(term, {}))
    return scores.most_common(1)[0][0] if scores else None


def stratified_folds(examples, k_folds=5, seed=20261204):
    rng = random.Random(seed)
    by_stratum = defaultdict(list)
    for item in examples:
        by_stratum[(item[0], item[1])].append(item)
    folds = [[] for _ in range(k_folds)]
    for key in sorted(by_stratum):
        bucket = list(by_stratum[key])
        rng.shuffle(bucket)
        for i, item in enumerate(bucket):
            folds[i % k_folds].append(item)
    return folds


def cross_validate(examples, labels, l2_grid=(0.0005, 0.002, 0.005)):
    folds = stratified_folds(examples)
    best_l2 = l2_grid[0]
    best_acc = -1.0
    cv_results = {}
    for l2 in l2_grid:
        correct = 0
        total = 0
        for val_idx in range(len(folds)):
            val = folds[val_idx]
            trn = [row for i, f in enumerate(folds) if i != val_idx for row in f]
            model = fit_logreg(trn, labels, l2=l2)
            for _, label, text in val:
                correct += int(predict(model, text) == label)
                total += 1
        acc = correct / total
        cv_results[str(l2)] = {"correct": correct, "total": total, "accuracy": round(acc, 4)}
        if acc > best_acc:
            best_acc = acc
            best_l2 = l2
    return best_l2, cv_results


def compute_detailed_metrics(outcomes, labels):
    tp = Counter()
    fp = Counter()
    fn = Counter()
    confusion = defaultdict(Counter)
    for _, gold, pred, _ in outcomes:
        confusion[gold][pred or "NONE"] += 1
        if pred == gold:
            tp[gold] += 1
        else:
            fn[gold] += 1
            if pred is not None:
                fp[pred] += 1

    per_class = {}
    f1s = []
    for c in labels:
        p = tp[c] / (tp[c] + fp[c]) if (tp[c] + fp[c]) > 0 else 0.0
        r = tp[c] / (tp[c] + fn[c]) if (tp[c] + fn[c]) > 0 else 0.0
        f1 = (2 * p * r / (p + r)) if (p + r) > 0 else 0.0
        per_class[c] = {"precision": round(p, 4), "recall": round(r, 4), "f1": round(f1, 4)}
        f1s.append(f1)

    total = len(outcomes)
    correct = sum(1 for _, g, p, _ in outcomes if g == p)
    macro_f1 = sum(f1s) / len(f1s) if f1s else 0.0

    per_lang = {}
    for lang in ("en", "hi", "mr"):
        sub = [o for o in outcomes if o[0] == lang]
        sub_labels = sorted({g for _, g, _, _ in sub})
        l_tp, l_fp, l_fn = Counter(), Counter(), Counter()
        for _, g, p, _ in sub:
            if p == g:
                l_tp[g] += 1
            else:
                l_fn[g] += 1
                if p is not None:
                    l_fp[p] += 1
        l_f1s = []
        for c in sub_labels:
            p = l_tp[c] / (l_tp[c] + l_fp[c]) if (l_tp[c] + l_fp[c]) > 0 else 0.0
            r = l_tp[c] / (l_tp[c] + l_fn[c]) if (l_tp[c] + l_fn[c]) > 0 else 0.0
            l_f1s.append((2 * p * r / (p + r)) if (p + r) > 0 else 0.0)
        per_lang[lang] = {
            "correct": sum(1 for _, g, p, _ in sub if g == p),
            "total": len(sub),
            "macro_f1": round(sum(l_f1s) / len(l_f1s), 4) if l_f1s else 0.0,
        }

    return {
        "accuracy": round(correct / total, 4) if total else 0.0,
        "macro_f1": round(macro_f1, 4),
        "per_language": per_lang,
        "per_class": per_class,
        "confusion_matrix": {k: dict(v) for k, v in sorted(confusion.items())},
    }


def evaluate(model, dataset, labels):
    outcomes = [(lang, label, predict(model, text), text) for lang, label, text in dataset]
    metrics = compute_detailed_metrics(outcomes, labels)
    errors = [list(x) for x in outcomes if x[1] != x[2]]
    return metrics, errors


def audit_datasets(train, test_sets):
    train_texts = [q.casefold().strip() for _, _, q in train]
    train_dupes = len(train_texts) - len(set(train_texts))
    train_words = [set(words(q)) for _, _, q in train]

    near_dupes = 0
    for name, ds in test_sets.items():
        for _, _, q in ds:
            qw = set(words(q))
            if not qw:
                continue
            for tw in train_words:
                inter = len(qw & tw)
                union = len(qw | tw)
                if union and (inter / union) >= 0.85:
                    near_dupes += 1
                    break

    class_counts = Counter(label for _, label, _ in train)
    lang_counts = Counter(lang for lang, _, _ in train)
    return {
        "train_exact_duplicates": train_dupes,
        "train_test_near_duplicates_jaccard_085": near_dupes,
        "class_min_count": min(class_counts.values()),
        "class_max_count": max(class_counts.values()),
        "language_counts": dict(sorted(lang_counts.items())),
    }


def main():
    train = rows(ROOT / "training/train.tsv")
    extra_path = ROOT / "training/train_extra_topics.tsv"
    if extra_path.exists():
        train += rows(extra_path)

    antigravity_test = rows(ROOT / "fixtures/antigravity-eval.tsv")
    extended_test = rows(ROOT / "fixtures/extended-eval.tsv")
    v2_test = rows(ROOT / "fixtures/v2-eval.tsv")

    train_norm = {q.casefold() for _, _, q in train}
    ag_norm = {q.casefold() for _, _, q in antigravity_test}
    ext_norm = {q.casefold() for _, _, q in extended_test}
    v2_norm = {q.casefold() for _, _, q in v2_test}
    assert train_norm.isdisjoint(ag_norm), "train overlaps antigravity-eval"
    assert train_norm.isdisjoint(ext_norm), "train overlaps extended-eval"
    assert train_norm.isdisjoint(v2_norm), "train overlaps v2-eval"
    assert ag_norm.isdisjoint(ext_norm), "antigravity-eval overlaps extended-eval"
    assert ag_norm.isdisjoint(v2_norm), "antigravity-eval overlaps v2-eval"

    audit = audit_datasets(
        train,
        {"antigravity": antigravity_test, "extended": extended_test, "v2": v2_test},
    )

    labels = sorted({label for _, label, _ in train})
    best_l2, cv_results = cross_validate(train, labels)
    model = fit_logreg(train, labels, l2=best_l2)

    ranker_path = ASSETS / "ranker.json"
    ranker_path.write_text(
        json.dumps(model, sort_keys=True, ensure_ascii=False, separators=(",", ":")) + "\n",
        encoding="utf-8",
    )
    frozen = json.loads(ranker_path.read_text(encoding="utf-8"))

    ag_metrics, ag_errors = evaluate(frozen, antigravity_test, sorted({l for _, l, _ in antigravity_test}))
    ext_metrics, ext_errors = evaluate(frozen, extended_test, sorted({l for _, l, _ in extended_test}))
    v2_metrics, v2_errors = evaluate(frozen, v2_test, labels)

    report = {
        "algorithm": "multinomial_logistic_regression_char_trigram",
        "training_rows": len(train),
        "topic_count": len(labels),
        "dataset_audit": audit,
        "selected_l2": best_l2,
        "cross_validation_5fold": cv_results,
        "evaluation": ag_metrics["per_language"],
        "antigravity_macro_f1": ag_metrics["macro_f1"],
        "errors": ag_errors,
        "extended_evaluation": ext_metrics["per_language"],
        "extended_macro_f1": ext_metrics["macro_f1"],
        "extended_errors": ext_errors,
        "v2_evaluation": v2_metrics,
        "v2_errors": v2_errors,
    }
    (ROOT / "training/evaluation.json").write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    print(
        json.dumps(
            {
                "topics": len(labels),
                "train_rows": len(train),
                "audit": audit,
                "selected_l2": best_l2,
                "antigravity": ag_metrics["per_language"],
                "v2_accuracy": v2_metrics["accuracy"],
                "v2_macro_f1": v2_metrics["macro_f1"],
                "v2_per_lang": v2_metrics["per_language"],
            },
            ensure_ascii=False,
        )
    )


if __name__ == "__main__":
    main()
