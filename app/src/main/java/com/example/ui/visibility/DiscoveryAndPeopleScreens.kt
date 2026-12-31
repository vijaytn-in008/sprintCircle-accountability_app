package com.example.ui.visibility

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountVisibility
import com.example.data.model.AppCategory
import com.example.data.model.CircleDirectoryEntry
import com.example.data.model.CircleJoinMode
import com.example.data.model.CircleSizeFilter
import com.example.data.model.DirectCircleInvite
import com.example.data.model.HandleRecord
import com.example.data.model.HandleValidator
import com.example.data.model.PublicProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.components.appCategoryIcon
import com.example.ui.components.appCategoryTint
import com.example.ui.theme.LocalSprintTokens

@Composable
fun AccountAndHandleCard(
    currentHandle: String,
    visibility: AccountVisibility,
    busy: Boolean,
    onSetVisibility: (AccountVisibility) -> Unit,
    onClaimHandle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    var handleInput by remember(currentHandle) { mutableStateOf(currentHandle) }
    val error = remember(handleInput) {
        if (handleInput.isBlank()) null else HandleValidator.validationError(handleInput)
    }

    SprintSurface(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Account visibility", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                Text(
                    text = if (visibility == AccountVisibility.PUBLIC) {
                        "Public · searchable by handle prefix (only chosen public fields shown)"
                    } else {
                        "Private (default) · not searchable; exact handle shows name & avatar only"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
            Switch(
                checked = visibility == AccountVisibility.PUBLIC,
                onCheckedChange = { pub ->
                    onSetVisibility(if (pub) AccountVisibility.PUBLIC else AccountVisibility.PRIVATE)
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        SprintDivider()
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = handleInput,
                onValueChange = { handleInput = HandleValidator.normalize(it) },
                label = { Text("Unique @handle (optional)") },
                placeholder = { Text("your_name") },
                singleLine = true,
                isError = error != null,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (error == null && handleInput.isNotBlank()) onClaimHandle(handleInput)
                }),
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = !busy && error == null && handleInput.isNotBlank() && handleInput != currentHandle,
                onClick = { onClaimHandle(handleInput) }
            ) {
                Text("Save", maxLines = 1, softWrap = false)
            }
        }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(error, style = MaterialTheme.typography.labelSmall, color = tokens.danger)
        }
    }
}

@Composable
fun DirectInvitesInboxCard(
    invites: List<DirectCircleInvite>,
    onAccept: (DirectCircleInvite) -> Unit,
    onDecline: (DirectCircleInvite) -> Unit,
    modifier: Modifier = Modifier
) {
    if (invites.isEmpty()) return
    val tokens = LocalSprintTokens.current
    SprintSurface(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Mail, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
            Text("Invitations (${invites.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
            SprintStatusBadge(label = "${invites.size}", tint = tokens.accent, background = tokens.accentSubtle)
        }
        Spacer(Modifier.height(8.dp))
        invites.forEach { inv ->
            Surface(
                color = tokens.bgSecondary,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, tokens.divider),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(inv.circleName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        Text("From ${inv.fromName}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                    TextButton(onClick = { onDecline(inv) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Decline", modifier = Modifier.size(16.dp))
                    }
                    Button(onClick = { onAccept(inv) }) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Accept", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun FindPeopleDialog(
    circleName: String?,
    myHandle: String,
    exactResult: HandleRecord?,
    exactPublicProfile: PublicProfile?,
    searchResults: List<HandleRecord>,
    blockedUids: Set<String>,
    onSearch: (String) -> Unit,
    onInvitePerson: (HandleRecord) -> Unit,
    onToggleBlock: (uid: String, blocked: Boolean) -> Unit,
    onReportPerson: (uid: String, reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var query by remember { mutableStateOf("") }
    var reportTargetUid by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (circleName != null) "Invite to $circleName" else "Find people") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (myHandle.isBlank()) {
                    Text(
                        text = "Tip: Claim an optional @handle in Profile so friends can find you easily.",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = HandleValidator.normalize(it) },
                        placeholder = { Text("Enter @handle or prefix") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onSearch(query) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = tokens.accent)
                    }
                }

                exactResult?.let { rec ->
                    PersonRow(
                        record = rec,
                        subtitle = if (rec.searchable) {
                            exactPublicProfile?.desiredStatement?.ifBlank { "Public account" } ?: "Public account"
                        } else {
                            "Private account · name & avatar only"
                        },
                        isBlocked = rec.uid in blockedUids,
                        canInvite = circleName != null,
                        onInvite = { onInvitePerson(rec) },
                        onToggleBlock = { onToggleBlock(rec.uid, rec.uid in blockedUids) },
                        onReport = { reportTargetUid = rec.uid }
                    )
                }

                val extraMatches = searchResults.filter { it.uid != exactResult?.uid }
                if (extraMatches.isNotEmpty()) {
                    Text("Public matches", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    extraMatches.forEach { rec ->
                        PersonRow(
                            record = rec,
                            subtitle = "@${rec.handle} · Public",
                            isBlocked = rec.uid in blockedUids,
                            canInvite = circleName != null,
                            onInvite = { onInvitePerson(rec) },
                            onToggleBlock = { onToggleBlock(rec.uid, rec.uid in blockedUids) },
                            onReport = { reportTargetUid = rec.uid }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    reportTargetUid?.let { uid ->
        ReportReasonDialog(
            title = "Report person",
            onDismiss = { reportTargetUid = null },
            onSubmit = { reason ->
                onReportPerson(uid, reason)
                reportTargetUid = null
            }
        )
    }
}

@Composable
private fun PersonRow(
    record: HandleRecord,
    subtitle: String,
    isBlocked: Boolean,
    canInvite: Boolean,
    onInvite: () -> Unit,
    onToggleBlock: () -> Unit,
    onReport: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Surface(
        color = tokens.bgSecondary,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AvatarBadge(name = record.displayName, colorHex = record.avatarColor, size = 34.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                }
                IconButton(onClick = onToggleBlock) {
                    Icon(Icons.Rounded.Block, contentDescription = if (isBlocked) "Unblock" else "Block", tint = if (isBlocked) tokens.danger else tokens.textSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Rounded.Flag, contentDescription = "Report", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            if (canInvite && !isBlocked) {
                Button(onClick = onInvite, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send invite", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverCirclesDialog(
    entries: List<CircleDirectoryEntry>,
    loading: Boolean,
    hasMore: Boolean,
    onRefresh: (CircleJoinMode?, String) -> Unit,
    onLoadMore: (CircleJoinMode?, String) -> Unit,
    onJoinOpen: (CircleDirectoryEntry) -> Unit,
    onRequestApproval: (CircleDirectoryEntry, String) -> Unit,
    onReportCircle: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var search by remember { mutableStateOf("") }
    var modeFilter by remember { mutableStateOf<CircleJoinMode?>(null) }
    var categoryFilter by remember { mutableStateOf("") }
    var sizeFilter by remember { mutableStateOf(CircleSizeFilter.ANY) }
    var activeThisWeek by remember { mutableStateOf(false) }
    var requestTarget by remember { mutableStateOf<CircleDirectoryEntry?>(null) }
    var requestNote by remember { mutableStateOf("") }
    var reportCircleId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(modeFilter, categoryFilter) {
        onRefresh(modeFilter, categoryFilter)
    }

    val filtered = remember(entries, search, modeFilter, categoryFilter, sizeFilter, activeThisWeek) {
        entries.filter { it.matches(search, modeFilter, categoryFilter, sizeFilter, activeThisWeek) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = tokens.accent)
                Text("Discover circles")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search circles…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = modeFilter == CircleJoinMode.OPEN, onClick = { modeFilter = if (modeFilter == CircleJoinMode.OPEN) null else CircleJoinMode.OPEN }, label = { Text("Open", maxLines = 1, softWrap = false) })
                    FilterChip(selected = modeFilter == CircleJoinMode.APPROVAL, onClick = { modeFilter = if (modeFilter == CircleJoinMode.APPROVAL) null else CircleJoinMode.APPROVAL }, label = { Text("Needs approval", maxLines = 1, softWrap = false) })
                    FilterChip(selected = activeThisWeek, onClick = { activeThisWeek = !activeThisWeek }, label = { Text("Active this week", maxLines = 1, softWrap = false) })
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AppCategory.entries, key = { it.code }) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat.code,
                            onClick = { categoryFilter = if (categoryFilter == cat.code) "" else cat.code },
                            leadingIcon = { Icon(appCategoryIcon(cat.code), contentDescription = null, tint = appCategoryTint(cat.code), modifier = Modifier.size(14.dp)) },
                            label = { Text(cat.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CircleSizeFilter.entries, key = { it.name }) { sz ->
                        FilterChip(selected = sizeFilter == sz, onClick = { sizeFilter = sz }, label = { Text(sz.label, maxLines = 1, softWrap = false) })
                    }
                }

                if (filtered.isEmpty() && !loading) {
                    Text("No public circles match your filters yet.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                } else {
                    filtered.forEach { entry ->
                        Surface(
                            color = tokens.bgSecondary,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary, modifier = Modifier.weight(1f))
                                    SprintStatusBadge(
                                        label = entry.mode().label,
                                        icon = if (entry.mode() == CircleJoinMode.OPEN) Icons.Rounded.Public else Icons.Rounded.Lock,
                                        tint = if (entry.mode() == CircleJoinMode.OPEN) tokens.warning else tokens.accent,
                                        background = if (entry.mode() == CircleJoinMode.OPEN) tokens.warning.copy(alpha = 0.14f) else tokens.accentSubtle
                                    )
                                }
                                if (entry.description.isNotBlank()) {
                                    Text(entry.description, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                                Text("~${entry.memberCount} members", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = {
                                            if (entry.mode() == CircleJoinMode.OPEN) onJoinOpen(entry)
                                            else requestTarget = entry
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (entry.mode() == CircleJoinMode.OPEN) "Join" else "Request", maxLines = 1, softWrap = false)
                                    }
                                    IconButton(onClick = { reportCircleId = entry.circleId }) {
                                        Icon(Icons.Rounded.Flag, contentDescription = "Report circle", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (hasMore) {
                        OutlinedButton(onClick = { onLoadMore(modeFilter, categoryFilter) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Load more", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    requestTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { requestTarget = null },
            title = { Text("Request to join ${target.name}") },
            text = {
                OutlinedTextField(
                    value = requestNote,
                    onValueChange = { requestNote = it.take(140) },
                    label = { Text("Optional note (up to 140 chars)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRequestApproval(target, requestNote.trim())
                    requestNote = ""
                    requestTarget = null
                }) { Text("Send request") }
            },
            dismissButton = {
                TextButton(onClick = { requestTarget = null }) { Text("Cancel") }
            }
        )
    }

    reportCircleId?.let { cid ->
        ReportReasonDialog(
            title = "Report circle",
            onDismiss = { reportCircleId = null },
            onSubmit = { reason ->
                onReportCircle(cid, reason)
                reportCircleId = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CircleDiscoverySettingsDialog(
    circleName: String,
    initialListed: Boolean,
    initialMode: CircleJoinMode,
    initialDescription: String,
    initialCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (listed: Boolean, mode: CircleJoinMode, description: String, categories: List<String>) -> Unit
) {
    var listed by remember { mutableStateOf(initialListed) }
    var mode by remember { mutableStateOf(initialMode) }
    var description by remember { mutableStateOf(initialDescription) }
    val selectedCats = remember { mutableStateListOf<String>().apply { addAll(initialCategories) } }
    var confirmOpenWarn by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Discovery · $circleName") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("List in Discover", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = listed, onCheckedChange = { listed = it })
                }
                if (listed) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CircleJoinMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(m.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(200) },
                        label = { Text("Description (up to 200 chars)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Categories (${selectedCats.size}/3)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppCategory.entries.forEach { cat ->
                            val sel = cat.code in selectedCats
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    if (sel) selectedCats.remove(cat.code)
                                    else if (selectedCats.size < 3) selectedCats.add(cat.code)
                                },
                                label = { Text(cat.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (listed && mode == CircleJoinMode.OPEN && initialMode != CircleJoinMode.OPEN) {
                    confirmOpenWarn = true
                } else {
                    onSave(listed, mode, description.trim(), selectedCats.toList())
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (confirmOpenWarn) {
        AlertDialog(
            onDismissRequest = { confirmOpenWarn = false },
            title = { Text("Make circle Open?") },
            text = { Text("Anyone can join and will see whatever members choose to share.") },
            confirmButton = {
                Button(onClick = {
                    confirmOpenWarn = false
                    onSave(listed, mode, description.trim(), selectedCats.toList())
                }) { Text("Make Open") }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpenWarn = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReportReasonDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val reasons = listOf("Spam or scam", "Harassment", "Inappropriate content", "Impersonation")
    var selected by remember { mutableStateOf(reasons.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                reasons.forEach { r ->
                    FilterChip(selected = selected == r, onClick = { selected = r }, label = { Text(r, maxLines = 1, softWrap = false) })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selected) }) { Text("Submit report") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
