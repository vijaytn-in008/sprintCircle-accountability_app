package com.example.ui.screentime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CircleMember
import com.example.data.model.PeerScreenTimeSnapshot
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalScreenTime
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.screentime.ScreenTimeUsageReader
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPillButton
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ActiveScreenTimeViewer

/**
 * Clear banner showing who can currently see the user's screen time across circles.
 * Shown both in CircleScreen's Screen Time card and in Settings -> Privacy Center.
 */
@Composable
fun ScreenTimeActiveViewersBanner(
    activeViewers: List<ActiveScreenTimeViewer>,
    modifier: Modifier = Modifier
) {
    val tokens = com.example.ui.theme.LocalSprintTokens.current
    val sharing = activeViewers.isNotEmpty()
    Surface(
        color = if (sharing) tokens.accentSubtle else tokens.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (sharing) tokens.accent.copy(alpha = 0.45f) else tokens.divider
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("screen_time_active_viewers_banner")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (sharing) Icons.Rounded.Visibility else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (sharing) tokens.accent else tokens.success,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (sharing) {
                        "Sharing screen time with ${activeViewers.size} ${if (activeViewers.size == 1) "person" else "people"}"
                    } else {
                        "Your screen time is completely private"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                Text(
                    text = if (sharing) {
                        activeViewers.joinToString(" · ") { v ->
                            "${v.grant.viewerName.ifBlank { "Member" }} (${v.grant.grantLevel().shortLabel}, ${v.circleName})"
                        }
                    } else {
                        "No active viewers. Published screen time is deleted whenever 0 active grants remain."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

/**
 * Full Screen Time consent & sharing panel for an active circle.
 */
@Composable
fun CircleScreenTimeCard(
    circleId: String,
    circleName: String,
    myUid: String,
    hasUsageAccess: Boolean,
    refreshingUsage: Boolean,
    todayScreenTime: PersonalScreenTime?,
    otherMembers: List<CircleMember>,
    activeViewersAllCircles: List<ActiveScreenTimeViewer>,
    ownerGrantsInCircle: List<ScreenTimeGrant>,
    viewerGrantsInCircle: List<ScreenTimeGrant>,
    peerSnapshots: Map<String, PeerScreenTimeSnapshot>,
    onRefreshUsage: () -> Unit,
    onRequestScreenTime: (targetUid: String, targetName: String, shareMineToo: Boolean, myLevel: ScreenTimeLevel) -> Unit,
    onUpdateGrant: (grantId: String, status: ScreenTimeGrantStatus, level: ScreenTimeLevel) -> Unit
) {
    val context = LocalContext.current
    var requestTarget by remember { mutableStateOf<CircleMember?>(null) }

    val pendingIncoming = remember(ownerGrantsInCircle) {
        ownerGrantsInCircle.filter { it.grantStatus() == ScreenTimeGrantStatus.PENDING }
    }
    val managedGrants = remember(ownerGrantsInCircle) {
        ownerGrantsInCircle.filter {
            it.grantStatus() == ScreenTimeGrantStatus.ACCEPTED || it.grantStatus() == ScreenTimeGrantStatus.PAUSED
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Screen Time (Consent Only)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Opt-in per person · pause or revoke anytime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (hasUsageAccess) {
                IconButton(
                    onClick = onRefreshUsage,
                    enabled = !refreshingUsage,
                    modifier = Modifier.testTag("screen_time_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh screen time")
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        ScreenTimeActiveViewersBanner(activeViewers = activeViewersAllCircles)

        Spacer(Modifier.height(12.dp))

        // 1. Friendly Usage Access walkthrough OR Private Today summary
        if (!hasUsageAccess) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enable Usage Access (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "1) Tap 'Open Usage Access' below\n2) Select SprintCircle and turn on 'Permit usage access'\n3) Return here — your daily total & top apps stay 100% private unless you accept a request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GradientPillButton(
                        text = "Open Usage Access Settings",
                        icon = Icons.Rounded.Smartphone,
                        onClick = {
                            runCatching {
                                context.startActivity(ScreenTimeUsageReader.buildUsageAccessSettingsIntent())
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("screen_time_open_usage_access_button")
                    )
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("My Screen Time Today", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = PeriodUtils.formatDurationMinutes(todayScreenTime?.totalMinutes ?: 0),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val apps = todayScreenTime?.topApps.orEmpty().take(5)
                    if (apps.isNotEmpty()) {
                        Text(
                            text = apps.joinToString(" · ") { "${it.appName} ${PeriodUtils.formatDurationMinutes(it.minutes)}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Tap refresh to read today's private totals & top apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2. Incoming Requests for MY screen time
        if (pendingIncoming.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Requests to see your screen time (${pendingIncoming.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pendingIncoming.forEach { grant ->
                    IncomingRequestRow(
                        grant = grant,
                        onAccept = { level ->
                            onUpdateGrant(grant.id, ScreenTimeGrantStatus.ACCEPTED, level)
                        },
                        onDecline = {
                            onUpdateGrant(grant.id, ScreenTimeGrantStatus.DECLINED, ScreenTimeLevel.TOTAL_ONLY)
                        }
                    )
                }
            }
        }

        // 3. People I've granted access to in this circle (Active or Paused)
        if (managedGrants.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Who can see my screen time in $circleName",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                managedGrants.forEach { grant ->
                    OwnerGrantManageRow(
                        grant = grant,
                        onToggleLevel = {
                            val nextLevel = if (grant.grantLevel() == ScreenTimeLevel.TOTAL_ONLY) {
                                ScreenTimeLevel.TOTAL_AND_APPS
                            } else ScreenTimeLevel.TOTAL_ONLY
                            onUpdateGrant(grant.id, grant.grantStatus(), nextLevel)
                        },
                        onTogglePause = {
                            val nextStatus = if (grant.grantStatus() == ScreenTimeGrantStatus.ACCEPTED) {
                                ScreenTimeGrantStatus.PAUSED
                            } else ScreenTimeGrantStatus.ACCEPTED
                            onUpdateGrant(grant.id, nextStatus, grant.grantLevel())
                        },
                        onRevoke = {
                            onUpdateGrant(grant.id, ScreenTimeGrantStatus.REVOKED, grant.grantLevel())
                        }
                    )
                }
            }
        }

        // 4. Circle Peers' Screen Time (Request or View if Accepted)
        if (otherMembers.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Circle Members' Screen Time",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                otherMembers.forEach { peer ->
                    val peerUid = peer.memberUid()
                    val myViewerGrant = viewerGrantsInCircle.firstOrNull { it.ownerUid == peerUid }
                    val snapshot = peerSnapshots[peerUid]
                    val status = myViewerGrant?.grantStatus()

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                when (status) {
                                    ScreenTimeGrantStatus.ACCEPTED -> {
                                        Text(
                                            text = snapshot?.todayTotalMinutes?.let { PeriodUtils.formatDurationMinutes(it) } ?: "No data yet",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    ScreenTimeGrantStatus.PENDING -> {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Rounded.HourglassTop, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Text("Requested", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                        }
                                    }
                                    ScreenTimeGrantStatus.PAUSED -> {
                                        Text("Paused by ${peer.displayName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    else -> {
                                        OutlinedButton(
                                            onClick = { requestTarget = peer },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.testTag("screen_time_request_$peerUid")
                                        ) {
                                            Text("Request")
                                        }
                                    }
                                }
                            }
                            if (status == ScreenTimeGrantStatus.ACCEPTED) {
                                val level = myViewerGrant.grantLevel()
                                Text(
                                    text = if (level == ScreenTimeLevel.TOTAL_AND_APPS) {
                                        val apps = snapshot?.topApps.orEmpty().take(5)
                                        if (apps.isNotEmpty()) {
                                            "Top apps: " + apps.joinToString(" · ") { "${it.appName} ${PeriodUtils.formatDurationMinutes(it.minutes)}" }
                                        } else "Total + top apps shared"
                                    } else {
                                        "Daily total only"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Request dialog with "Share mine too" checkbox + my level picker
    requestTarget?.let { target ->
        ScreenTimeRequestDialog(
            targetName = target.displayName,
            onDismiss = { requestTarget = null },
            onSend = { shareMineToo, myLevel ->
                onRequestScreenTime(target.memberUid(), target.displayName, shareMineToo, myLevel)
                requestTarget = null
            }
        )
    }
}

@Composable
private fun IncomingRequestRow(
    grant: ScreenTimeGrant,
    onAccept: (ScreenTimeLevel) -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "${grant.viewerName.ifBlank { "A member" }} wants to see your screen time",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onAccept(ScreenTimeLevel.TOTAL_ONLY) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Total only", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onAccept(ScreenTimeLevel.TOTAL_AND_APPS) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Total + apps", maxLines = 1)
                }
                IconButton(onClick = onDecline) {
                    Icon(Icons.Rounded.Close, contentDescription = "Decline request")
                }
            }
        }
    }
}

@Composable
fun OwnerGrantManageRow(
    grant: ScreenTimeGrant,
    circleLabel: String? = null,
    onToggleLevel: () -> Unit,
    onTogglePause: () -> Unit,
    onRevoke: () -> Unit
) {
    val isActive = grant.grantStatus() == ScreenTimeGrantStatus.ACCEPTED
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = grant.viewerName.ifBlank { "Member" } + (circleLabel?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${grant.grantStatus().label} · ${grant.grantLevel().label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onTogglePause) {
                        Icon(
                            imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isActive) "Pause sharing" else "Resume sharing"
                        )
                    }
                    IconButton(onClick = onRevoke) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = "Revoke access",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            FilterChip(
                selected = grant.grantLevel() == ScreenTimeLevel.TOTAL_AND_APPS,
                onClick = onToggleLevel,
                label = {
                    Text(
                        if (grant.grantLevel() == ScreenTimeLevel.TOTAL_ONLY) {
                            "Level: Total only (tap to include top apps)"
                        } else {
                            "Level: Total + top apps (tap for total only)"
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun ScreenTimeRequestDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onSend: (shareMineToo: Boolean, myLevel: ScreenTimeLevel) -> Unit
) {
    var shareMineToo by remember { mutableStateOf(true) }
    var myLevel by remember { mutableStateOf(ScreenTimeLevel.TOTAL_ONLY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request $targetName's screen time") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$targetName will decide whether to accept, and can choose Total only or Total + top apps, or pause/revoke anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { shareMineToo = !shareMineToo },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = shareMineToo,
                        onCheckedChange = { shareMineToo = it },
                        modifier = Modifier.testTag("screen_time_share_mine_too_checkbox")
                    )
                    Column {
                        Text("Share mine too", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Immediately lets $targetName view your screen time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (shareMineToo) {
                    Text("Level to share with $targetName:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScreenTimeLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = myLevel == lvl,
                                onClick = { myLevel = lvl },
                                label = { Text(lvl.shortLabel) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(shareMineToo, myLevel) }) {
                Text("Send request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
