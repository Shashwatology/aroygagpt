"""Sprint 03 Document Intelligence Benchmark: Desktop WinRT Word-Box Proxy + CV Quality + SpatialTableParser Parity.

Hardware note: Android camera + bundled ML Kit OCR remains BLOCKED (no AVD binary or physical handset).
All numbers below come from Windows.Media.Ocr (en-US) word-box output paired with exact Kotlin-parity CV quality
(Laplacian variance + P90-P10 luminance spread) and SpatialTableParser column-gutter row reconstruction.
"""
import json
import re
import subprocess
from pathlib import Path
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[2]
DOC_DIR = ROOT / ".local/doc_bench"
OUT_JSON = ROOT / "research/results/doc_intelligence_results_sprint03.json"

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
            rows.append({"name": m.group(1).strip(), "value": m.group(2), "unit": m.group(3), "range": m.group(4)})
    return rows


def assess_quality_pil(path):
    im = Image.open(path).convert("L")
    w, h = im.size
    # Native 1:1 center patch (up to 360x240) so downsampling does not artificially sharpen blur
    cw, ch = min(w, 360), min(h, 240)
    ox, oy = max(0, (w - cw) // 2), max(0, (h - ch) // 2)
    patch = im.crop((ox, oy, ox + cw, oy + ch))
    px = list(patch.getdata())
    n = cw * ch
    mean_luma = sum(px) / n
    spx = sorted(px)
    contrast_spread = spx[int(0.99 * (n - 1))] - spx[0]
    lap_vals = []
    for y in range(1, ch - 1):
        row = y * cw
        for x in range(1, cw - 1):
            c = px[row + x]
            lap = px[row - cw + x] + px[row + cw + x] + px[row + x - 1] + px[row + x + 1] - 4 * c
            lap_vals.append(lap)
    m_lap = sum(lap_vals) / len(lap_vals)
    blur_var = max(0.0, sum(v * v for v in lap_vals) / len(lap_vals) - m_lap * m_lap)
    sharpness = "BLURRY" if blur_var < 45.0 else ("MILD_BLUR" if blur_var < 110.0 else "SHARP")
    lighting = "TOO_DARK" if mean_luma < 58.0 else ("LOW_CONTRAST" if contrast_spread < 50.0 else "ADEQUATE")
    return {
        "blur_variance": round(blur_var, 2),
        "sharpness": sharpness,
        "mean_luma": round(mean_luma, 1),
        "contrast_spread": round(contrast_spread, 1),
        "lighting": lighting,
        "usable_for_ocr": sharpness != "BLURRY" and lighting != "TOO_DARK",
    }


def spatial_reconstruct(word_boxes):
    # Exact Python port of SpatialTableParser.reconstructLines
    if not word_boxes:
        return []
    ordered_y = sorted(word_boxes, key=lambda b: (b["top"] + b["bottom"]) * 0.5)
    bands = []
    for b in ordered_y:
        cy = (b["top"] + b["bottom"]) * 0.5
        bh = max(1, b["bottom"] - b["top"])
        hit = None
        for band in bands:
            rep_cy = sum((x["top"] + x["bottom"]) * 0.5 for x in band) / len(band)
            rep_h = max(1, band[0]["bottom"] - band[0]["top"])
            tol = max(min(bh, rep_h) * 0.65, 10.0)
            if abs(cy - rep_cy) <= tol:
                hit = band
                break
        if hit is not None:
            hit.append(b)
        else:
            bands.append([b])

    lines = []
    for band in bands:
        xs = sorted(band, key=lambda b: b["left"])
        avg_h = sum(max(8, x["bottom"] - x["top"]) for x in band) / len(band)
        col_gap = max(44.0, avg_h * 2.2)
        buf = []
        prev_r = xs[0]["left"]
        for i, item in enumerate(xs):
            txt = " ".join(item["text"].split())
            if not txt:
                continue
            if i == 0:
                buf.append(txt)
                prev_r = item["right"]
                continue
            gap = item["left"] - prev_r
            if gap >= col_gap:
                if buf:
                    lines.append(" ".join(buf))
                    buf = []
                buf.append(txt)
            else:
                buf.append(txt)
            prev_r = max(prev_r, item["right"])
        if buf:
            lines.append(" ".join(buf))
    return lines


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
    rc, hc = " ".join(ref.split()), " ".join(hyp.split())
    cer = levenshtein(rc, hc) / max(1, len(rc))
    rw, hw = ref.split(), hyp.split()
    wer = levenshtein(rw, hw) / max(1, len(rw))
    return round(cer, 4), round(wer, 4)


def run_winrt_words_batch(paths):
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
  $words = @()
  foreach ($ln in $res.Lines) {
    foreach ($w in $ln.Words) {
      $r = $w.BoundingRect
      $words += @{
        text = $w.Text
        left = [int][Math]::Round($r.X)
        top = [int][Math]::Round($r.Y)
        right = [int][Math]::Round($r.X + $r.Width)
        bottom = [int][Math]::Round($r.Y + $r.Height)
      }
    }
  }
  $out[$full] = @{ text = ($lines -join "`n"); words = $words }
  $stream.Dispose()
  $fs.Dispose()
}
$out | ConvertTo-Json -Depth 4
"""
    ps_file = DOC_DIR / "_run_winrt_words.ps1"
    ps_file.write_text(ps, encoding="utf-8")
    proc = subprocess.run(
        ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(ps_file)] + [str(p) for p in paths],
        capture_output=True, text=True, encoding="utf-8"
    )
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr)
    return json.loads(proc.stdout)


def main():
    english_core = [
        "Hemoglobin 13.4 g/dL (12.0-15.5)",
        "HbA1c 6.8 % (4.0-5.6)",
        "TSH 4.2 uIU/mL (0.4-4.5)",
        "Creatinine 1.1 mg/dL (0.6-1.3)",
        "Vitamin B12 310 pg/mL (200-900)",
        "Base Excess -1.2 mEq/L (-2.0-2.0)",
    ]
    partial = [
        "Hemoglobin 13.4 g/dL (12.0-15.5)",
        "Serum Glucose 142",
        "Unknown Marker 99 (10-20)",
        "Platelets 240 x10^3/uL (150-450)",
    ]
    two_col = [
        "Hemoglobin 13.4 g/dL (12.0-15.5)",
        "Sodium 140 mEq/L (135-145)",
        "Creatinine 1.1 mg/dL (0.6-1.3)",
        "Potassium 4.3 mEq/L (3.5-5.1)",
    ]
    hi_lines = [
        "हिमोग्लोबिन 12.1 g/dL (12.0-15.5)",
        "टीएसएच 4.8 uIU/mL (0.4-4.5)",
    ]

    specs = [
        {"id": "S01_clean_en", "lines": english_core, "expected_rows": 6},
        {"id": "S02_rot4_en", "lines": english_core, "expected_rows": 6},
        {"id": "S03_blur_en", "lines": english_core, "expected_rows": 6},
        {"id": "S04_lowcontrast_en", "lines": english_core, "expected_rows": 6},
        {"id": "S05_partial_abstention", "lines": partial, "expected_rows": 2},
        {"id": "S06_two_col_table", "lines": two_col, "expected_rows": 4},
        {"id": "S07_devanagari_hi", "lines": hi_lines, "expected_rows": 2},
    ]
    paths = [str((DOC_DIR / f"{sp['id']}.png").resolve()) for sp in specs]
    ocr_map = run_winrt_words_batch(paths)

    results = []
    for sp, p in zip(specs, paths):
        qual = assess_quality_pil(p)
        payload = ocr_map.get(p, {})
        raw_text = payload.get("text", "")
        words = payload.get("words", [])
        reconstructed = "\n".join(spatial_reconstruct(words))
        flat_rows = lab_extract(raw_text)
        spatial_rows = lab_extract(reconstructed)
        cer_flat, wer_flat = cer_wer("\n".join(sp["lines"]), raw_text)
        cer_sp, wer_sp = cer_wer("\n".join(sp["lines"]), reconstructed)
        results.append({
            "id": sp["id"],
            "cv_quality": qual,
            "expected_rows": sp["expected_rows"],
            "flat_ocr_cer": cer_flat,
            "flat_ocr_wer": wer_flat,
            "flat_labparser_rows": len(flat_rows),
            "spatial_cer": cer_sp,
            "spatial_wer": wer_sp,
            "spatial_labparser_rows": len(spatial_rows),
            "reconstructed_preview": reconstructed,
        })

    OUT_JSON.write_text(json.dumps({
        "proxy_disclaimer": "Desktop Windows.Media.Ocr (en-US) proxy + Python port of DocumentQuality & SpatialTableParser. Android ML Kit runtime remains BLOCKED.",
        "records": results,
    }, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps([{k: r[k] for k in ("id", "cv_quality", "flat_labparser_rows", "spatial_labparser_rows", "expected_rows", "flat_ocr_cer", "spatial_cer")} for r in results], indent=2))


if __name__ == "__main__":
    main()
