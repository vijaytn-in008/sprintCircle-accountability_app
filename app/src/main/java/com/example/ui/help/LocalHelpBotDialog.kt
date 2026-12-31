package com.example.ui.help

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalSprintTokens

data class HelpBotMessage(
    val isUser: Boolean,
    val text: String
)

/**
 * 100% local, offline, rule-based help assistant.
 * Contains ZERO API keys and makes ZERO network calls — runs strictly on demand.
 */
object LocalHelpBotEngine {
    val quickTopics = listOf(
        "Getting started",
        "Find people & circles",
        "Daily notes → Goals",
        "Privacy & E2EE",
        "Offline & backup",
        "Updates"
    )

    fun reply(rawQuestion: String): String {
        val q = rawQuestion.trim().lowercase()
        return when {
            q.contains("start") || q.contains("new") || q.contains("setup") || q.contains("onboard") ->
                "Welcome to SprintCircle! Start with 3 quick steps:\n" +
                    "• Today tab: add 2–3 small daily habits (tap '+' or Templates).\n" +
                    "• Profile → My identity: set who you are becoming (private & encrypted).\n" +
                    "• Circles tab: create a circle, join with a 6-character code, or tap Find people to search by @handle."

            q.contains("find") || q.contains("people") || q.contains("handle") || q.contains("friend") || q.contains("invite") || q.contains("discover") ->
                "To connect with others:\n" +
                    "• Open Circles → Find people to search public accounts or enter an exact @handle.\n" +
                    "• Set your own optional @handle in Profile → Account & Handle (accounts stay Private by default).\n" +
                    "• Tap Discover to browse listed circles, or share your circle's 6-character invite code.\n" +
                    "• Direct invitations appear in the Invitations inbox at the top of Circles."

            q.contains("note") || q.contains("bullet") || q.contains("convert") || q.contains("journal") ->
                "Daily Notes live on the Today tab under Daily Check-In & Log:\n" +
                    "• Use the toolbar to add Titles (H1/H2), Bullets, Checklists, Quotes, and Dividers.\n" +
                    "• In Preview mode, tap the checklist boxes to tick items done.\n" +
                    "• Tap the Convert icon next to any line to turn it directly into a Habit, Weekly Goal, or Task!"

            q.contains("privacy") || q.contains("encrypt") || q.contains("e2ee") || q.contains("safe") || q.contains("public") ->
                "Your personal data is end-to-end encrypted (AES-256-GCM) on your device before reaching Firestore.\n" +
                    "• Even the project owner cannot read your habits, notes, identity, or chat message text.\n" +
                    "• Accounts default to Private; nothing is shared unless you enable mutual sharing.\n" +
                    "• Only fields you explicitly set to 'Everyone' in Privacy Center are public (with a warning first)."

            q.contains("offline") || q.contains("backup") || q.contains("recover") || q.contains("lost") || q.contains("key") ->
                "SprintCircle works offline once you've signed in:\n" +
                    "• Your cached profile, local vault, habits, and daily notes open immediately without internet and sync when reconnected.\n" +
                    "• Save a recovery passphrase or Google key backup in Profile → Privacy Center so reinstalling or changing phones unlocks your data."

            q.contains("chat") || q.contains("message") || q.contains("nudge") || q.contains("notification") || q.contains("remind") ->
                "Circle Chat & Reminders:\n" +
                    "• Open any circle's chat via the chat icon in Circles (or the inbox icon in the header).\n" +
                    "• Send text, preset nudges, 1-tap questions, cheers, and wins — all encrypted with your circle key.\n" +
                    "• On the free Spark plan, background message checks run about every 15 minutes with generic alerts (no message text)."

            q.contains("update") || q.contains("version") || q.contains("github") || q.contains("apk") ->
                "Updating SprintCircle:\n" +
                    "• When a new signed release is published, a full-screen update prompt appears on launch.\n" +
                    "• Tap 'Update now' and install over the existing app — your habits, keys, and circles stay intact.\n" +
                    "• You can also check manually in Profile → App version & updates."

            q.contains("goal") || q.contains("habit") || q.contains("task") || q.contains("plan") ->
                "How Tabs Fit Together:\n" +
                    "• Today: daily habits, check-in mood, and structured Daily Notes.\n" +
                    "• Plan: private & circle tasks plus time-blocked schedules.\n" +
                    "• Goals: weekly, monthly, and long-term goals linked to your tasks, habits, and identity pillars.\n" +
                    "• Circles: shared accountability, discovery, invites, and encrypted group chat."

            else ->
                "I'm your offline SprintCircle guide (no internet or API keys needed). Try asking about:\n" +
                    "• Getting started\n" +
                    "• Find people & circles\n" +
                    "• Daily notes → Goals\n" +
                    "• Privacy & E2EE\n" +
                    "• Offline & backup\n" +
                    "• Updates"
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalHelpBotDialog(
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val messages = remember {
        mutableStateListOf(
            HelpBotMessage(
                isUser = false,
                text = "Hi! I'm your offline SprintCircle Help Assistant — no internet or API keys used. Tap a topic below or ask a question."
            )
        )
    }
    var input by remember { mutableStateOf("") }

    val sendQuery: (String) -> Unit = { raw ->
        val q = raw.trim()
        if (q.isNotEmpty()) {
            messages.add(HelpBotMessage(isUser = true, text = q))
            messages.add(HelpBotMessage(isUser = false, text = LocalHelpBotEngine.reply(q)))
            input = ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = tokens.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, tokens.divider),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 580.dp)
                .testTag("local_help_bot_dialog")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = tokens.accentSubtle, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column {
                            Text("Help Assistant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                            Text("Offline guide · no API keys", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close help", tint = tokens.textSecondary)
                    }
                }

                Spacer(Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LocalHelpBotEngine.quickTopics.forEach { topic ->
                        FilterChip(
                            selected = false,
                            onClick = { sendQuery(topic) },
                            label = { Text(topic, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages) { m ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (m.isUser) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Surface(
                                color = if (m.isUser) tokens.accentSubtle else tokens.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, tokens.divider)
                            ) {
                                Text(
                                    text = m.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.take(120) },
                        placeholder = { Text("Ask how something works…", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendQuery(input) }),
                        modifier = Modifier.weight(1f).testTag("help_bot_input")
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (input.isNotBlank()) tokens.accent else tokens.surfaceVariant)
                            .clickable(enabled = input.isNotBlank()) { sendQuery(input) }
                            .testTag("help_bot_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Ask",
                            tint = if (input.isNotBlank()) Color.White else tokens.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
