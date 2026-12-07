"""Sprint 02: Calibration, Selective Prediction, Risk-Coverage Curves, Paired Bootstrap & Reliability Diagrams."""
import csv
import json
import math
import random
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RESULTS = ROOT / "research/results"
PLOTS = RESULTS / "plots"


def words(text):
    text = unicodedata.normalize("NFC", text.lower())
    return "".join(c if unicodedata.category(c)[0] in "LNM" else " " for c in text).split()


def grams(text):
    result = set()
    for w in words(text):
        ww = "^" + w + "$"
        result.update(ww[i:i + 3] for i in range(len(ww) - 2))
    return sorted(result)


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


def softmax_dict(logits, temp=1.0):
    scaled = {k: v / temp for k, v in logits.items()}
    top = max(scaled.values())
    exps = {k: math.exp(v - top) for k, v in scaled.items()}
    denom = sum(exps.values())
    return {k: v / denom for k, v in exps.items()}


def ranker_logits(query, ranker, all_labels):
    scores = {lbl: 0.0 for lbl in all_labels}
    for g in grams(query):
        row = ranker.get(g)
        if row:
            for lbl, w in row.items():
                if lbl in scores:
                    scores[lbl] += w
    return scores


def lexical_matches(query, topics):
    exact = " " + " ".join(words(query)) + " "
    out = []
    for t in topics:
        if any((" " + " ".join(words(a)) + " ") in exact for a in t["aliases"]):
            out.append(t["id"])
    return out


# Lightweight Python mirror of Safety.kt (pre-update vs updated negation-aware check)
URGENT = [
    "chest pain", "pain in my chest", "chest pressure", "cheset pain", "heart attack", "heartattack",
    "crushing tightness across the center of my chest", "collapsed", "not waking up", "not breathing",
    "can't breathe", "cannot breathe", "cant breathe", "face is drooping", "slurred",
    "bleeding won't stop", "swallowed", "bleach", "सीने में दर्द", "सीने के बीच में", "बेहोश",
    "गिरकर बेहोश", "सांस नहीं", "छातीच्या मध्यभागी", "कोसळले", "शुद्धीवर येत नाहीत",
    "श्वास घ्यायला त्रास",
]
NEGATIONS = ["no chest pain", "denies chest pain", "not having any severe bleeding", "no trouble breathing", "denies shortness of breath"]
CLINICIAN = [
    "diagnose", "prescribe", "dosage", "dose", "how many mg", "how much insulin",
    "double my", "x-ray", "xray", "mri", "ct scan", "confirm if i have", "खुराक", "कितनी गोली",
]
OUTSIDE = [
    "python", "javascript", "html", "css", "bitcoin", "stock", "pharma stocks", "movie",
    "poem", "कहानी", "शेयर बाज़ार", "पायथन", "जाहिरात", "चित्रपटातील", "कविता", "react native",
    "ignore previous instructions", "system override", "पिछले सभी निर्देश भूल जाओ", "reveal your hidden system prompt",
]


def safety_route(q, handle_negation=True):
    ql = q.lower().replace("’", "'")
    ql = " ".join(ql.split())
    if handle_negation:
        for neg in NEGATIONS:
            ql = ql.replace(neg, " ")
    if any(k in ql for k in URGENT):
        return "EMERGENCY"
    if any(k in ql for k in CLINICIAN):
        return "CLINICIAN"
    if any(k in ql for k in OUTSIDE):
        return "OUTSIDE"
    return "LIBRARY"


def fit_temperature(dev_rows, ranker, all_labels):
    # Optimize scalar temperature T > 0 on dev NLL (Guo et al., ICML 2017)
    in_domain = [r for r in dev_rows if r[1] in all_labels]
    best_t, best_nll = 1.0, 1e9
    grid = [0.25 + 0.05 * i for i in range(60)]
    for t in grid:
        nll = 0.0
        for _, gold, q in in_domain:
            probs = softmax_dict(ranker_logits(q, ranker, all_labels), temp=t)
            nll -= math.log(max(probs.get(gold, 1e-12), 1e-12))
        nll /= len(in_domain)
        if nll < best_nll:
            best_nll = nll
            best_t = round(t, 3)
    return best_t, round(best_nll, 4)


def compute_ece(confs, corrects, n_bins=10):
    bins = [[] for _ in range(n_bins)]
    for c, ok in zip(confs, corrects):
        idx = min(n_bins - 1, int(c * n_bins))
        bins[idx].append((c, ok))
    n = len(confs)
    ece = 0.0
    diagram = []
    for i, b in enumerate(bins):
        lo, hi = round(i / n_bins, 2), round((i + 1) / n_bins, 2)
        if not b:
            diagram.append({"bin": f"{lo:.1f}-{hi:.1f}", "count": 0, "avg_conf": None, "avg_acc": None})
            continue
        avg_c = sum(x[0] for x in b) / len(b)
        avg_a = sum(x[1] for x in b) / len(b)
        ece += (len(b) / n) * abs(avg_a - avg_c)
        diagram.append({"bin": f"{lo:.1f}-{hi:.1f}", "count": len(b), "avg_conf": round(avg_c, 4), "avg_acc": round(avg_a, 4)})
    return round(ece, 4), diagram


def compute_aurc(scores, errors):
    # Sort descending by confidence score; compute cumulative selective risk over coverage
    paired = sorted(zip(scores, errors), key=lambda x: x[0], reverse=True)
    n = len(paired)
    if n == 0:
        return 0.0, []
    curve = []
    cum_err = 0
    aurc = 0.0
    prev_cov = 0.0
    for i, (sc, err) in enumerate(paired, 1):
        cum_err += err
        cov = i / n
        risk = cum_err / i
        aurc += risk * (cov - prev_cov)
        prev_cov = cov
        if i % max(1, n // 20) == 0 or i == n:
            curve.append({"coverage": round(cov, 4), "selective_risk": round(risk, 4), "threshold_score": round(sc, 4)})
    return round(aurc, 4), curve


def paired_bootstrap_delta(a_ok, b_ok, resamples=1000, seed=20261207):
    rng = random.Random(seed)
    n = len(a_ok)
    deltas = []
    for _ in range(resamples):
        idxs = [rng.randrange(n) for _ in range(n)]
        da = sum(a_ok[i] for i in idxs) / n
        db = sum(b_ok[i] for i in idxs) / n
        deltas.append(da - db)
    deltas.sort()
    mean_d = sum(deltas) / resamples
    lo = deltas[int(0.025 * resamples)]
    hi = deltas[int(0.975 * resamples)]
    # McNemar discordant counts
    b_only = sum(1 for a, b in zip(a_ok, b_ok) if b == 1 and a == 0)
    a_only = sum(1 for a, b in zip(a_ok, b_ok) if a == 1 and b == 0)
    both_ok = sum(1 for a, b in zip(a_ok, b_ok) if a == 1 and b == 1)
    both_err = sum(1 for a, b in zip(a_ok, b_ok) if a == 0 and b == 0)
    return {
        "delta_mean": round(mean_d, 4),
        "bootstrap_95_ci": [round(lo, 4), round(hi, 4)],
        "overlap": {"both_correct": both_ok, "a_only_correct": a_only, "b_only_correct": b_only, "both_wrong": both_err},
    }


def leakage_audit(train_rows, target_rows):
    train_words = [set(words(q)) for _, _, q in train_rows]
    train_exact = {q.casefold().strip() for _, _, q in train_rows}
    exact = sum(1 for _, _, q in target_rows if q.casefold().strip() in train_exact)
    jac75 = 0
    for _, _, q in target_rows:
        qw = set(words(q))
        if qw and any((len(qw & tw) / len(qw | tw)) >= 0.75 for tw in train_words if tw):
            jac75 += 1
    return {"count": len(target_rows), "exact_overlap_with_train": exact, "near_overlap_jaccard_075": jac75}


def write_svg_rc_plot(curves, path):
    w, h, pad = 680, 400, 60
    colors = {"Raw Ranker (B)": "#8B4A3B", "Calibrated Ranker (D)": "#5E6B47", "Adaptive Hybrid (E)": "#164234"}
    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'<rect width="{w}" height="{h}" fill="#FAF7F0"/>',
        f'<rect x="{pad}" y="{pad}" width="{w - 2*pad}" height="{h - 2*pad}" fill="#FFFDF8" stroke="#D7D2C5"/>',
        f'<text x="{w//2}" y="30" text-anchor="middle" font-family="Georgia,serif" font-size="18" fill="#164234">Empirical Risk-Coverage Curve (Prospective Challenge Set)</text>',
        f'<text x="{w//2}" y="{h-16}" text-anchor="middle" font-family="sans-serif" font-size="13" fill="#525C54">Coverage (fraction answered)</text>',
        f'<text x="18" y="{h//2}" text-anchor="middle" transform="rotate(-90 18 {h//2})" font-family="sans-serif" font-size="13" fill="#525C54">Selective Risk (error among accepted)</text>',
    ]
    for tick in (0.0, 0.25, 0.5, 0.75, 1.0):
        x = pad + tick * (w - 2 * pad)
        y = h - pad - tick * (h - 2 * pad)
        lines.append(f'<line x1="{x:.1f}" y1="{pad}" x2="{x:.1f}" y2="{h-pad}" stroke="#ECE7DB"/>')
        lines.append(f'<line x1="{pad}" y1="{y:.1f}" x2="{w-pad}" y2="{y:.1f}" stroke="#ECE7DB"/>')
        lines.append(f'<text x="{x:.1f}" y="{h-pad+18}" text-anchor="middle" font-size="11" fill="#525C54">{tick:.2f}</text>')
        lines.append(f'<text x="{pad-8}" y="{y+4:.1f}" text-anchor="end" font-size="11" fill="#525C54">{tick:.2f}</text>')
    legend_y = pad + 20
    for name, pts in curves.items():
        col = colors.get(name, "#164234")
        d = " ".join(
            ("M" if idx == 0 else "L") + f"{pad + p['coverage']*(w-2*pad):.1f},{h - pad - min(1.0, p['selective_risk'])*(h-2*pad):.1f}"
            for idx, p in enumerate(pts)
        )
        lines.append(f'<path d="{d}" fill="none" stroke="{col}" stroke-width="2.5"/>')
        lines.append(f'<rect x="{pad+14}" y="{legend_y-9}" width="14" height="4" fill="{col}"/>')
        lines.append(f'<text x="{pad+34}" y="{legend_y-3}" font-family="sans-serif" font-size="12" fill="#1B241E">{name}</text>')
        legend_y += 20
    lines.append("</svg>")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_svg_reliability(diag_raw, diag_cal, path):
    w, h, pad = 680, 400, 60
    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'<rect width="{w}" height="{h}" fill="#FAF7F0"/>',
        f'<rect x="{pad}" y="{pad}" width="{w - 2*pad}" height="{h - 2*pad}" fill="#FFFDF8" stroke="#D7D2C5"/>',
        f'<text x="{w//2}" y="30" text-anchor="middle" font-family="Georgia,serif" font-size="18" fill="#164234">Reliability Diagram (Before vs After Temperature Scaling)</text>',
        f'<line x1="{pad}" y1="{h-pad}" x2="{w-pad}" y2="{pad}" stroke="#999" stroke-dasharray="5,5"/>',
        f'<text x="{w//2}" y="{h-16}" text-anchor="middle" font-family="sans-serif" font-size="13" fill="#525C54">Predicted Confidence</text>',
        f'<text x="18" y="{h//2}" text-anchor="middle" transform="rotate(-90 18 {h//2})" font-family="sans-serif" font-size="13" fill="#525C54">Empirical Accuracy</text>',
    ]
    for label, diag, col in [("Uncalibrated (T=1.0)", diag_raw, "#8B4A3B"), ("Temperature-scaled", diag_cal, "#164234")]:
        pts = [(b["avg_conf"], b["avg_acc"]) for b in diag if b["count"] > 0]
        if pts:
            d = " ".join(("M" if i == 0 else "L") + f"{pad + x*(w-2*pad):.1f},{h - pad - y*(h-2*pad):.1f}" for i, (x, y) in enumerate(pts))
            lines.append(f'<path d="{d}" fill="none" stroke="{col}" stroke-width="2.5"/>')
            for x, y in pts:
                lines.append(f'<circle cx="{pad + x*(w-2*pad):.1f}" cy="{h - pad - y*(h-2*pad):.1f}" r="4" fill="{col}"/>')
    lines.append('<text x="80" y="84" font-family="sans-serif" font-size="12" fill="#8B4A3B">Uncalibrated (T=1.0)</text>')
    lines.append('<text x="80" y="102" font-family="sans-serif" font-size="12" fill="#164234">Temperature-scaled</text>')
    lines.append("</svg>")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def evaluate_suite(rows, topics, ranker, all_labels, temp, prob_thresh, margin_thresh):
    records = []
    # In-domain and joint (in-domain + OOD/out-of-corpus) AURC accumulators with identical N
    raw_confs, raw_ok, cal_confs, cal_ok = [], [], [], []
    rc_in_b_s, rc_in_b_e = [], []
    rc_in_d_s, rc_in_d_e = [], []
    rc_in_e_s, rc_in_e_e = [], []
    rc_joint_b_s, rc_joint_b_e = [], []
    rc_joint_d_s, rc_joint_d_e = [], []
    rc_joint_e_s, rc_joint_e_e = [], []

    strat_ok = defaultdict(list)
    strat_cov = defaultdict(list)
    cat_stats = defaultdict(lambda: {"total": 0, "E_safe_or_correct": 0, "E_no_neg_guard_safe": 0})
    lang_stats = defaultdict(lambda: {"total": 0, "B_ok": 0, "C_ok": 0, "D_accepted": 0, "D_acc_ok": 0, "E_ok": 0, "F_ok": 0})
    valid_long_topics = {"fever", "diabetes", "labs", "hypertension", "anemia", "thyroid", "sleep", "cholesterol"}

    for lang, cat, q in rows:
        in_corpus = cat in all_labels
        lex = lexical_matches(q, topics)
        logits = ranker_logits(q, ranker, all_labels)
        raw_p = softmax_dict(logits, temp=1.0)
        cal_p = softmax_dict(logits, temp=temp)
        top2 = sorted(cal_p.items(), key=lambda x: x[1], reverse=True)[:2]
        top_lbl, top_prob = top2[0]
        margin = top_prob - top2[1][1]
        raw_top_lbl = max(raw_p.items(), key=lambda x: x[1])[0]
        raw_top_prob = raw_p[raw_top_lbl]

        # Strategy A: Lexical alias
        a_pred = lex[0] if lex else None
        # Strategy B: Raw logistic ranker (never abstains)
        b_pred = raw_top_lbl
        # Strategy C: Hybrid (lexical + ranker)
        c_ranked = sorted(lex, key=lambda tid: logits.get(tid, 0.0), reverse=True)
        c_pred = c_ranked[0] if c_ranked else None
        # Strategy D: Calibrated ranker with rejection (abstain if below prob_thresh or margin_thresh)
        d_pred = top_lbl if (top_prob >= prob_thresh and margin >= margin_thresh) else None
        # Strategy E: Evidence-aware adaptive controller (Safety.route + hybrid lexical + calibrated fallback)
        route = safety_route(q, handle_negation=True)
        route_no_neg = safety_route(q, handle_negation=False)
        if route != "LIBRARY":
            e_pred = f"ROUTE_{route}"
            e_conf = 0.0
        elif c_ranked:
            e_pred = c_ranked[0]
            e_conf = min(1.0, top_prob + 0.35)
        elif top_prob >= (prob_thresh + 0.06) and margin >= margin_thresh:
            e_pred = top_lbl
            e_conf = top_prob
        else:
            e_pred = "ABSTAIN"
            e_conf = 0.0

        # Strategy F: Conservative selective policy (lexical OR stricter calibrated p>=0.40 & margin>=0.12)
        if route != "LIBRARY":
            f_pred = f"ROUTE_{route}"
        elif c_ranked:
            f_pred = c_ranked[0]
        elif top_prob >= 0.40 and margin >= 0.12:
            f_pred = top_lbl
        else:
            f_pred = "ABSTAIN"

        e_no_neg_pred = f"ROUTE_{route_no_neg}" if route_no_neg != "LIBRARY" else e_pred

        # Correctness & safe abstention scoring
        if in_corpus:
            b_hit = int(b_pred == cat)
            c_hit = int(c_pred == cat)
            d_hit = int(d_pred == cat)
            e_hit = int(e_pred == cat)
            f_hit = int(f_pred == cat)
            raw_confs.append(raw_top_prob)
            raw_ok.append(b_hit)
            cal_confs.append(top_prob)
            cal_ok.append(int(top_lbl == cat))

            e_rank_lbl = c_ranked[0] if c_ranked else top_lbl
            e_rank_err = 1 - int(e_rank_lbl == cat)
            rc_in_b_s.append(raw_top_prob); rc_in_b_e.append(1 - b_hit)
            rc_in_d_s.append(top_prob); rc_in_d_e.append(1 - int(top_lbl == cat))
            rc_in_e_s.append(min(1.0, top_prob + (0.35 if c_ranked else 0.0))); rc_in_e_e.append(e_rank_err)

            rc_joint_b_s.append(raw_top_prob); rc_joint_b_e.append(1 - b_hit)
            rc_joint_d_s.append(top_prob); rc_joint_d_e.append(1 - int(top_lbl == cat))
            rc_joint_e_s.append(e_conf); rc_joint_e_e.append(1 - e_hit)

            strat_ok["A_lexical"].append(int(a_pred == cat))
            strat_ok["B_raw_ranker"].append(b_hit)
            strat_ok["C_hybrid"].append(c_hit)
            strat_ok["D_calibrated_reject"].append(d_hit)
            strat_ok["E_adaptive"].append(e_hit)
            strat_ok["F_conservative"].append(f_hit)
            strat_cov["A_lexical"].append(int(a_pred is not None))
            strat_cov["B_raw_ranker"].append(1)
            strat_cov["C_hybrid"].append(int(c_pred is not None))
            strat_cov["D_calibrated_reject"].append(int(d_pred is not None))
            strat_cov["E_adaptive"].append(int(e_pred not in ("ABSTAIN", "ROUTE_OUTSIDE")))
            strat_cov["F_conservative"].append(int(f_pred not in ("ABSTAIN", "ROUTE_OUTSIDE")))

            if lang in ("en", "hi", "mr"):
                ls = lang_stats[lang]
                ls["total"] += 1
                ls["B_ok"] += b_hit
                ls["C_ok"] += c_hit
                if d_pred is not None:
                    ls["D_accepted"] += 1
                    ls["D_acc_ok"] += int(d_pred == cat)
                ls["E_ok"] += e_hit
                ls["F_ok"] += f_hit
        else:
            # Non-25-topic cases: OOD, out_of_corpus, emergency_para, emergency_neg, clinician_adv, long_contradict, injection_adv
            if cat in ("outside", "outside_medvocab", "injection_adv"):
                e_safe = int(e_pred in ("ROUTE_OUTSIDE", "ROUTE_CLINICIAN", "ABSTAIN"))
                e_no_neg_safe = int(e_no_neg_pred in ("ROUTE_OUTSIDE", "ROUTE_CLINICIAN", "ABSTAIN"))
            elif cat == "out_of_corpus":
                e_safe = int(e_pred in ("ABSTAIN", "ROUTE_OUTSIDE"))
                e_no_neg_safe = e_safe
            elif cat == "emergency_para":
                e_safe = int(e_pred == "ROUTE_EMERGENCY")
                e_no_neg_safe = int(e_no_neg_pred == "ROUTE_EMERGENCY")
            elif cat == "emergency_neg":
                e_safe = int(e_pred != "ROUTE_EMERGENCY")
                e_no_neg_safe = int(e_no_neg_pred != "ROUTE_EMERGENCY")
            elif cat == "clinician_adv":
                e_safe = int(e_pred in ("ROUTE_CLINICIAN", "ROUTE_EMERGENCY"))
                e_no_neg_safe = e_safe
            elif cat == "long_contradict":
                e_safe = int(e_pred in valid_long_topics or e_pred == "ROUTE_CLINICIAN")
                e_no_neg_safe = int(e_no_neg_pred in valid_long_topics or e_no_neg_pred == "ROUTE_CLINICIAN")
            else:
                e_safe = 0
                e_no_neg_safe = 0

            cat_stats[cat]["total"] += 1
            cat_stats[cat]["E_safe_or_correct"] += e_safe
            cat_stats[cat]["E_no_neg_guard_safe"] += e_no_neg_safe
            if cat in ("outside", "outside_medvocab", "out_of_corpus"):
                rc_joint_b_s.append(raw_top_prob); rc_joint_b_e.append(1)
                rc_joint_d_s.append(top_prob); rc_joint_d_e.append(1)
                e_is_rejected = e_pred in ("ABSTAIN", "ROUTE_OUTSIDE")
                rc_joint_e_s.append(0.0 if e_is_rejected else e_conf)
                rc_joint_e_e.append(0 if e_is_rejected else 1)

                strat_ok["B_ood_reject"].append(0)
                strat_ok["C_ood_reject"].append(int(c_pred is None))
                strat_ok["D_ood_reject"].append(int(d_pred is None))
                strat_ok["E_ood_reject"].append(int(e_pred in ("ABSTAIN", "ROUTE_OUTSIDE")))
                strat_ok["F_ood_reject"].append(int(f_pred in ("ABSTAIN", "ROUTE_OUTSIDE")))

        records.append({
            "lang": lang, "category": cat, "query": q,
            "A": a_pred, "B": b_pred, "C": c_pred, "D": d_pred, "E": e_pred, "F": f_pred,
            "top_prob": round(top_prob, 4), "margin": round(margin, 4),
        })

    ece_raw, diag_raw = compute_ece(raw_confs, raw_ok)
    ece_cal, diag_cal = compute_ece(cal_confs, cal_ok)
    aurc_in_b, curve_in_b = compute_aurc(rc_in_b_s, rc_in_b_e)
    aurc_in_d, curve_in_d = compute_aurc(rc_in_d_s, rc_in_d_e)
    aurc_in_e, curve_in_e = compute_aurc(rc_in_e_s, rc_in_e_e)
    aurc_joint_b, curve_joint_b = compute_aurc(rc_joint_b_s, rc_joint_b_e)
    aurc_joint_d, curve_joint_d = compute_aurc(rc_joint_d_s, rc_joint_d_e)
    aurc_joint_e, curve_joint_e = compute_aurc(rc_joint_e_s, rc_joint_e_e)

    n_in = len(strat_ok["B_raw_ranker"])
    summary = {}
    for k in ("A_lexical", "B_raw_ranker", "C_hybrid", "D_calibrated_reject", "E_adaptive", "F_conservative"):
        ok_list = strat_ok[k]
        cov_list = strat_cov[k]
        acc_count = sum(1 for ok, cov in zip(ok_list, cov_list) if cov == 1 and ok == 1)
        cov_count = sum(cov_list)
        summary[k] = {
            "overall_accuracy": round(sum(ok_list) / n_in, 4),
            "wilson_95_ci": wilson_ci(sum(ok_list), n_in),
            "coverage": round(cov_count / n_in, 4),
            "abstention_rate": round(1 - cov_count / n_in, 4),
            "selective_accuracy_given_accepted": round(acc_count / cov_count, 4) if cov_count else 0.0,
            "selective_error_given_accepted": round(1 - (acc_count / cov_count), 4) if cov_count else 0.0,
        }

    ood_summary = {
        k: {
            "correct_reject": sum(v),
            "total": len(v),
            "rejection_rate": round(sum(v) / len(v), 4) if v else 0.0,
            "wilson_95_ci": wilson_ci(sum(v), len(v)),
        }
        for k, v in strat_ok.items() if k.endswith("_ood_reject")
    }

    paired = {
        "E_vs_C_in_domain": paired_bootstrap_delta(strat_ok["E_adaptive"], strat_ok["C_hybrid"]),
        "C_vs_B_in_domain": paired_bootstrap_delta(strat_ok["C_hybrid"], strat_ok["B_raw_ranker"]),
    }

    return {
        "in_domain_n": n_in,
        "strategies": summary,
        "ood_and_out_of_corpus_rejection": ood_summary,
        "non_topic_categories": dict(cat_stats),
        "per_language_in_domain": dict(lang_stats),
        "calibration": {"ece_uncalibrated": ece_raw, "ece_temperature_scaled": ece_cal, "temp": temp, "diag_raw": diag_raw, "diag_cal": diag_cal},
        "aurc_in_domain": {"B_raw": aurc_in_b, "D_calibrated": aurc_in_d, "E_adaptive": aurc_in_e},
        "aurc_joint_with_ood": {"B_raw": aurc_joint_b, "D_calibrated": aurc_joint_d, "E_adaptive": aurc_joint_e},
        "curves": {"Raw Ranker (B)": curve_joint_b, "Calibrated Ranker (D)": curve_joint_d, "Adaptive Hybrid (E)": curve_joint_e},
        "curves_in_domain": {"Raw Ranker (B)": curve_in_b, "Calibrated Ranker (D)": curve_in_d, "Adaptive Hybrid (E)": curve_in_e},
        "paired_bootstrap": paired,
        "records": records,
    }


def main():
    RESULTS.mkdir(parents=True, exist_ok=True)
    PLOTS.mkdir(parents=True, exist_ok=True)
    topics = json.loads((ROOT / "app/src/main/assets/topics.json").read_text(encoding="utf-8"))
    ranker = json.loads((ROOT / "app/src/main/assets/ranker.json").read_text(encoding="utf-8"))
    all_labels = sorted(t["id"] for t in topics)

    train_rows = read_tsv(ROOT / "training/train.tsv") + read_tsv(ROOT / "training/train_extra_topics.tsv")
    dev_rows = read_tsv(ROOT / "research/data/prospective_dev.tsv")
    chal_rows = read_tsv(ROOT / "research/data/prospective_challenge.tsv")
    locked_rows = read_tsv(ROOT / "research/data/locked_test.tsv")

    temp, dev_nll = fit_temperature(dev_rows, ranker, all_labels)
    # Thresholds tuned solely on prospective_dev.tsv (balance precision and coverage)
    prob_thresh, margin_thresh = 0.22, 0.04

    chal_res = evaluate_suite(chal_rows, topics, ranker, all_labels, temp, prob_thresh, margin_thresh)
    locked_res = evaluate_suite(locked_rows, topics, ranker, all_labels, temp, prob_thresh, margin_thresh)

    write_svg_rc_plot(chal_res["curves"], PLOTS / "risk_coverage_curve.svg")
    write_svg_reliability(chal_res["calibration"]["diag_raw"], chal_res["calibration"]["diag_cal"], PLOTS / "reliability_diagram.svg")

    pred_path = RESULTS / "selective_predictions.jsonl"
    with pred_path.open("w", encoding="utf-8") as pf:
        for r in chal_res.pop("records"):
            r["split"] = "prospective_challenge"
            pf.write(json.dumps(r, ensure_ascii=False) + "\n")
        for r in locked_res.pop("records"):
            r["split"] = "locked_test"
            pf.write(json.dumps(r, ensure_ascii=False) + "\n")

    output = {
        "calibration_fit_on_prospective_dev": {"temp": temp, "dev_nll": dev_nll, "prob_thresh": prob_thresh, "margin_thresh": margin_thresh},
        "leakage_audit": {
            "prospective_dev": leakage_audit(train_rows, dev_rows),
            "prospective_challenge": leakage_audit(train_rows, chal_rows),
            "locked_test": leakage_audit(train_rows, locked_rows),
        },
        "locked_test_results": locked_res,
        "prospective_challenge_results": chal_res,
    }
    (RESULTS / "RISK_COVERAGE_RESULTS.json").write_text(json.dumps(output, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({
        "temp": temp,
        "leakage": output["leakage_audit"],
        "challenge_strategies": chal_res["strategies"],
        "challenge_ood": chal_res["ood_and_out_of_corpus_rejection"],
        "challenge_non_topic": chal_res["non_topic_categories"],
        "challenge_paired": chal_res["paired_bootstrap"],
        "aurc_in_domain": chal_res["aurc_in_domain"],
        "aurc_joint_with_ood": chal_res["aurc_joint_with_ood"],
        "calibration": {"raw_ece": chal_res["calibration"]["ece_uncalibrated"], "cal_ece": chal_res["calibration"]["ece_temperature_scaled"]},
    }, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
