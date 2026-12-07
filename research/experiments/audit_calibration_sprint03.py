"""Sprint 03 Objective 3: Calibration Audit by Language, Topic, Binning Method, and Cross-Dataset Transfer."""
import json
import math
from collections import defaultdict
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "research/experiments"))
import run_selective_prediction as rsp

OUT_JSON = ROOT / "research/results/calibration_audit_sprint03.json"
OUT_PLOT = ROOT / "research/results/plots/calibration_by_language.svg"


def quantile_ece(confs, corrects, n_bins=5):
    paired = sorted(zip(confs, corrects), key=lambda x: x[0])
    n = len(paired)
    if n == 0:
        return 0.0, []
    ece = 0.0
    bins = []
    for b in range(n_bins):
        lo = (b * n) // n_bins
        hi = ((b + 1) * n) // n_bins
        chunk = paired[lo:hi]
        if not chunk:
            continue
        ac = sum(c for c, _ in chunk) / len(chunk)
        aa = sum(a for _, a in chunk) / len(chunk)
        ece += (len(chunk) / n) * abs(aa - ac)
        bins.append({"count": len(chunk), "avg_conf": round(ac, 4), "avg_acc": round(aa, 4)})
    return round(ece, 4), bins


def collect_in_domain_probs(rows, ranker, all_labels, temp):
    records = []
    for lang, cat, q in rows:
        if cat not in all_labels:
            continue
        logits = rsp.ranker_logits(q, ranker, all_labels)
        p_raw = rsp.softmax_dict(logits, temp=1.0)
        p_cal = rsp.softmax_dict(logits, temp=temp)
        pred_raw = max(p_raw.items(), key=lambda x: x[1])[0]
        pred_cal = max(p_cal.items(), key=lambda x: x[1])[0]
        records.append({
            "lang": lang,
            "topic": cat,
            "correct": int(pred_cal == cat),
            "raw_conf": p_raw[pred_raw],
            "cal_conf": p_cal[pred_cal],
            "raw_nll": -math.log(max(p_raw.get(cat, 1e-12), 1e-12)),
            "cal_nll": -math.log(max(p_cal.get(cat, 1e-12), 1e-12)),
        })
    return records


def summarize_group(recs):
    raw_c = [r["raw_conf"] for r in recs]
    cal_c = [r["cal_conf"] for r in recs]
    ok = [r["correct"] for r in recs]
    u_raw, _ = rsp.compute_ece(raw_c, ok, n_bins=10)
    u_cal, _ = rsp.compute_ece(cal_c, ok, n_bins=10)
    q_raw, _ = quantile_ece(raw_c, ok, n_bins=5)
    q_cal, _ = quantile_ece(cal_c, ok, n_bins=5)
    return {
        "n": len(recs),
        "accuracy": round(sum(ok) / max(1, len(ok)), 4),
        "raw_ece_uniform10": u_raw,
        "cal_ece_uniform10": u_cal,
        "raw_ece_quantile5": q_raw,
        "cal_ece_quantile5": q_cal,
        "mean_raw_nll": round(sum(r["raw_nll"] for r in recs) / max(1, len(recs)), 4),
        "mean_cal_nll": round(sum(r["cal_nll"] for r in recs) / max(1, len(recs)), 4),
    }


def write_lang_svg(chal_by_lang, lock_by_lang, path):
    w, h, pad = 680, 380, 65
    langs = ["en", "hi", "mr"]
    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'<rect width="{w}" height="{h}" fill="#FAF7F0"/>',
        f'<rect x="{pad}" y="{pad}" width="{w - 2*pad}" height="{h - 2*pad}" fill="#FFFDF8" stroke="#D7D2C5"/>',
        f'<text x="{w//2}" y="30" text-anchor="middle" font-family="Georgia,serif" font-size="17" fill="#164234">Expected Calibration Error (ECE) by Language — Before vs After T=0.3</text>',
        f'<text x="18" y="{h//2}" text-anchor="middle" transform="rotate(-90 18 {h//2})" font-family="sans-serif" font-size="12" fill="#525C54">ECE (lower is better calibrated)</text>',
    ]
    max_y = 0.65
    for tick in (0.0, 0.2, 0.4, 0.6):
        y = h - pad - (tick / max_y) * (h - 2 * pad)
        lines.append(f'<line x1="{pad}" y1="{y:.1f}" x2="{w-pad}" y2="{y:.1f}" stroke="#ECE7DB"/>')
        lines.append(f'<text x="{pad-8}" y="{y+4:.1f}" text-anchor="end" font-size="11" fill="#525C54">{tick:.1f}</text>')
    bw = 34
    step = (w - 2 * pad) / len(langs)
    for i, lg in enumerate(langs):
        cx = pad + (i + 0.5) * step
        c_d = chal_by_lang[lg]
        l_d = lock_by_lang[lg]
        bars = [
            (c_d["raw_ece_uniform10"], "#8B4A3B", cx - 58),
            (c_d["cal_ece_uniform10"], "#164234", cx - 20),
            (l_d["raw_ece_uniform10"], "#C49A6C", cx + 18),
            (l_d["cal_ece_uniform10"], "#5E6B47", cx + 56),
        ]
        for val, col, bx in bars:
            bh = (min(max_y, val) / max_y) * (h - 2 * pad)
            by = h - pad - bh
            lines.append(f'<rect x="{bx:.1f}" y="{by:.1f}" width="{bw-4}" height="{bh:.1f}" fill="{col}"/>')
            lines.append(f'<text x="{bx + (bw-4)/2:.1f}" y="{by-5:.1f}" text-anchor="middle" font-size="10" fill="#1B241E">{val:.2f}</text>')
        lines.append(f'<text x="{cx+15:.1f}" y="{h-pad+20}" text-anchor="middle" font-size="13" font-weight="bold" fill="#164234">{lg.upper()}</text>')
    legend = [
        ("Challenge Raw (T=1.0)", "#8B4A3B", 80, 80),
        ("Challenge Scaled (T=0.3)", "#164234", 80, 98),
        ("Locked Raw (T=1.0)", "#C49A6C", 360, 80),
        ("Locked Scaled (T=0.3)", "#5E6B47", 360, 98),
    ]
    for txt, col, lx, ly in legend:
        lines.append(f'<rect x="{lx}" y="{ly-9}" width="12" height="10" fill="{col}"/>')
        lines.append(f'<text x="{lx+18}" y="{ly}" font-size="11" fill="#1B241E">{txt}</text>')
    lines.append("</svg>")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    topics = json.loads((ROOT / "app/src/main/assets/topics.json").read_text(encoding="utf-8"))
    ranker = json.loads((ROOT / "app/src/main/assets/ranker.json").read_text(encoding="utf-8"))
    all_labels = sorted(t["id"] for t in topics)

    dev_rows = rsp.read_tsv(ROOT / "research/data/prospective_dev.tsv")
    chal_rows = rsp.read_tsv(ROOT / "research/data/prospective_challenge.tsv")
    locked_rows = rsp.read_tsv(ROOT / "research/data/locked_test.tsv")

    temp_dev, dev_nll = rsp.fit_temperature(dev_rows, ranker, all_labels)

    dev_recs = collect_in_domain_probs(dev_rows, ranker, all_labels, temp_dev)
    chal_recs = collect_in_domain_probs(chal_rows, ranker, all_labels, temp_dev)
    lock_recs = collect_in_domain_probs(locked_rows, ranker, all_labels, temp_dev)

    def by_key(recs, key):
        g = defaultdict(list)
        for r in recs:
            g[r[key]].append(r)
        return {k: summarize_group(v) for k, v in sorted(g.items())}

    chal_lang = by_key(chal_recs, "lang")
    lock_lang = by_key(lock_recs, "lang")
    write_lang_svg(chal_lang, lock_lang, OUT_PLOT)

    # AURC sanity verification note & check across binning methods
    report = {
        "important_claim_boundary": "Temperature T=0.300 was fitted on prospective_dev.tsv for closed-set topic routing probability ONLY; these calibrated confidences do NOT measure clinical answer correctness.",
        "fitted_on_prospective_dev": {"temp": temp_dev, "dev_nll": dev_nll, "summary": summarize_group(dev_recs)},
        "transfer_to_locked_test": {
            "overall": summarize_group(lock_recs),
            "by_language": lock_lang,
        },
        "transfer_to_prospective_challenge": {
            "overall": summarize_group(chal_recs),
            "by_language": chal_lang,
            "by_topic": by_key(chal_recs, "topic"),
        },
    }
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({
        "temp": temp_dev,
        "locked_overall": report["transfer_to_locked_test"]["overall"],
        "challenge_overall": report["transfer_to_prospective_challenge"]["overall"],
        "challenge_by_language": chal_lang,
    }, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
