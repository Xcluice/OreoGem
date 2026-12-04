# OreoGem

Lightweight native Kotlin + Jetpack Compose Gemini chat app for **Android 8.0 Oreo+ (`minSdk 26`)** with **zero WebView** and **zero API key** required on the phone.

## How it works
1. **Android App (`/app`)**: Pure native Compose monochrome UI (~3 MB signed release APK) with multi-chat local history, native Markdown/code rendering, animated Gem emblem, and GitHub Releases auto-update screen.
2. **Self-Hosted Cookie Proxy (`/server`)**: Tiny FastAPI server powered by `gemini-webapi` that reuses your `gemini.google.com` login cookies (`__Secure-1PSID` and `__Secure-1PSIDTS`).

## Option A: Deploy Proxy on Render (Free Tier)
1. Go to [Render](https://dashboard.render.com) → **New** → **Blueprint** → select `Xcluice/OreoGem`.
2. Set environment variables:
   - `GEMINI_PSID`: your `__Secure-1PSID` cookie from `gemini.google.com`
   - `GEMINI_PSIDTS`: your `__Secure-1PSIDTS` cookie from `gemini.google.com`
   - `PROXY_TOKEN` *(optional)*: a secret passcode so only your phone can use the proxy
3. Open **OreoGem** on Android 8 → tap **Settings** → paste your Render URL (`https://oreogem-proxy.onrender.com`) + passcode → tap **Save & Test Connection**.

## Option B: Run Proxy Locally in Termux (Zero Cloud)
```bash
pkg install python
git clone https://github.com/Xcluice/OreoGem.git
cd OreoGem/server
pip install -r requirements.txt
export GEMINI_PSID="your_psid"
export GEMINI_PSIDTS="your_psidts"
python main.py
```
Then set Server URL in OreoGem to `http://127.0.0.1:8000`.
