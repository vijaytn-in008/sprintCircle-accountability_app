# GitHub Release Guide

SprintCircle includes an automated GitHub Actions release workflow at [`.github/workflows/release.yml`](.github/workflows/release.yml) that runs unit tests, builds a signed release APK, generates `SHA256SUMS.txt`, and publishes a GitHub Release automatically.

> Keeping GitHub Releases updated also powers **Share APK & Code** inside the Circles tab (`AppConfig.GITHUB_RELEASES_URL` points to `/releases/latest`) and the in-app **Check for updates** feature (`appConfig/androidUpdate`).

---

## 1. Required GitHub Repository Secrets

Go to **GitHub repo → Settings → Secrets and variables → Actions → New repository secret** and add these **4** secrets:

| Secret Name | Source | Description |
| :--- | :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | `my-upload-key.jks` (base64 encoded) | Release signing keystore. Always reuse the same keystore so sideloaded users can update in place without uninstalling. |
| `STORE_PASSWORD` | `.env` (`STORE_PASSWORD`) | Keystore password for `my-upload-key.jks`. |
| `KEY_PASSWORD` | `.env` (`KEY_PASSWORD`) | Key password for the `upload` key alias. |
| `GOOGLE_SERVICES_JSON_BASE64` | `app/google-services.json` (base64 encoded) | Firebase Android configuration used to generate `default_web_client_id` for Google Sign-In. |

Generate the two base64 values locally (do **not** commit the output or paste it into any tracked file):

```bash
# 1. Encode release keystore (copy the single-line output into RELEASE_KEYSTORE_BASE64)
base64 -w 0 my-upload-key.jks

# 2. Encode Firebase config (copy the single-line output into GOOGLE_SERVICES_JSON_BASE64)
base64 -w 0 app/google-services.json
```

### Credentials NOT Needed in GitHub Secrets
- **No Personal Access Token (PAT):** The workflow uses the built-in `GITHUB_TOKEN` with `permissions: contents: write`.
- **No `KEY_ALIAS` secret:** `app/build.gradle.kts` sets `keyAlias = "upload"`.
- **No `KEYSTORE_PATH` secret:** The workflow decodes the keystore to `my-upload-key.jks` and sets `KEYSTORE_PATH` automatically.
- **No API keys:** Firebase AI Logic and Firestore use `app/google-services.json` and App Check.

> Check **Settings → Actions → General → Workflow permissions** and confirm **Read and write permissions** is allowed (or that repository policies permit `contents: write`).

---

## 2. How to Publish a New Release

1. **Bump version in `app/build.gradle.kts`:**
   ```kotlin
   versionCode = 2       // must increase for every release
   versionName = "1.1.0"
   ```
2. **Commit and push your changes to `main`:**
   ```bash
   git add .
   git commit -m "chore(release): prepare v1.1.0"
   git push origin main
   ```
3. **Trigger the release (pick one):**
   - **By Git tag (recommended):**
     ```bash
     git tag v1.1.0
     git push origin v1.1.0
     ```
   - **Manually from GitHub UI:** **Actions → Release Android APK → Run workflow**, enter tag (e.g., `v1.1.0`).

The workflow will attach:
- `SprintCircle-<tag>.apk` (signed with `my-upload-key.jks`)
- `SHA256SUMS.txt`

---

## 3. Post-Release Checklist (Firebase Console)

1. **Publish `firestore.rules`:** If rules changed, copy `firestore.rules` to **Firebase Console → Firestore Database → Rules → Publish**.
2. **Update in-app update metadata:** Expand the `appConfig/androidUpdate` snippet on the published GitHub Release page and update **Firestore → `appConfig` → `androidUpdate`** so already-installed sideloaded users see the update prompt.
3. **Verify Google Sign-In SHA-1:** Confirm your release keystore fingerprint is listed under **Firebase Console → Project Settings → Your Android app → SHA certificate fingerprints**.
