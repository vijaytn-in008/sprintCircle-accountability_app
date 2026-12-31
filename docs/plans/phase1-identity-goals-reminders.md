# Phase 1 Plan — Identity, Long-Term Goals & Better Reminders

**Branch:** `feature/identity-goals-reminders`  
**Target Version:** `1.1.0` (`versionCode = 3`)  
**Scope:** Personal features only — zero new sharing, zero 6th tab, zero breaking changes for `v1.0.2`.

---

## Key Design Decisions

1. **Identity Storage & Zero-Knowledge E2EE**
   - Stored at `users/{uid}/identity/current` — **new** Firestore match block (owner-only read/write/delete; existing rules untouched).
   - Entire payload (`currentStatement`, `patternTags`, `ifContinueText`, `ifContinueIsAiDraft`, `desiredStatement`, `pillars`, `checkpoints`, `todayCardDismissed`) is AES-256-GCM encrypted under the user's existing personal `vaultKey` via `EncryptedPayloadCodec.encryptIdentity` / `decryptIdentity` (`aadUser(uid, "identity")`). Top-level Firestore doc carries only opaque placeholders (`enc`, `updatedAt`, `schemaVersion`).
2. **Optional Goal / Habit / Task / Schedule Fields (Version-Skew Safe)**
   - `horizon`, `targetDate`, `parentGoalId`, `identityPillarId`, `linkedGoalId`, `reminders`, and `identityAlignmentScore` are stored **inside the existing encrypted `enc` JSON** on `users/{uid}/goals`, `users/{uid}/sprints/{sid}/habits`, `users/{uid}/todos`, `users/{uid}/scheduleEvents`, and `users/{uid}/reviews`.
   - Zero existing `firestore.rules` match blocks are altered or loosened.
   - Old documents missing new keys decode cleanly with safe defaults (`SHORT_TERM`, `null`, `""`, empty reminders).
3. **Long-Term Progress Formula**
   - Let $M$ = milestone completion (`0..100`, only included when `milestones.isNotEmpty()`).
   - Let $L$ = average `effectiveProgress()` of linked short-term goals (`parentGoalId == longTermGoal.id`, only included when linked goals exist).
   - Both present → `((M + L) / 2.0).roundToInt().coerceIn(0, 100)`.
   - Only one present → that component.
   - Neither present → manual `progress.coerceIn(0, 100)`.
4. **Offline-First, Privacy-Safe Reminders**
   - `AlarmManager` schedules a rolling 7-day window (capped at 40 pending alarms to stay well below OS limits), refilled daily by `WorkManager`.
   - Uses exact alarms (`setExactAndAllowWhileIdle`) when permitted (`canScheduleExactAlarms()` on API 31+); otherwise falls back to `setAndAllowWhileIdle` and flags an optional in-app banner.
   - Alarm `Intent` extras carry **IDs and action types only** — never habit/task/goal titles. Real titles resolve from a private on-device `SharedPreferences` cache populated from decrypted state (`ReminderCacheStore`).
   - Lock-screen public notification version (`VISIBILITY_PRIVATE`) displays a generic `"Reminder"`.
   - Notification actions (`Done`, `Snooze`, `Open`) work offline by updating the local cache / guest store immediately and queuing a pending completion applied on next sync/app open.
   - Separate notification channels per type; existing `sprintcircle_daily_reminder` and `sprintcircle_peer_completions` channels remain intact.
5. **Protected Areas**
   - `EncryptedPayloadCodec` extended additively only (existing encrypt/decrypt methods untouched except adding optional trailing JSON keys with backwards-compatible defaults).
   - `LocalGuestStore` migration extended to migrate identity & new goal/habit/todo/schedule fields while keeping partial-failure retention.
   - `ZeroKnowledgeCrypto`, `VaultKeyManager`, backup/recovery, update checker, `applicationId`/signing, release workflow, floating navbar & 5 tabs untouched.
6. **Feature Flags (`AppConfig.kt`)**
   - `ENABLE_IDENTITY`, `ENABLE_LONG_TERM_GOALS`, `ENABLE_ENHANCED_REMINDERS`, `ENABLE_IDENTITY_AI_DRAFT` (all `true` by default).
