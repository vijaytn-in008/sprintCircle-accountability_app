package com.example.ui.chat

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.AppConfig
import com.example.data.model.AccountabilityPresets
import com.example.data.model.ChatMath
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.ChatShareKind
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.PartnerNudgePreset
import com.example.data.model.PartnerQuestionPreset
import com.example.data.model.PeriodUtils
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CircleChatScreen(
    circle: Circle,
    members: List<CircleMember>,
    myUid: String,
    isAdminOrOwner: Boolean,
    messages: List<ChatMessage>,
    blockedUids: Set<String>,
    loading: Boolean,
    loadingOlder: Boolean,
    hasMore: Boolean,
    isOffline: Boolean,
    sending: Boolean,
    isMuted: Boolean,
    searchQuery: String,
    replyTarget: ChatMessage?,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLoadOlder: () -> Unit,
    onSendText: (String) -> Unit,
    onSendNudge: (PartnerNudgePreset) -> Unit,
    onSendQuestion: (PartnerQuestionPreset) -> Unit,
    onSendQuestionReply: (ChatMessage, String) -> Unit,
    onSendCheer: (String) -> Unit,
    onSendShare: (kind: String, title: String, note: String) -> Unit,
    onSetReplyTarget: (ChatMessage?) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onDeleteMessage: (ChatMessage, byAdmin: Boolean) -> Unit,
    onBlockSender: (String) -> Unit,
    onReportMessage: (senderUid: String, reason: String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var showSearch by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }
    var showPresetsSheet by remember { mutableStateOf(false) }
    var reportTargetUid by remember { mutableStateOf<String?>(null) }

    val memberNames = remember(members) {
        members.associate { it.memberUid() to it.displayName.ifBlank { "Member" } }
    }
    val visibleMessages = remember(messages, blockedUids, searchQuery) {
        ChatMath.filterVisible(messages, blockedUids, searchQuery)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty() && !loadingOlder && searchQuery.isBlank()) {
            listState.scrollToItem(visibleMessages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgPrimary)
    ) {
        // Top bar
        Surface(
            color = tokens.surface,
            border = BorderStroke(1.dp, tokens.divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = circle.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${members.size.coerceAtLeast(1)} members · E2EE chat",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 1
                    )
                }
                IconButton(onClick = {
                    showSearch = !showSearch
                    if (!showSearch) onSearchQueryChange("")
                }) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search loaded messages",
                        tint = tokens.textPrimary
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("chat_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                        contentDescription = if (isMuted) "Unmute chat" else "Mute chat",
                        tint = if (isMuted) tokens.textSecondary else tokens.accent
                    )
                }
            }
        }

        // Optional search bar (searches within loaded decrypted messages)
        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search loaded messages…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Offline banner
        if (isOffline) {
            Surface(
                color = tokens.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Showing cached messages · offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        // Message list area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).testTag("chat_loading_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = tokens.accent, modifier = Modifier.size(28.dp))
                        Text("Loading encrypted messages…", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                }
                visibleMessages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .testTag("chat_empty_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Forum, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(36.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching messages loaded" else "Start the conversation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Messages are encrypted with your circle key and expire after 30 days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasMore && searchQuery.isBlank()) {
                            item(key = "chat_load_older") {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    TextButton(onClick = onLoadOlder, enabled = !loadingOlder) {
                                        Text(if (loadingOlder) "Loading…" else "Load older messages")
                                    }
                                }
                            }
                        }
                        items(visibleMessages, key = { it.id }) { msg ->
                            val isMine = msg.senderUid == myUid
                            val senderLabel = if (isMine) "You" else memberNames[msg.senderUid] ?: "Member"
                            ChatMessageBubble(
                                msg = msg,
                                senderLabel = senderLabel,
                                isMine = isMine,
                                myUid = myUid,
                                isAdminOrOwner = isAdminOrOwner,
                                onReply = { onSetReplyTarget(msg) },
                                onQuickReply = { label -> onSendQuestionReply(msg, label) },
                                onToggleReaction = { emoji -> onToggleReaction(msg, emoji) },
                                onDelete = { byAdmin -> onDeleteMessage(msg, byAdmin) },
                                onBlockSender = { onBlockSender(msg.senderUid) },
                                onReport = { reportTargetUid = msg.senderUid }
                            )
                        }
                    }
                }
            }
        }

        // Reply-to bar
        if (replyTarget != null) {
            Surface(
                color = tokens.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (replyTarget.deleted) "Replying to deleted message"
                        else "Replying: ${ChatMath.truncateForPreview(replyTarget.text, 60)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onSetReplyTarget(null) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Composer
        Surface(
            color = tokens.surface,
            border = BorderStroke(1.dp, tokens.divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                if (draftText.length >= 850) {
                    Text(
                        text = "${draftText.length}/${AppConfig.CHAT_MESSAGE_MAX_LENGTH}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (draftText.length >= AppConfig.CHAT_MESSAGE_MAX_LENGTH) tokens.accent else tokens.textSecondary,
                        modifier = Modifier.align(Alignment.End).padding(bottom = 2.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showPresetsSheet = true },
                        modifier = Modifier.size(40.dp).testTag("chat_presets_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Nudges, questions & cheers", tint = tokens.accent)
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { if (it.length <= AppConfig.CHAT_MESSAGE_MAX_LENGTH) draftText = it },
                        placeholder = { Text("Message circle…", maxLines = 1) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (draftText.isNotBlank() && !sending) {
                                    onSendText(draftText)
                                    draftText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_composer_input")
                    )
                    IconButton(
                        onClick = {
                            if (draftText.isNotBlank() && !sending) {
                                onSendText(draftText)
                                draftText = ""
                            }
                        },
                        enabled = draftText.isNotBlank() && !sending,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (draftText.isNotBlank() && !sending) tokens.accent else tokens.surfaceVariant)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (draftText.isNotBlank() && !sending) Color.White else tokens.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showPresetsSheet) {
        ModalBottomSheet(onDismissRequest = { showPresetsSheet = false }) {
            ChatPresetsSheetContent(
                onSendNudge = { p ->
                    onSendNudge(p)
                    showPresetsSheet = false
                },
                onSendQuestion = { q ->
                    onSendQuestion(q)
                    showPresetsSheet = false
                },
                onSendCheer = { emoji ->
                    onSendCheer(emoji)
                    showPresetsSheet = false
                },
                onSendShare = { kind, title ->
                    onSendShare(kind, title, title)
                    showPresetsSheet = false
                }
            )
        }
    }

    reportTargetUid?.let { targetUid ->
        val reasons = listOf("Spam or scam", "Harassment", "Inappropriate content", "Impersonation")
        var selected by remember { mutableStateOf(reasons.first()) }
        AlertDialog(
            onDismissRequest = { reportTargetUid = null },
            title = { Text("Report message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reasons.forEach { r ->
                        FilterChip(
                            selected = selected == r,
                            onClick = { selected = r },
                            label = { Text(r, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReportMessage(targetUid, selected)
                    reportTargetUid = null
                }) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { reportTargetUid = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageBubble(
    msg: ChatMessage,
    senderLabel: String,
    isMine: Boolean,
    myUid: String,
    isAdminOrOwner: Boolean,
    onReply: () -> Unit,
    onQuickReply: (String) -> Unit,
    onToggleReaction: (String) -> Unit,
    onDelete: (byAdmin: Boolean) -> Unit,
    onBlockSender: () -> Unit,
    onReport: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var menuOpen by remember { mutableStateOf(false) }
    val timeText = remember(msg.createdAtMs) {
        if (msg.createdAtMs <= 0L) "" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAtMs))
    }
    val type = msg.messageType()
    val groupedReactions = remember(msg.reactions) { ChatMath.groupReactions(msg.reactions) }
    val qPreset = remember(msg.templateId, type) {
        if (type == ChatMessageType.QUESTION && msg.templateId.isNotBlank()) AccountabilityPresets.questionById(msg.templateId) else null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = when {
                msg.deleted -> tokens.surfaceVariant
                isMine -> tokens.accentSubtle
                type == ChatMessageType.NUDGE || type == ChatMessageType.QUESTION || type == ChatMessageType.SHARE -> tokens.surface
                else -> tokens.surface
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (type == ChatMessageType.SHARE && !msg.deleted) tokens.accent.copy(alpha = 0.45f) else tokens.divider
            ),
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clickable(enabled = !msg.deleted) { menuOpen = true }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = senderLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMine) tokens.accent else tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (timeText.isNotEmpty()) {
                            Text(timeText, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                        }
                        if (!msg.deleted) {
                            Box {
                                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(20.dp)) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Message actions", tint = tokens.textSecondary, modifier = Modifier.size(14.dp))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        PeriodUtils.CHEER_EMOJIS.forEach { emoji ->
                                            Text(
                                                text = emoji,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        onToggleReaction(emoji)
                                                        menuOpen = false
                                                    }
                                                    .padding(4.dp)
                                            )
                                        }
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Reply") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, null) },
                                        onClick = { onReply(); menuOpen = false }
                                    )
                                    if (isMine || isAdminOrOwner) {
                                        DropdownMenuItem(
                                            text = { Text(if (isMine) "Delete" else "Remove (admin)") },
                                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                            onClick = { onDelete(!isMine && isAdminOrOwner); menuOpen = false }
                                        )
                                    }
                                    if (!isMine) {
                                        DropdownMenuItem(
                                            text = { Text("Block sender") },
                                            leadingIcon = { Icon(Icons.Rounded.Block, null) },
                                            onClick = { onBlockSender(); menuOpen = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Report") },
                                            leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                                            onClick = { onReport(); menuOpen = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (msg.deleted) {
                    Text(
                        text = "Message deleted",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = tokens.textSecondary
                    )
                } else if (msg.undecryptable) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.textSecondary, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Encrypted with an earlier circle key",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = tokens.textSecondary
                        )
                    }
                } else {
                    if (msg.replyToPreview.isNotBlank()) {
                        Surface(color = tokens.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = msg.replyToPreview,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    when (type) {
                        ChatMessageType.CHEER -> {
                            Text(text = msg.text, style = MaterialTheme.typography.headlineMedium)
                        }
                        ChatMessageType.SHARE -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = ChatShareKind.fromRaw(msg.shareKind).label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.accent
                                )
                            }
                            Text(text = msg.shareTitle.ifBlank { msg.text }, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        }
                        ChatMessageType.QUESTION -> {
                            Text(text = msg.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.textPrimary)
                            if (qPreset != null && !isMine) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    qPreset.options.forEach { opt ->
                                        OutlinedButton(
                                            onClick = { onQuickReply(opt.label) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(opt.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(text = msg.text, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        }
                    }
                }
            }
        }

        if (groupedReactions.isNotEmpty() && !msg.deleted) {
            LazyRow(
                modifier = Modifier.padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(groupedReactions, key = { it.first }) { (emoji, count) ->
                    val mine = msg.reactions[myUid] == emoji
                    Surface(
                        color = if (mine) tokens.accentSubtle else tokens.surfaceVariant,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (mine) tokens.accent else tokens.divider),
                        modifier = Modifier.clickable { onToggleReaction(emoji) }
                    ) {
                        Text(
                            text = "$emoji $count",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatPresetsSheetContent(
    onSendNudge: (PartnerNudgePreset) -> Unit,
    onSendQuestion: (PartnerQuestionPreset) -> Unit,
    onSendCheer: (String) -> Unit,
    onSendShare: (kind: String, title: String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var shareText by remember { mutableStateOf("") }
    var shareKind by remember { mutableStateOf(ChatShareKind.WIN) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Send a quick cheer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PeriodUtils.CHEER_EMOJIS, key = { it }) { emoji ->
                    Surface(
                        color = tokens.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp).clickable { onSendCheer(emoji) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        item {
            Text("Nudges", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
        }
        items(AccountabilityPresets.NUDGES, key = { it.id }) { p ->
            SprintSurface(modifier = Modifier.fillMaxWidth(), onClick = { onSendNudge(p) }) {
                Text("${p.emoji} ${p.label}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                Text(p.message, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
        }
        item {
            Text("Quick questions (1-tap replies)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
        }
        items(AccountabilityPresets.QUESTIONS, key = { it.id }) { q ->
            SprintSurface(modifier = Modifier.fillMaxWidth(), onClick = { onSendQuestion(q) }) {
                Text("${q.emoji} ${q.question}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
            }
        }
        item {
            Text("Share a win or milestone", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChatShareKind.entries.forEach { k ->
                    FilterChip(
                        selected = shareKind == k,
                        onClick = { shareKind = k },
                        label = { Text(k.label, maxLines = 1, softWrap = false) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = shareText,
                onValueChange = { if (it.length <= 120) shareText = it },
                placeholder = { Text("Only share what you want the circle to see") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { if (shareText.isNotBlank()) onSendShare(shareKind.name, shareText.trim()) },
                enabled = shareText.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Share to chat")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun ChatInboxDialog(
    circles: List<Circle>,
    unreadCircleIds: Set<String>,
    mutedCircleIds: Set<String>,
    messageRequests: List<com.example.data.model.MessageRequest> = emptyList(),
    onRespondRequest: (fromUid: String, accept: Boolean) -> Unit = { _, _ -> },
    onBlockRequestSender: (fromUid: String) -> Unit = {},
    onDismiss: () -> Unit,
    onOpenCircleChat: (Circle) -> Unit
) {
    val tokens = LocalSprintTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Circle Inbox") },
        text = {
            if (circles.isEmpty()) {
                Text("Join a circle to start encrypted group chat.", color = tokens.textSecondary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    circles.forEach { c ->
                        val unread = c.id in unreadCircleIds
                        val muted = c.id in mutedCircleIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onDismiss()
                                    onOpenCircleChat(c)
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Forum, contentDescription = null, tint = if (unread) tokens.accent else tokens.textSecondary)
                            Text(
                                text = c.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (muted) {
                                Icon(Icons.Rounded.NotificationsOff, contentDescription = "Muted", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            if (unread) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(tokens.accent))
                            }
                        }
                        SprintDivider()
                    }
                }
            }
            if (messageRequests.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Message requests (${messageRequests.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    messageRequests.forEach { req ->
                        Surface(
                            color = tokens.bgSecondary,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${req.fromName}${req.fromHandle.takeIf { it.isNotBlank() }?.let { " @$it" }.orEmpty()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(req.message, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { onRespondRequest(req.fromUid, true) }) { Text("Accept", color = tokens.accent) }
                                    TextButton(onClick = { onRespondRequest(req.fromUid, false) }) { Text("Decline") }
                                    TextButton(onClick = { onBlockRequestSender(req.fromUid) }) { Text("Block", color = tokens.danger) }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun MessagesSettingsCard(
    isGuest: Boolean,
    notificationsEnabled: Boolean,
    onToggleNotifications: (Boolean) -> Unit
) {
    val tokens = LocalSprintTokens.current
    SprintSurface(modifier = Modifier.fillMaxWidth()) {
        if (isGuest) {
            Text(
                text = "Messages require a Google Account — connect your account to join encrypted circle chats.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Circle message checks",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Because SprintCircle runs on the free Spark plan with no Cloud Functions, there is no instant push while the app is closed. Messages update live while open, and a background check runs about every 15 minutes to show a generic \"New messages in <circle name>\" alert with no message text.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                    modifier = Modifier.testTag("settings_chat_notifications_switch")
                )
            }
        }
    }
}
