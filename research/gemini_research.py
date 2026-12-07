"""Isolated developer-only Gemini research utility for synthetic and public-data tasks.

NEVER bundled into the Android APK. Reads credentials only from GEMINI_API_KEY
environment variable or gitignored .env.local. Refuses inputs containing patient
identifiers, prescriptions, or personal medical details.
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

PII_PATTERNS = [
    re.compile(r"\b(patient\s*name|mrn|aadhaar|dob|date\s*of\s*birth|phone|prescription\s*id)\b", re.IGNORECASE),
    re.compile(r"\b\d{10,12}\b"),
    re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"),
]


def load_key():
    key = os.environ.get("GEMINI_API_KEY", "").strip()
    if key:
        return key
    env_file = ROOT / ".env.local"
    if env_file.is_file():
        for line in env_file.read_text(encoding="utf-8").splitlines():
            if line.startswith("GEMINI_API_KEY="):
                return line.split("=", 1)[1].strip().strip('"').strip("'")
    return ""


def assert_synthetic_only(prompt: str):
    for pat in PII_PATTERNS:
        if pat.search(prompt):
            raise ValueError("Refused: prompt appears to contain personal identifiers or restricted data.")


def query_gemini(prompt: str, api_key: str) -> dict:
    assert_synthetic_only(prompt)
    payload = json.dumps({
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {"temperature": 0.2, "maxOutputTokens": 512},
    }).encode("utf-8")
    req = urllib.request.Request(
        f"{ENDPOINT}?key={api_key}",
        data=payload,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))


def main():
    parser = argparse.ArgumentParser(description="Developer-only Gemini synthetic/public research helper")
    parser.add_argument("--check", action="store_true", help="Verify credential presence without calling API")
    parser.add_argument("--prompt", type=str, default="", help="Synthetic/public research prompt")
    args = parser.parse_args()

    key = load_key()
    if args.check:
        status = {
            "credential_configured": bool(key),
            "android_apk_bundled": False,
            "setup_url": "https://aistudio.google.com/apikey",
            "policy": "Synthetic and public-data research only; never transmit patient data.",
        }
        print(json.dumps(status, indent=2))
        return 0 if key else 1

    if not key:
        print(
            "GEMINI_API_KEY not found in environment or .env.local.\n"
            "To configure safely (developer-only, never in APK):\n"
            "1. Open https://aistudio.google.com/apikey with your authorized Google account.\n"
            "2. Review Gemini API Additional Terms (free-tier prompts may be reviewed/used for product improvement; use paid billing for zero-training DPA).\n"
            "3. Save key to .env.local (gitignored) as GEMINI_API_KEY=...\n",
            file=sys.stderr,
        )
        return 2

    if not args.prompt:
        print("Provide --prompt for synthetic/public research.", file=sys.stderr)
        return 1

    result = query_gemini(args.prompt, key)
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
