# SprintCircle Baseline Report

**Captured:** 2027-01-01 (IST)  
**Branch:** `chore/baseline-green` (branched from `main` at `40b60a3`)  
**Current App Version:** `v1.0.2` (`versionCode = 2`, `applicationId = "com.vijaymano.sprintcircle"`)  
**Status:** **GREEN** (`13/13` Firestore rules tests, `9/9` unit tests, `4/4` Robolectric tests, `assembleDebug` succeeded)

---

## 1. Docs & Rules Read

- `README.md` (178 lines)
- `CHANGELOG.md`
- `SECURITY.md` (84 lines)
- `RELEASE.md` (71 lines)
- `firestore.rules` (1,235 lines — **unchanged**)
- `firestore.test.js` (13 `test(...)` cases — stale payloads in test #13 aligned with `firestore.rules`)
- `firebase.json` (named database `ai-studio-android-sprintci-6bfc147f-e7b0-4295-970c-ee1109c787a1`, emulator port `127.0.0.1:8085`)
- `AppConfig.kt` (54 lines)
- `firestore.indexes.json` — does not currently exist

---

## 2. Command Results

### `./gradlew testDebugUnitTest assembleDebug` — **PASSED (exit code 0)**
- Executed using a local gitignored `debug.keystore` (`alias: androiddebugkey`, `storepass/keypass: android`). Release keystore (`my-upload-key.jks`) untouched.
- `app/build/test-results/testDebugUnitTest/TEST-com.example.ExampleUnitTest.xml`: **9 tests, 0 failures, 0 errors, 0 skipped** (0.058s)
- `app/build/test-results/testDebugUnitTest/TEST-com.example.ExampleRobolectricTest.xml`: **4 tests, 0 failures, 0 errors, 0 skipped** (11.093s)
- `assembleDebug`: **BUILD SUCCESSFUL**

### Firestore Rules Emulator Tests — **PASSED (13/13, exit code 0)**
Tooling installed into conversation scratch directory (repo left clean, no `package.json`/`node_modules` added):
`/home/vijay/.gemini/antigravity/brain/39eaa1de-ebb8-4405-ae68-b3a3750fccf7/scratch/emulator-tools`
(`firebase-tools@14` + `@firebase/rules-unit-testing`; OpenJDK `21.0.13.1`).

Command run:
```bash
NODE_PATH=/home/vijay/.gemini/antigravity/brain/39eaa1de-ebb8-4405-ae68-b3a3750fccf7/scratch/emulator-tools/node_modules \
/home/vijay/.gemini/antigravity/brain/39eaa1de-ebb8-4405-ae68-b3a3750fccf7/scratch/emulator-tools/node_modules/.bin/firebase \
  emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

Result: **13 tests, 13 pass, 0 fail, 0 skipped** (`duration_ms: 6534.74ms`).

#### Fix Applied in `firestore.test.js:952` (no changes to `firestore.rules`)
Aligned the stale test payloads from `767c01b` with the existing strict schema in `firestore.rules` and real repository writes:
1. Personal habit: replaced disallowed unencrypted `visibleToUids` with opaque `name: "•"` + `enc` (matching real E2EE habit storage).
2. Published view-only todo: added required `title: "•"` placeholder.
3. Partner interaction: used `senderName`, `recipientName`, `templateId`, `promptText`, `replyCode`, `replyText`, `status: "SENT"` → `"ANSWERED"`, and `updatedAt`.

### Additional Tooling Note
- `gh` (GitHub CLI): **not installed** (PRs provided as title + description text).

---

## 3. Existing Firestore Rules Surface (Reference)

Match blocks in `firestore.rules`:
- `users/{uid}` (+ `vault/{docId}`, `sprints/{sid}`, `habits/{hid}`, `days/{dateId}`, `todos/{todoId}`, `scheduleEvents/{eventId}`, `goals/{goalId}`, `reviews/{reviewId}`, `screenTime/{dateId}`, `screenTimeGrants/{grantId}` denied)
- `invites/{code}`
- `circles/{cid}` (+ `members/{memberUid}`, `joinRequests/{reqUid}`, `invites/{code}`, `settings/{docId}`, `keyEnvelopes/{recipientUid}`, `todos/{todoId}`, `interactions/{interactionId}`, `screenTimeGrants/{grantId}`, `published/{ownerUid}` with `days/{dateId}/cheers/{cheererUid}`, `reflections/{dateId}`, `todos/{todoId}`, `goals/{goalId}`, `reviews/{reviewId}`, `schedule/{eventId}`, `screenTime/{dateId}`, `screenTimeApps/{dateId}`)
- `appConfig/{docId}` (`get` only for `androidUpdate` when signed in; all writes denied)
