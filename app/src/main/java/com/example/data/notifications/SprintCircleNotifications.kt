package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesRepository
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.PartnerInteraction
import com.example.data.model.PartnerInteractionStatus
import com.example.data.model.PersonalGoal
import com.example.data.model.PublishedSummary
import com.example.data.model.SharingEvaluator
import com.example.data.model.SprintDateUtils
import com.example.security.EncryptedPayloadCodec
import com.example.security.VaultKeyManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

private const val TAG = "SprintNotifications"

object SprintCircleNotificationChannels {
    const val CHANNEL_DAILY_REMINDER = "sprintcircle_daily_reminder"
    const val CHANNEL_PEER_COMPLETIONS = "sprintcircle_peer_completions"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY_REMINDER,
            "Daily check-in reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Gentle daily reminder at your chosen time to log your habits."
        }

        val peerChannel = NotificationChannel(
            CHANNEL_PEER_COMPLETIONS,
            "Circle member completions",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies you when a circle member whose progress you can see completes their day."
        }

        manager.createNotificationChannel(dailyChannel)
        manager.createNotificationChannel(peerChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildLaunchPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Local daily check-in reminder scheduled via WorkManager at the user's chosen time.
 */
class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!SprintCircleNotificationChannels.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        SprintCircleNotificationChannels.ensureChannels(applicationContext)

        val notification = NotificationCompat.Builder(
            applicationContext,
            SprintCircleNotificationChannels.CHANNEL_DAILY_REMINDER
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Time for your daily check-in")
            .setContentText("Log today's habits in SprintCircle — takes just 15 seconds.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(SprintCircleNotificationChannels.buildLaunchPendingIntent(applicationContext))
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(1001, notification)
        }.onFailure {
            Log.w(TAG, "Daily reminder post failed: ${it.message}")
        }

        // Also remind about any personal goals hitting their configured due-date reminder window
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null) {
            runCatching {
                val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
                val vault = VaultKeyManager.getInstance(applicationContext)
                val init = vault.initializeForUser(db, uid)
                val vk = vault.getVaultKey(uid)
                if (init.ready && vk != null) {
                    val todayIso = SprintDateUtils.todayIso()
                    val goals = db.collection("users").document(uid).collection("goals")
                        .get().await().documents.mapNotNull {
                            it.toObject(PersonalGoal::class.java)
                        }.map { EncryptedPayloadCodec.decryptPersonalGoal(uid, vk, it) }
                        .filter { it.isInReminderWindow(todayIso) }

                    goals.take(2).forEachIndexed { idx, g ->
                        val daysLeft = g.daysUntilDue(todayIso) ?: 0
                        val whenLabel = when (daysLeft) {
                            0 -> "due today"
                            1 -> "due tomorrow"
                            else -> "due in $daysLeft days"
                        }
                        val body = if (g.actionStep.isNotBlank()) {
                            "Small step: ${g.actionStep}"
                        } else {
                            "Take one small step today to hit ${g.title}."
                        }
                        val goalNotif = NotificationCompat.Builder(
                            applicationContext,
                            SprintCircleNotificationChannels.CHANNEL_DAILY_REMINDER
                        )
                            .setSmallIcon(R.mipmap.ic_launcher)
                            .setContentTitle("${g.title} ($whenLabel)")
                            .setContentText(body)
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .setAutoCancel(true)
                            .setContentIntent(SprintCircleNotificationChannels.buildLaunchPendingIntent(applicationContext))
                            .build()
                        NotificationManagerCompat.from(applicationContext).notify(1010 + idx, goalNotif)
                    }
                }
            }
        }

        return Result.success()
    }
}

/**
 * Spark-plan-friendly periodic WorkManager worker (no Cloud Functions needed).
 * Queries ONLY circles & peers the signed-in user is mutually allowed to view,
 * and shows a local notification when a visible member completes 100% of their day.
 */
class PeerCompletionCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!SprintCircleNotificationChannels.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

        SprintCircleNotificationChannels.ensureChannels(applicationContext)
        val db = FirebaseFirestore.getInstance(
            applicationContext.getString(R.string.firestore_database_id)
        )
        val vaultManager = VaultKeyManager.getInstance(applicationContext)
        val initResult = runCatching { vaultManager.initializeForUser(db, uid) }.getOrNull()
        if (initResult == null || !initResult.ready) {
            return Result.success()
        }
        val prefs = PreferencesRepository(applicationContext)
        val todayIso = SprintDateUtils.todayIso()
        val alreadyNotified = prefs.getNotifiedCompletionKeys().toMutableSet()

        try {
            val circleDocs = db.collection("circles")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents

            var notifCounter = 2000
            for (cDoc in circleDocs) {
                val circle = cDoc.toObject(Circle::class.java) ?: continue
                val members = cDoc.reference.collection("members").get().await()
                    .documents.mapNotNull { it.toObject(CircleMember::class.java) }
                val me = members.firstOrNull { it.memberUid() == uid } ?: continue
                vaultManager.syncCircleKeyEnvelopes(db, uid, circle.id, circle.ownerUid, members)
                val cKey = vaultManager.getCircleKey(uid, circle.id) ?: continue

                for (peer in members) {
                    val peerUid = peer.memberUid()
                    if (peerUid == uid) continue
                    val access = SharingEvaluator.evaluateProgress(me, peer)
                    if (!access.canView) continue

                    val key = "$todayIso:${circle.id}:$peerUid"
                    if (key in alreadyNotified) continue

                    val summarySnap = runCatching {
                        cDoc.reference.collection("published").document(peerUid)
                            .get()
                            .await()
                    }.getOrNull()

                    val rawSummary = summarySnap?.toObject(PublishedSummary::class.java) ?: continue
                    val summary = EncryptedPayloadCodec.decryptPublishedSummary(circle.id, cKey, rawSummary)
                    val visibleHabits = summary.visibleHabitsFor(uid)
                    val isTodayComplete = summary.todayDate == todayIso &&
                        summary.todayPercent >= 100 &&
                        visibleHabits.isNotEmpty()

                    if (isTodayComplete) {
                        val notification = NotificationCompat.Builder(
                            applicationContext,
                            SprintCircleNotificationChannels.CHANNEL_PEER_COMPLETIONS
                        )
                            .setSmallIcon(R.mipmap.ic_launcher)
                            .setContentTitle("${peer.displayName} finished today!")
                            .setContentText("100% completed in ${circle.name}. Tap to send a cheer.")
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .setAutoCancel(true)
                            .setContentIntent(
                                SprintCircleNotificationChannels.buildLaunchPendingIntent(applicationContext)
                            )
                            .build()

                        runCatching {
                            NotificationManagerCompat.from(applicationContext)
                                .notify(notifCounter++, notification)
                        }
                        prefs.markCompletionNotified(key, todayIso)
                        alreadyNotified.add(key)
                    }
                }

                // Also notify on incoming unread partner nudges / quick questions
                val incomingDocs = runCatching {
                    cDoc.reference.collection("interactions")
                        .whereEqualTo("recipientUid", uid)
                        .get().await().documents
                }.getOrNull().orEmpty()
                incomingDocs.mapNotNull { it.toObject(PartnerInteraction::class.java) }
                    .map { EncryptedPayloadCodec.decryptPartnerInteraction(circle.id, cKey, it) }
                    .filter { it.interactionStatus() == PartnerInteractionStatus.SENT }
                    .forEach { interaction ->
                        val iKey = "interaction:${interaction.id}"
                        if (iKey !in alreadyNotified) {
                            val notification = NotificationCompat.Builder(
                                applicationContext,
                                SprintCircleNotificationChannels.CHANNEL_PEER_COMPLETIONS
                            )
                                .setSmallIcon(R.mipmap.ic_launcher)
                                .setContentTitle("${interaction.senderName} in ${circle.name}")
                                .setContentText(interaction.promptText)
                                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                                .setAutoCancel(true)
                                .setContentIntent(
                                    SprintCircleNotificationChannels.buildLaunchPendingIntent(applicationContext)
                                )
                                .build()
                            runCatching {
                                NotificationManagerCompat.from(applicationContext)
                                    .notify(notifCounter++, notification)
                            }
                            prefs.markCompletionNotified(iKey, todayIso)
                            alreadyNotified.add(iKey)
                        }
                    }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Peer completion check skipped: ${e.message}")
            return Result.retry()
        }

        return Result.success()
    }
}

object ReminderScheduler {
    private const val DAILY_WORK_NAME = "sprintcircle_daily_checkin_reminder"
    private const val PEER_WORK_NAME = "sprintcircle_peer_completion_check"

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        SprintCircleNotificationChannels.ensureChannels(context)
        val now = LocalDateTime.now()
        var nextRun = now.withHour(hour.coerceIn(0, 23))
            .withMinute(minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1L)

        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelDailyReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_WORK_NAME)
    }

    fun schedulePeerCompletionChecks(context: Context) {
        SprintCircleNotificationChannels.ensureChannels(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Android WorkManager enforces a 15-minute minimum period for PeriodicWorkRequest
        val request = PeriodicWorkRequestBuilder<PeerCompletionCheckWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PEER_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeerCompletionChecks(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PEER_WORK_NAME)
    }
}
