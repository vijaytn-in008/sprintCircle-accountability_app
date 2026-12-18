package com.example.data.screentime

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.data.model.AppUsageEntry
import com.example.data.model.PersonalScreenTime
import com.example.data.model.SprintDateUtils
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads opt-in daily device screen time via Android's UsageStatsManager.
 * All reads stay strictly local until the user saves them privately and
 * explicitly accepts a circle member's consent request.
 */
object ScreenTimeUsageReader {

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun readTodayScreenTime(context: Context): PersonalScreenTime? {
        if (!hasUsageAccess(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val pm = context.packageManager

        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val startMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = System.currentTimeMillis()

        val rawStats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
        }.getOrNull().orEmpty()

        val perPackageMs = mutableMapOf<String, Long>()
        rawStats.forEach { stat ->
            val pkg = stat.packageName ?: return@forEach
            val fg = stat.totalTimeInForeground
            if (fg <= 0L) return@forEach
            // Skip pure Android system UI / launcher shell packages
            if (pkg == "com.android.systemui" || pkg == "android") return@forEach
            perPackageMs[pkg] = (perPackageMs[pkg] ?: 0L) + fg
        }

        val entries = perPackageMs.entries
            .map { (pkg, ms) ->
                val minutes = (ms / 60_000L).toInt()
                val label = resolveAppLabel(pm, pkg)
                AppUsageEntry(appName = label, packageName = pkg, minutes = minutes)
            }
            .filter { it.minutes >= 1 }
            .sortedByDescending { it.minutes }

        val totalMinutes = entries.sumOf { it.minutes }.coerceIn(0, 1440)
        return PersonalScreenTime(
            id = SprintDateUtils.formatIso(today),
            date = SprintDateUtils.formatIso(today),
            totalMinutes = totalMinutes,
            topApps = entries.take(8)
        )
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString().take(40)
        }.getOrElse {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }.take(40)
        }
    }
}
