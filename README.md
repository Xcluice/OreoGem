# OreoGem

Lightweight native Kotlin + Jetpack Compose Gemini chat app for **Android 8.0 Oreo+ (`minSdk 26`)** — **no WebView, no API key, and no Render server required**.

## How it works
OreoGem talks directly from your Android 8 phone to `gemini.google.com`'s streaming endpoint over native HTTPS (`HttpURLConnection` + `org.json`):
- **Instant Guest Mode:** Open the app and start chatting immediately with zero setup.
- **Optional Account Sign-In:** Tap the Settings gear icon and paste your `__Secure-1PSID` (and optional `__Secure-1PSIDTS`) cookies from `gemini.google.com` to unlock Flash/Pro model switching and higher limits.
- **Ultra-lightweight:** ~1.15 MB signed release APK with monochrome UI, custom adaptive Gem icon, native Markdown + code block copy, and automatic GitHub Releases force-update screen.
