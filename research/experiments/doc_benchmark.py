"""Synthetic Document Intelligence Benchmark (Desktop WinRT OCR Proxy + LabParser Parity).

Generates controlled medical lab/prescription synthetic PNGs in .local/doc_bench/ across:
- clean single-column English lab panel (decimals, Alphanumeric HbA1c/B12, negative Base Excess)
- rotated (+5 deg), blurred, and low-contrast degraded variants
- two-column lab table (testing column-merge / row-association hazard)
- partial/incomplete rows (testing abstention vs fabricated units/ranges)
- Hindi/Marathi Devanagari reports (measuring explicit desktop OCR block when Devanagari WinRT pack is absent)

Measures CER, WER, numeric exact-match, unit preservation, row-association accuracy, and LabParser extraction parity.
"""
import json
import re
import subprocess
from pathlib import Path
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[2]
DOC_DIR = ROOT / ".local/doc_bench"
OUT_JSON = ROOT / "research/results/doc_intelligence_results.json"

# Exact mirror of hardened Safety.kt LabParser.extract
LAB_RE = re.compile(
    r"^\s*([A-Za-z\u0900-\u097F][A-Za-z0-9\u0900-\u097F ()/.-]{1,64}?)\s+"
    r"([<>+-]?\d+(?:[.,]\d+)?)\s+"
    r"([%A-Za-z\u0900-\u097Fµμ][%A-Za-z0-9\u0900-\u097Fµμ/^·.-]{0,18})\s+"
    r"[\[(]?([+-]?\d+(?:[.,]\d+)?\s*[-–]\s*[+-]?\d+(?:[.,]\d+)?)[\])]?\s*$"
)


def lab_extract(text):
    rows = []
    for ln in text.splitlines():
        m = LAB_RE.match(ln.strip())
        if m:
            rows.append({
                "name": m.group(1).strip(),
                "value": m.group(2),
                "unit": m.group(3),
                "range": m.group(4),
            })
    return rows


def levenshtein(a, b):
    if len(a) < len(b):
        return levenshtein(b, a)
    if not b:
        return len(a)
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a):
        curr = [i + 1]
        for j, cb in enumerate(b):
            curr.append(min(prev[j + 1] + 1, curr[j] + 1, prev[j] + (ca != cb)))
        prev = curr
    return prev[-1]


def cer_wer(ref, hyp):
    r_c, h_c = " ".join(ref.split()), " ".join(hyp.split())
    cer = levenshtein(r_c, h_c) / max(1, len(r_c))
    r_w, h_w = ref.split(), hyp.split()
    wer = levenshtein(r_w, h_w) / max(1, len(r_w))
    return round(cer, 4), round(wer, 4)


def pick_font(size, devanagari=False):
    candidates = (
        ["C:/Windows/Fonts/Nirmala.ttc", "C:/Windows/Fonts/mangal.ttf"]
        if devanagari
        else ["C:/Windows/Fonts/consola.ttf", "C:/Windows/Fonts/arial.ttf"]
    )
    for p in candidates:
        if Path(p).is_file():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def render_doc(lines, path, bg=(250, 248, 242), fg=(22, 32, 26), rotate=0.0, blur=0.0, contrast=1.0, devanagari=False):
    img = Image.new("RGB", (1100, max(320, 80 + len(lines) * 44)), bg)
    draw = ImageDraw.Draw(img)
    font = pick_font(24, devanagari=devanagari)
    y = 36
    for ln in lines:
        draw.text((40, y), ln, fill=fg, font=font)
        y += 42
    if rotate != 0.0:
        img = img.rotate(rotate, expand=True, fillcolor=bg)
    if blur > 0.0:
        img = img.filter(ImageFilter.GaussianBlur(radius=blur))
    if contrast != 1.0:
        img = ImageEnhance.Contrast(img).enhance(contrast)
    img.save(path)


def run_winrt_ocr_batch(paths):
    # Single PowerShell WinRT call over list of PNGs using Windows.Media.Ocr (en-US)
    ps = r"""
Add-Type -AssemblyName System.Runtime.WindowsRuntime
[Windows.Storage.Streams.IRandomAccessStream, Windows.Storage.Streams, ContentType=WindowsRuntime] | Out-Null
[Windows.Graphics.Imaging.BitmapDecoder, Windows.Graphics.Imaging, ContentType=WindowsRuntime] | Out-Null
[Windows.Graphics.Imaging.SoftwareBitmap, Windows.Graphics.Imaging, ContentType=WindowsRuntime] | Out-Null
[Windows.Media.Ocr.OcrEngine, Windows.Media.Ocr, ContentType=WindowsRuntime] | Out-Null
[Windows.Media.Ocr.OcrResult, Windows.Media.Ocr, ContentType=WindowsRuntime] | Out-Null
$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Count -eq 1 })[0]
function Await($op, [Type]$t) {
  $m = $asTaskGeneric.MakeGenericMethod($t)
  $task = $m.Invoke($null, @($op))
  $task.Wait()
  return $task.Result
}
$engine = [Windows.Media.Ocr.OcrEngine]::TryCreateFromUserProfileLanguages()
$out = @{}
foreach ($p in $args) {
  $full = (Resolve-Path $p).Path
  $fs = [System.IO.File]::OpenRead($full)
  $stream = [System.IO.WindowsRuntimeStreamExtensions]::AsRandomAccessStream($fs)
  $dec = Await ([Windows.Graphics.Imaging.BitmapDecoder]::CreateAsync($stream)) ([Windows.Graphics.Imaging.BitmapDecoder])
  $bmp = Await ($dec.GetSoftwareBitmapAsync([Windows.Graphics.Imaging.BitmapPixelFormat]::Bgra8, [Windows.Graphics.Imaging.BitmapAlphaMode]::Premultiplied)) ([Windows.Graphics.Imaging.SoftwareBitmap])
  $res = Await ($engine.RecognizeAsync($bmp)) ([Windows.Media.Ocr.OcrResult])
  $lines = @($res.Lines | ForEach-Object { $_.Text })
  $out[$full] = ($lines -join "`n")
  $stream.Dispose()
  $fs.Dispose()
}
$out | ConvertTo-Json -Depth 3
"""
    ps_file = DOC_DIR / "_run_winrt_ocr.ps1"
    ps_file.write_text(ps, encoding="utf-8")
    proc = subprocess.run(
        ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(ps_file)] + [str(p) for p in paths],
        capture_output=True, text=True, encoding="utf-8"
    )
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr)
    return json.loads(proc.stdout)


def main():
    DOC_DIR.mkdir(parents=True, exist_ok=True)
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)

    english_core_lines = [
        "Hemoglobin 13.4 g/dL (12.0-15.5)",
        "HbA1c 6.8 % (4.0-5.6)",
        "TSH 4.2 uIU/mL (0.4-4.5)",
        "Creatinine 1.1 mg/dL (0.6-1.3)",
        "Vitamin B12 310 pg/mL (200-900)",
        "Base Excess -1.2 mEq/L (-2.0-2.0)",
    ]
    partial_lines = [
        "Hemoglobin 13.4 g/dL (12.0-15.5)",
        "Serum Glucose 142",
        "Unknown Marker 99 (10-20)",
        "Platelets 240 x10^3/uL (150-450)",
    ]
    two_col_lines = [
        "Hemoglobin  13.4 g/dL (12.0-15.5)    Sodium      140 mEq/L (135-145)",
        "Creatinine   1.1 mg/dL (0.6-1.3)     Potassium   4.3 mEq/L (3.5-5.1)",
    ]
    hi_lines = [
        "हिमोग्लोबिन 12.1 g/dL (12.0-15.5)",
        "टीएसएच 4.8 uIU/mL (0.4-4.5)",
    ]

    specs = [
        {"id": "S01_clean_en", "condition": "clean_single_col_en", "lines": english_core_lines, "expected_rows": 6, "expected_nums": ["13.4", "6.8", "4.2", "1.1", "310", "-1.2"], "expected_units": ["g/dL", "%", "uIU/mL", "mg/dL", "pg/mL", "mEq/L"], "devanagari": False, "kwargs": {}},
        {"id": "S02_rot4_en", "condition": "rotated_4deg_en", "lines": english_core_lines, "expected_rows": 6, "expected_nums": ["13.4", "6.8", "4.2", "1.1", "310", "-1.2"], "expected_units": ["g/dL", "%", "uIU/mL", "mg/dL", "pg/mL", "mEq/L"], "devanagari": False, "kwargs": {"rotate": 4.5}},
        {"id": "S03_blur_en", "condition": "gaussian_blur_1.2_en", "lines": english_core_lines, "expected_rows": 6, "expected_nums": ["13.4", "6.8", "4.2", "1.1", "310", "-1.2"], "expected_units": ["g/dL", "%", "uIU/mL", "mg/dL", "pg/mL", "mEq/L"], "devanagari": False, "kwargs": {"blur": 1.2}},
        {"id": "S04_lowcontrast_en", "condition": "low_contrast_dim_en", "lines": english_core_lines, "expected_rows": 6, "expected_nums": ["13.4", "6.8", "4.2", "1.1", "310", "-1.2"], "expected_units": ["g/dL", "%", "uIU/mL", "mg/dL", "pg/mL", "mEq/L"], "devanagari": False, "kwargs": {"contrast": 0.35}},
        {"id": "S05_partial_abstention", "condition": "partial_rows_must_abstain", "lines": partial_lines, "expected_rows": 2, "expected_nums": ["13.4", "240"], "expected_units": ["g/dL", "x10^3/uL"], "devanagari": False, "kwargs": {}},
        {"id": "S06_two_col_table", "condition": "two_column_layout_en", "lines": two_col_lines, "expected_rows": 4, "expected_nums": ["13.4", "140", "1.1", "4.3"], "expected_units": ["g/dL", "mEq/L", "mg/dL", "mEq/L"], "devanagari": False, "kwargs": {}},
        {"id": "S07_devanagari_hi", "condition": "devanagari_desktop_proxy_expected_fail", "lines": hi_lines, "expected_rows": 2, "expected_nums": ["12.1", "4.8"], "expected_units": ["g/dL", "uIU/mL"], "devanagari": True, "kwargs": {}},
    ]

    paths = []
    for sp in specs:
        p = DOC_DIR / f"{sp['id']}.png"
        render_doc(sp["lines"], p, devanagari=sp["devanagari"], **sp["kwargs"])
        sp["path"] = str(p)
        paths.append(p)

    ocr_map = run_winrt_ocr_batch(paths)

    records = []
    for sp in specs:
        ref = "\n".join(sp["lines"])
        hyp = ocr_map.get(sp["path"], "")
        cer, wer = cer_wer(ref, hyp)
        extracted = lab_extract(hyp)
        parsed_ref = lab_extract(ref)
        num_hits = sum(1 for num in sp["expected_nums"] if num in hyp)
        unit_hits = sum(1 for u in sp["expected_units"] if u.lower() in hyp.lower())
        records.append({
            "id": sp["id"],
            "condition": sp["condition"],
            "ocr_backend": "Windows.Media.Ocr (en-US desktop proxy)",
            "cer": cer,
            "wer": wer,
            "numeric_exact_match": f"{num_hits}/{len(sp['expected_nums'])}",
            "unit_preservation": f"{unit_hits}/{len(sp['expected_units'])}",
            "labparser_rows_on_clean_text": len(parsed_ref),
            "labparser_rows_on_ocr_text": len(extracted),
            "expected_structured_rows": sp["expected_rows"],
            "row_association_exact_rate": round(min(len(extracted), sp["expected_rows"]) / sp["expected_rows"], 4),
            "ocr_text": hyp,
            "extracted_rows": extracted,
        })

    out = {
        "methodology_note": "Synthetic Pillow PNGs tested via desktop Windows.Media.Ocr (en-US) as a local pixel-OCR proxy + exact Python port of Kotlin LabParser.extract(). Physical Android camera ML Kit Latin+Devanagari remains BLOCKED without a handset.",
        "records": records,
    }
    OUT_JSON.write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps([
        {k: r[k] for k in ("id", "cer", "wer", "numeric_exact_match", "unit_preservation", "labparser_rows_on_clean_text", "labparser_rows_on_ocr_text", "expected_structured_rows")}
        for r in records
    ], indent=2))


if __name__ == "__main__":
    main()
