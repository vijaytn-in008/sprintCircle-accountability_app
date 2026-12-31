# SprintCircle

**Privacy-first, zero-knowledge end-to-end encrypted accountability & habit-tracking Android app** built with Kotlin, Jetpack Compose, and Firebase (Spark Plan).

SprintCircle helps small accountability circles track daily habits in focused sprints, share plans and goals selectively, cheer each other on, and import existing trackers using AI via Firebase AI Logic — while keeping all sensitive personal and circle data encrypted client-side before it ever reaches Cloud Firestore.

---

## Highlights

- **Zero-Knowledge End-to-End Encryption (AES-256-GCM + ECDH P-256):** Personal habits, sprints, daily check-ins, reflections, to-dos, schedule events, goals, period reviews, and screen-time records are encrypted on-device before writing to Firestore.
- **Firebase Free Spark Plan Architecture:** Runs entirely on Google Sign-In, Cloud Firestore (with offline persistence), Firebase App Check, and Firebase AI Logic — no Cloud Functions, no Cloud Storage, and no client-side AI API keys required.
- **Universal AI Tracker Import & Habit Creator:** Turn PDFs, spreadsheets, documents, images, text prompts, or voice recordings into structured sprint habits and pre-filled check-ins.
- **Granular Mutual & Consent-Gated Sharing:** Control visibility per habit (`Private`, `Selected people`, or `Circle`), share schedules as `Busy/Free only` or `Full`, and require explicit owner approval before anyone can view screen time.
- **Offline-First & Guest Mode:** Start immediately as a local guest without signing in, work offline seamlessly, and migrate local data when connecting a Google account.

---

## Features

### 1. Today Check-In & Sprint Analytics
- **Daily Habit Tracking (`TodayScreen`):** Track both **To Pursue** (build) and **To Quit** (avoid) habits with optional identity labels (e.g., *"Energized Athlete"*) and targets (e.g., *"30 mins"*, *"5 km"*, *"2L"*).
- **Streak & Progress Engine:** Days count toward an active streak at a `70%` completion threshold (`AppConfig.STREAK_THRESHOLD`).
- **Daily Reflections:** Log after-sleep freshness (1–10), overall day rating (1–10), and a daily win.
- **Sprint Grid & Cheers (`SprintScreen`):** View full sprint matrices for yourself and peers whose progress you mutually share, switch between sprints, and send emoji **Day Cheers** on shared days.

### 2. AI Habit Creator & Document Importer
Powered by **Firebase AI Logic** with automatic fallback on transient errors/timeouts and gated by **Firebase App Check**:
- **Natural Text & Voice Input (`AiHabitCreatorDialog`):** Describe routines in plain text or record audio (`RECORD_AUDIO`) to generate a structured sprint draft.
- **Multi-Format File Import (`PdfTrackerImportService`):** Pick files up to 18 MB via Android's zero-permission system document picker:
  - **Binary media:** `.pdf`, `.png`, `.jpg`, `.jpeg`, `.webp`, `.heic`, `.heif`, `.gif`, `.bmp`
  - **Spreadsheets & Docs:** `.xlsx`, `.xlsm`, `.docx`, `.ods`, `.odt`
  - **Plain-text / Structured:** `.csv`, `.tsv`, `.txt`, `.md`, `.json`, `.xml`, `.html`, `.rtf`, `.yaml`
- **Interactive Review (`PdfImportReviewScreen`):** Edit extracted habits, targets, types, dates, and per-habit visibility before saving to a new or active sprint.

### 3. Accountability Circles (`CircleScreen`)
- **Multi-Circle Support:** Create up to **5 circles** and join up to **10 circles** (up to **50 members** per circle).
- **Invite Codes & Moderation:** Generate 6-character invite codes (excluding look-alike characters `0`, `O`, `1`, `I`) with configurable max uses and expiration, optional join-request approval, Owner/Admin role management, and shared default starter sprints (`sharedLocked` habits).
- **Mutual Sharing Rules:** Progress, reflections, goals, period reviews, and schedules are governed by bidirectional sharing checks enforced directly in [`firestore.rules`](firestore.rules).
- **Opt-In Leaderboards:** Per-circle `"Show me on the leaderboard"` opt-in (disabled by default) and client-side circle comparisons computed strictly across visible members.

### 4. Planning, Goals & Period Reviews
- **Plan (`PlanScreen`):** Manage private personal to-dos, circle-shared to-dos (any circle member can check/uncheck and re-encrypt with the shared circle key), and daily/weekly schedules with `NONE`, `BUSY_ONLY` (title sanitized to `"Busy"` with empty notes), or `FULL` sharing.
- **Goals & Reviews (`GoalsScreen`):** Track weekly and monthly goals with progress sliders alongside structured period reviews, with independent mutual-sharing controls.

### 5. Consent-Gated Screen Time (`ScreenTimeScreen`)
- Reads opt-in daily device foreground usage locally via Android's `UsageStatsManager` (`PACKAGE_USAGE_STATS`).
- **Zero-Leak Enforcement:** Screen time is private by default. Circle peers must send a request, and only the data owner can accept, decline, pause, revoke, or switch access level between `TOTAL_ONLY` and `TOTAL_AND_APPS`.
- Daily totals (`screenTime`) and top apps (`screenTimeApps`) live in separate Firestore subcollections so `TOTAL_ONLY` viewers are blocked by `firestore.rules` from reading app names.

### 6. Local Notifications, Identity & Privacy Center
- **Personal Identity (`IdentityScreen`):** Private, vault-encrypted current/desired identity statements, up to 5 pattern tags, up to 5 icon-only pillars with weekly evidence, checkpoint timeline (last 20), optional `"AI draft, not a prediction"` reflection, and weekly 1–10 alignment slider.
- **Long-Term & Short-Term Goals (`GoalsScreen`):** Weekly, Monthly, and Long-term goals (3m / 6m / 1y / custom date) with linked goals, tasks, blocks, habits, and a Goal Detail view.
- **Enhanced Local Reminders (`ReminderEngine`):** Rolling 7-day `AlarmManager` window + daily `WorkManager` refill, quiet hours (22:00–07:00), offline `Done` / `Snooze` / `Open` actions, ID-only intents, generic lock-screen `"Reminder"`, and boot/timezone/package-replace rescheduling.
- **Account Visibility, Direct Invites & Discovery (Phase 2):** Optional `@handle` + `PRIVATE` (default) / `PUBLIC` toggle, block list, owner/admin direct circle invitations inbox, opt-in `circleDirectory` discovery with filters (`Open` / `Needs approval`, category, size, active this week), explicit plaintext warning before publishing public identity fields, and `Report circle` / `Report person`.
- **Encrypted Circle Group Chat (Phase 3):** One E2EE group chat per circle (`circles/{cid}/messages`) with `TEXT` (≤ 1000 chars), `NUDGE`, `QUESTION` (with 1-tap preset replies), `CHEER`, and `SHARE` cards, reply-to, cheer emoji reactions, tombstones, per-circle mute, search within loaded messages, block/report from a message, 30-message pagination, 30-day expiry + client prune, single `chatMeta/index` unread tracker, and ~15-min generic `WorkManager` message checks (no Cloud Functions needed).
- **Privacy Center (`PrivacyCenterScreen`):** Audit per-habit, identity audience (`Who can see my identity`), and per-circle sharing settings, manage active screen-time viewers, and back up or restore your encryption vault.

---

## Security & Zero-Knowledge Architecture

SprintCircle combines **client-side cryptography** with **Firestore Security Rules** for defense in depth. See [`SECURITY.md`](SECURITY.md) for the complete collection-by-collection permissions matrix and architecture specification.

- **Personal Vault Encryption:** Each user generates a local 256-bit AES key (`vaultKey`) and a `P-256` (`secp256r1`) ECDH key pair, wrapped at rest with a hardware-backed `AndroidKeyStore` key (`sprintcircle_keystore_wrapper_v1`).
- **Opaque Firestore Payloads:** Sensitive fields are encrypted into `e2ee:v1:<iv_b64>:<ct_b64>` (`enc`) using AES-256-GCM before upload, while top-level query fields retain only opaque placeholders.
- **Circle Key Envelopes:** Each circle uses a dedicated 256-bit AES `circleKey` exchanged between members via `ECDH(myPriv, peerPub)` + SHA-256 key derivation (`circles/{cid}/keyEnvelopes/{recipientUid}`).
- **Cross-Device Vault Recovery:**
  1. **Google Block Store & Credential Manager (`GoogleVaultBackupHelper`):** Seamless encrypted key backup (`SCKEY1:...`) via Android Block Store and Google Password Manager.
  2. **Recovery Passphrase (`users/{uid}/vault/backup`):** Optional client-side `PBKDF2WithHmacSHA256` (`150,000` iterations + 16-byte random salt) wrapped backup.
  3. **Manual Key Export/Import:** Export and restore the Base64 recovery key directly.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & UI** | Kotlin (`2.4.21`), Jetpack Compose (`BOM 2024.09.00`), Material 3, Adaptive `NavigationBar` / `NavigationRail` |
| **Android SDK** | `minSdk 26` (Android 8.0), `targetSdk 36`, `compileSdk 36`, Java 11 |
| **Architecture & State** | StateFlow + `ViewModel`, Coroutines, DataStore Preferences, `WorkManager` |
| **Backend (Spark Plan)** | Firebase BoM `35.1.0` — Cloud Firestore (offline persistence), Firebase Auth + Credential Manager (`googleid`), Firebase App Check (`recaptcha` / `debug`) |
| **AI** | Firebase AI Logic (`firebase-ai`) |
| **Cryptography** | `AndroidKeyStore`, `AES/GCM/NoPadding` (256-bit), `ECDH` (`secp256r1`), `PBKDF2WithHmacSHA256` |
| **Testing** | JUnit 4, Robolectric `4.16.1`, Compose UI Test, `@firebase/rules-unit-testing` (`node:test` + Firestore Emulator) |

---

## Project Structure

```text
.
├── app/
│   ├── build.gradle.kts                  # App config, Firebase/Compose deps, Secrets Gradle Plugin
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # Permissions (INTERNET, POST_NOTIFICATIONS, RECORD_AUDIO, PACKAGE_USAGE_STATS)
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt       # App Check init, adaptive navigation, screen routing
│       │   │   ├── AppConfig.kt          # Streak threshold, circle caps, invite code rules
│       │   │   ├── data/
│       │   │   │   ├── ai/               # PdfTrackerImportService (multimodal AI + document extractors)
│       │   │   │   ├── local/            # LocalGuestStore, PreferencesRepository
│       │   │   │   ├── model/            # Core & extended data models, stats & sharing evaluators
│       │   │   │   ├── network/          # ConnectivityObserver
│       │   │   │   ├── notifications/    # WorkManager daily & peer completion workers
│       │   │   │   ├── repository/       # SprintCircleRepository, ExtendedFeaturesRepository
│       │   │   │   └── screentime/       # ScreenTimeUsageReader (UsageStatsManager)
│       │   │   ├── firebase/             # AppCheckHelper, FirestoreErrorHandler
│       │   │   ├── security/             # ZeroKnowledgeCrypto, EncryptedPayloadCodec, VaultKeyManager, GoogleVaultBackupHelper
│       │   │   └── ui/                   # Today, Plan, Goals, Circles, Sprint, ScreenTime, PrivacyCenter, Settings, AI & PDF review UI
│       │   └── res/                      # Fonts, drawables, theme resources, firebase_applet_config.xml
│       ├── test/                         # Unit tests & Robolectric tests (ExampleUnitTest, ExampleRobolectricTest)
│       └── androidTest/                  # Instrumented tests
├── gradle/libs.versions.toml             # Version catalog
├── firestore.rules                       # Hard enforcement of E2EE isolation, roles, mutual sharing & screen-time grants
├── firestore.test.js                     # Firestore security rules test suite (Node + Emulator)
├── firebase.json                         # Firestore database & emulator config (port 8085)
├── firebase-blueprint.json               # Firestore schema blueprint
├── SECURITY.md                           # Security, privacy & E2EE architecture documentation
└── .env.example                          # Secrets Gradle Plugin template (no client API keys needed)
```

---

## Getting Started

### Prerequisites
- **Android Studio** (or Gradle CLI) with **JDK 11+** and **Android SDK 36**
- A **Firebase project** (Spark plan works) with:
  - **Authentication** enabled (Google Sign-In provider)
  - **Cloud Firestore** database created
  - **Firebase AI Logic** enabled
  - **Firebase App Check** configured (reCAPTCHA for release, Debug provider for local debug builds)
- **Node.js** & **Firebase CLI** (optional, for running `firestore.test.js` against the Firestore Emulator)

### Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/vijaytn-in008/sprintCircle-accountability_app.git
   cd sprintCircle-accountability_app
   ```

2. **Add Firebase configuration**
   - Download `google-services.json` from your Firebase Console and place it at `app/google-services.json`. *(The build configures `MissingGoogleServicesStrategy.WARN`, so compilation can run without it, but Firebase Auth/Firestore/AI calls require a valid `google-services.json`.)*
   - Update `app/src/main/res/values/firebase_applet_config.xml` with your `firestore_database_id` (if using a named database) and `recaptcha_site_key` (for App Check in release builds).
   - Optionally copy `.env.example` to `.env` if you need Secrets Gradle Plugin entries; no client-side AI API key is required.

3. **Deploy Firestore Security Rules**
   ```bash
   firebase deploy --only firestore:rules
   ```

4. **Build the Android App**
   ```bash
   ./gradlew assembleDebug
   ```
   > **Note on Signing:** Debug builds expect `debug.keystore` at the repository root (or adjust `signingConfigs` in `app/build.gradle.kts`). Release builds read `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables (defaulting to `my-upload-key.jks`).

---

## Running Tests

### Android Unit & Robolectric Tests
Runs `ExampleUnitTest` (visibility, invite codes, stats calculations) and `ExampleRobolectricTest` (AES-256-GCM / ECDH / PBKDF2 round-trips, `LocalGuestStore` migration):
```bash
./gradlew testDebugUnitTest
```

### Firestore Security Rules Tests
Requires `@firebase/rules-unit-testing` and the Firebase Firestore Emulator (configured in `firebase.json` on `127.0.0.1:8085`):
```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

## Further Reading

- [`SECURITY.md`](SECURITY.md) — Detailed permissions matrix, sanitization guarantees, and zero-knowledge cryptography overview.
- [`firestore.rules`](firestore.rules) — Production Firestore rules enforcing mutual sharing, role boundaries, key envelopes, and consent-gated screen time.
