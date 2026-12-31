# Phase 2 Plan — Identity Visibility, Public/Private Accounts, Direct Invites & Circle Discovery

**Branch:** `feature/visibility-accounts-discovery` (branched from `feature/identity-goals-reminders` at `36fa148`; merge Phase 1 PR into `main` first)  
**Target Version:** `1.2.0` (`versionCode = 4`)

---

## Design Decisions & Security Guarantees

1. **Identity Audiences**
   - Separate `IdentityAudience` (`ME_ONLY` default | `SELECTED_PEOPLE` | `CIRCLES` | `EVERYONE`) for:
     - `current` (Who I am now)
     - `desiredAndPillars` (Who I'm becoming and pillars)
     - `progress` (alignment trend & pillar evidence)
   - `ifContinueText` and `checkpoints` remain strictly **`ME_ONLY`** — no sharing toggle or publish path exists for them.
   - `SELECTED_PEOPLE` and `CIRCLES` publish a sanitized AES-256-GCM copy encrypted with `circleKey` under `circles/{cid}/published/{ownerUid}/identity/current`.
   - `EVERYONE` publishes **only** the selected fields in plaintext to `publicProfiles/{uid}` after an explicit confirmation dialog explaining it is **not end-to-end encrypted**. Unpublishing deletes those fields / document.

2. **Private vs. Public Accounts & Handles**
   - `accountVisibility` defaults to **`PRIVATE`** for everyone (including existing users missing the field).
   - `handles/{handleLower}` (`3–20` chars, `[a-z0-9_]`) stores `{ uid, searchable, displayName, avatarColor }`.
   - `PRIVATE` users set `searchable = false`; Firestore rules deny `list` queries on any doc where `searchable != true`, so `PRIVATE` users are never listable and only reachable via exact `get` lookup.
   - Changing a handle runs inside a Firestore transaction (creates new doc, deletes old doc). Never forces existing users to claim one.

3. **Block List**
   - `users/{uid}/blocks/{otherUid}` (owner-only).
   - Enforced in Firestore rules via `isBlockedEitherWay(a, b)` on:
     - `publicProfiles/{uid}` (`get`)
     - `users/{uid}/circleInvites/{inviteId}` (`create`)
     - `circles/{cid}/interactions/{interactionId}` (`create` — strictly tightens security without affecting existing users with no blocks)

4. **Direct Circle Invitations**
   - Deterministic doc ID: `users/{toUid}/circleInvites/{circleId}_{fromUid}`, 7-day expiry, created by circle Owner/Admin only.
   - Accepting routes through the existing join flow (invite code / key envelope sync / sharing-setup screen); declining deletes the invitation.
   - Existing 6-character code flow remains untouched.

5. **Circle Discovery (`circleDirectory/{cid}`)**
   - Opt-in (`listed = false` by default so existing circles never change).
   - Strict `hasOnly` allowlist: `name`, `description` (≤ 200), `categories` (≤ 3 from existing 13), `joinMode` (`OPEN | APPROVAL | INVITE_ONLY`), `memberCount` (approximate), `createdAt`, `lastActiveAt`.
   - Never contains `memberUids`, habits, encrypted payloads, or owner email.
   - Non-members remain strictly blocked from reading `circles/{cid}` and all subcollections even when `joinMode == 'OPEN'`.
   - Making a circle `OPEN` warns the owner first. Joining a discovered circle forces sharing setup defaulting to **share-with-no-one**.
   - **Reports (`reports/{id}`):** create-only for signed-in users; all client reads/updates/deletes denied for admin review.

6. **Version Skew**
   - Every new collection and field is additive and safely ignored by `v1.0.2` and Phase 1 (`v1.1.0`) clients.
   - Feature flags in `AppConfig.kt`: `ENABLE_IDENTITY_SHARING`, `ENABLE_PUBLIC_ACCOUNTS`, `ENABLE_DIRECT_INVITES`, `ENABLE_CIRCLE_DISCOVERY`.
