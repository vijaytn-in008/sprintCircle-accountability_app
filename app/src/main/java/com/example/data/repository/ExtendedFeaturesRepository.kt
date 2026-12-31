package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AppUsageEntry
import com.example.data.model.CircleTodo
import com.example.data.model.DayCheer
import com.example.data.model.GoalMilestone
import com.example.data.model.GoalPeriodType
import com.example.data.model.PartnerInteraction
import com.example.data.model.PartnerInteractionKind
import com.example.data.model.PartnerInteractionStatus
import com.example.data.model.PeriodReview
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalScreenTime
import com.example.data.model.PersonalTodo
import com.example.data.model.PublishedGoal
import com.example.data.model.PublishedReview
import com.example.data.model.PublishedScheduleEvent
import com.example.data.model.PublishedScreenTimeApps
import com.example.data.model.PublishedScreenTimeTotal
import com.example.data.model.PublishedTodo
import com.example.data.model.ScheduleEvent
import com.example.data.model.ScheduleShareMode
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.model.ShareMode
import com.example.data.local.GuestExtendedSnapshot
import com.example.firebase.FirestoreErrorHandler
import com.example.firebase.OperationType
import com.example.security.EncryptedPayloadCodec
import com.example.security.VaultKeyManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "ExtendedRepo"

/**
 * Modular Firestore repository handling Prompts 2, 3, and 4 with Zero-Knowledge E2EE:
 * - Private & circle-shared To-dos, Schedule events (Busy/Free vs Full), Goals, and Period Reviews
 * - Explicit consent-gated Screen Time (separate totals & topApps subcollections)
 * - Leaderboard opt-in toggle and Day Cheers
 */
class ExtendedFeaturesRepository(context: Context) {

    // Always bind to the named Firestore database from firebase_applet_config.xml
    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    private val vaultManager: VaultKeyManager = VaultKeyManager.getInstance(context)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    // =========================================================================
    // 1. PRIVATE & CIRCLE-SHARED TO-DOS
    // =========================================================================

    fun observePersonalTodos(uid: String): Flow<List<PersonalTodo>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("todos")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observePersonalTodos error: ${err.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PersonalTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPersonalTodo(uid, vk, it) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addPersonalTodo(
        uid: String,
        title: String,
        dueDate: String?,
        visibleToCircle: Boolean = false,
        category: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        done: Boolean = false,
        identityPillarId: String = "",
        reminders: com.example.data.model.ItemReminderConfig? = null
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("todos").document()
        val model = PersonalTodo(
            id = ref.id,
            title = title.trim().take(140),
            dueDate = dueDate?.trim()?.ifBlank { null },
            done = done,
            visibleToCircle = visibleToCircle,
            category = category.trim().take(40),
            linkedGoalId = linkedGoalId.trim(),
            repeatType = repeatType,
            repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val enc = EncryptedPayloadCodec.encryptPersonalTodo(uid, vk, model)
        val payload = mapOf<String, Any>(
            "title" to "•",
            "done" to false,
            "enc" to enc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "users/$uid/todos/${ref.id}")
        }
    }

    suspend fun togglePersonalTodo(uid: String, todoId: String, done: Boolean) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("todos").document(todoId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptPersonalTodo(uid, vk, it) }
                ?: PersonalTodo(id = todoId)
            val updated = existing.copy(done = done)
            val enc = EncryptedPayloadCodec.encryptPersonalTodo(uid, vk, updated)
            ref.update(
                mapOf(
                    "done" to false,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/todos/$todoId")
        }
    }

    suspend fun updatePersonalTodo(
        uid: String,
        todoId: String,
        title: String,
        dueDate: String?,
        visibleToCircle: Boolean,
        category: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String? = null,
        reminders: com.example.data.model.ItemReminderConfig? = null
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("todos").document(todoId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptPersonalTodo(uid, vk, it) }
                ?: PersonalTodo(id = todoId)
            val updated = existing.copy(
                title = title.trim().take(140),
                dueDate = dueDate?.trim()?.ifBlank { null },
                visibleToCircle = visibleToCircle,
                category = category.trim().take(40),
                linkedGoalId = linkedGoalId.trim(),
                repeatType = repeatType,
                repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
                identityPillarId = identityPillarId ?: existing.identityPillarId,
                reminders = reminders ?: existing.reminders
            )
            val enc = EncryptedPayloadCodec.encryptPersonalTodo(uid, vk, updated)
            ref.update(
                mapOf(
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/todos/$todoId")
        }
    }

    suspend fun setPersonalTodoVisibleToCircle(uid: String, todoId: String, visible: Boolean) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("todos").document(todoId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptPersonalTodo(uid, vk, it) }
                ?: PersonalTodo(id = todoId)
            val updated = existing.copy(visibleToCircle = visible)
            val enc = EncryptedPayloadCodec.encryptPersonalTodo(uid, vk, updated)
            ref.update(
                mapOf(
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/todos/$todoId")
        }
    }

    suspend fun publishTodosToCircle(circleId: String, ownerUid: String, todos: List<PersonalTodo>) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId) ?: return
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("todos")
        val existingIds = runCatching { col.get().await().documents.map { it.id }.toSet() }.getOrDefault(emptySet())
        val sharedTodos = todos.filter { it.visibleToCircle }
        val activeIds = sharedTodos.map { it.id }.toSet()
        val batch = db.batch()
        (existingIds - activeIds).forEach { batch.delete(col.document(it)) }
        sharedTodos.forEach { t ->
            val model = PublishedTodo(
                id = t.id,
                ownerUid = ownerUid,
                title = t.title.take(140),
                dueDate = t.dueDate,
                done = t.done,
                category = t.category
            )
            val enc = EncryptedPayloadCodec.encryptPublishedTodo(circleId, cKey, model)
            val payload = mutableMapOf<String, Any>(
                "ownerUid" to ownerUid,
                "title" to "•",
                "done" to false,
                "enc" to enc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(col.document(t.id), payload)
        }
        runCatching { batch.commit().await() }
            .onFailure { Log.w(TAG, "publishTodosToCircle($circleId) failed: ${it.message}") }
    }

    suspend fun deletePublishedTodosFromCircle(circleId: String, ownerUid: String) {
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("todos")
        runCatching {
            val docs = col.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    fun observePeerPublishedTodos(circleId: String, peerUid: String): Flow<List<PublishedTodo>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid).collection("todos")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PublishedTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPublishedTodo(circleId, cKey, it) }
                    ?.sortedWith(compareBy<PublishedTodo> { it.done }.thenBy { it.dueDate ?: "9999-12-31" })
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun deletePersonalTodo(uid: String, todoId: String) {
        try {
            db.collection("users").document(uid).collection("todos").document(todoId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "users/$uid/todos/$todoId")
        }
    }

    fun observeCircleTodos(circleId: String): Flow<List<CircleTodo>> = callbackFlow {
        val reg = db.collection("circles").document(circleId).collection("todos")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observeCircleTodos error: ${err.message}")
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CircleTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptCircleTodo(circleId, cKey, it) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addCircleTodo(
        circleId: String,
        createdByUid: String,
        title: String,
        assigneeUid: String?,
        assigneeName: String?,
        dueDate: String?,
        category: String = ""
    ) {
        val cKey = vaultManager.getCircleKey(createdByUid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val ref = db.collection("circles").document(circleId).collection("todos").document()
        val model = CircleTodo(
            id = ref.id,
            title = title.trim().take(140),
            createdBy = createdByUid,
            assigneeUid = assigneeUid?.ifBlank { null },
            assigneeName = assigneeName?.trim()?.take(60)?.ifBlank { null },
            dueDate = dueDate?.trim()?.ifBlank { null },
            done = false,
            updatedBy = createdByUid,
            category = category.trim().take(40)
        )
        val enc = EncryptedPayloadCodec.encryptCircleTodo(circleId, cKey, model)
        val payload = mapOf<String, Any>(
            "title" to "•",
            "createdBy" to createdByUid,
            "done" to false,
            "updatedBy" to createdByUid,
            "enc" to enc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "circles/$circleId/todos/${ref.id}")
        }
    }

    suspend fun updateCircleTodo(
        circleId: String,
        todoId: String,
        uid: String,
        title: String,
        assigneeUid: String?,
        assigneeName: String?,
        dueDate: String?,
        category: String = ""
    ) {
        val cKey = vaultManager.getCircleKey(uid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val ref = db.collection("circles").document(circleId).collection("todos").document(todoId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(CircleTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptCircleTodo(circleId, cKey, it) }
                ?: CircleTodo(id = todoId, createdBy = uid)
            val updated = existing.copy(
                title = title.trim().take(140),
                assigneeUid = assigneeUid?.ifBlank { null },
                assigneeName = assigneeName?.trim()?.take(60)?.ifBlank { null },
                dueDate = dueDate?.trim()?.ifBlank { null },
                category = category.trim().take(40),
                updatedBy = uid
            )
            val enc = EncryptedPayloadCodec.encryptCircleTodo(circleId, cKey, updated)
            ref.update(
                mapOf(
                    "updatedBy" to uid,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/todos/$todoId")
        }
    }

    suspend fun toggleCircleTodo(circleId: String, todoId: String, uid: String, done: Boolean) {
        val cKey = vaultManager.getCircleKey(uid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val ref = db.collection("circles").document(circleId).collection("todos").document(todoId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(CircleTodo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptCircleTodo(circleId, cKey, it) }
                ?: CircleTodo(id = todoId)
            val updated = existing.copy(done = done, updatedBy = uid)
            val enc = EncryptedPayloadCodec.encryptCircleTodo(circleId, cKey, updated)
            ref.update(
                mapOf(
                    "done" to false,
                    "updatedBy" to uid,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/todos/$todoId")
        }
    }

    suspend fun deleteCircleTodo(circleId: String, todoId: String) {
        try {
            db.collection("circles").document(circleId).collection("todos").document(todoId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "circles/$circleId/todos/$todoId")
        }
    }

    // =========================================================================
    // 2. SCHEDULE EVENTS (PRIVATE SOURCE OF TRUTH + BUSY/FULL SANITIZED PUBLISH)
    // =========================================================================

    fun observePersonalScheduleEvents(uid: String): Flow<List<ScheduleEvent>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("scheduleEvents")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observePersonalScheduleEvents error: ${err.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(ScheduleEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptScheduleEvent(uid, vk, it) }
                    ?.sortedWith(compareBy<ScheduleEvent> { it.date }.thenBy { it.startMinute })
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addScheduleEvent(
        uid: String,
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String = "",
        linkedTodoId: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String = "",
        reminders: com.example.data.model.ItemReminderConfig? = null
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("scheduleEvents").document()
        val safeStart = startMinute.coerceIn(0, 1425)
        val safeEnd = endMinute.coerceIn(safeStart + 15, 1440)
        val model = ScheduleEvent(
            id = ref.id,
            title = title.trim().take(120),
            date = date,
            startMinute = safeStart,
            endMinute = safeEnd,
            notes = notes.trim().take(300),
            category = category.trim().take(40),
            linkedTodoId = linkedTodoId.trim(),
            linkedGoalId = linkedGoalId.trim(),
            repeatType = repeatType,
            repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val enc = EncryptedPayloadCodec.encryptScheduleEvent(uid, vk, model)
        val payload = mapOf(
            "title" to "•",
            "date" to "1970-01-01",
            "startMinute" to 0,
            "endMinute" to 15,
            "notes" to "",
            "enc" to enc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "users/$uid/scheduleEvents/${ref.id}")
        }
    }

    suspend fun updateScheduleEvent(
        uid: String,
        eventId: String,
        title: String,
        date: String,
        startMinute: Int,
        endMinute: Int,
        notes: String,
        category: String = "",
        linkedTodoId: String = "",
        linkedGoalId: String = "",
        repeatType: String = com.example.data.model.RepeatType.ONCE.name,
        repeatDays: List<Int> = emptyList(),
        identityPillarId: String? = null,
        reminders: com.example.data.model.ItemReminderConfig? = null
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("scheduleEvents").document(eventId)
        val safeStart = startMinute.coerceIn(0, 1425)
        val safeEnd = endMinute.coerceIn(safeStart + 15, 1440)
        try {
            val snap = runCatching { ref.get().await() }.getOrNull()
            val existing = snap?.toObject(ScheduleEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptScheduleEvent(uid, vk, it) }
            val model = ScheduleEvent(
                id = eventId,
                title = title.trim().take(120),
                date = date,
                startMinute = safeStart,
                endMinute = safeEnd,
                notes = notes.trim().take(300),
                category = category.trim().take(40),
                linkedTodoId = linkedTodoId.trim(),
                linkedGoalId = linkedGoalId.trim(),
                repeatType = repeatType,
                repeatDays = repeatDays.filter { it in 1..7 }.distinct().sorted(),
                identityPillarId = identityPillarId ?: existing?.identityPillarId.orEmpty(),
                reminders = reminders ?: existing?.reminders
            )
            val enc = EncryptedPayloadCodec.encryptScheduleEvent(uid, vk, model)
            ref.update(
                mapOf(
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/scheduleEvents/$eventId")
        }
    }

    suspend fun deleteScheduleEvent(uid: String, eventId: String) {
        try {
            db.collection("users").document(uid).collection("scheduleEvents").document(eventId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "users/$uid/scheduleEvents/$eventId")
        }
    }

    suspend fun publishScheduleToCircle(
        circleId: String,
        ownerUid: String,
        mode: ScheduleShareMode,
        events: List<ScheduleEvent>
    ) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId) ?: return
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("schedule")
        val existingIds = runCatching { col.get().await().documents.map { it.id }.toSet() }.getOrDefault(emptySet())
        val activeIds = events.map { it.id }.toSet()

        val batch = db.batch()
        (existingIds - activeIds).forEach { staleId -> batch.delete(col.document(staleId)) }

        val busyOnly = mode == ScheduleShareMode.BUSY_ONLY
        events.forEach { ev ->
            val model = PublishedScheduleEvent(
                id = ev.id,
                ownerUid = ownerUid,
                title = if (busyOnly) "Busy" else ev.title.take(120),
                date = ev.date,
                startMinute = ev.startMinute,
                endMinute = ev.endMinute,
                notes = if (busyOnly) "" else ev.notes.take(300),
                busyOnly = busyOnly,
                category = if (busyOnly) "" else ev.category
            )
            val enc = EncryptedPayloadCodec.encryptPublishedScheduleEvent(circleId, cKey, model)
            batch.set(
                col.document(ev.id),
                mapOf(
                    "ownerUid" to ownerUid,
                    "title" to "•",
                    "date" to "1970-01-01",
                    "startMinute" to 0,
                    "endMinute" to 15,
                    "notes" to "",
                    "busyOnly" to true,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        runCatching { batch.commit().await() }
            .onFailure { Log.w(TAG, "publishScheduleToCircle($circleId) failed: ${it.message}") }
    }

    suspend fun deletePublishedScheduleFromCircle(circleId: String, ownerUid: String) {
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("schedule")
        runCatching {
            val docs = col.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    fun observePeerPublishedSchedule(circleId: String, peerUid: String): Flow<List<PublishedScheduleEvent>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid).collection("schedule")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PublishedScheduleEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPublishedScheduleEvent(circleId, cKey, it) }
                    ?.sortedWith(compareBy<PublishedScheduleEvent> { it.date }.thenBy { it.startMinute })
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // =========================================================================
    // 3. WEEKLY & MONTHLY GOALS + END-OF-PERIOD REVIEWS
    // =========================================================================

    fun observePersonalGoals(uid: String): Flow<List<PersonalGoal>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("goals")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observePersonalGoals error: ${err.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PersonalGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPersonalGoal(uid, vk, it) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addGoal(
        uid: String,
        title: String,
        periodType: GoalPeriodType,
        periodKey: String,
        description: String = "",
        dueDate: String? = null,
        reminderDaysBefore: Int = 3,
        actionStep: String = "",
        milestones: List<GoalMilestone> = emptyList(),
        category: String = "",
        initialProgress: Int = 0,
        horizon: String = com.example.data.model.GoalHorizon.SHORT_TERM.name,
        targetDate: String? = null,
        parentGoalId: String = "",
        identityPillarId: String = "",
        reminders: com.example.data.model.ItemReminderConfig? = null
    ): String {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("goals").document()
        val model = PersonalGoal(
            id = ref.id,
            title = title.trim().take(140),
            periodType = periodType.name,
            periodKey = periodKey,
            progress = initialProgress.coerceIn(0, 100),
            category = category.trim().take(40),
            description = description.trim().take(300),
            dueDate = dueDate?.trim()?.ifBlank { null },
            reminderDaysBefore = reminderDaysBefore.coerceIn(0, 14),
            actionStep = actionStep.trim().take(140),
            milestones = milestones,
            horizon = com.example.data.model.GoalHorizon.fromRaw(horizon).name,
            targetDate = targetDate?.trim()?.ifBlank { null },
            parentGoalId = parentGoalId.trim(),
            identityPillarId = identityPillarId.trim(),
            reminders = reminders
        )
        val enc = EncryptedPayloadCodec.encryptPersonalGoal(uid, vk, model.copy(progress = model.effectiveProgress()))
        val payload = mapOf(
            "title" to "•",
            "periodType" to GoalPeriodType.WEEKLY.name,
            "periodKey" to "0000",
            "progress" to 0,
            "enc" to enc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "users/$uid/goals/${ref.id}")
        }
        return ref.id
    }

    suspend fun updateGoal(uid: String, updatedGoal: PersonalGoal) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("goals").document(updatedGoal.id)
        try {
            val clean = updatedGoal.copy(
                title = updatedGoal.title.trim().take(140),
                category = updatedGoal.category.trim().take(40),
                description = updatedGoal.description.trim().take(300),
                dueDate = updatedGoal.dueDate?.trim()?.ifBlank { null },
                reminderDaysBefore = updatedGoal.reminderDaysBefore.coerceIn(0, 14),
                actionStep = updatedGoal.actionStep.trim().take(140),
                progress = updatedGoal.effectiveProgress()
            )
            val enc = EncryptedPayloadCodec.encryptPersonalGoal(uid, vk, clean)
            ref.update(
                mapOf(
                    "progress" to 0,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/goals/${updatedGoal.id}")
        }
    }

    suspend fun updateGoalProgress(uid: String, goalId: String, progress: Int) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val ref = db.collection("users").document(uid).collection("goals").document(goalId)
        try {
            val snap = ref.get().await()
            val existing = snap.toObject(PersonalGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { EncryptedPayloadCodec.decryptPersonalGoal(uid, vk, it) }
                ?: PersonalGoal(id = goalId)
            val updated = existing.copy(progress = progress.coerceIn(0, 100))
            val enc = EncryptedPayloadCodec.encryptPersonalGoal(uid, vk, updated)
            ref.update(
                mapOf(
                    "progress" to 0,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid/goals/$goalId")
        }
    }

    suspend fun deleteGoal(uid: String, goalId: String) {
        try {
            db.collection("users").document(uid).collection("goals").document(goalId).delete().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "users/$uid/goals/$goalId")
        }
    }

    fun observePersonalReviews(uid: String): Flow<List<PeriodReview>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("reviews")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observePersonalReviews error: ${err.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PeriodReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPeriodReview(uid, vk, it) }
                    ?.sortedByDescending { it.periodKey }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun savePeriodReview(
        uid: String,
        periodType: GoalPeriodType,
        periodKey: String,
        wins: String,
        misses: String,
        nextFocus: String,
        energyScore: Int? = null,
        lesson: String = "",
        identityAlignmentScore: Int? = null
    ) {
        val vk = vaultManager.getVaultKey(uid)
            ?: throw IllegalStateException("Unlock or restore your encryption vault first.")
        val docId = "${periodType.name.lowercase()}_$periodKey"
        val ref = db.collection("users").document(uid).collection("reviews").document(docId)
        val existingSnap = runCatching { ref.get().await() }.getOrNull()
        val model = PeriodReview(
            id = docId,
            periodType = periodType.name,
            periodKey = periodKey,
            wins = wins.trim().take(600),
            misses = misses.trim().take(600),
            nextFocus = nextFocus.trim().take(600),
            energyScore = energyScore?.coerceIn(1, 10),
            lesson = lesson.trim().take(400),
            identityAlignmentScore = identityAlignmentScore?.coerceIn(1, 10)
        )
        val enc = EncryptedPayloadCodec.encryptPeriodReview(uid, vk, model)
        val payload = mutableMapOf<String, Any>(
            "periodType" to GoalPeriodType.WEEKLY.name,
            "periodKey" to "0000",
            "wins" to "",
            "misses" to "",
            "nextFocus" to "",
            "enc" to enc,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingSnap?.exists() == true && existingSnap.getTimestamp("createdAt") != null) {
            payload["createdAt"] = existingSnap.getTimestamp("createdAt")!!
        } else {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid/reviews/$docId")
        }
    }

    suspend fun publishGoalsToCircle(circleId: String, ownerUid: String, goals: List<PersonalGoal>) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId) ?: return
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("goals")
        val existingIds = runCatching { col.get().await().documents.map { it.id }.toSet() }.getOrDefault(emptySet())
        val activeIds = goals.map { it.id }.toSet()
        val batch = db.batch()
        (existingIds - activeIds).forEach { batch.delete(col.document(it)) }
        goals.forEach { g ->
            val model = PublishedGoal(
                id = g.id,
                ownerUid = ownerUid,
                title = g.title.take(140),
                periodType = g.periodType,
                periodKey = g.periodKey,
                progress = g.effectiveProgress(),
                category = g.category,
                description = g.description.take(300),
                dueDate = g.dueDate,
                reminderDaysBefore = g.reminderDaysBefore.coerceIn(0, 14),
                actionStep = g.actionStep.take(140),
                milestones = g.milestones
            )
            val enc = EncryptedPayloadCodec.encryptPublishedGoal(circleId, cKey, model)
            batch.set(
                col.document(g.id),
                mapOf(
                    "ownerUid" to ownerUid,
                    "title" to "•",
                    "periodType" to GoalPeriodType.WEEKLY.name,
                    "periodKey" to "0000",
                    "progress" to 0,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        runCatching { batch.commit().await() }
    }

    suspend fun deletePublishedGoalsFromCircle(circleId: String, ownerUid: String) {
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("goals")
        runCatching {
            val docs = col.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    suspend fun publishReviewsToCircle(circleId: String, ownerUid: String, reviews: List<PeriodReview>) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId) ?: return
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("reviews")
        val existingIds = runCatching { col.get().await().documents.map { it.id }.toSet() }.getOrDefault(emptySet())
        val activeIds = reviews.map { it.id }.toSet()
        val batch = db.batch()
        (existingIds - activeIds).forEach { batch.delete(col.document(it)) }
        reviews.forEach { r ->
            val model = PublishedReview(
                id = r.id,
                ownerUid = ownerUid,
                periodType = r.periodType,
                periodKey = r.periodKey,
                wins = r.wins.take(600),
                misses = r.misses.take(600),
                nextFocus = r.nextFocus.take(600),
                energyScore = r.energyScore?.coerceIn(1, 10),
                lesson = r.lesson.take(400)
            )
            val enc = EncryptedPayloadCodec.encryptPublishedReview(circleId, cKey, model)
            batch.set(
                col.document(r.id),
                mapOf(
                    "ownerUid" to ownerUid,
                    "periodType" to GoalPeriodType.WEEKLY.name,
                    "periodKey" to "0000",
                    "wins" to "",
                    "misses" to "",
                    "nextFocus" to "",
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        runCatching { batch.commit().await() }
    }

    suspend fun deletePublishedReviewsFromCircle(circleId: String, ownerUid: String) {
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("reviews")
        runCatching {
            val docs = col.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    fun observePeerPublishedGoals(circleId: String, peerUid: String): Flow<List<PublishedGoal>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid).collection("goals")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PublishedGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPublishedGoal(circleId, cKey, it) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePeerPublishedReviews(circleId: String, peerUid: String): Flow<List<PublishedReview>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid).collection("reviews")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PublishedReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPublishedReview(circleId, cKey, it) }
                    ?.sortedByDescending { it.periodKey }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // =========================================================================
    // 4. EXTENDED CIRCLE MEMBER SHARING & LEADERBOARD OPT-IN
    // =========================================================================

    suspend fun updateExtendedCircleSharing(
        circleId: String,
        uid: String,
        shareGoals: ShareMode,
        shareGoalsWith: List<String>,
        shareReviews: ShareMode,
        shareReviewsWith: List<String>,
        shareTasks: ShareMode,
        shareTasksWith: List<String>,
        shareSchedule: ScheduleShareMode,
        shareScheduleAudience: ShareMode,
        shareScheduleWith: List<String>
    ) {
        try {
            db.collection("circles").document(circleId)
                .collection("members").document(uid)
                .update(
                    mapOf(
                        "shareGoals" to shareGoals.name,
                        "shareGoalsWith" to if (shareGoals == ShareMode.SELECTED) shareGoalsWith.distinct().take(50) else emptyList(),
                        "shareReviews" to shareReviews.name,
                        "shareReviewsWith" to if (shareReviews == ShareMode.SELECTED) shareReviewsWith.distinct().take(50) else emptyList(),
                        "shareTasks" to shareTasks.name,
                        "shareTasksWith" to if (shareTasks == ShareMode.SELECTED) shareTasksWith.distinct().take(50) else emptyList(),
                        "shareSchedule" to shareSchedule.name,
                        "shareScheduleAudience" to if (shareSchedule == ScheduleShareMode.NONE) ShareMode.NONE.name else shareScheduleAudience.name,
                        "shareScheduleWith" to if (shareSchedule != ScheduleShareMode.NONE && shareScheduleAudience == ShareMode.SELECTED) {
                            shareScheduleWith.distinct().take(50)
                        } else emptyList(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/members/$uid")
        }
    }

    suspend fun setLeaderboardOptIn(circleId: String, uid: String, optIn: Boolean) {
        try {
            db.collection("circles").document(circleId)
                .collection("members").document(uid)
                .update(
                    mapOf(
                        "leaderboardOptIn" to optIn,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/members/$uid")
        }
    }

    // =========================================================================
    // 5. OPT-IN SCREEN TIME WITH EXPLICIT CONSENT GRANTS (PROMPT 3)
    // =========================================================================

    fun observePersonalScreenTime(uid: String): Flow<Map<String, PersonalScreenTime>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("screenTime")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observePersonalScreenTime error: ${err.message}")
                    return@addSnapshotListener
                }
                val vk = vaultManager.getVaultKey(uid)
                val map = snap?.documents?.mapNotNull {
                    it.toObject(PersonalScreenTime::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPersonalScreenTime(uid, vk, it) }
                    ?.associateBy { it.date.ifBlank { it.id } }
                    .orEmpty()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }

    suspend fun savePersonalScreenTime(uid: String, record: PersonalScreenTime) {
        val vk = vaultManager.getVaultKey(uid) ?: return
        val cleanRecord = record.copy(
            totalMinutes = record.totalMinutes.coerceIn(0, 1440),
            topApps = record.topApps.take(10).map { app ->
                AppUsageEntry(
                    appName = app.appName.take(40),
                    packageName = app.packageName.take(120),
                    minutes = app.minutes.coerceIn(0, 1440)
                )
            }
        )
        val enc = EncryptedPayloadCodec.encryptPersonalScreenTime(uid, vk, cleanRecord)
        try {
            db.collection("users").document(uid).collection("screenTime").document(record.date)
                .set(
                    mapOf(
                        "date" to record.date,
                        "totalMinutes" to 0,
                        "topApps" to emptyList<Map<String, Any>>(),
                        "enc" to enc,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid/screenTime/${record.date}")
        }
    }

    fun observeScreenTimeGrantsAsOwner(circleId: String, myUid: String): Flow<List<ScreenTimeGrant>> = callbackFlow {
        val reg = db.collection("circles").document(circleId).collection("screenTimeGrants")
            .whereEqualTo("ownerUid", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(ScreenTimeGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeScreenTimeGrantsAsViewer(circleId: String, myUid: String): Flow<List<ScreenTimeGrant>> = callbackFlow {
        val reg = db.collection("circles").document(circleId).collection("screenTimeGrants")
            .whereEqualTo("viewerUid", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(ScreenTimeGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Request to view [targetOwnerUid]'s screen time inside [circleId].
     * If [shareMineToo] is true, ALSO atomically grants [myUid]'s own screen time to [targetOwnerUid]
     * at [myShareLevel] (since [myUid] is the data owner of their own screen time).
     */
    suspend fun requestScreenTimeAccess(
        circleId: String,
        myUid: String,
        myName: String,
        targetOwnerUid: String,
        targetOwnerName: String,
        shareMineToo: Boolean,
        myShareLevel: ScreenTimeLevel
    ) {
        val col = db.collection("circles").document(circleId).collection("screenTimeGrants")
        val requestDocId = ScreenTimeGrant.docId(ownerUid = targetOwnerUid, viewerUid = myUid)
        val existingReq = runCatching { col.document(requestDocId).get().await() }.getOrNull()

        val batch = db.batch()
        if (existingReq?.exists() == true) {
            val prevStatus = existingReq.getString("status")
            if (prevStatus == ScreenTimeGrantStatus.DECLINED.name || prevStatus == ScreenTimeGrantStatus.REVOKED.name) {
                batch.update(
                    col.document(requestDocId),
                    mapOf(
                        "status" to ScreenTimeGrantStatus.PENDING.name,
                        "requesterUid" to myUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        } else {
            batch.set(
                col.document(requestDocId),
                mapOf(
                    "ownerUid" to targetOwnerUid,
                    "viewerUid" to myUid,
                    "requesterUid" to myUid,
                    "ownerName" to targetOwnerName.take(60),
                    "viewerName" to myName.take(60),
                    "status" to ScreenTimeGrantStatus.PENDING.name,
                    "level" to ScreenTimeLevel.TOTAL_ONLY.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (shareMineToo) {
            val reciprocalDocId = ScreenTimeGrant.docId(ownerUid = myUid, viewerUid = targetOwnerUid)
            val existingRecip = runCatching { col.document(reciprocalDocId).get().await() }.getOrNull()
            if (existingRecip?.exists() == true) {
                batch.update(
                    col.document(reciprocalDocId),
                    mapOf(
                        "status" to ScreenTimeGrantStatus.ACCEPTED.name,
                        "level" to myShareLevel.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    col.document(reciprocalDocId),
                    mapOf(
                        "ownerUid" to myUid,
                        "viewerUid" to targetOwnerUid,
                        "requesterUid" to myUid,
                        "ownerName" to myName.take(60),
                        "viewerName" to targetOwnerName.take(60),
                        "status" to ScreenTimeGrantStatus.ACCEPTED.name,
                        "level" to myShareLevel.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }

        try {
            batch.commit().await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "circles/$circleId/screenTimeGrants/$requestDocId")
        }
    }

    suspend fun respondToScreenTimeGrant(
        circleId: String,
        grantId: String,
        status: ScreenTimeGrantStatus,
        level: ScreenTimeLevel
    ) {
        try {
            db.collection("circles").document(circleId)
                .collection("screenTimeGrants").document(grantId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "level" to level.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/screenTimeGrants/$grantId")
        }
    }

    suspend fun publishScreenTimeToCircle(
        circleId: String,
        ownerUid: String,
        record: PersonalScreenTime,
        publishApps: Boolean
    ) {
        val cKey = vaultManager.getCircleKey(ownerUid, circleId) ?: return
        val pubRef = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)

        val totalModel = PublishedScreenTimeTotal(
            id = record.date,
            ownerUid = ownerUid,
            date = record.date,
            totalMinutes = record.totalMinutes.coerceIn(0, 1440)
        )
        val totalEnc = EncryptedPayloadCodec.encryptPublishedScreenTimeTotal(circleId, cKey, totalModel)

        val batch = db.batch()
        batch.set(
            pubRef.collection("screenTime").document(record.date),
            mapOf(
                "ownerUid" to ownerUid,
                "date" to record.date,
                "totalMinutes" to 0,
                "enc" to totalEnc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (publishApps) {
            val cleanApps = record.topApps.take(10).map { app ->
                AppUsageEntry(
                    appName = app.appName.take(40),
                    packageName = app.packageName.take(120),
                    minutes = app.minutes.coerceIn(0, 1440)
                )
            }
            val appsModel = PublishedScreenTimeApps(
                id = record.date,
                ownerUid = ownerUid,
                date = record.date,
                topApps = cleanApps
            )
            val appsEnc = EncryptedPayloadCodec.encryptPublishedScreenTimeApps(circleId, cKey, appsModel)
            batch.set(
                pubRef.collection("screenTimeApps").document(record.date),
                mapOf(
                    "ownerUid" to ownerUid,
                    "date" to record.date,
                    "topApps" to emptyList<Map<String, Any>>(),
                    "enc" to appsEnc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        runCatching { batch.commit().await() }
            .onFailure { Log.w(TAG, "publishScreenTimeToCircle($circleId) failed: ${it.message}") }
    }

    suspend fun deletePublishedScreenTimeAppsFromCircle(circleId: String, ownerUid: String) {
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("screenTimeApps")
        runCatching {
            val docs = col.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    suspend fun deleteAllPublishedScreenTimeFromCircle(circleId: String, ownerUid: String) {
        deletePublishedScreenTimeAppsFromCircle(circleId, ownerUid)
        val col = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid).collection("screenTime")
        runCatching {
            val docs = col.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    fun observePeerScreenTimeTotal(circleId: String, peerUid: String, date: String): Flow<PublishedScreenTimeTotal?> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid)
            .collection("screenTime").document(date)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val item = snap?.toObject(PublishedScreenTimeTotal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.let { EncryptedPayloadCodec.decryptPublishedScreenTimeTotal(circleId, cKey, it) }
                trySend(item)
            }
        awaitClose { reg.remove() }
    }

    fun observePeerScreenTimeApps(circleId: String, peerUid: String, date: String): Flow<PublishedScreenTimeApps?> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(peerUid)
            .collection("screenTimeApps").document(date)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val item = snap?.toObject(PublishedScreenTimeApps::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.let { EncryptedPayloadCodec.decryptPublishedScreenTimeApps(circleId, cKey, it) }
                trySend(item)
            }
        awaitClose { reg.remove() }
    }

    // =========================================================================
    // 6. DAY CHEERS (PROMPT 4 — ONLY ON DAYS THE CHEERER IS ALLOWED TO SEE)
    // =========================================================================

    fun observeDayCheers(circleId: String, ownerUid: String, date: String): Flow<List<DayCheer>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)
            .collection("days").document(date)
            .collection("cheers")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid.orEmpty()
                val cKey = if (uid.isNotBlank()) vaultManager.getCircleKey(uid, circleId) else null
                val list = snap?.documents?.mapNotNull {
                    it.toObject(DayCheer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptDayCheer(circleId, cKey, it) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendDayCheer(
        circleId: String,
        ownerUid: String,
        date: String,
        cheererUid: String,
        cheererName: String,
        emoji: String
    ) {
        val cKey = vaultManager.getCircleKey(cheererUid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val cheerModel = DayCheer(
            id = cheererUid,
            ownerUid = ownerUid,
            date = date,
            cheererUid = cheererUid,
            cheererName = cheererName.trim().ifBlank { "Member" }.take(60),
            emoji = emoji.take(16)
        )
        val enc = EncryptedPayloadCodec.encryptDayCheer(circleId, cKey, cheerModel)
        val ref = db.collection("circles").document(circleId)
            .collection("published").document(ownerUid)
            .collection("days").document(date)
            .collection("cheers").document(cheererUid)
        try {
            ref.set(
                mapOf(
                    "ownerUid" to ownerUid,
                    "date" to date,
                    "cheererUid" to cheererUid,
                    "cheererName" to "Member",
                    "emoji" to "•",
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "circles/$circleId/published/$ownerUid/days/$date/cheers/$cheererUid")
        }
    }

    suspend fun removeDayCheer(circleId: String, ownerUid: String, date: String, cheererUid: String) {
        runCatching {
            db.collection("circles").document(circleId)
                .collection("published").document(ownerUid)
                .collection("days").document(date)
                .collection("cheers").document(cheererUid)
                .delete().await()
        }
    }

    // =========================================================================
    // 6B. ACCOUNTABILITY PARTNER PRESET NUDGES & QUICK Q&A (E2EE)
    // =========================================================================

    fun observeIncomingInteractions(circleId: String, myUid: String): Flow<List<PartnerInteraction>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("interactions")
            .whereEqualTo("recipientUid", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val cKey = vaultManager.getCircleKey(myUid, circleId)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PartnerInteraction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPartnerInteraction(circleId, cKey, it) }
                    ?.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeSentInteractions(circleId: String, myUid: String): Flow<List<PartnerInteraction>> = callbackFlow {
        val reg = db.collection("circles").document(circleId)
            .collection("interactions")
            .whereEqualTo("senderUid", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val cKey = vaultManager.getCircleKey(myUid, circleId)
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PartnerInteraction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }?.map { EncryptedPayloadCodec.decryptPartnerInteraction(circleId, cKey, it) }
                    ?.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendPartnerInteraction(
        circleId: String,
        senderUid: String,
        senderName: String,
        recipientUid: String,
        recipientName: String,
        kind: PartnerInteractionKind,
        templateId: String,
        promptText: String
    ) {
        val cKey = vaultManager.getCircleKey(senderUid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val ref = db.collection("circles").document(circleId).collection("interactions").document()
        val model = PartnerInteraction(
            id = ref.id,
            circleId = circleId,
            senderUid = senderUid,
            senderName = senderName.trim().ifBlank { "Member" }.take(60),
            recipientUid = recipientUid,
            recipientName = recipientName.trim().ifBlank { "Member" }.take(60),
            kind = kind.name,
            templateId = templateId.take(40),
            promptText = promptText.take(160),
            replyCode = "",
            replyText = "",
            status = PartnerInteractionStatus.SENT.name
        )
        val enc = EncryptedPayloadCodec.encryptPartnerInteraction(circleId, cKey, model)
        val payload = mapOf<String, Any>(
            "circleId" to circleId,
            "senderUid" to senderUid,
            "senderName" to "Member",
            "recipientUid" to recipientUid,
            "recipientName" to "Member",
            "kind" to kind.name,
            "templateId" to templateId.take(40),
            "promptText" to "•",
            "replyCode" to "",
            "replyText" to "",
            "status" to PartnerInteractionStatus.SENT.name,
            "enc" to enc,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "circles/$circleId/interactions/${ref.id}")
        }
    }

    suspend fun respondToPartnerInteraction(
        circleId: String,
        interaction: PartnerInteraction,
        recipientUid: String,
        replyCode: String,
        replyText: String,
        status: PartnerInteractionStatus
    ) {
        val cKey = vaultManager.getCircleKey(recipientUid, circleId)
            ?: throw IllegalStateException("Syncing circle encryption key — please try again in a moment.")
        val updated = interaction.copy(
            replyCode = replyCode.take(40),
            replyText = replyText.take(120),
            status = status.name
        )
        val enc = EncryptedPayloadCodec.encryptPartnerInteraction(circleId, cKey, updated)
        val ref = db.collection("circles").document(circleId)
            .collection("interactions").document(interaction.id)
        try {
            ref.update(
                mapOf(
                    "replyCode" to replyCode.take(40),
                    "replyText" to "",
                    "status" to status.name,
                    "enc" to enc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "circles/$circleId/interactions/${interaction.id}")
        }
    }

    // =========================================================================
    // 7. ONE-TIME LEGACY PLAINTEXT -> E2EE MIGRATION FOR EXTENDED COLLECTIONS
    // =========================================================================

    suspend fun migrateLegacyPlaintextIfNeeded(uid: String) {
        if (vaultManager.isExtendedMigrationDone(uid)) return
        val vk = vaultManager.getVaultKey(uid) ?: return

        runCatching {
            val userRef = db.collection("users").document(uid)
            val pending = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            userRef.collection("todos").get().await().documents.forEach { doc ->
                val item = doc.toObject(PersonalTodo::class.java)
                if (item != null && item.enc.isNullOrBlank()) {
                    pending.add(
                        doc.reference to mapOf(
                            "title" to "•",
                            "done" to false,
                            "enc" to EncryptedPayloadCodec.encryptPersonalTodo(uid, vk, item),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            userRef.collection("scheduleEvents").get().await().documents.forEach { doc ->
                val item = doc.toObject(ScheduleEvent::class.java)
                if (item != null && item.enc.isNullOrBlank()) {
                    pending.add(
                        doc.reference to mapOf(
                            "title" to "•",
                            "date" to "1970-01-01",
                            "startMinute" to 0,
                            "endMinute" to 15,
                            "notes" to "",
                            "enc" to EncryptedPayloadCodec.encryptScheduleEvent(uid, vk, item),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            userRef.collection("goals").get().await().documents.forEach { doc ->
                val item = doc.toObject(PersonalGoal::class.java)
                if (item != null && item.enc.isNullOrBlank()) {
                    pending.add(
                        doc.reference to mapOf(
                            "title" to "•",
                            "periodType" to GoalPeriodType.WEEKLY.name,
                            "periodKey" to "0000",
                            "progress" to 0,
                            "enc" to EncryptedPayloadCodec.encryptPersonalGoal(uid, vk, item),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            userRef.collection("reviews").get().await().documents.forEach { doc ->
                val item = doc.toObject(PeriodReview::class.java)
                if (item != null && item.enc.isNullOrBlank()) {
                    pending.add(
                        doc.reference to mapOf(
                            "periodType" to GoalPeriodType.WEEKLY.name,
                            "periodKey" to "0000",
                            "wins" to "",
                            "misses" to "",
                            "nextFocus" to "",
                            "enc" to EncryptedPayloadCodec.encryptPeriodReview(uid, vk, item),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            userRef.collection("screenTime").get().await().documents.forEach { doc ->
                val item = doc.toObject(PersonalScreenTime::class.java)
                if (item != null && item.enc.isNullOrBlank()) {
                    pending.add(
                        doc.reference to mapOf(
                            "date" to item.date.ifBlank { doc.id },
                            "totalMinutes" to 0,
                            "topApps" to emptyList<Map<String, Any>>(),
                            "enc" to EncryptedPayloadCodec.encryptPersonalScreenTime(uid, vk, item),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            pending.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map) -> batch.set(ref, map, SetOptions.merge()) }
                batch.commit().await()
            }
            vaultManager.markExtendedMigrationDone(uid)
        }.onFailure {
            Log.w(TAG, "Extended plaintext migration deferred: ${it.message}")
        }
    }

    suspend fun migrateGuestExtendedDataToCloud(uid: String, snapshot: GuestExtendedSnapshot): Boolean {
        if (vaultManager.getVaultKey(uid) == null) return false
        var allSucceeded = true
        val goalIdMap = mutableMapOf<String, String>()

        // Migrate long-term goals first so short-term parentGoalId links remap cleanly
        val orderedGoals = snapshot.goals.sortedBy {
            if (it.goalHorizon() == com.example.data.model.GoalHorizon.LONG_TERM) 0 else 1
        }
        orderedGoals.forEach { g ->
            runCatching {
                val mappedParent = if (g.parentGoalId.isNotBlank()) {
                    goalIdMap[g.parentGoalId] ?: g.parentGoalId
                } else ""
                val newId = addGoal(
                    uid = uid,
                    title = g.title,
                    periodType = g.type(),
                    periodKey = g.periodKey,
                    description = g.description,
                    dueDate = g.dueDate,
                    reminderDaysBefore = g.reminderDaysBefore,
                    actionStep = g.actionStep,
                    milestones = g.milestones,
                    category = g.category,
                    initialProgress = g.effectiveProgress(),
                    horizon = g.horizon,
                    targetDate = g.targetDate,
                    parentGoalId = mappedParent,
                    identityPillarId = g.identityPillarId,
                    reminders = g.reminders
                )
                goalIdMap[g.id] = newId
            }.onFailure {
                Log.w(TAG, "Guest goal migration failed: ${it.message}")
                allSucceeded = false
            }
        }

        snapshot.todos.forEach { t ->
            runCatching {
                val mappedGoal = if (t.linkedGoalId.isNotBlank()) {
                    goalIdMap[t.linkedGoalId] ?: t.linkedGoalId
                } else ""
                addPersonalTodo(
                    uid = uid,
                    title = t.title,
                    dueDate = t.dueDate,
                    visibleToCircle = t.visibleToCircle,
                    category = t.category,
                    linkedGoalId = mappedGoal,
                    repeatType = t.repeatType,
                    repeatDays = t.repeatDays,
                    done = t.done,
                    identityPillarId = t.identityPillarId,
                    reminders = t.reminders
                )
            }.onFailure {
                Log.w(TAG, "Guest todo migration failed: ${it.message}")
                allSucceeded = false
            }
        }
        snapshot.scheduleEvents.forEach { ev ->
            runCatching {
                val mappedGoal = if (ev.linkedGoalId.isNotBlank()) {
                    goalIdMap[ev.linkedGoalId] ?: ev.linkedGoalId
                } else ""
                addScheduleEvent(
                    uid = uid,
                    title = ev.title,
                    date = ev.date,
                    startMinute = ev.startMinute,
                    endMinute = ev.endMinute,
                    notes = ev.notes,
                    category = ev.category,
                    linkedTodoId = ev.linkedTodoId,
                    linkedGoalId = mappedGoal,
                    repeatType = ev.repeatType,
                    repeatDays = ev.repeatDays,
                    identityPillarId = ev.identityPillarId,
                    reminders = ev.reminders
                )
            }.onFailure {
                Log.w(TAG, "Guest schedule migration failed: ${it.message}")
                allSucceeded = false
            }
        }
        snapshot.reviews.forEach { r ->
            runCatching {
                savePeriodReview(
                    uid = uid,
                    periodType = r.type(),
                    periodKey = r.periodKey,
                    wins = r.wins,
                    misses = r.misses,
                    nextFocus = r.nextFocus,
                    energyScore = r.energyScore,
                    lesson = r.lesson,
                    identityAlignmentScore = r.identityAlignmentScore
                )
            }.onFailure {
                Log.w(TAG, "Guest review migration failed: ${it.message}")
                allSucceeded = false
            }
        }
        snapshot.screenTimeByDate.values.forEach { st ->
            runCatching { savePersonalScreenTime(uid, st) }
                .onFailure {
                    Log.w(TAG, "Guest screenTime migration failed: ${it.message}")
                    allSucceeded = false
                }
        }
        if (snapshot.identity.hasAnyIdentity() || snapshot.identity.todayCardDismissed) {
            runCatching {
                IdentityRepository(db, vaultManager).saveIdentity(uid, snapshot.identity)
            }.onFailure {
                Log.w(TAG, "Guest identity migration failed: ${it.message}")
                allSucceeded = false
            }
        }
        return allSucceeded
    }
}
