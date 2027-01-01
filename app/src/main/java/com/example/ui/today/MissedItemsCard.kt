package com.example.ui.today

import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PersonalGoal
import com.example.data.model.PersonalTodo
import com.example.data.model.SprintDateUtils
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import org.json.JSONArray
import org.json.JSONObject

data class SkippedItemRecord(
    val itemId: String,
    val kind: String, // "TASK" | "GOAL"
    val title: String,
    val reason: String,
    val skippedAtIso: String
)

/**
 * Private on-device log of skipped/missed tasks & goals with user-chosen reasons
 * (zero Firestore schema changes; works offline and in Guest mode).
 */
object MissedItemsLogStore {
    private const val PREFS = "sprintcircle_missed_log"
    private const val KEY_LOG = "skipped_items_json"
    private const val MAX_ENTRIES = 50

    fun read(context: Context): List<SkippedItemRecord> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LOG, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                SkippedItemRecord(
                    itemId = o.optString("itemId"),
                    kind = o.optString("kind", "TASK"),
                    title = o.optString("title"),
                    reason = o.optString("reason"),
                    skippedAtIso = o.optString("skippedAtIso")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun recordSkip(context: Context, itemId: String, kind: String, title: String, reason: String) {
        val today = SprintDateUtils.todayIso()
        val updated = (listOf(
            SkippedItemRecord(itemId, kind, title.take(80), reason.trim().take(100), today)
        ) + read(context).filterNot { it.itemId == itemId && it.skippedAtIso == today })
            .take(MAX_ENTRIES)
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(
                JSONObject()
                    .put("itemId", r.itemId)
                    .put("kind", r.kind)
                    .put("title", r.title)
                    .put("reason", r.reason)
                    .put("skippedAtIso", r.skippedAtIso)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LOG, arr.toString())
            .apply()
    }
}

@Composable
fun MissedItemsCard(
    overdueTodos: List<PersonalTodo>,
    stalledGoals: List<PersonalGoal>,
    skippedLog: List<SkippedItemRecord>,
    onMarkTodoDone: (String) -> Unit,
    onSnoozeTodoTomorrow: (PersonalTodo) -> Unit,
    onSkipWithReason: (itemId: String, kind: String, title: String, reason: String) -> Unit,
    onOpenGoals: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var skipTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) } // id, kind, title
    var showLog by remember { mutableStateOf(false) }

    if (overdueTodos.isEmpty() && stalledGoals.isEmpty() && skippedLog.isEmpty()) return

    val todayIso = remember { SprintDateUtils.todayIso() }
    val skippedTodayIds = remember(skippedLog, todayIso) {
        skippedLog.filter { it.skippedAtIso == todayIso }.map { it.itemId }.toSet()
    }
    val activeTodos = overdueTodos.filterNot { it.id in skippedTodayIds }.take(4)
    val activeGoals = stalledGoals.filterNot { it.id in skippedTodayIds }.take(3)

    if (activeTodos.isEmpty() && activeGoals.isEmpty() && skippedLog.isEmpty()) return

    SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = tokens.warning, modifier = Modifier.size(18.dp))
                Column {
                    Text(
                        text = "Missed & needs a nudge",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "${activeTodos.size} overdue task(s) · ${activeGoals.size} goal(s) waiting",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }
            if (skippedLog.isNotEmpty()) {
                TextButton(onClick = { showLog = !showLog }) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(if (showLog) " Hide" else " Log (${skippedLog.size})", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (activeTodos.isNotEmpty() || activeGoals.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                activeTodos.forEach { todo ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = todo.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Task · due ${todo.dueDate ?: "earlier"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.warning
                            )
                        }
                        Row {
                            TextButton(onClick = { onMarkTodoDone(todo.id) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Icon(Icons.Rounded.CheckCircleOutline, contentDescription = "Done", modifier = Modifier.size(16.dp), tint = tokens.success)
                            }
                            TextButton(onClick = { onSnoozeTodoTomorrow(todo) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("Tomorrow", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                onClick = { skipTarget = Triple(todo.id, "TASK", todo.title) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("Skip", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                        }
                    }
                }
                activeGoals.forEach { goal ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = goal.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Goal · ${goal.progress}% done${goal.dueDate?.let { " · due $it" }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        Row {
                            TextButton(onClick = onOpenGoals, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("Open", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                            }
                            TextButton(
                                onClick = { skipTarget = Triple(goal.id, "GOAL", goal.title) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("Skip", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        if (showLog && skippedLog.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Recent skipped items & reasons", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tokens.textSecondary)
                skippedLog.take(8).forEach { r ->
                    Text(
                        text = "• ${r.skippedAtIso} [${r.kind}] ${r.title} — ${r.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    skipTarget?.let { (id, kind, title) ->
        val presets = listOf("Too busy", "Low energy", "Reprioritized", "Blocked", "Travel / Event")
        var reason by remember { mutableStateOf(presets.first()) }
        AlertDialog(
            onDismissRequest = { skipTarget = null },
            title = { Text("Why skip today?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presets.forEach { p ->
                            FilterChip(
                                selected = reason == p,
                                onClick = { reason = p },
                                label = { Text(p, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(100) },
                        label = { Text("Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSkipWithReason(id, kind, title, reason.ifBlank { "Skipped" })
                        skipTarget = null
                    }
                ) { Text("Save reason", color = tokens.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { skipTarget = null }) { Text("Cancel") }
            }
        )
    }
}
