package com.example.data.repository

import android.util.Log
import com.example.AppConfig
import com.example.data.model.AccountVisibility
import com.example.data.model.CircleDirectoryEntry
import com.example.data.model.CircleJoinMode
import com.example.data.model.DirectCircleInvite
import com.example.data.model.HandleRecord
import com.example.data.model.HandleValidator
import com.example.data.model.IdentityAudience
import com.example.data.model.IdentityAudienceType
import com.example.data.model.IdentitySharingSettings
import com.example.data.model.PersonalIdentity
import com.example.data.model.PillarEvidence
import com.example.data.model.PublicProfile
import com.example.data.model.PublishedIdentity
import com.example.security.EncryptedPayloadCodec
import com.example.security.VaultKeyManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

private const val TAG = "Phase2Repo"

class Phase2Repository(
    private val db: FirebaseFirestore,
    private val vaultManager: VaultKeyManager
) {
    // =========================================================================
    // A. IDENTITY AUDIENCE & PUBLIC PROFILE
    // =========================================================================

    fun observeIdentitySharing(uid: String): Flow<IdentitySharingSettings> = callbackFlow {
        val reg = db.collection("users").document(uid)
            .collection("identitySharing").document("settings")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) {
                    trySend(IdentitySharingSettings())
                    return@addSnapshotListener
                }
                val parsed = runCatching {
                    fun readAud(key: String): IdentityAudience {
                        val m = snap.get(key) as? Map<*, *> ?: return IdentityAudience()
                        return IdentityAudience(
                            type = (m["type"] as? String) ?: IdentityAudienceType.ME_ONLY.name,
                            selectedUids = (m["selectedUids"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            circleIds = (m["circleIds"] as? List<*>)?.filterIsInstance<String>().orEmpty()
                        )
                    }
                    IdentitySharingSettings(
                        current = readAud("current"),
                        desiredAndPillars = readAud("desiredAndPillars"),
                        progress = readAud("progress")
                    )
                }.getOrDefault(IdentitySharingSettings())
                trySend(parsed)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveIdentitySharingAndPublish(
        uid: String,
        displayName: String,
        avatarColor: String,
        handle: String,
        identity: PersonalIdentity,
        settings: IdentitySharingSettings,
        alignmentTrend: List<Int>,
        pillarEvidence: List<PillarEvidence>,
        joinedCircleIds: List<String>
    ) {
        if (!AppConfig.ENABLE_IDENTITY_SHARING) return

        // 1. Save private settings doc under users/{uid}/identitySharing/settings
        fun audMap(a: IdentityAudience) = mapOf(
            "type" to a.type,
            "selectedUids" to a.selectedUids.distinct(),
            "circleIds" to a.circleIds.distinct()
        )
        db.collection("users").document(uid)
            .collection("identitySharing").document("settings")
            .set(
                mapOf(
                    "current" to audMap(settings.current),
                    "desiredAndPillars" to audMap(settings.desiredAndPillars),
                    "progress" to audMap(settings.progress),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

        // 2. Circle-key E2EE copy for CIRCLES / SELECTED_PEOPLE audiences
        val evCountMap = pillarEvidence.associate { it.pillar.id to it.totalActions }
        joinedCircleIds.forEach { cid ->
            val includeCurrent = matchesCircle(settings.current, cid)
            val includeDesired = matchesCircle(settings.desiredAndPillars, cid)
            val includeProgress = matchesCircle(settings.progress, cid)
            val pubRef = db.collection("circles").document(cid)
                .collection("published").document(uid)
                .collection("identity").document("current")

            if (!includeCurrent && !includeDesired && !includeProgress) {
                runCatching { pubRef.delete().await() }
                return@forEach
            }
            val cKey = vaultManager.getCircleKey(uid, cid) ?: return@forEach
            val visUids = buildSet {
                if (settings.current.audienceType() == IdentityAudienceType.SELECTED_PEOPLE) addAll(settings.current.selectedUids)
                if (settings.desiredAndPillars.audienceType() == IdentityAudienceType.SELECTED_PEOPLE) addAll(settings.desiredAndPillars.selectedUids)
                if (settings.progress.audienceType() == IdentityAudienceType.SELECTED_PEOPLE) addAll(settings.progress.selectedUids)
            }.toList()

            val pub = PublishedIdentity(
                id = "current",
                ownerUid = uid,
                currentStatement = if (includeCurrent) identity.currentStatement else "",
                patternTags = if (includeCurrent) identity.patternTags else emptyList(),
                desiredStatement = if (includeDesired) identity.desiredStatement else "",
                pillars = if (includeDesired) identity.pillars else emptyList(),
                alignmentTrend = if (includeProgress) alignmentTrend else emptyList(),
                pillarEvidenceCount = if (includeProgress) evCountMap else emptyMap(),
                visibleToUids = visUids
            )
            val enc = EncryptedPayloadCodec.encryptPublishedIdentity(cid, cKey, pub)
            runCatching {
                pubRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "enc" to enc,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        // 3. Plaintext public profile ONLY if user explicitly picked EVERYONE for at least 1 section
        val publicRef = db.collection("publicProfiles").document(uid)
        if (!settings.hasAnyPublicField()) {
            runCatching { publicRef.delete().await() }
        } else {
            val payload = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { "Member" }.take(60),
                "avatarColor" to avatarColor.ifBlank { "#FF2E88" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (HandleValidator.isValid(handle)) {
                payload["handle"] = HandleValidator.normalize(handle)
            }
            if (settings.current.audienceType() == IdentityAudienceType.EVERYONE) {
                payload["currentStatement"] = identity.currentStatement.take(280)
                payload["patternTags"] = identity.patternTags.take(PersonalIdentity.MAX_PATTERN_TAGS)
            }
            if (settings.desiredAndPillars.audienceType() == IdentityAudienceType.EVERYONE) {
                payload["desiredStatement"] = identity.desiredStatement.take(280)
                payload["pillars"] = identity.pillars.take(PersonalIdentity.MAX_PILLARS).map { p ->
                    mapOf("label" to p.label, "iconName" to p.iconName, "why" to p.why)
                }
            }
            if (settings.progress.audienceType() == IdentityAudienceType.EVERYONE) {
                payload["alignmentTrend"] = alignmentTrend.takeLast(12)
                payload["pillarEvidenceSummary"] = pillarEvidence
                    .take(5)
                    .joinToString(" · ") { "${it.pillar.label}: ${it.totalActions}" }
                    .take(300)
            }
            publicRef.set(payload).await()
        }
    }

    suspend fun unpublishPublicProfile(uid: String) {
        runCatching { db.collection("publicProfiles").document(uid).delete().await() }
    }

    private fun matchesCircle(aud: IdentityAudience, cid: String): Boolean = when (aud.audienceType()) {
        IdentityAudienceType.CIRCLES -> cid in aud.circleIds
        IdentityAudienceType.SELECTED_PEOPLE -> aud.selectedUids.isNotEmpty()
        else -> false
    }

    // =========================================================================
    // B. HANDLES, PRIVATE/PUBLIC ACCOUNTS & BLOCKS
    // =========================================================================

    suspend fun claimOrChangeHandle(
        uid: String,
        oldHandle: String?,
        newHandleRaw: String,
        visibility: AccountVisibility,
        displayName: String,
        avatarColor: String
    ): Result<String> = runCatching {
        val clean = HandleValidator.normalize(newHandleRaw)
        val err = HandleValidator.validationError(clean)
        if (err != null) throw IllegalArgumentException(err)

        val oldClean = oldHandle?.let { HandleValidator.normalize(it) }?.takeIf { it.isNotBlank() && it != clean }
        val newRef = db.collection("handles").document(clean)
        val oldRef = oldClean?.let { db.collection("handles").document(it) }
        val userRef = db.collection("users").document(uid)

        db.runTransaction { tx ->
            val snap = tx.get(newRef)
            if (snap.exists() && snap.getString("uid") != uid) {
                throw IllegalStateException("Handle @$clean is already taken.")
            }
            tx.set(
                newRef,
                mapOf(
                    "uid" to uid,
                    "searchable" to (visibility == AccountVisibility.PUBLIC),
                    "displayName" to displayName.trim().ifBlank { "Member" }.take(60),
                    "avatarColor" to avatarColor.ifBlank { "#FF2E88" }
                )
            )
            if (oldRef != null) {
                val oldSnap = tx.get(oldRef)
                if (oldSnap.exists() && oldSnap.getString("uid") == uid) {
                    tx.delete(oldRef)
                }
            }
            tx.update(
                userRef,
                mapOf(
                    "handle" to clean,
                    "accountVisibility" to visibility.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        clean
    }

    suspend fun setAccountVisibility(
        uid: String,
        handle: String?,
        visibility: AccountVisibility,
        displayName: String,
        avatarColor: String
    ) {
        db.collection("users").document(uid).update(
            mapOf(
                "accountVisibility" to visibility.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (!handle.isNullOrBlank() && HandleValidator.isValid(handle)) {
            val clean = HandleValidator.normalize(handle)
            runCatching {
                db.collection("handles").document(clean).update(
                    mapOf(
                        "searchable" to (visibility == AccountVisibility.PUBLIC),
                        "displayName" to displayName.trim().ifBlank { "Member" }.take(60),
                        "avatarColor" to avatarColor.ifBlank { "#FF2E88" }
                    )
                ).await()
            }
        }
    }

    suspend fun findHandleExact(rawHandle: String): HandleRecord? {
        val clean = HandleValidator.normalize(rawHandle)
        if (!HandleValidator.isValid(clean)) return null
        val snap = runCatching { db.collection("handles").document(clean).get().await() }.getOrNull()
        if (snap == null || !snap.exists()) return null
        return snap.toObject(HandleRecord::class.java)
    }

    suspend fun searchPublicHandlesPrefix(prefixRaw: String): List<HandleRecord> {
        val clean = HandleValidator.normalize(prefixRaw)
        if (clean.isEmpty()) return emptyList()
        return runCatching {
            db.collection("handles")
                .whereEqualTo("searchable", true)
                .orderBy("__name__")
                .startAt(clean)
                .endAt(clean + "\uf8ff")
                .limit(20)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(HandleRecord::class.java) }
        }.getOrElse {
            Log.w(TAG, "searchPublicHandlesPrefix failed: ${it.message}")
            emptyList()
        }
    }

    suspend fun fetchPublicProfile(uid: String): PublicProfile? =
        runCatching {
            db.collection("publicProfiles").document(uid).get().await()
                .toObject(PublicProfile::class.java)
        }.getOrNull()

    fun observeBlockedUids(uid: String): Flow<Set<String>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("blocks")
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptySet())
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.map { it.id }?.toSet().orEmpty())
            }
        awaitClose { reg.remove() }
    }

    suspend fun blockUser(myUid: String, otherUid: String) {
        if (myUid == otherUid) return
        db.collection("users").document(myUid).collection("blocks").document(otherUid)
            .set(mapOf("blockedUid" to otherUid, "blockedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    suspend fun unblockUser(myUid: String, otherUid: String) {
        db.collection("users").document(myUid).collection("blocks").document(otherUid)
            .delete()
            .await()
    }

    // =========================================================================
    // C. DIRECT CIRCLE INVITATIONS
    // =========================================================================

    fun observeIncomingCircleInvites(myUid: String): Flow<List<DirectCircleInvite>> = callbackFlow {
        val reg = db.collection("users").document(myUid).collection("circleInvites")
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val nowMs = System.currentTimeMillis()
                val list = snap?.documents?.mapNotNull {
                    it.toObject(DirectCircleInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.filter { !it.isExpired(nowMs) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendDirectCircleInvite(
        circleId: String,
        circleName: String,
        fromUid: String,
        fromName: String,
        toUid: String,
        inviteCode: String = ""
    ) {
        val docId = DirectCircleInvite.deterministicId(circleId, fromUid)
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + DirectCircleInvite.EXPIRY_DAYS * 86_400_000L))
        val payload = mutableMapOf<String, Any>(
            "circleId" to circleId,
            "circleName" to circleName.take(60),
            "fromUid" to fromUid,
            "fromName" to fromName.take(60),
            "toUid" to toUid,
            "expiresAt" to expiresAt,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (AppConfig.isValidInviteCodeFormat(inviteCode)) {
            payload["inviteCode"] = inviteCode
        }
        db.collection("users").document(toUid).collection("circleInvites").document(docId)
            .set(payload)
            .await()
    }

    suspend fun declineDirectCircleInvite(myUid: String, inviteId: String) {
        db.collection("users").document(myUid).collection("circleInvites").document(inviteId)
            .delete()
            .await()
    }

    // =========================================================================
    // D. DISCOVER CIRCLES & REPORTS
    // =========================================================================

    suspend fun publishCircleDirectory(
        circleId: String,
        listed: Boolean,
        name: String,
        description: String,
        categories: List<String>,
        joinMode: CircleJoinMode,
        memberCount: Int,
        activeMembersCount: Int = 0,
        sprintWindow: String = "",
        avgStreakDays: Int = 0
    ) {
        val ref = db.collection("circleDirectory").document(circleId)
        if (!listed) {
            runCatching { ref.delete().await() }
            return
        }
        val payload = mutableMapOf<String, Any>(
            "name" to name.trim().take(60),
            "description" to description.trim().take(200),
            "categories" to categories.distinct().take(3),
            "joinMode" to joinMode.name,
            "memberCount" to memberCount.coerceIn(1, 50),
            "createdAt" to FieldValue.serverTimestamp(),
            "lastActiveAt" to FieldValue.serverTimestamp()
        )
        if (activeMembersCount > 0) payload["activeMembersCount"] = activeMembersCount.coerceIn(0, 50)
        if (sprintWindow.isNotBlank()) payload["sprintWindow"] = sprintWindow.trim().take(40)
        if (avgStreakDays > 0) payload["avgStreakDays"] = avgStreakDays.coerceIn(0, 5000)
        ref.set(payload).await()
    }

    suspend fun fetchCircleDirectoryEntry(circleId: String): CircleDirectoryEntry? =
        runCatching {
            val snap = db.collection("circleDirectory").document(circleId).get().await()
            if (!snap.exists()) null
            else snap.toObject(CircleDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()

    // =========================================================================
    // PHASE 4: FRIENDS LIST & MESSAGE REQUESTS
    // =========================================================================

    fun observeFriends(uid: String): Flow<List<com.example.data.model.FriendEntry>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("friends")
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(com.example.data.model.FriendEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addFriend(
        myUid: String,
        friendUid: String,
        displayName: String,
        handle: String,
        avatarColor: String
    ) {
        if (myUid == friendUid) return
        db.collection("users").document(myUid).collection("friends").document(friendUid)
            .set(
                mapOf(
                    "friendUid" to friendUid,
                    "displayName" to displayName.trim().ifBlank { "Member" }.take(60),
                    "handle" to handle.trim().take(20),
                    "avatarColor" to avatarColor.ifBlank { "#FF2E88" },
                    "addedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    suspend fun removeFriend(myUid: String, friendUid: String) {
        db.collection("users").document(myUid).collection("friends").document(friendUid)
            .delete().await()
    }

    fun observeMessageRequests(uid: String): Flow<List<com.example.data.model.MessageRequest>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("messageRequests")
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(com.example.data.model.MessageRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty().filter { it.status == "PENDING" }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendMessageRequest(
        toUid: String,
        fromUid: String,
        fromName: String,
        fromHandle: String,
        message: String
    ) {
        val cleanMsg = message.trim().take(280)
        if (cleanMsg.isEmpty() || toUid == fromUid) return
        db.collection("users").document(toUid).collection("messageRequests").document(fromUid)
            .set(
                mapOf(
                    "fromUid" to fromUid,
                    "fromName" to fromName.trim().ifBlank { "Member" }.take(60),
                    "fromHandle" to fromHandle.trim().take(20),
                    "message" to cleanMsg,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    suspend fun respondMessageRequest(myUid: String, fromUid: String, accept: Boolean) {
        db.collection("users").document(myUid).collection("messageRequests").document(fromUid)
            .update("status", if (accept) "ACCEPTED" else "DECLINED")
            .await()
    }

    suspend fun fetchCircleDirectoryPage(
        lastSnapshot: DocumentSnapshot? = null,
        modeFilter: CircleJoinMode? = null,
        categoryFilter: String = ""
    ): Pair<List<CircleDirectoryEntry>, DocumentSnapshot?> {
        var q: Query = db.collection("circleDirectory")
        if (categoryFilter.isNotBlank()) {
            q = q.whereArrayContains("categories", categoryFilter)
        } else if (modeFilter != null) {
            q = q.whereEqualTo("joinMode", modeFilter.name)
        }
        q = q.orderBy("lastActiveAt", Query.Direction.DESCENDING).limit(AppConfig.DISCOVERY_PAGE_SIZE)
        if (lastSnapshot != null) q = q.startAfter(lastSnapshot)
        val snap = runCatching { q.get().await() }.getOrNull() ?: return emptyList<CircleDirectoryEntry>() to null
        val list = snap.documents.mapNotNull {
            it.toObject(CircleDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        return list to snap.documents.lastOrNull()
    }

    suspend fun submitReport(
        reporterUid: String,
        targetType: String, // "CIRCLE" | "PERSON"
        targetId: String,
        reason: String,
        note: String = ""
    ) {
        val ref = db.collection("reports").document(UUID.randomUUID().toString())
        val payload = mutableMapOf<String, Any>(
            "targetType" to targetType,
            "targetId" to targetId,
            "reporterUid" to reporterUid,
            "reason" to reason.trim().ifBlank { "Inappropriate content" }.take(60),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (note.isNotBlank()) payload["note"] = note.trim().take(300)
        ref.set(payload).await()
    }
}
