# SpeakingChallenge

Native Android English-speaking coach built with Kotlin + Jetpack Compose. Gemini Live API connects directly from the app over WebSocket; no Termux, VPS, or always-on backend is required.

## Included

- Free Speaking, Multilevel (A1–C1), and IELTS-style practice modes.
- Gemini Live bidirectional audio over WebSocket.
- Microphone capture: PCM 16 kHz mono; audio playback: PCM 24 kHz mono.
- Live user and AI transcription captions.
- Strict, energetic bilingual English/Uzbek speaking-coach system prompt.
- Three-model connection fallback: `gemini-3.8-live`, `gemini-3.1-flash-live-preview`, then `gemini-2.5-flash-native-audio-preview-12-2025`.
- Animated coach face, Help/About drawer, and GitHub Actions APK build.

## Configure API key

Open:

`app/src/main/res/values/strings.xml`

Replace `PASTE_YOUR_GEMINI_API_KEY_HERE` with your Google AI Studio API key. This is a convenience for a private test build only: **any key packaged in an APK can be extracted**. Restrict the key in Google AI Studio/Google Cloud where available, monitor usage, and rotate it if exposed. Do not publish an APK containing a personal unrestricted key.

## Build on GitHub

1. Create a GitHub repository and upload the contents of this folder.
2. Open **Actions**.
3. Run **Android Debug APK** (or push to `main`).
4. Download `SpeakingChallenge-debug-apk` from workflow artifacts.

The workflow uses JDK 21, Android SDK 36, and Gradle 8.14.

## Run locally

Open the folder in Android Studio with Android SDK 36 installed, or run:

```bash
gradle :app:assembleDebug
```

## Important limitations

- Gemini Live requires an internet connection and an API key with access to the selected Live models. Free-tier quotas and model availability can change.
- Model fallback is for connection/setup failures. It does not transparently migrate an already-running conversation if a model disconnects mid-session.
- Direct API-key use in the app is not production-secure. A production app should use a trusted backend to issue short-lived tokens.
- The app does not use Accessibility to block Home/Back/Recents or prevent exiting. It must remain possible to leave the app and stop a session at any time.
- No compulsory physical-exercise penalty or exercise counter is included. Use speaking goals, vocabulary targets, and progress streaks for accountability instead.

## Project structure

```text
SpeakingChallenge/
├── app/
│   └── src/main/
│       ├── java/com/shakhzodjon/speakingchallenge/MainActivity.kt
│       ├── res/values/strings.xml
│       └── AndroidManifest.xml
├── .github/workflows/android.yml
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```
