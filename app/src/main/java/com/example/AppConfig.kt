package com.example

object AppConfig {
    /**
     * GitHub Releases URL for first-time sideload installs, invite messages, and fallback update checks.
     */
    const val GITHUB_RELEASES_URL = "https://github.com/vijaytn-in008/sprintCircle-accountability_app/releases/latest"

    fun isSafeHttpsUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        return trimmed.startsWith("https://", ignoreCase = true) &&
            trimmed.length in 12..1000 &&
            !trimmed.any { it.isWhitespace() }
    }

    /**
     * A day counts toward a member's active streak when completion rate >= 70%.
     */
    const val STREAK_THRESHOLD = 0.70

    /** Client-enforced multi-circle caps (documented in SECURITY.md). */
    const val MAX_CREATED_CIRCLES = 5
    const val MAX_JOINED_CIRCLES = 10
    const val MAX_CIRCLE_MEMBERS = 50

    /** Debounce window before publishing sanitized habit/reflection updates to circles. */
    const val PUBLISH_DEBOUNCE_MS = 1500L

    /** 6-character invite codes avoiding look-alike characters (O, 0, I, 1). */
    const val INVITE_CODE_LENGTH = 6
    const val INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val INVITE_LOOKALIKE_CHARS = "0O1I"
    const val DEFAULT_INVITE_MAX_USES = 10
    const val MAX_INVITE_USES = 50
    const val INVITE_EXPIRY_DAYS = 30L

    fun sanitizeInviteCodeInput(raw: String): String =
        raw.uppercase()
            .filter { it.isLetterOrDigit() }
            .take(INVITE_CODE_LENGTH)

    fun findLookalikeChars(code: String): Set<Char> =
        code.uppercase()
            .filter { it in INVITE_LOOKALIKE_CHARS }
            .toSet()

    fun isValidInviteCodeFormat(code: String): Boolean =
        code.length == INVITE_CODE_LENGTH && code.all { it in INVITE_CODE_ALPHABET }

    /** Default sprint window when creating a first sprint without PDF import. */
    const val DEFAULT_SPRINT_START = "2026-12-16"
    const val DEFAULT_SPRINT_END = "2026-12-31"
    const val DEFAULT_SPRINT_TITLE = "Dec 16 – Dec 31, 2026"

    // =========================================================================
    // FEATURE FLAGS (switch any optional feature off in one line)
    // =========================================================================
    const val ENABLE_PARTNER_INTERACTIONS = true
    const val ENABLE_VIEW_ONLY_TASK_SHARING = true
    const val ENABLE_HABIT_TEMPLATES = true
    const val ENABLE_DAY_CHEERS = true
    const val ENABLE_SCREEN_TIME_SHARING = true

    // =========================================================================
    // SPARK-PLAN FIRESTORE LISTENER LIMITS (prevents unbounded snapshot reads)
    // =========================================================================
    const val QUERY_LIMIT_SPRINTS = 50L
    const val QUERY_LIMIT_HABITS = 100L
    const val QUERY_LIMIT_DAYS = 120L
    const val QUERY_LIMIT_TODOS = 200L
    const val QUERY_LIMIT_CIRCLE_TODOS = 100L
    const val QUERY_LIMIT_SCHEDULE_EVENTS = 200L
    const val QUERY_LIMIT_GOALS = 100L
    const val QUERY_LIMIT_REVIEWS = 60L
    const val QUERY_LIMIT_SCREEN_TIME_DAYS = 90L
    const val QUERY_LIMIT_INTERACTIONS = 50L
    const val QUERY_LIMIT_GRANTS = 50L
    const val QUERY_LIMIT_CHEERS = 50L
    const val QUERY_LIMIT_INVITES = 50L
    const val QUERY_LIMIT_JOIN_REQUESTS = 50L
    const val QUERY_LIMIT_MY_CIRCLES = 20L
}
