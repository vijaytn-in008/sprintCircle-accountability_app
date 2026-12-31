package com.example.data.repository

import android.util.Log
import com.example.AppConfig
import com.example.data.model.IdentityCheckpoint
import com.example.data.model.IdentityPillar
import com.example.data.model.PersonalIdentity
import com.example.data.model.SprintDateUtils
import com.example.firebase.FirestoreErrorHandler
import com.example.firebase.OperationType
import com.example.security.EncryptedPayloadCodec
import com.example.security.VaultKeyManager
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val TAG = "IdentityRepo"

class IdentityRepository(
    private val db: FirebaseFirestore,
    private val vaultManager: VaultKeyManager
) {
    private fun docRef(uid: String) =
        db.collection("users").document(uid).collection("identity").document("current")

    fun observeIdentity(uid: String): Flow<PersonalIdentity> = callbackFlow {
        val reg = docRef(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "observeIdentity error: ${err.message}")
                trySend(PersonalIdentity())
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(PersonalIdentity())
                return@addSnapshotListener
            }
            val raw = snap.toObject(
                PersonalIdentity::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: PersonalIdentity()
            val vk = vaultManager.getVaultKey(uid)
            trySend(EncryptedPayloadCodec.decryptIdentity(uid, vk, raw))
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveIdentity(uid: String, identity: PersonalIdentity) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val clean = sanitizeIdentity(identity)
        val enc = EncryptedPayloadCodec.encryptIdentity(uid, vk, clean)
        try {
            docRef(uid).set(
                mapOf(
                    "enc" to enc,
                    "schemaVersion" to 1,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid/identity/current")
        }
    }

    suspend fun dismissTodayIdentityCard(uid: String, current: PersonalIdentity) {
        saveIdentity(uid, current.copy(todayCardDismissed = true))
    }

    companion object {
        fun sanitizeIdentity(identity: PersonalIdentity): PersonalIdentity =
            identity.copy(
                currentStatement = identity.currentStatement.trim().take(280),
                patternTags = identity.patternTags
                    .map { it.trim().take(32) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(PersonalIdentity.MAX_PATTERN_TAGS),
                ifContinueText = identity.ifContinueText.trim().take(600),
                desiredStatement = identity.desiredStatement.trim().take(280),
                pillars = identity.pillars
                    .map { p ->
                        IdentityPillar(
                            id = p.id.ifBlank { "pil_${UUID.randomUUID().toString().take(8)}" },
                            label = p.label.trim().take(40),
                            iconName = p.iconName.trim().ifBlank { "WORKOUT" },
                            why = p.why.trim().take(140)
                        )
                    }
                    .filter { it.label.isNotBlank() }
                    .take(PersonalIdentity.MAX_PILLARS),
                checkpoints = identity.checkpoints
                    .takeLast(PersonalIdentity.MAX_CHECKPOINTS)
                    .map { cp ->
                        IdentityCheckpoint(
                            id = cp.id.ifBlank { "cp_${UUID.randomUUID().toString().take(8)}" },
                            kind = if (cp.kind == "DESIRED") "DESIRED" else "CURRENT",
                            statement = cp.statement.trim().take(280),
                            savedAtIso = cp.savedAtIso.ifBlank { SprintDateUtils.todayIso() },
                            savedAtEpochMs = cp.savedAtEpochMs
                        )
                    }
            )
    }
}

/**
 * Opt-in AI reflection drafter reusing existing Firebase AI Logic plumbing.
 * Called ONLY on explicit user tap; sends only aggregate last-30-day stats (never raw journals/peer data).
 * Returns an editable draft — never saved automatically.
 */
object IdentityAiDraftHelper {
    data class ThirtyDayStats(
        val activeHabitsCount: Int,
        val completionPercent: Int,
        val streakDays: Int,
        val tasksDone: Int,
        val goalsCompleted: Int,
        val patternTags: List<String>
    )

    suspend fun draftIfContinue(stats: ThirtyDayStats): Result<String> {
        if (!AppConfig.ENABLE_IDENTITY_AI_DRAFT) {
            return Result.failure(IllegalStateException("AI drafts are currently disabled."))
        }
        return runCatching {
            val prompt = buildString {
                appendLine("Write a calm, grounded, 2-3 sentence first-person reflection starting with 'If I continue like this for a year...'")
                appendLine("Use ONLY these last-30-day personal stats (do not invent names, diseases, or dramatic claims):")
                appendLine("- Active habits: ${stats.activeHabitsCount}")
                appendLine("- 30-day completion rate: ${stats.completionPercent}%")
                appendLine("- Current streak: ${stats.streakDays} days")
                appendLine("- Tasks completed: ${stats.tasksDone}")
                appendLine("- Goals completed: ${stats.goalsCompleted}")
                if (stats.patternTags.isNotEmpty()) {
                    appendLine("- Self-described pattern tags: ${stats.patternTags.joinToString(", ")}")
                }
                appendLine("Keep it honest, supportive, specific to the numbers, and under 65 words.")
            }
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    temperature = 0.4f
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                }
            )
            val resp = model.generateContent(prompt)
            val text = resp.text?.trim().orEmpty()
            if (text.isBlank()) throw IllegalStateException("AI returned an empty draft. Please try again.")
            text.take(600)
        }
    }
}
