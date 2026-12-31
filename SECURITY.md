# SprintCircle Security & Privacy Architecture

SprintCircle runs entirely on the **Firebase Free Spark plan** (Google Sign-In, Cloud Firestore with offline persistence, and Firebase AI Logic for file/voice/text habit import only — no Cloud Functions, no Cloud Storage, no client-side API keys).

All sensitive user records (habits, sprint titles/dates, daily check-ins, reflections, private to-dos, schedule events, goals, period reviews, screen-time totals/apps, and shared circle projections/to-dos) are **end-to-end encrypted (AES-256-GCM) on the client device before writing to Firestore** (`enc` field). Even the Firebase project owner inspecting Cloud Firestore in Google Cloud Console cannot read user content.

All data isolation, role boundaries, invite limits, **mutual selective sharing** (habits, reflections, goals, reviews, schedule), **explicit consent-gated screen time**, **circle key envelopes**, and **day cheers** are also enforced directly by `firestore.rules`.

---

## Who Can Read / Write What

| Collection / Document Path | Read (`get` / `list`) | Create | Update | Delete |
| :--- | :--- | :--- | :--- | :--- |
| `users/{uid}` | **Owner only** (`get`); `list` denied (stores `e2eePublicKey` for ECDH) | Owner only | Owner only | Owner only |
| `users/{uid}/vault/backup` | **Owner only** (`get`, `list`) — stores optional PBKDF2-HMAC-SHA256 passphrase-wrapped vault backup | Owner only | Owner only | Owner only |
| `users/{uid}/identity/current` | **Owner only** (`get`, `list`) — AES-256-GCM encrypted (`enc`) current/desired identity statements, pattern tags, pillars & checkpoints | Owner only | Owner only | Owner only |
| `users/{uid}/identitySharing/settings` | **Owner only** (`get`, `list`, `delete`) — separate audience settings (`ME_ONLY` default, `SELECTED_PEOPLE`, `CIRCLES`, `EVERYONE`) | Owner only | Owner only | Owner only |
| `users/{uid}/blocks/{otherUid}` | **Owner only** (`get`, `list`, `delete`) — blocked users cannot invite, message, or view public profile | Owner only | Denied | Owner only |
| `users/{uid}/circleInvites/{circleId}_{fromUid}` | **Recipient or Sender** (`get`, `list`) | Circle Owner/Admin only (if not blocked either way, ≤ 8d expiry) | Denied | Recipient or Sender |
| `circles/{cid}/published/{ownerUid}/identity/current` | **Same-circle members** — encrypted with `circleKey` (`enc`) | `ownerUid` only | `ownerUid` only | `ownerUid` or Owner/Admin |
| `circles/{cid}/messages/{msgId}` | **Current circle members** (`get`, `list`) — encrypted with `circleKey` (`enc`); top-level fields hold only opaque metadata (`senderUid`, `type`, `replyToId`, `reactions` map `uid -> emoji`, `deleted`, `deletedByRole`, `createdAt`, `updatedAt`, `expireAt` 30d) | Circle member (`senderUid == auth.uid`, `enc <= 6000` bytes) | **Reaction**: any member mutates ONLY their own `reactions[auth.uid]` cheer emoji. **Tombstone delete**: sender (`SENDER`) or Owner/Admin (`ADMIN`) sets `deleted: true, enc: ""`. No content edits allowed. | Sender, Owner/Admin, or any member pruning expired (`expireAt <= request.time`) docs |
| `circles/{cid}/chatState/meta` | **Current circle members** (`get`, `list`) — lightweight unread marker (`lastMessageAt`, `lastSenderUid`, `updatedAt`; zero message text) | Circle member (`lastSenderUid == auth.uid`) | Circle member (`lastSenderUid == auth.uid`) | Owner/Admin |
| `users/{uid}/chatMeta/index` | **Owner only** (`get`, `list`, `delete`) — single small index doc (`lastReadAtMs`, `mutedCircleIds`, `notificationsEnabled`) | Owner only | Owner only | Owner only |
| `handles/{handleLower}` | Signed-in `get` (exact lookup). **`list` allowed ONLY when `searchable == true`** (`PRIVATE` users never listable) | Owner only (`3–20` `[a-z0-9_]`) | Owner only | Owner only |
| `publicProfiles/{uid}` | Signed-in `get` ONLY if not blocked either way; `list` denied. **Plaintext (NOT E2EE)** — contains ONLY fields explicitly set to `EVERYONE` (never `ifContinueText` or checkpoints) | Owner only | Owner only | Owner only |
| `circleDirectory/{cid}` | Signed-in `get`, `list` — `name`, `description` (≤ 200), up to 3 `categories`, `joinMode`, approx `memberCount`, timestamps (never members/habits/enc) | Circle Owner/Admin only | Circle Owner/Admin only | Circle Owner/Admin only |
| `reports/{reportId}` | **Denied for all clients** (admin console review only) | Any signed-in user (`reporterUid == auth.uid`) | Denied | Denied |
| `users/{uid}/sprints/{sid}` (+ `habits/{hid}`, `days/{date}`) | **Owner only** (`get`, `list`) — AES-256-GCM encrypted (`enc`) with personal vault key | Owner only | Owner only (cannot unlock `sharedLocked`) | Owner only |
| `users/{uid}/todos/{todoId}` | **Owner only** (AES-256-GCM encrypted, private by default) | Owner only | Owner only | Owner only |
| `users/{uid}/scheduleEvents/{eventId}` | **Owner only** (AES-256-GCM encrypted private source of truth) | Owner only | Owner only | Owner only |
| `users/{uid}/goals/{goalId}` & `users/{uid}/reviews/{reviewId}` | **Owner only** (AES-256-GCM encrypted weekly/monthly goals & period reviews) | Owner only | Owner only | Owner only |
| `users/{uid}/screenTime/{date}` | **Owner only** (AES-256-GCM encrypted daily totals & top apps from `UsageStatsManager`) | Owner only | Owner only | Owner only |
| `circles/{cid}` | **Current circle members** (`uid in memberUids`); `list` requires `array-contains` | Any signed-in user (becomes `ownerUid`) | **Owner**: settings/roles/transfer/members. **Admin**: approve/remove non-owner members. **Joiner**: atomic invite self-join. **Member**: self-leave. | **Owner only** |
| `circles/{cid}/members/{memberUid}` | **Current circle members** (`get`, `list`) — display name, avatar, role, sharing modes, `e2eePublicKey`, `leaderboardOptIn` | Owner on create; self on valid direct join; Owner/Admin on approval | **Self**: profile, sharing preferences, `e2eePublicKey`, `leaderboardOptIn` (cannot change `role`). **Owner**: role changes. | **Self** (leave), **Owner** (anyone), **Admin** (`MEMBER` only) |
| `circles/{cid}/keyEnvelopes/{recipientUid}` | **Current circle members** (`get`, `list`) — ECDH P-256 sealed `circleKey` per recipient | Any circle member (`senderUid == auth.uid`) for any circle member | Any circle member (`senderUid == auth.uid`) | Recipient, sender, or Owner/Admin |
| `circles/{cid}/joinRequests/{reqUid}` | **Requester** or **Owner/Admin** | Signed-in non-member with valid invite | Denied | **Requester** or **Owner/Admin** |
| `invites/{code}` | **Direct `get` only**; `list` always denied | **Owner or Admin** | **Owner/Admin**: revoke. **Join/Approval**: atomic `uses + 1` | **Owner or Admin** |
| `circles/{cid}/invites/{code}` | **Owner or Admin** (`get`, `list`) | **Owner or Admin** | **Owner or Admin** | **Owner or Admin** |
| `circles/{cid}/settings/defaultSprint` | **Current circle members** (`get`, `list`) — circle-key encrypted (`enc`) starter sprint template | **Owner or Admin** | **Owner or Admin** | **Owner or Admin** |
| `circles/{cid}/todos/{todoId}` | **Current circle members** (`get`, `list`) — circle-key encrypted (`enc`) | Any circle member (`createdBy == auth.uid`) | **Any circle member**: tick/untick `done` & re-encrypt `enc`. **Creator or Admin/Owner**: edit details. | **Creator** or **Owner/Admin** |
| `circles/{cid}/interactions/{interactionId}` | **Sender or Recipient only** (`senderUid` or `recipientUid`, must be circle member) — circle-key encrypted (`enc`) | Any circle member (`senderUid == auth.uid`, `status == 'PENDING'`, recipient in circle) | **Recipient ONLY**: respond (`REPLIED`/`DISMISSED`) & update encrypted `enc` | **Sender**, **Recipient**, or **Owner/Admin** |
| `circles/{cid}/screenTimeGrants/{ownerUid}__{viewerUid}` | **Data owner** or **viewer** (must be circle members) | **Viewer**: create `PENDING` request between two circle members. **Owner**: create `ACCEPTED` ("Share mine too"). | **Owner ONLY**: accept, decline, pause, revoke, or switch level (`TOTAL_ONLY` vs `TOTAL_AND_APPS`). Viewer may only re-request if previously `DECLINED`/`REVOKED`. | **Owner**, **Viewer** (if `PENDING`), or **Circle Owner** |
| `circles/{cid}/published/{ownerUid}` & `.../days/{date}` | **Mutual Progress Rule**: `ownerUid` OR circle member `V` when BOTH `ownerUid` and `V` share progress with each other | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/days/{date}/cheers/{cheererUid}` | **Mutual Progress Rule** (only visible on days the reader is allowed to see) | **Circle member `cheererUid`** (`!= ownerUid`) who satisfies `canReadPublishedProgress(cid, ownerUid)` | **Same `cheererUid`** (change emoji) | **`cheererUid`**, **`ownerUid`**, or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/reflections/{date}` | **Mutual Reflections Rule** (bidirectional check on `shareReflections`) | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/goals/{goalId}` | **Mutual Goals Rule** (bidirectional check on `shareGoals`) | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/reviews/{reviewId}` | **Mutual Reviews Rule** (bidirectional check on `shareReviews`) | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/todos/{todoId}` | **Mutual Tasks Rule** (bidirectional check on `shareTasks` — strictly **read-only** for partners) | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/schedule/{eventId}` | **Mutual Schedule Rule** (bidirectional check on `shareSchedule != 'NONE'` & audience). Client publishes `"Busy"` with empty notes when `BUSY_ONLY`. | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/screenTime/{date}` | **Owner** OR viewer with `screenTimeGrants/{ownerUid}__{viewerUid}.status == 'ACCEPTED'` (totals ONLY — never includes app names) | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |
| `circles/{cid}/published/{ownerUid}/screenTimeApps/{date}` | **Owner** OR viewer with `screenTimeGrants/{ownerUid}__{viewerUid}.status == 'ACCEPTED'` **AND** `level == 'TOTAL_AND_APPS'` | **`ownerUid` only** | **`ownerUid` only** | **`ownerUid`** or **Owner/Admin** |

---

## Privacy & Sanitization Guarantees

1. **Private Source of Truth**: Habits, reflections, private to-dos, schedule events, goals, reviews, and raw `UsageStatsManager` screen time live exclusively under `users/{uid}/...`.
2. **Schedule Sanitization (`BUSY_ONLY` vs `FULL`)**: When a member shares a circle's schedule as `"Busy/Free only"`, only `{ date, startMinute, endMinute, title: "Busy", notes: "", busyOnly: true }` is written to `circles/{cid}/published/{ownerUid}/schedule/{eventId}`. Real titles and notes never leave `users/{uid}`.
3. **Screen Time Explicit Consent & Zero-Leak Splitting**:
   - Screen time is **never** shared by default and **never** unlocked automatically via mutual rules. Every viewer requires an explicit `ACCEPTED` grant approved by the data owner.
   - Daily totals (`screenTime/{date}`) and top apps (`screenTimeApps/{date}`) are stored in separate subcollections so a viewer granted `TOTAL_ONLY` is cryptographically/rules-blocked from reading `screenTimeApps`.
   - Pausing or revoking a grant immediately blocks all reads in `firestore.rules`. When **zero** grants remain `ACCEPTED` in a circle, the client deletes all published `screenTime` and `screenTimeApps` documents in that circle.
4. **Local-Only Circle Comparisons & Opt-in Leaderboards**:
   - Circle rankings on the Circles Overview are computed strictly client-side across **my own joined circles**, averaging only members whose progress I am already allowed to see (`"based on N of M members"`).
   - Within-circle leaderboards require an explicit per-circle `"Show me on the leaderboard"` opt-in (default `false`) AND mutual progress sharing. No public or cross-user global leaderboard exists.
5. **Spark-Plan Notifications (AlarmManager + WorkManager)**: Daily reminders, rolling 7-day item/habit/goal/weekly-review/overdue alarms, and peer-completion notifications run locally without Cloud Functions. Alarm intents carry **IDs only** (never titles or notes), lock-screen public previews display a generic `"Reminder"`, and offline actions (`Done`, `Snooze`, `Open`) resolve from a private on-device cache.

---

## Rules vs. Client Enforcement (Spark Plan)

| Requirement | Enforced in `firestore.rules`? | Enforced in Client? | Notes |
| :--- | :--- | :--- | :--- |
| Mutual sharing (progress, reflections, goals, reviews, schedule) | **Yes (hard)** | Yes | Bidirectional `getMemberData` checks |
| Circle-shared to-do ticking by any circle member | **Yes (hard)** | Yes | `isCircleMember(cid, auth.uid)` |
| Screen time request only between same-circle members | **Yes (hard)** | Yes | Checks `isCircleMember` for both `ownerUid` and `viewerUid` |
| Only data owner can accept, change level, pause, or revoke screen time | **Yes (hard)** | Yes | `request.auth.uid == existing().ownerUid` |
| `TOTAL_ONLY` viewer blocked from reading top apps | **Yes (hard)** | Yes | Separate `screenTimeApps` subcollection requires `level == 'TOTAL_AND_APPS'` |
| Cheers allowed only on days viewer can see | **Yes (hard)** | Yes | `canReadPublishedProgress(cid, ownerUid)` |
| Per-user circle caps (5 created, 10 joined) | Client-enforced | **Yes** | Spark plan rules cannot aggregate across collections |
| Deleting published screen time when 0 accepted grants remain | Instant read block in rules + client cleanup | **Yes** | Rules immediately deny reads on pause/revoke; client deletes published docs |
| Circle default sprint & `sharedLocked` starter habits | **Yes (hard)** | **Yes** | Only Owner/Admin can set `defaultSprint`; `sharedLocked` habits stay `SHARED` in rules & UI |

---

## Zero-Knowledge Encryption Architecture

1. **Personal Vault Key (`vaultKey`)**: Generated locally per user (`256-bit AES-GCM`) along with a `P-256 (secp256r1)` ECDH key pair. Keys are wrapped locally with a hardware-backed `AndroidKeyStore` AES-256-GCM key (`sprintcircle_keystore_wrapper_v1`) and never uploaded in plaintext.
2. **Passphrase Recovery Backup (`users/{uid}/vault/backup`)**: Users can optionally protect their vault with a Recovery Passphrase (or export their Base64 vault key). Using `PBKDF2WithHmacSHA256` (`150,000` iterations + random 16-byte salt), the vault is encrypted client-side before upload so changing phones restores personal & circle keys without the Firebase project owner ever knowing the passphrase or keys.
3. **Per-Circle Key Exchange (`circles/{cid}/keyEnvelopes/{recipientUid}`)**: Each circle uses a unique `256-bit AES-GCM` `circleKey`. Existing members automatically seal envelopes for new members using `ECDH(myPriv, peerPub)` + `SHA-256` key derivation (`sharedSecret || ":sprintcircle:" || circleId`).
4. **Defense in Depth**:
   - **Firestore Rules** isolate private paths to `uid`, block outsiders, and enforce mutual/selective & consent rules across circle subcollections.
   - **Client E2EE + Sanitization** strips private habits, masked titles, and busy-only titles *before* encrypting under `circleKey`, and stores only opaque structural placeholders (`"•"`, `"1970-01-01"`, `0`, `[]`) in top-level Firestore query fields.
   - **Gemini AI Input Note**: When the user explicitly invokes Gemini file import or voice/text habit creation, only the selected document/prompt is sent to Firebase AI Logic (`Firebase.ai`) over HTTPS + App Check to parse habit drafts; stored records remain E2EE.

---

## Circle Chat Privacy, Metadata & Key-Rotation Gaps (Phase 3)

- **Metadata Visible to Firestore:** Message text, preset metadata (`templateId`), reply previews, and share payloads are AES-256-GCM encrypted under `circleKey` (`enc`). However, `senderUid`, `type` (`TEXT`/`NUDGE`/`QUESTION`/`CHEER`/`SHARE`), `replyToId`, `reactions` (`uid -> emoji`), `deleted`, `deletedByRole`, `createdAt`, `updatedAt`, and `expireAt` are stored in plaintext at the document top level for rule enforcement, ordering, and 30-day expiry.
- **No Push Without Cloud Functions (Spark Plan):** Instant push while the app is closed is not available without Cloud Functions. While the app is open, a real-time listener is attached **only to the currently open chat**. When closed/backgrounded, a `WorkManager` job runs roughly every 15 minutes and posts a generic `"New messages in <circle name>"` notification with zero message content.
- **Documented Key-Rotation Gaps (crypto core intentionally unchanged in Phase 3):**
  1. **Self-leave (`leaveCircle`)** does not rotate `circleKey`; a member who voluntarily leaves retains the old key locally (though `firestore.rules` blocks them from reading future messages).
  2. **Single-version local key slot:** After `removeMember` calls `rotateCircleKey`, `VaultKeyManager` stores only the newest `circleKey` version per circle. Older messages encrypted under a previous key version render safely as `"Encrypted with an earlier circle key"` instead of failing.
  3. **Offline/missing public key during rotation:** Remaining members who have not yet published an `e2eePublicKey` miss the rotated envelope until another member re-syncs envelopes.
- **30-Day Retention & TTL:** Every chat message sets `expireAt` to `createdAt + 30 days`. Clients best-effort prune expired docs (`.limit(20)`) when opening a chat. If a Firestore TTL policy is enabled on the database, target collection group `messages`, field `expireAt`.

