# PAISA — Setup & Deployment Guide

## 1. Firebase Authentication & Cloud Firestore Setup
1. Create a project in [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name **`com.paisa.finance`** (and **`com.paisa.finance.debug`** for debug builds if desired).
3. Add your SHA-1 / SHA-256 signing fingerprints for Google Sign-In.
4. Enable **Authentication** providers:
   - Email/Password
   - Google
5. Enable **Cloud Firestore** and deploy `firestore.rules`:
   ```bash
   firebase deploy --only firestore:rules
   ```
6. Download `google-services.json` and place it at `app/google-services.json`.
   - `app/build.gradle.kts` detects this file automatically and applies `com.google.gms.google-services`.
   - Without `google-services.json`, the app compiles and runs cleanly in **Offline Local Vault** mode and clearly explains that Firebase cloud auth/sync is unconfigured.
7. Set your OAuth **Web Client ID** (for Credential Manager Google Sign-In) in `gradle.properties` or environment:
   ```properties
   PAISA_GOOGLE_WEB_CLIENT_ID=your-web-client-id.apps.googleusercontent.com
   ```

## 2. ANSH AI Assistant — Powered by Groq
PAISA **never** embeds a private Groq API key inside the APK.

### Option A — Production Kotlin Ktor Proxy (`:backend`) (Recommended)
Run the included pure-Kotlin Ktor Server proxy:
```bash
export GROQ_API_KEY="gsk_your_real_groq_key"
export FIREBASE_PROJECT_ID="your-firebase-project-id"
export PORT="8080"
gradle :backend:run
```
Deploy behind HTTPS (e.g. Cloud Run / Fly.io / VM) and configure `PAISA_ANSH_PROXY_URL` in `gradle.properties` or inside **Settings → ANSH AI Configuration**.

### Option B — Bring Your Own Key (BYOK)
Users can open **Settings → ANSH AI Configuration**, choose **BYOK Mode**, and paste their own Groq API key.
- Stored locally encrypted with **Android Keystore AES-256-GCM**.
- Note: Client-side API credentials on a user device cannot be completely protected from determined reverse engineering; always prefer the server proxy for shared deployments.

## 3. Building & Testing
```bash
gradle :app:testDebugUnitTest :backend:test
gradle :app:assembleDebug
gradle :app:assembleRelease
```
For a signed release APK, supply `PAISA_KEYSTORE_PATH`, `PAISA_KEYSTORE_PASSWORD`, `PAISA_KEY_ALIAS`, and `PAISA_KEY_PASSWORD` via environment variables or local `gradle.properties`.

## 4. GitHub Actions CI/CD & Automatic In-App Updates
PAISA includes `.github/workflows/paisa-release.yml` and a built-in GitHub Releases updater (`AppUpdateManager`).

### Step-by-step Setup
1. Push this repository to GitHub with default branch **`main`**.
2. Add the following **Repository Secrets** (`Settings → Secrets and variables → Actions`):
   - `KEYSTORE_BASE64` — Base64-encoded release `.jks` keystore *(required so every release APK has the same signature for seamless in-place updates)*
   - `PAISA_KEYSTORE_PASSWORD`
   - `PAISA_KEY_ALIAS`
   - `PAISA_KEY_PASSWORD`
   - `GOOGLE_SERVICES_JSON` *(optional)* — contents of your real `app/google-services.json`
   - `PAISA_GOOGLE_WEB_CLIENT_ID` *(optional)* — OAuth Web Client ID
3. Add optional **Repository Variable**:
   - `PAISA_ANSH_PROXY_URL` — HTTPS URL of your deployed `:backend` Ktor proxy
4. Every push to `main` automatically:
   - Runs `:app:testDebugUnitTest` and `:backend:test`
   - Stamps `versionCode = github.run_number` and `versionName = 1.0.<run_number>`
   - Builds the signed APK + `.sha256` checksum
   - Publishes a GitHub Release tagged `v1.0.<run_number>`
5. Installed apps check GitHub Releases automatically on launch (or via **Settings → About, Updates & Privacy → Check Updates**), verify SHA-256 integrity, and open Android's native installer.

## 5. Installing on a Physical Android Device
Enable **USB Debugging** on Android 8.0+ (API 26+), connect via USB, and run:
```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
