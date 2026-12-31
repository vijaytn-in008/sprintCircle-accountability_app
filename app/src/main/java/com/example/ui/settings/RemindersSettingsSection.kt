package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ReminderSettings
import com.example.data.model.ReminderOffset
import com.example.data.notifications.ReminderEngine
import com.example.data.notifications.SprintCircleNotificationChannels
import com.example.ui.components.SprintClockPickerDialog
import com.example.ui.components.SprintDivider
import com.example.ui.theme.LocalSprintTokens

private val DAY_LABELS = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhancedRemindersCard(
    settings: ReminderSettings,
    onUpdateSettings: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalSprintTokens.current
    val hasNotifPerm = SprintCircleNotificationChannels.hasNotificationPermission(context)
    val exactPermitted = ReminderEngine.canScheduleExactAlarms(context)

    var clockTarget by remember { mutableStateOf<String?>(null) }

    Surface(
        color = tokens.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, tokens.divider),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Contextual permission notice
            if (!hasNotifPerm) {
                Surface(
                    color = tokens.warning.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Allow notifications so reminders can alert you on time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRequestNotificationPermission) {
                            Text("Allow", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // Inexact alarm fallback banner (API 31+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactPermitted && !settings.exactAlarmBannerDismissed) {
                Surface(
                    color = tokens.accentSubtle,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Using flexible timing — enable Exact Alarms for on-the-minute reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        val i = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(i)
                                    }
                                }
                            ) {
                                Text("Enable", maxLines = 1, softWrap = false)
                            }
                            TextButton(
                                onClick = { onUpdateSettings { it.copy(exactAlarmBannerDismissed = true) } }
                            ) {
                                Text("Dismiss", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // Master Switch
            ReminderToggleRow(
                title = "All reminders",
                subtitle = "Master switch · locks show generic 'Reminder'",
                checked = settings.masterEnabled,
                onCheckedChange = { enabled -> onUpdateSettings { it.copy(masterEnabled = enabled) } }
            )

            if (settings.masterEnabled) {
                SprintDivider()
                ReminderToggleRow(
                    title = "Item reminders",
                    subtitle = "Tasks, schedule blocks & goals",
                    checked = settings.itemRemindersEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(itemRemindersEnabled = v) } }
                )
                ReminderToggleRow(
                    title = "Habit daily reminders",
                    subtitle = "Skipped automatically if already ticked",
                    checked = settings.habitRemindersEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(habitRemindersEnabled = v) } }
                )
                ReminderToggleRow(
                    title = "Evening check-in",
                    subtitle = String.format("At %02d:%02d · skipped if checked in", settings.dailyReminderHour, settings.dailyReminderMinute),
                    checked = settings.dailyReminderEnabled,
                    onCheckedChange = { v ->
                        if (v && !hasNotifPerm) onRequestNotificationPermission()
                        onUpdateSettings { it.copy(dailyReminderEnabled = v) }
                    }
                )
                if (settings.dailyReminderEnabled) {
                    OutlinedButton(onClick = { clockTarget = "CHECKIN" }) {
                        Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(String.format("Check-in time: %02d:%02d", settings.dailyReminderHour, settings.dailyReminderMinute), maxLines = 1, softWrap = false)
                    }
                }

                ReminderToggleRow(
                    title = "Weekly review & alignment",
                    subtitle = String.format(
                        "%s at %02d:%02d",
                        DAY_LABELS.firstOrNull { it.first == settings.weeklyReviewDayOfWeek }?.second ?: "Sun",
                        settings.weeklyReviewHour,
                        settings.weeklyReviewMinute
                    ),
                    checked = settings.weeklyReviewEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(weeklyReviewEnabled = v) } }
                )
                if (settings.weeklyReviewEnabled) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DAY_LABELS.forEach { (dow, label) ->
                            FilterChip(
                                selected = settings.weeklyReviewDayOfWeek == dow,
                                onClick = { onUpdateSettings { it.copy(weeklyReviewDayOfWeek = dow) } },
                                label = { Text(label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedButton(onClick = { clockTarget = "WEEKLY" }) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(String.format("Review time: %02d:%02d", settings.weeklyReviewHour, settings.weeklyReviewMinute), maxLines = 1, softWrap = false)
                    }
                }

                ReminderToggleRow(
                    title = "Overdue task nudge",
                    subtitle = "At most one gentle nudge per day",
                    checked = settings.overdueNudgeEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(overdueNudgeEnabled = v) } }
                )

                SprintDivider()

                // Quiet Hours
                ReminderToggleRow(
                    title = "Quiet hours",
                    subtitle = String.format(
                        "%02d:%02d – %02d:%02d (items can opt out)",
                        settings.quietStartMinute / 60, settings.quietStartMinute % 60,
                        settings.quietEndMinute / 60, settings.quietEndMinute % 60
                    ),
                    checked = settings.quietHoursEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(quietHoursEnabled = v) } }
                )
                if (settings.quietHoursEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { clockTarget = "QUIET_START" }, modifier = Modifier.weight(1f)) {
                            Text(String.format("Start %02d:%02d", settings.quietStartMinute / 60, settings.quietStartMinute % 60), maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(onClick = { clockTarget = "QUIET_END" }, modifier = Modifier.weight(1f)) {
                            Text(String.format("End %02d:%02d", settings.quietEndMinute / 60, settings.quietEndMinute % 60), maxLines = 1, softWrap = false)
                        }
                    }
                }

                // Default Offsets
                Text("Default reminder offsets", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReminderOffset.entries.forEach { off ->
                        val selected = off.name in settings.defaultOffsets
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateSettings { curr ->
                                    val next = if (selected) curr.defaultOffsets - off.name else curr.defaultOffsets + off.name
                                    curr.copy(defaultOffsets = next)
                                }
                            },
                            label = { Text(off.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                // Test Notification + Gentle Battery Tip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!hasNotifPerm) onRequestNotificationPermission()
                            else onSendTestNotification()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send test notification", maxLines = 1, softWrap = false)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = tokens.textSecondary, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Tip: If alarms run late, allow Unrestricted battery for SprintCircle in system settings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }
    }

    clockTarget?.let { target ->
        val initial = when (target) {
            "CHECKIN" -> settings.dailyReminderHour * 60 + settings.dailyReminderMinute
            "WEEKLY" -> settings.weeklyReviewHour * 60 + settings.weeklyReviewMinute
            "QUIET_START" -> settings.quietStartMinute
            else -> settings.quietEndMinute
        }
        val title = when (target) {
            "CHECKIN" -> "Evening check-in time"
            "WEEKLY" -> "Weekly review time"
            "QUIET_START" -> "Quiet hours start"
            else -> "Quiet hours end"
        }
        SprintClockPickerDialog(
            title = title,
            initialMinuteOfDay = initial,
            onDismiss = { clockTarget = null },
            onTimeSelected = { mins ->
                onUpdateSettings { curr ->
                    when (target) {
                        "CHECKIN" -> curr.copy(dailyReminderHour = mins / 60, dailyReminderMinute = mins % 60)
                        "WEEKLY" -> curr.copy(weeklyReviewHour = mins / 60, weeklyReviewMinute = mins % 60)
                        "QUIET_START" -> curr.copy(quietStartMinute = mins)
                        else -> curr.copy(quietEndMinute = mins)
                    }
                }
                clockTarget = null
            }
        )
    }
}

@Composable
private fun ReminderToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalSprintTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
