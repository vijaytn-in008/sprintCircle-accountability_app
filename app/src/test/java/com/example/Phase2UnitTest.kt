package com.example

import com.example.data.model.AccountVisibility
import com.example.data.model.CircleDirectoryEntry
import com.example.data.model.CircleJoinMode
import com.example.data.model.CircleSizeFilter
import com.example.data.model.DirectCircleInvite
import com.example.data.model.HandleValidator
import com.example.data.model.IdentityAudience
import com.example.data.model.IdentityAudienceType
import com.example.data.model.IdentitySharingSettings
import com.example.data.model.IdentityVisibilityEvaluator
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class Phase2UnitTest {

    @Test
    fun handleValidator_enforcesFormatAndNormalization() {
        assertTrue(HandleValidator.isValid("alice_123"))
        assertTrue(HandleValidator.isValid("@bob"))
        assertFalse(HandleValidator.isValid("ab"))
        assertFalse(HandleValidator.isValid("a".repeat(21)))
        assertFalse(HandleValidator.isValid("bad-name!"))
        assertEquals("alice_dev", HandleValidator.normalize("@Alice_Dev!"))
        assertEquals("alicedev", HandleValidator.normalize("@Alice Dev!"))
        assertNull(HandleValidator.validationError("valid_user_9"))
        assertNotNull(HandleValidator.validationError("x"))
    }

    @Test
    fun accountVisibility_defaultsToPrivate() {
        assertEquals(AccountVisibility.PRIVATE, AccountVisibility.fromRaw(null))
        assertEquals(AccountVisibility.PRIVATE, AccountVisibility.fromRaw("UNKNOWN"))
        assertEquals(AccountVisibility.PUBLIC, AccountVisibility.fromRaw("PUBLIC"))
    }

    @Test
    fun identityVisibilityEvaluator_keepsIfContinueAndCheckpointsPrivate() {
        val settings = IdentitySharingSettings(
            current = IdentityAudience(IdentityAudienceType.EVERYONE.name),
            desiredAndPillars = IdentityAudience(IdentityAudienceType.CIRCLES.name, circleIds = listOf("c1")),
            progress = IdentityAudience(IdentityAudienceType.ME_ONLY.name)
        )
        assertTrue(settings.hasAnyPublicField())
        val summary = IdentityVisibilityEvaluator.summarize(settings)
        assertEquals(5, summary.size)
        assertTrue(summary[0].isPublicPlaintext)
        assertFalse(summary[3].isPublicPlaintext)
        assertEquals("Only me", summary[3].audienceLabel)
        assertEquals("Only me", summary[4].audienceLabel)
    }

    @Test
    fun directInvite_deterministicIdAndExpiry() {
        assertEquals("c1_uA", DirectCircleInvite.deterministicId("c1", "uA"))
        val now = 1_800_000_000_000L
        val active = DirectCircleInvite(expiresAt = Timestamp(Date(now + 1000L)))
        val expired = DirectCircleInvite(expiresAt = Timestamp(Date(now - 1000L)))
        assertFalse(active.isExpired(now))
        assertTrue(expired.isExpired(now))
    }

    @Test
    fun circleDirectoryFilter_matchesModeCategorySizeAndActivity() {
        val now = 1_800_000_000_000L
        val recent = CircleDirectoryEntry(
            circleId = "c1",
            name = "Morning Runners",
            description = "5k daily squad",
            categories = listOf("WORKOUT"),
            joinMode = CircleJoinMode.OPEN.name,
            memberCount = 8,
            lastActiveAt = Timestamp(Date(now - 2 * 86_400_000L))
        )
        assertTrue(recent.matches("run", CircleJoinMode.OPEN, "WORKOUT", CircleSizeFilter.MEDIUM, true, now))
        assertFalse(recent.matches("study", null, "", CircleSizeFilter.ANY, false, now))
        assertFalse(recent.matches("", CircleJoinMode.APPROVAL, "", CircleSizeFilter.ANY, false, now))
        assertFalse(recent.matches("", null, "", CircleSizeFilter.LARGE, false, now))
    }
}
