package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import com.example.AppConfig
import com.example.MainActivity
import com.example.R
import com.example.data.model.ChatMath
import com.example.data.repository.ChatRepository
import com.example.security.VaultKeyManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Spark-plan friendly periodic chat check (~15 min via WorkManager).
 * Posts strictly generic "New messages in <circle name>" with zero message content.
 * No Cloud Functions / FCM push are used in Phase 3.
 */
object ChatNotificationHelper {
    const val CHANNEL_CHAT = "sprintcircle_chat_messages"
    const val EXTRA_OPEN_CIRCLE_CHAT_ID = "open_circle_chat_id"
    private const val PREFS = "sprintcircle_chat_notif_cache"
    private const val KEY_CIRCLES_JSON = "circles_json"
    private const val KEY_NOTIFIED_PREFIX = "last_notified_"
    private const val WORK_NAME = "sprintcircle_chat_poll_15m"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_CHAT,
            "Circle messages",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Generic alerts when new messages arrive in unmuted circles (no message text shown)."
        }
        manager.createNotificationChannel(channel)
    }

    fun cacheJoinedCircles(context: Context, circles: List<Pair<String, String>>) {
        val obj = JSONObject()
        circles.forEach { (id, name) -> obj.put(id, name) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CIRCLES_JSON, obj.toString())
            .apply()
    }

    fun readCachedCircles(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CIRCLES_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "Circle")
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun schedulePeriodicCheck(context: Context) {
        if (!AppConfig.ENABLE_CIRCLE_CHAT) return
        ensureChannel(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = PeriodicWorkRequestBuilder<ChatNotificationWorker>(
            AppConfig.CHAT_POLL_INTERVAL_MINUTES,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun cancelPeriodicCheck(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
    }

    fun postGenericNewMessagesNotification(
        context: Context,
        circleId: String,
        circleName: String,
        lastMessageAtMs: Long
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prev = prefs.getLong(KEY_NOTIFIED_PREFIX + circleId, 0L)
        if (lastMessageAtMs <= prev) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CIRCLE_CHAT_ID, circleId)
        }
        val pi = PendingIntent.getActivity(
            context,
            circleId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_CHAT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("SprintCircle")
            .setContentText("New circle message")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_CHAT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("New messages in $circleName")
            .setContentText("Open SprintCircle to read encrypted messages")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(circleId.hashCode(), notification)
            prefs.edit().putLong(KEY_NOTIFIED_PREFIX + circleId, lastMessageAtMs).apply()
        }
    }
}

class ChatNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (!AppConfig.ENABLE_CIRCLE_CHAT) return Result.success()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val circles = ChatNotificationHelper.readCachedCircles(applicationContext)
        if (circles.isEmpty()) return Result.success()

        return runCatching {
            val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
            val repo = ChatRepository(db, VaultKeyManager.getInstance(applicationContext))
            val meta = repo.fetchChatMeta(uid)
            if (!meta.notificationsEnabled) return Result.success()
            val states = repo.fetchCircleChatStates(circles.keys.toList())
            val unread = ChatMath.unreadCircleIds(
                meta = meta,
                states = states,
                myUid = uid,
                excludeMuted = true
            )
            states.filter { it.circleId in unread }.forEach { st ->
                ChatNotificationHelper.postGenericNewMessagesNotification(
                    context = applicationContext,
                    circleId = st.circleId,
                    circleName = circles[st.circleId] ?: "your circle",
                    lastMessageAtMs = st.lastMessageAtMs
                )
            }
            Result.success()
        }.getOrDefault(Result.retry())
    }
}
