package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

// =============================================================================
// SECTION A. IDENTITY AUDIENCE & PUBLIC PROFILE
// =============================================================================

enum class IdentityAudienceType(val label: String, val shortLabel: String) {
    ME_ONLY("Only me", "Only me"),
    SELECTED_PEOPLE("Selected people", "Selected"),
    CIRCLES("Circles", "Circles"),
    EVERYONE("Everyone (public)", "Public");

    companion object {
        fun fromRaw(raw: String?): IdentityAudienceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ME_ONLY
    }
}

@Keep
@IgnoreExtraProperties
data class IdentityAudience(
    val type: String = IdentityAudienceType.ME_ONLY.name,
    val selectedUids: List<String> = emptyList(),
    val circleIds: List<String> = emptyList()
) {
    fun audienceType(): IdentityAudienceType = IdentityAudienceType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class IdentitySharingSettings(
    val current: IdentityAudience = IdentityAudience(),
    val desiredAndPillars: IdentityAudience = IdentityAudience(),
    val progress: IdentityAudience = IdentityAudience()
) {
    // Note: "If I continue" and checkpoints have NO audience field — strictly ME_ONLY forever.
    fun hasAnyPublicField(): Boolean =
        current.audienceType() == IdentityAudienceType.EVERYONE ||
            desiredAndPillars.audienceType() == IdentityAudienceType.EVERYONE ||
            progress.audienceType() == IdentityAudienceType.EVERYONE

    fun hasAnyCircleShare(): Boolean =
        current.audienceType() in listOf(IdentityAudienceType.CIRCLES, IdentityAudienceType.SELECTED_PEOPLE) ||
            desiredAndPillars.audienceType() in listOf(IdentityAudienceType.CIRCLES, IdentityAudienceType.SELECTED_PEOPLE) ||
            progress.audienceType() in listOf(IdentityAudienceType.CIRCLES, IdentityAudienceType.SELECTED_PEOPLE)
}

@Keep
@IgnoreExtraProperties
data class PublishedIdentity(
    @DocumentId val id: String = "current",
    val ownerUid: String = "",
    val currentStatement: String = "",
    val patternTags: List<String> = emptyList(),
    val desiredStatement: String = "",
    val pillars: List<IdentityPillar> = emptyList(),
    val alignmentTrend: List<Int> = emptyList(),
    val pillarEvidenceCount: Map<String, Int> = emptyMap(),
    val visibleToUids: List<String> = emptyList(),
    val enc: String? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val uid: String = "",
    val handle: String = "",
    val displayName: String = "",
    val avatarColor: String = "#FF2E88",
    val currentStatement: String = "",
    val patternTags: List<String> = emptyList(),
    val desiredStatement: String = "",
    val pillars: List<Map<String, String>> = emptyList(),
    val alignmentTrend: List<Int> = emptyList(),
    val pillarEvidenceSummary: String = "",
    val currentStreak: Int? = null,
    val sprintsCompleted: Int? = null,
    val overallRatePercent: Int? = null,
    val topCategories: List<String> = emptyList(),
    val updatedAt: Timestamp? = null
)

// =============================================================================
// SECTION B. PRIVATE / PUBLIC ACCOUNTS, HANDLES & BLOCKS
// =============================================================================

enum class AccountVisibility(val label: String) {
    PRIVATE("Private"),
    PUBLIC("Public");

    companion object {
        fun fromRaw(raw: String?): AccountVisibility =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRIVATE
    }
}

object HandleValidator {
    private val REGEX = Regex("^[a-z0-9_]{3,20}$")

    fun normalize(raw: String): String =
        raw.trim().lowercase().removePrefix("@").filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(20)

    fun isValid(raw: String): Boolean {
        val clean = raw.trim().lowercase().removePrefix("@")
        return REGEX.matches(clean)
    }

    fun validationError(raw: String): String? {
        val clean = raw.trim().lowercase().removePrefix("@")
        return when {
            clean.length < 3 -> "Handle must be at least 3 characters."
            clean.length > 20 -> "Handle must be 20 characters or fewer."
            !REGEX.matches(clean) -> "Use only lowercase letters, numbers, and underscores."
            else -> null
        }
    }
}

@Keep
@IgnoreExtraProperties
data class HandleRecord(
    @DocumentId val handle: String = "",
    val uid: String = "",
    val searchable: Boolean = false,
    val displayName: String = "",
    val avatarColor: String = "#FF2E88"
)

// =============================================================================
// SECTION C. DIRECT CIRCLE INVITES
// =============================================================================

@Keep
@IgnoreExtraProperties
data class DirectCircleInvite(
    @DocumentId val id: String = "",
    val circleId: String = "",
    val circleName: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val inviteCode: String = "",
    val expiresAt: Timestamp? = null,
    val createdAt: Timestamp? = null
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAt?.toDate()?.time ?: return false
        return nowMs >= exp
    }

    companion object {
        const val EXPIRY_DAYS = 7L
        fun deterministicId(circleId: String, fromUid: String): String = "${circleId}_${fromUid}"
    }
}

// =============================================================================
// SECTION D. DISCOVER CIRCLES & REPORTS
// =============================================================================

enum class CircleJoinMode(val label: String) {
    OPEN("Open"),
    APPROVAL("Needs approval"),
    INVITE_ONLY("Invite only");

    companion object {
        fun fromRaw(raw: String?): CircleJoinMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INVITE_ONLY
    }
}

enum class CircleSizeFilter(val label: String) {
    ANY("Any size"),
    SMALL("2–5"),
    MEDIUM("6–15"),
    LARGE("16+")
}

@Keep
@IgnoreExtraProperties
data class CircleDirectoryEntry(
    @DocumentId val circleId: String = "",
    val name: String = "",
    val description: String = "",
    val categories: List<String> = emptyList(),
    val joinMode: String = CircleJoinMode.INVITE_ONLY.name,
    val memberCount: Int = 1,
    val activeMembersCount: Int = 0,
    val sprintWindow: String = "",
    val avgStreakDays: Int = 0,
    val createdAt: Timestamp? = null,
    val lastActiveAt: Timestamp? = null
) {
    fun mode(): CircleJoinMode = CircleJoinMode.fromRaw(joinMode)

    fun isActiveThisWeek(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastActiveAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: return false
        return (nowMs - last) <= 7L * 24L * 60L * 60L * 1000L
    }

    fun matches(
        query: String,
        modeFilter: CircleJoinMode?,
        categoryFilter: String,
        sizeFilter: CircleSizeFilter,
        activeThisWeekOnly: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val q = query.trim().lowercase()
        if (q.isNotEmpty() && !name.lowercase().contains(q) && !description.lowercase().contains(q)) return false
        if (modeFilter != null && mode() != modeFilter) return false
        if (categoryFilter.isNotBlank() && categoryFilter !in categories) return false
        val sizeOk = when (sizeFilter) {
            CircleSizeFilter.ANY -> true
            CircleSizeFilter.SMALL -> memberCount in 1..5
            CircleSizeFilter.MEDIUM -> memberCount in 6..15
            CircleSizeFilter.LARGE -> memberCount >= 16
        }
        if (!sizeOk) return false
        if (activeThisWeekOnly && !isActiveThisWeek(nowMs)) return false
        return true
    }
}

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val friendUid: String = "",
    val displayName: String = "",
    val handle: String = "",
    val avatarColor: String = "#FF2E88",
    val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageRequest(
    @DocumentId val fromUid: String = "",
    val fromName: String = "",
    val fromHandle: String = "",
    val message: String = "",
    val status: String = "PENDING", // PENDING | ACCEPTED | DECLINED
    val createdAt: Timestamp? = null
)

data class IdentityAudienceSummary(
    val sectionLabel: String,
    val audienceLabel: String,
    val reason: String,
    val isPublicPlaintext: Boolean = false
)

object IdentityVisibilityEvaluator {
    fun summarize(settings: IdentitySharingSettings): List<IdentityAudienceSummary> {
        fun row(title: String, aud: IdentityAudience): IdentityAudienceSummary {
            val type = aud.audienceType()
            return when (type) {
                IdentityAudienceType.ME_ONLY -> IdentityAudienceSummary(
                    title, "Only me", "Private and encrypted in your vault."
                )
                IdentityAudienceType.SELECTED_PEOPLE -> IdentityAudienceSummary(
                    title,
                    if (aud.selectedUids.isEmpty()) "No one selected" else "${aud.selectedUids.size} selected",
                    if (aud.selectedUids.isEmpty()) "Select at least one person from your circles." else "Encrypted with circle key; mutual sharing required."
                )
                IdentityAudienceType.CIRCLES -> IdentityAudienceSummary(
                    title,
                    if (aud.circleIds.isEmpty()) "No circles" else "${aud.circleIds.size} circle(s)",
                    if (aud.circleIds.isEmpty()) "Choose at least one circle." else "Encrypted with circle key; circle members only."
                )
                IdentityAudienceType.EVERYONE -> IdentityAudienceSummary(
                    title,
                    "Everyone (public)",
                    "Plaintext on publicProfiles — NOT end-to-end encrypted.",
                    isPublicPlaintext = true
                )
            }
        }
        return listOf(
            row("Who I am now", settings.current),
            row("Who I'm becoming & pillars", settings.desiredAndPillars),
            row("Progress & alignment trend", settings.progress),
            IdentityAudienceSummary("If I continue (1-year view)", "Only me", "Always private — no sharing option."),
            IdentityAudienceSummary("Checkpoints timeline", "Only me", "Always private — no sharing option.")
        )
    }
}
