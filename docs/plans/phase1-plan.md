# Phase 1 Plan — Spark-Plan Hardening & Feature Flags

**Branch:** `feat/phase1-hardening` (from `main` at `40b60a3`)  
**Target Version:** `v1.0.3` (`versionCode = 3`)  
**Version Skew:** Fully compatible with `v1.0.2` clients (zero Firestore schema, rule, or index changes).

---

## Scope

1. **Feature flags in `AppConfig.kt`**
   - One-line compile-time switches for optional/social features:
     - `ENABLE_PARTNER_INTERACTIONS`
     - `ENABLE_VIEW_ONLY_TASK_SHARING`
     - `ENABLE_HABIT_TEMPLATES`
     - `ENABLE_DAY_CHEERS`
     - `ENABLE_SCREEN_TIME_SHARING`
   - All default to `true` so existing `v1.0.2` behavior is unchanged.
2. **Bounded Firestore snapshot listeners (Spark-plan read-quota protection)**
   - Add `QUERY_LIMIT_*` constants in `AppConfig.kt` and apply `.limit(...)` to collection `addSnapshotListener` calls in `ExtendedFeaturesRepository.kt` and `SprintCircleRepository.kt`.
   - **Design decision (no new composite indexes):** Queries that already have `orderBy` (`todos`, `circleTodos`, `goals`) keep their exact `orderBy` and add `.limit(...)`. Queries with `whereEqualTo` / `whereArrayContains` without `orderBy` (`interactions`, `screenTimeGrants`, `circles`) add `.limit(...)` **without** adding a new `orderBy`, avoiding any requirement to deploy composite indexes before clients can run.
   - `firestore.rules`: **untouched** (zero rule changes, zero loosening).
   - `firestore.indexes.json`: **not required** for Phase 1 because no composite queries are introduced.
3. **Protected areas untouched**
   - `ZeroKnowledgeCrypto`, `VaultKeyManager`, `EncryptedPayloadCodec`, backup/recovery, `LocalGuestStore` migration, update checker, `applicationId`/signing, release workflow, floating nav bar & 5 tabs.
4. **Tests & docs**
   - Add unit tests verifying `AppConfig` limits and flags.
   - Run `./gradlew testDebugUnitTest assembleDebug` and Firestore emulator tests (note: test #13 fix lives on PR `chore/baseline-green`).
   - Update `CHANGELOG.md`, `SECURITY.md`, and `README.md`, then bump version to `1.0.3` (`versionCode = 3`) in the final commit.
