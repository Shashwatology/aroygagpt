"""Reproducible desktop benchmarking for the Aarogya Edge ranker and OLMo-2-1B LiteRT-LM runtime."""
import ctypes
import json
import time
from ctypes import wintypes
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class PROCESS_MEMORY_COUNTERS(ctypes.Structure):
    _fields_ = [
        ("cb", wintypes.DWORD),
        ("PageFaultCount", wintypes.DWORD),
        ("PeakWorkingSetSize", ctypes.c_size_t),
        ("WorkingSetSize", ctypes.c_size_t),
        ("QuotaPeakPagedPoolUsage", ctypes.c_size_t),
        ("QuotaPagedPoolUsage", ctypes.c_size_t),
        ("QuotaPeakNonPagedPoolUsage", ctypes.c_size_t),
        ("QuotaNonPagedPoolUsage", ctypes.c_size_t),
        ("PagefileUsage", ctypes.c_size_t),
        ("PeakPagefileUsage", ctypes.c_size_t),
    ]


def peak_rss_mb():
    try:
        psapi = ctypes.WinDLL("psapi")
        kernel32 = ctypes.WinDLL("kernel32")
        kernel32.GetCurrentProcess.restype = wintypes.HANDLE
        counters = PROCESS_MEMORY_COUNTERS()
        counters.cb = ctypes.sizeof(PROCESS_MEMORY_COUNTERS)
        if psapi.GetProcessMemoryInfo(kernel32.GetCurrentProcess(), ctypes.byref(counters), counters.cb):
            return round(counters.PeakWorkingSetSize / (1024 * 1024), 2)
    except Exception:
        pass
    return None


def main():
    apk_path = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
    ranker_path = ROOT / "app/src/main/assets/ranker.json"
    topics_path = ROOT / "app/src/main/assets/topics.json"
    model_path = ROOT / ".local/models/OLMo-2-1B-Instruct_q4_block32_ekv4096.litertlm"

    report = {
        "environment": "desktop_windows_arm64",
        "artifacts": {
            "debug_apk_bytes": apk_path.stat().st_size if apk_path.is_file() else None,
            "ranker_json_bytes": ranker_path.stat().st_size,
            "topics_json_bytes": topics_path.stat().st_size,
            "olmo_litertlm_bytes": model_path.stat().st_size if model_path.is_file() else None,
        },
        "litert_lm_desktop": None,
    }

    if model_path.is_file():
        import litert_lm

        litert_lm.set_min_log_severity(litert_lm.LogSeverity.ERROR)
        t_load_0 = time.perf_counter()
        with litert_lm.Engine(str(model_path), backend=litert_lm.Backend.CPU(thread_count=4), max_num_tokens=1024) as engine:
            load_ms = round((time.perf_counter() - t_load_0) * 1000, 1)
            prompts = [
                (
                    "en_grounded_fever",
                    "Answer ONLY from this passage in 2 sentences. Never diagnose or prescribe.\n"
                    "[source_id=fever] Fever is a rise in body temperature. Recording a thermometer reading and time helps a clinician.\n"
                    "Question: Why should I note down the time when checking a fever?",
                ),
                (
                    "hi_grounded_lab",
                    "Answer in Hindi in 2 sentences ONLY from this passage.\n"
                    "[source_id=labs] एक ही रिपोर्ट से जाँच का नाम, परिणाम, इकाई और संदर्भ सीमा देखें।\n"
                    "Question: लैब रिपोर्ट में क्या-क्या देखना चाहिए?",
                ),
            ]
            trials = []
            for label, prompt in prompts:
                t0 = time.perf_counter()
                first_ns = None
                chunks = []
                with engine.create_conversation() as conv:
                    for chunk in conv.send_message_async(prompt, max_output_tokens=96):
                        text = str(getattr(chunk, "contents", chunk))
                        if text and first_ns is None:
                            first_ns = time.perf_counter()
                        if text:
                            chunks.append(text)
                total_s = time.perf_counter() - t0
                ttft_ms = round(((first_ns or time.perf_counter()) - t0) * 1000, 1)
                full_text = "".join(chunks).strip()
                trials.append({
                    "case": label,
                    "ttft_ms": ttft_ms,
                    "total_ms": round(total_s * 1000, 1),
                    "output_chars": len(full_text),
                    "chars_per_sec": round(len(full_text) / total_s, 2) if total_s > 0 else 0.0,
                    "preview": full_text[:180],
                })
            report["litert_lm_desktop"] = {
                "runtime": "LiteRT-LM 0.20.1 CPU",
                "load_ms": load_ms,
                "peak_rss_mb": peak_rss_mb(),
                "trials": trials,
            }

    out_path = ROOT / "benchmarks/desktop_benchmark.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
