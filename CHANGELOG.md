# SprintCircle — Project Status & Update Log

A complete summary of everything built and updated in **SprintCircle** so far, along with the current release configuration, test status, and remaining manual checklist items.

> **Current Version:** `v1.0.2` (`versionCode = 2`)  
> **Package Name:** `com.vijaymano.sprintcircle`  
> **Latest Commit on `main`:** `40b60a3`  
> **SDK:** `minSdk 26` · `targetSdk 36` · `compileSdk 36.1`  
> **Related Docs:** [README.md](README.md) · [RELEASE.md](RELEASE.md) · [SECURITY.md](SECURITY.md)

---

## 1. Current Feature Inventory (What We Have So Far)

### Navigation & Design System
- **5 primary tabs** (`HomeTab` in `MainActivity.kt`): **Today**, **Plan**, **Goals**, **Circles**, and **Profile**
- **3 secondary screens** (`SecondaryScreen`): **Sprint Analytics**, **Screen Time**, and **Privacy Center**
- **Floating pill bottom navigation bar** on phones (`RoundedCornerShape(28.dp)`, centered `widthIn(max = 460.dp)`, shadow elevation, hairline border, active tab pill highlight, haptic feedback, and proper edge-to-edge `navigationBarsPadding()` + horizontal safe-drawing insets)
- **Adaptive `NavigationRail`** on wide screens/tablets (`screenWidthDp >= 700`)
- Responsive `14.dp` horizontal / `32.dp` bottom list padding and non-wrapping badges (`maxLines = 1, softWrap = false` + `FlowRow`) so chips/pills never split mid-word or clip on narrow phones

### Today (Daily Habits & Check-In)
- Personal greeting header with quick buttons for **Sprint Analytics**, **Screen Time**, and **Profile**
- Swipeable sprint date strip with locked future dates
- Daily progress ring, streak counter, and motivational status line
- **Low-friction quick-add habit bar**:
  - `ImeAction.Done` keyboard submit
  - Privacy picker (Shared / Masked / Selected People / Private)
  - Single horizontal scrollable chip row combining **To Pursue**, **To Quit**, **Templates**, **Details**, **Ask AI**, and **Import**
- **Curated Habit Template Picker** (`HabitCatalog.kt` & `HabitTemplatePicker.kt`) with **52 icon-based starter templates** across Build and Quit tabs (no emojis in categories/catalog)
- **Habit editing, archiving, deletion, and per-habit visibility** (`HabitVisibilitySheet`)
- **Daily Check-In & Log** with auto-save:
  - Always visible: **Mood & Energy** chips, **Overall Day Rating** slider, and **Small Daily Win**
  - Collapsible under **More check-in details**: Deep Focus Time, Sleep Duration, After-Sleep Freshness, Main Blocker / Friction tags + note, and Tomorrow's #1 Priority
- **AI habit creation** (voice/text dialog) and **file import** (Excel, Word, PDF, CSV, or text) with review screen
- **Incoming partner interactions card** for replying to nudges/questions right from Today

### Plan (Tasks & Schedule)
- Segmented **Tasks** / **Schedule** views with optional circle switching
- **Tasks Inbox** with 1-tap quick-add (`ImeAction.Done` submit + optional calendar due date picker)
- Task filters (Inbox / Today / Upcoming / Done / All) and category filtering
- **Full Edit support** for tasks and schedule blocks
- **Task ↔ Goal ↔ Schedule linking** so scheduled blocks connect directly to goals or tasks
- **Clock picker** (`SprintClockPickerDialog`) and **date picker** (`SprintDatePickerDialog`) for schedule/task creation & editing
- **View-only partner tasks sharing** (mutually gated privacy mode — peers can view only, never edit) and **Busy/Free or Full** schedule sharing per circle
- Recurrence rules on habits, tasks, and schedule blocks (`ONCE`, `EVERYDAY`, `WEEKDAYS`, `WEEKENDS`, `SPECIFIC_DAYS`)

### Goals & Reviews
- **Weekly** and **Monthly** goal tabs with peer selector
- Goal creation & editing with **milestones**, computed progress, **categories**, **due dates**, **reminder window (`reminderDaysBefore`)**, and **next small action step**
- Mutual sharing controls for goals and period reviews
- **Quick cheer reactions** (`🔥`, `👏`, `🎉`, `💪`, `✨`, `❤️`)

### Circles & Accountability
- Multi-circle support (up to 5 created / 10 joined / 50 members per circle)
- 6-character invite codes (look-alike-safe alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`) with max uses, expiry, and revocation
- Optional **require-approval** join flow with E2EE key envelope syncing
- **Zero-typing partner interactions** (`PartnerInteractionSheet`): preset nudges and preset questions with 1-tap reply options
- **One-tap quick cheer reaction row** (`QuickCheerReactionRow`) in Circle, Sprint, and Goals
- Circle overview rankings / opt-in leaderboard and peer habit/sprint drill-down
- **Share APK & Code** using `AppConfig.GITHUB_RELEASES_URL` (`/releases/latest`)

### Unified Categories (13 Icon-Only Categories)
Defined in `app/src/main/java/com/example/data/model/HabitCatalog.kt` and styled in `app/src/main/java/com/example/ui/components/CategoryAndRepeatComponents.kt`:

| Category | Code | Templates | Backward-Compatible Aliases |
| :--- | :--- | :---: | :--- |
| Workout | `WORKOUT` | 5 | `HEALTH`, `FITNESS` |
| Studies | `STUDIES` | 5 | `STUDY`, `LEARNING` |
| Work | `WORK` | 5 | — |
| People | `PEOPLE` | 4 | `SOCIAL` |
| Personal | `PERSONAL` | 5 | `ERRANDS`, `MIND` |
| Meetings | `MEETINGS` | 4 | `MEETING` |
| Playing | `PLAYING` | 4 | `PLAY`, `CREATIVE`, `HOBBY` |
| Travel | `TRAVEL` | 3 | `COMMUTE`, `TRIP` |
| Rest | `REST` | 3 | `SLEEP`, `BREAK`, `RELAX` |
| Food | `FOOD` | 3 | `MEAL`, `MEALS`, `EAT`, `COOK`, `COOKING` |
| Home | `HOME` | 3 | `CHORES`, `CLEAN`, `CLEANING` |
| Finance | `FINANCE` | 3 | `MONEY`, `BUDGET` |
| Quitting | `QUITTING` | 5 | `QUIT` |

### Privacy, E2EE & Unified Google Cloud Backup
- **Zero-Knowledge E2EE** (`ZeroKnowledgeCrypto.kt`, `VaultKeyManager.kt`, `EncryptedPayloadCodec.kt`): real habit names, completion IDs, reflections, and extended data are encrypted on-device before Firestore sync; top-level Firestore placeholders store `"•"` / empty lists
- When a habit fails to decrypt or its vault key isn't available yet, the UI displays **`"Locked habit"`** instead of a raw `"•"` dot
- **Unified Google Cloud Backup card** in `PrivacyCenterScreen.kt`: explains clearly that all habits, logs, schedule blocks, tasks, goals, and reviews auto-sync encrypted under the Google account while Google Password Manager / Block Store backs up the master encryption key
- Expandable **Backup PIN, key code & offline copy** section for setting/updating a Backup PIN, viewing the key code, or exporting an optional offline JSON copy
- **Guest mode** (`LocalGuestStore.kt`) with safe migration to cloud: preserves mood, focus, sleep, blocker, tomorrow focus, habit visibility/category/repeat rules, todo `done` state, and goal progress; only clears local data when all migrated items succeed
- Optimistic habit toggle safely reverts and displays an error if a Firestore write fails

### Screen Time, Notifications & Self-Hosted Updates
- On-device **Screen Time** reader and section (`ScreenTimeUsageReader.kt`, `ScreenTimeScreen.kt`, `ScreenTimeSection.kt`) with privacy-controlled sharing
- Notification channels and helper (`SprintCircleNotifications.kt`)
- **In-app update checker** (`AppConfig.kt`, `SprintCircleRepository.fetchAppUpdateConfig()`, `SprintCircleViewModel.checkForAppUpdate()`): reads Firestore **`appConfig/androidUpdate`** automatically on launch (when signed in with Google) and manually via **Profile → App version & updates**, validates HTTPS URLs and `latestVersionCode > BuildConfig.VERSION_CODE`, and shows a download dialog linking directly to the GitHub Release APK

### Distribution & CI/CD
- Migrated package ID to **`com.vijaymano.sprintcircle`** for Google's **Limited Distribution** developer verification
- Release signing via `my-upload-key.jks` (alias `upload`), configured via `.env` locally (gitignored)
- Automated GitHub Actions release workflow at [`.github/workflows/release.yml`](.github/workflows/release.yml) plus [`.github/release.yml`](.github/release.yml), [`.env.example`](.env.example), and [`RELEASE.md`](RELEASE.md)
- Firestore rules & emulator tests (`firestore.rules`, `firestore.test.js`)

---

## 2. Chronological Update Log (Git History)

### `40b60a3` — 2026-12-22 — Expanded Icon-Only Categories (`v1.0.2`)
- Added **Travel**, **Rest**, **Food**, **Home**, and **Finance** to `AppCategory` (8 → 13 categories total)
- Added 15 new starter habit templates (3 per new category) and backward-compatible raw string aliases
- Mapped rounded Material icons and distinct accent colors in `CategoryAndRepeatComponents.kt`
- Updated `ExampleUnitTest` category count assertion (`13`)

### `8b155ed` — 2026-12-22 — `v1.0.2` Floating Navbar, Unified Backup, Habit Catalog & Padding Fixes
- Bumped app version from `1.0.0` (`versionCode = 1`) to **`1.0.2`** (`versionCode = 2`) in `app/build.gradle.kts`
- Upgraded mobile bottom bar to a **floating pill navbar** with edge-to-edge navigation bar and safe-drawing insets
- Fixed narrow-phone layout bugs: `maxLines = 1, softWrap = false` on badges (`SprintStatusBadge`, `CategoryIconBadge`, `RepeatBadge`), `FlowRow` in `CompactHabitRow`, and responsive list padding across Today, Plan, Goals, and Circles
- Reduced UI friction: merged Today's quick-add chips (`To Pursue`, `To Quit`, `Templates`, `Details`, `Ask AI`, `Import`) into one horizontal `LazyRow`, collapsed secondary Daily Check-In fields under **More check-in details**, and added `ImeAction.Done` submit to Today & Plan quick-add inputs
- Unified `PrivacyCenterScreen` into a single **Google Cloud Backup** card with collapsible PIN / key code / offline JSON copy options
- Updated `EncryptedPayloadCodec.decryptHabit` to fall back to `"Locked habit"` instead of `"•"`
- Added curated `HabitCatalog`, `RepeatType` / `RepeatScheduleHelper`, `HabitTemplatePickerDialog`, `CategoryAndRepeatComponents`, `QuickCheerReactionRow`, and Tasks Inbox
- Fixed guest-to-cloud migration bugs (partial-failure handling, preserving reflection/habit/todo/goal fields) and optimistic habit toggle rollback on Firestore error
- Expanded `ExampleUnitTest` and `ExampleRobolectricTest`

### `767c01b` — 2026-12-21 — Package Rename, UX Upgrades & Release Workflow
- Switched `applicationId` from `com.aistudio.sprintcircle.kxmzqr` to **`com.vijaymano.sprintcircle`**
- Added GitHub Release automation (`.github/workflows/release.yml`, `.github/release.yml`, `RELEASE.md`, `.env.example`) and updated `AppConfig.GITHUB_RELEASES_URL`
- Added clock picker, richer goal creation (due date, reminder window, milestones, action step), view-only partner tasks sharing, edit dialogs for tasks/schedule/goals, Task ↔ Goal ↔ Schedule linking, and preset nudges/Q&A (`PartnerInteractionComponents.kt`)
- Added `SprintCircleNotifications.kt` and updated `firestore.rules`, `firestore.test.js`, and `SECURITY.md`

### `4de74c8` — 2026-12-18 — README & UI Copy Cleanup
- Added comprehensive project `README.md`
- Refined awkward AI/backup/messaging UI labels across screens and services
- Updated `.gitignore` to protect local signing/Firebase secrets

### `9c57d57` — 2026-12-18 — E2EE Public Keys & Key Envelope Versioning
- Added optional E2EE public keys to user profiles and circle join requests
- Updated `VaultKeyManager.kt`, repository, ViewModel, and Firestore rules/tests to support flexible key envelope versioning and key sync retries

### `ff2df93` — 2026-12-18 — Core Application Initialization
- Initialized full SprintCircle Android app (Jetpack Compose, Material 3, Firebase Auth/Firestore/AI/App Check, Zero-Knowledge E2EE, Today/Plan/Goals/Circles/Sprint/Screen Time/Privacy Center/Settings/Onboarding/PDF import)

### `82859a2` — 2026-12-17 — Initial Commit
- Initial repository setup and placeholder `README.md`

---

## 3. Latest Verified Build & Test Status

| Check | Result |
| :--- | :--- |
| `ExampleUnitTest` | **9 / 9 passed** (0 failures, 0 skipped) |
| `ExampleRobolectricTest` | **4 / 4 passed** (0 failures, 0 skipped) |
| Release build (`./gradlew assembleRelease`) | **BUILD SUCCESSFUL** (`app/build/outputs/apk/release/app-release.apk`, 22 MB) |
| `v1.0.2` APK SHA-256 | `48ec0ed7073c9d089ccfc8ae537066591279f897eae0f6db8e7b6a0153bd6582` |
| GitHub Release `v1.0.2` | Published (direct APK URL returns `HTTP 302` to release asset) |

---

## 4. Remaining Manual Checklist

- [ ] **Fix Firestore collection casing for auto-update:** Ensure the collection is named **`appConfig`** (capital **`C`**, not `appconfig`) with document ID **`androidUpdate`** and fields:
  - `latestVersionCode` (`int64`): `2`
  - `latestVersionName` (`string`): `"1.0.2"`
  - `apkUrl` (`string`): `"https://github.com/vijaytn-in008/sprintCircle-accountability_app/releases/download/v1.0.2/app-release.apk"`
  - `releaseNotes` (`string`): `"Floating navbar, unified backup, 5 new categories, and faster check-ins."`
  - `forceUpdate` (`boolean`): `false`
- [ ] **Delete old lowercase `appconfig` collection** (if still present in Firebase Console)
- [ ] **Verify in-app update end-to-end** from `v1.0.0` → **Profile → App version & updates** → install `v1.0.2` over existing app (do not uninstall first)
- [ ] **Publish latest `firestore.rules`** in Firebase Console → Firestore Database → **Security** tab (if not yet published)
- [ ] *(Optional)* **Set up the 4 GitHub Actions secrets** (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `GOOGLE_SERVICES_JSON_BASE64`) from [RELEASE.md](RELEASE.md) so future `v*` tags build and publish releases automatically
