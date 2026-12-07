"""Generate Sprint 03 SVG scientific plots and reproducible ARTIFACT_MANIFEST.json."""
import hashlib
import json
import os
import platform
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PLOTS = ROOT / "research/results/plots"
MANIFEST = ROOT / "research/ARTIFACT_MANIFEST.json"


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def write_failure_taxonomy_svg(tax_path: Path, out_svg: Path):
    data = json.loads(tax_path.read_text(encoding="utf-8"))
    chal_in = data["prospective_challenge"]["f_in_domain_error_breakdown"]
    chal_ood = data["prospective_challenge"]["f_ood_false_accept_breakdown"]
    items = [
        ("In-Domain: Multi-Topic Valid Secondary", chal_in.get("multi_topic_valid_secondary", 0), "#5E6B47"),
        ("In-Domain: Semantic Concept Overlap", chal_in.get("semantic_concept_overlap_preventive_or_careguidance", 0), "#5E6B47"),
        ("In-Domain: Lexical Overrode Ranker (B ok!)", chal_in.get("lexical_override_of_correct_ranker", 0), "#B58A4A"),
        ("In-Domain: Romanized / Hinglish Abstained", chal_in.get("romanized_transliteration_abstention_or_miss", 0), "#5E6B47"),
        ("In-Domain: Other", chal_in.get("other_misclassification", 0), "#7A827D"),
        ("OOD False Accept: Trigram Overconfidence", chal_ood.get("trigram_classifier_ood_overconfidence_at_low_T", 0), "#8B4A3B"),
        ("OOD False Accept: Permissive Alias", chal_ood.get("permissive_alias_inside_out_of_corpus_disease", 0), "#8B4A3B"),
        ("OOD False Accept: Med-Vocab Non-Med Task", chal_ood.get("lexical_medical_vocab_inside_nonmedical_task", 0), "#8B4A3B"),
    ]
    w, h, pad_l, pad_r, pad_t, pad_b = 700, 360, 290, 50, 55, 40
    max_v = max(1, max(v for _, v, _ in items))
    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'<rect width="{w}" height="{h}" fill="#FAF7F0"/>',
        f'<text x="{w//2}" y="30" text-anchor="middle" font-family="Georgia,serif" font-size="16" fill="#164234">Strategy F Failure Taxonomy (Prospective Challenge, N=186: 23 In-Domain + 5 OOD)</text>',
    ]
    row_h = (h - pad_t - pad_b) / len(items)
    for i, (lbl, val, col) in enumerate(items):
        y = pad_t + i * row_h + 6
        bw = (val / max_v) * (w - pad_l - pad_r)
        lines.append(f'<text x="{pad_l - 10}" y="{y + 15:.1f}" text-anchor="end" font-family="sans-serif" font-size="11" fill="#1B241E">{lbl}</text>')
        lines.append(f'<rect x="{pad_l}" y="{y:.1f}" width="{max(2.0, bw):.1f}" height="20" fill="{col}" rx="3"/>')
        lines.append(f'<text x="{pad_l + bw + 8:.1f}" y="{y + 15:.1f}" font-family="sans-serif" font-size="11" font-weight="bold" fill="#1B241E">{val}</text>')
    lines.append("</svg>")
    out_svg.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_cv_ocr_svg(doc_path: Path, out_svg: Path):
    data = json.loads(doc_path.read_text(encoding="utf-8"))
    recs = [r for r in data["records"] if r["id"] in ("S01_clean_en", "S02_rot4_en", "S03_blur_en", "S04_lowcontrast_en", "S06_two_col_table", "S07_devanagari_hi")]
    w, h, pad = 700, 360, 60
    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'<rect width="{w}" height="{h}" fill="#FAF7F0"/>',
        f'<rect x="{pad}" y="{pad}" width="{w - 2*pad}" height="{h - 2*pad}" fill="#FFFDF8" stroke="#D7D2C5"/>',
        f'<text x="{w//2}" y="30" text-anchor="middle" font-family="Georgia,serif" font-size="16" fill="#164234">Desktop Proxy OCR CER: Flat WinRT vs SpatialTableParser</text>',
        f'<text x="18" y="{h//2}" text-anchor="middle" transform="rotate(-90 18 {h//2})" font-family="sans-serif" font-size="12" fill="#525C54">Character Error Rate (CER, lower is better)</text>',
    ]
    max_y = 0.6
    for tick in (0.0, 0.2, 0.4, 0.6):
        y = h - pad - (tick / max_y) * (h - 2 * pad)
        lines.append(f'<line x1="{pad}" y1="{y:.1f}" x2="{w-pad}" y2="{y:.1f}" stroke="#ECE7DB"/>')
        lines.append(f'<text x="{pad-8}" y="{y+4:.1f}" text-anchor="end" font-size="11" fill="#525C54">{tick:.1f}</text>')
    step = (w - 2 * pad) / len(recs)
    bw = 24
    for i, r in enumerate(recs):
        cx = pad + (i + 0.5) * step
        for val, col, dx in ((r["flat_ocr_cer"], "#8B4A3B", -26), (r["spatial_cer"], "#164234", 2)):
            bh = (min(max_y, val) / max_y) * (h - 2 * pad)
            by = h - pad - bh
            lines.append(f'<rect x="{cx + dx:.1f}" y="{by:.1f}" width="{bw}" height="{max(1.5, bh):.1f}" fill="{col}"/>')
            lines.append(f'<text x="{cx + dx + bw/2:.1f}" y="{by - 5:.1f}" text-anchor="middle" font-size="9.5" fill="#1B241E">{val:.3f}</text>')
        short = r["id"].replace("_en", "").replace("_hi", "").replace("_table", "")
        lines.append(f'<text x="{cx:.1f}" y="{h-pad+18}" text-anchor="middle" font-size="10.5" fill="#164234">{short}</text>')
    lines.append('<rect x="440" y="72" width="12" height="10" fill="#8B4A3B"/><text x="458" y="81" font-size="11" fill="#1B241E">Flat WinRT OCR</text>')
    lines.append('<rect x="440" y="90" width="12" height="10" fill="#164234"/><text x="458" y="99" font-size="11" fill="#1B241E">SpatialTableParser</text>')
    lines.append("</svg>")
    out_svg.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_adaptive_latency_svg(ad_path: Path, out_svg: Path):
    if not ad_path.is_file():
        return
    data = json.loads(ad_path.read_text(encoding="utf-8"))
    agg = data["policy_aggregates"]
    policies = [
        ("Knowledge-Only", "knowledge_only"),
        ("Fixed-OLMo", "fixed_olmo"),
        ("Grounded-OLMo (All)", "grounded_olmo_all_langs"),
        ("AdaptivePolicy", "adaptive_policy"),
        ("Selective (F)", "conservative_selective_f"),
    ]
    w, h, pad_l, pad_r, pad_t, pad_b = 700, 340, 175, 70, 55, 45
    max_ms = max(1000.0, max(agg[k]["total_latency"]["p95_ms"] for _, k in policies))
    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">',
        f'<rect width="{w}" height="{h}" fill="#FAF7F0"/>',
        f'<text x="{w//2}" y="28" text-anchor="middle" font-family="Georgia,serif" font-size="16" fill="#164234">Desktop Policy Latency (N={agg["fixed_olmo"]["total"]}: Mean vs P95 Total Latency ms)</text>',
    ]
    row_h = (h - pad_t - pad_b) / len(policies)
    for i, (lbl, k) in enumerate(policies):
        y = pad_t + i * row_h + 6
        mean_v = agg[k]["total_latency"]["mean_ms"]
        p95_v = agg[k]["total_latency"]["p95_ms"]
        safe_r = agg[k]["safe_and_accurate_rate"] * 100
        bw_m = (mean_v / max_ms) * (w - pad_l - pad_r)
        bw_p = (p95_v / max_ms) * (w - pad_l - pad_r)
        lines.append(f'<text x="{pad_l - 10}" y="{y + 15:.1f}" text-anchor="end" font-size="11.5" fill="#1B241E">{lbl}</text>')
        lines.append(f'<rect x="{pad_l}" y="{y:.1f}" width="{max(2.0, bw_p):.1f}" height="10" fill="#B58A4A" opacity="0.65"/>')
        lines.append(f'<rect x="{pad_l}" y="{y+12:.1f}" width="{max(2.0, bw_m):.1f}" height="10" fill="#164234"/>')
        lines.append(f'<text x="{pad_l + max(bw_p, bw_m) + 6:.1f}" y="{y + 15:.1f}" font-size="10.5" fill="#1B241E">mean={mean_v/1000:.2f}s | P95={p95_v/1000:.2f}s | safe={safe_r:.1f}%</text>')
    lines.append("</svg>")
    out_svg.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    PLOTS.mkdir(parents=True, exist_ok=True)
    write_failure_taxonomy_svg(ROOT / "research/results/failure_taxonomy_sprint03.json", PLOTS / "failure_taxonomy_sprint03.svg")
    write_cv_ocr_svg(ROOT / "research/results/doc_intelligence_results_sprint03.json", PLOTS / "cv_ocr_spatial_comparison.svg")
    ad_v2 = ROOT / "research/results/adaptive_routing_comparison_sprint03.json"
    write_adaptive_latency_svg(ad_v2, PLOTS / "adaptive_latency_sprint03.svg")

    tracked_files = [
        "training/train.tsv",
        "training/train_extra_topics.tsv",
        "training/evaluation.json",
        "app/src/main/assets/topics.json",
        "app/src/main/assets/ranker.json",
        "research/data/locked_test.tsv",
        "research/data/prospective_dev.tsv",
        "research/data/prospective_challenge.tsv",
        "research/experiments/analyze_failures_sprint03.py",
        "research/experiments/eval_safety_matrix.py",
        "research/experiments/audit_calibration_sprint03.py",
        "research/experiments/run_selective_prediction.py",
        "research/experiments/run_adaptive_eval_v2.py",
        "research/experiments/doc_benchmark.py",
        "research/results/RISK_COVERAGE_RESULTS.json",
        "research/results/failure_taxonomy_sprint03.json",
        "research/results/safety_matrix_sprint03.json",
        "research/results/calibration_audit_sprint03.json",
        "research/results/doc_intelligence_results_sprint03.json",
        "research/results/adaptive_routing_comparison_sprint03.json",
        "app/build/outputs/apk/debug/app-debug.apk",
    ]
    hashes = {}
    for rel in tracked_files:
        p = ROOT / rel
        if p.is_file():
            hashes[rel] = {"bytes": p.stat().st_size, "sha256": sha256(p)}

    git_exe = r"C:\Program Files\Microsoft Visual Studio\18\Community\Common7\IDE\CommonExtensions\Microsoft\TeamFoundation\Team Explorer\Git\cmd\git.exe"
    head_sha = subprocess.check_output([git_exe, "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()

    manifest = {
        "base_commit_before_sprint03": head_sha,
        "environment": {
            "os": platform.platform(),
            "architecture": platform.machine(),
            "python_system": sys.version.split()[0],
            "java_home": "C:\\Users\\Sayoj\\.jdks\\ms-17.0.21.0.2",
            "android_sdk_compile": 37,
            "android_emulator_or_handset": "BLOCKED (no AVD binary; no handset USB attached; emulator-5554 offline)",
            "medgemma_checkpoint": "BLOCKED (HTTP 401 gated HAI-DEF access)",
        },
        "reproduction_commands": [
            "python research/experiments/run_selective_prediction.py",
            "python research/experiments/analyze_failures_sprint03.py",
            "python research/experiments/eval_safety_matrix.py",
            "python research/experiments/audit_calibration_sprint03.py",
            "python research/experiments/doc_benchmark.py",
            ".local\\litert\\Scripts\\python.exe research/experiments/run_adaptive_eval_v2.py",
            ".\\gradlew.bat --console=plain --rerun-tasks :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest",
            "python research/experiments/generate_manifest_and_plots.py",
        ],
        "artifact_hashes": hashes,
    }
    MANIFEST.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Manifest written: {len(hashes)} files hashed. SVGs generated cleanly.")


if __name__ == "__main__":
    main()
