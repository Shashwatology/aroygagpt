# Gemini Research Integration Status (Developer-Only)

## 1. Credential & Security Audit
- **Credential Status**: Checked environment (`GEMINI_API_KEY`, `GOOGLE_API_KEY`) and workspace `.env.local` — **not configured** (`credential_configured = false`).
- **Android APK Isolation**: The shipped Android application (`app/`) contains **no Gemini SDK, no API key, and no `INTERNET` permission** (`tools:node="remove"`).
- **Developer Helper**: [gemini_research.py](file:///c:/Users/Sayoj/Downloads/Aarogya%20GPT/research/gemini_research.py) runs strictly on the developer workstation for synthetic training-query ideation and public-health literature summarization, reading `GEMINI_API_KEY` solely from environment variables or a gitignored `.env.local` file and rejecting inputs matching patient identifiers.

## 2. Gemini API Terms & Data Usage Summary
Reviewed from the [Gemini API Additional Terms of Service](https://ai.google.dev/gemini-api/terms):
- **Unpaid / Free Quota**: Prompts and uploaded files may be used by Google to improve products/models and may undergo human review. **Never submit patient records, photos, symptoms, or PII.**
- **Paid / Cloud Billing Tier**: Prompts and responses are covered under Google's Data Processing Addendum and are not used to train models (ring-fenced abuse logging only).

## 3. Account-Owner Setup Workflow
1. Open `https://aistudio.google.com/apikey` in your browser using your authorized Google account.
2. Review and accept the Gemini API Additional Terms of Service (and billing choice, if desired).
3. Create an API key and store it locally in `.env.local` (never committed, never placed in `app/src/`):
   ```sh
   GEMINI_API_KEY=your_key_here
   ```
4. Verify locally with `python research/gemini_research.py --check`.
