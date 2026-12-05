"""Train a regularized multinomial logistic regression topic ranker and evaluate the frozen export."""
import csv
import json
import math
import random
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"


def grams(text):
    text = unicodedata.normalize("NFC", text.lower())
    words = "".join(c if unicodedata.category(c)[0] in "LNM" else " " for c in text).split()
    result = set()
    for word in words:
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


def fit_logreg(examples, labels, l2=0.005, epochs=150, lr=0.6):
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


def cross_validate(examples, labels, l2_grid=(0.001, 0.003, 0.01)):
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


def evaluate(model, dataset):
    outcomes = [(lang, label, predict(model, text), text) for lang, label, text in dataset]
    summary = {
        lang: {
            "correct": sum(a == b for l, a, b, _ in outcomes if l == lang),
            "total": sum(l == lang for l, _, _, _ in outcomes),
        }
        for lang in ("en", "hi", "mr")
    }
    errors = [list(x) for x in outcomes if x[1] != x[2]]
    return summary, errors


def main():
    train = rows(ROOT / "training/train.tsv")
    extra_path = ROOT / "training/train_extra_topics.tsv"
    if extra_path.exists():
        train += rows(extra_path)
    antigravity_test = rows(ROOT / "fixtures/antigravity-eval.tsv")
    extended_test = rows(ROOT / "fixtures/extended-eval.tsv")

    train_norm = {q.casefold() for _, _, q in train}
    ag_norm = {q.casefold() for _, _, q in antigravity_test}
    ext_norm = {q.casefold() for _, _, q in extended_test}
    assert train_norm.isdisjoint(ag_norm), "train overlaps antigravity-eval"
    assert train_norm.isdisjoint(ext_norm), "train overlaps extended-eval"
    assert ag_norm.isdisjoint(ext_norm), "antigravity-eval overlaps extended-eval"

    labels = sorted({label for _, label, _ in train})
    best_l2, cv_results = cross_validate(train, labels)
    model = fit_logreg(train, labels, l2=best_l2)

    ranker_path = ASSETS / "ranker.json"
    ranker_path.write_text(
        json.dumps(model, sort_keys=True, ensure_ascii=False, separators=(",", ":")) + "\n",
        encoding="utf-8",
    )
    frozen = json.loads(ranker_path.read_text(encoding="utf-8"))

    ag_summary, ag_errors = evaluate(frozen, antigravity_test)
    ext_summary, ext_errors = evaluate(frozen, extended_test)

    report = {
        "algorithm": "multinomial_logistic_regression_char_trigram",
        "training_rows": len(train),
        "topic_count": len(labels),
        "selected_l2": best_l2,
        "cross_validation_5fold": cv_results,
        "evaluation": ag_summary,
        "errors": ag_errors,
        "extended_evaluation": ext_summary,
        "extended_errors": ext_errors,
    }
    (ROOT / "training/evaluation.json").write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    print(json.dumps({"selected_l2": best_l2, "antigravity": ag_summary, "extended": ext_summary}, ensure_ascii=False))


if __name__ == "__main__":
    main()
