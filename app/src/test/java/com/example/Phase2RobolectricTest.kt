package com.example

import com.example.data.model.IdentityPillar
import com.example.data.model.PublishedIdentity
import com.example.security.EncryptedPayloadCodec
import com.example.security.ZeroKnowledgeCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Phase2RobolectricTest {

    @Test
    fun publishedIdentityCodec_roundTripsWithCircleKey() {
        val cKey = ZeroKnowledgeCrypto.generateAesKey()
        val item = PublishedIdentity(
            ownerUid = "u1",
            currentStatement = "Staying steady",
            patternTags = listOf("calm"),
            desiredStatement = "Focused builder",
            pillars = listOf(IdentityPillar("p1", "Work", "WORK", "Ship weekly")),
            alignmentTrend = listOf(6, 7, 8),
            pillarEvidenceCount = mapOf("p1" to 5),
            visibleToUids = listOf("u2")
        )
        val enc = EncryptedPayloadCodec.encryptPublishedIdentity("c1", cKey, item)
        assertTrue(ZeroKnowledgeCrypto.isEncryptedPayload(enc))
        val dec = EncryptedPayloadCodec.decryptPublishedIdentity("c1", cKey, PublishedIdentity(enc = enc))
        assertEquals("Focused builder", dec.desiredStatement)
        assertEquals(listOf(6, 7, 8), dec.alignmentTrend)
        assertEquals(5, dec.pillarEvidenceCount["p1"])
        assertEquals(listOf("u2"), dec.visibleToUids)
    }
}
