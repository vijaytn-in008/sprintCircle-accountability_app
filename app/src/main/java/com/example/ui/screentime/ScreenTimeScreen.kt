package com.example.ui.screentime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.PeerScreenTimeSnapshot
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalScreenTime
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.model.SprintDateUtils
import com.example.data.screentime.ScreenTimeUsageReader
import com.example.ui.components.AvatarBadge
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintPrimaryButton
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ActiveScreenTimeViewer
import java.time.LocalDate

@Composable
fun ScreenTimeScreen(
    myUid: String,
    circles: List<Circle>,
    activeCircle: Circle?,
    activeCircleMembers: List<CircleMember>,
    hasUsageAccess: Boolean,
    refreshingUsage: Boolean,
    personalScreenTimeByDate: Map<String, PersonalScreenTime>,
    activeViewersAllCircles: List<ActiveScreenTimeViewer>,
    ownerGrantsInActiveCircle: List<ScreenTimeGrant>,
    viewerGrantsInActiveCircle: List<ScreenTimeGrant>,
    peerSnapshots: Map<String, PeerScreenTimeSnapshot>,
    onBack: () -> Unit,
    onSelectCircle: (String) -> Unit,
    onRefreshUsage: () -> Unit,
    onRequestScreenTime: (circleId: String, targetUid: String, targetName: String, shareMineToo: Boolean, myLevel: ScreenTimeLevel) -> Unit,
    onUpdateGrant: (circleId: String, grantId: String, status: ScreenTimeGrantStatus, level: ScreenTimeLevel) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val context = LocalContext.current
    val todayIso = remember { SprintDateUtils.todayIso() }
    val todayScreenTime = personalScreenTimeByDate[todayIso]
    var requestTarget by remember { mutableStateOf<CircleMember?>(null) }

    val otherMembers = remember(activeCircleMembers, myUid) {
        activeCircleMembers.filter { it.memberUid() != myUid }
    }
    val pendingIncoming = remember(ownerGrantsInActiveCircle) {
        ownerGrantsInActiveCircle.filter { it.grantStatus() == ScreenTimeGrantStatus.PENDING }
    }
    val managedGrants = remember(ownerGrantsInActiveCircle) {
        ownerGrantsInActiveCircle.filter {
            it.grantStatus() == ScreenTimeGrantStatus.ACCEPTED || it.grantStatus() == ScreenTimeGrantStatus.PAUSED
        }
    }

    // Real 7-day window from personalScreenTimeByDate
    val last7Days = remember(todayIso, personalScreenTimeByDate) {
        val today = SprintDateUtils.parseOrNull(todayIso) ?: LocalDate.now()
        (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val iso = d.toString()
            val mins = personalScreenTimeByDate[iso]?.totalMinutes ?: 0
            Triple(iso, SprintDateUtils.formatWeekdayInitial(iso), mins)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Bar
            item(key = "st_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("screen_time_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary
                            )
                        }
                        Column {
                            Text(
                                text = "Screen Time",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Digital discipline · consent-only sharing",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    if (hasUsageAccess) {
                        Surface(
                            color = tokens.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("screen_time_refresh_button")
                                .clickable(enabled = !refreshingUsage, onClick = onRefreshUsage)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh screen time",
                                    tint = if (refreshingUsage) tokens.accent else tokens.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Prominent Active Viewers Banner
            item(key = "st_viewers_banner") {
                ScreenTimeActiveViewersBanner(activeViewers = activeViewersAllCircles)
            }

            // 3. Usage Access Walkthrough OR Personal Usage Hero + 7-Day Bar Chart + Top Apps
            if (!hasUsageAccess) {
                item(key = "st_usage_walkthrough") {
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = tokens.accentSubtle,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Smartphone,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Enable Usage Access (Optional)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Private by default until you accept a request.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "1. Tap \"Open Usage Access\" below.\n2. Select SprintCircle and toggle \"Permit usage access\".\n3. Return here to see your daily totals, 7-day trend, and top apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        SprintPrimaryButton(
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
                // Today Hero + 7-Day Usage Chart
                item(key = "st_personal_chart") {
                    val todayMins = todayScreenTime?.totalMinutes ?: 0
                    val weekAvgMins = remember(last7Days) {
                        val nonZero = last7Days.map { it.third }.filter { it > 0 }
                        if (nonZero.isEmpty()) 0 else nonZero.average().toInt()
                    }
                    val maxMins = remember(last7Days) {
                        (last7Days.maxOfOrNull { it.third } ?: 0).coerceAtLeast(60)
                    }

                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "TODAY'S SCREEN TIME",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.7.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.textSecondary
                                )
                                Text(
                                    text = PeriodUtils.formatDurationMinutes(todayMins),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.textPrimary
                                )
                            }
                            SprintStatusBadge(
                                label = "7d avg ${PeriodUtils.formatDurationMinutes(weekAvgMins)}",
                                tint = tokens.accent,
                                background = tokens.accentSubtle
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        // 7-Day Proportional Bar Chart
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            last7Days.forEach { (iso, dayInitial, mins) ->
                                val isToday = iso == todayIso
                                val fraction = if (mins <= 0) 0.04f else (mins.toFloat() / maxMins).coerceIn(0.08f, 1f)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    if (mins > 0) {
                                        Text(
                                            text = if (mins >= 60) "${mins / 60}h" else "${mins}m",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontSize = 9.sp
                                            ),
                                            color = if (isToday) tokens.accent else tokens.textSecondary,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height((76f * fraction).dp)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                            .background(
                                                when {
                                                    mins <= 0 -> tokens.surfaceVariant
                                                    isToday -> tokens.accent
                                                    else -> tokens.accent.copy(alpha = 0.45f)
                                                }
                                            )
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = dayInitial,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isToday) tokens.textPrimary else tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Top Apps Breakdown
                item(key = "st_top_apps") {
                    val apps = todayScreenTime?.topApps.orEmpty().take(6)
                    val maxAppMins = (apps.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(
                            title = "Top Apps Today",
                            trailingText = if (apps.isNotEmpty()) "${apps.size} apps" else null
                        )
                        SprintSurface(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            if (apps.isEmpty()) {
                                Text(
                                    text = "Tap the refresh icon above to read today's private app breakdown.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                apps.forEachIndexed { idx, app ->
                                    val barRatio = (app.minutes.toFloat() / maxAppMins).coerceIn(0.05f, 1f)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = app.appName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = PeriodUtils.formatDurationMinutes(app.minutes),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = tokens.accent
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(tokens.surfaceVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(barRatio)
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(tokens.accent)
                                            )
                                        }
                                    }
                                    if (idx < apps.lastIndex) {
                                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Consent-Based Circle Sharing Section
            if (circles.isNotEmpty() && activeCircle != null) {
                item(key = "st_circle_picker") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(
                            title = "Circle Accountability",
                            trailingText = activeCircle.name
                        )
                        if (circles.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(circles, key = { it.id }) { c ->
                                    val selected = c.id == activeCircle.id
                                    Surface(
                                        color = if (selected) tokens.accentSubtle else tokens.bgSecondary,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) tokens.accent else tokens.divider
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectCircle(c.id) }
                                    ) {
                                        Text(
                                            text = c.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) tokens.accent else tokens.textSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Incoming Requests
                if (pendingIncoming.isNotEmpty()) {
                    item(key = "st_incoming_requests") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(
                                title = "Pending Requests",
                                trailingText = "${pendingIncoming.size}"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                pendingIncoming.forEach { grant ->
                                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "${grant.viewerName.ifBlank { "A member" }} requested your screen time",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.textPrimary
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    onUpdateGrant(activeCircle.id, grant.id, ScreenTimeGrantStatus.ACCEPTED, ScreenTimeLevel.TOTAL_ONLY)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Total only", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onUpdateGrant(activeCircle.id, grant.id, ScreenTimeGrantStatus.ACCEPTED, ScreenTimeLevel.TOTAL_AND_APPS)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Total + apps", maxLines = 1)
                                            }
                                            IconButton(
                                                onClick = {
                                                    onUpdateGrant(activeCircle.id, grant.id, ScreenTimeGrantStatus.DECLINED, ScreenTimeLevel.TOTAL_ONLY)
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Decline request", tint = tokens.textSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Active / Paused Grants I've given in this circle
                if (managedGrants.isNotEmpty()) {
                    item(key = "st_managed_grants") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(title = "Shared by Me in ${activeCircle.name}")
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                managedGrants.forEach { grant ->
                                    OwnerGrantManageRow(
                                        grant = grant,
                                        onToggleLevel = {
                                            val nextLevel = if (grant.grantLevel() == ScreenTimeLevel.TOTAL_ONLY) {
                                                ScreenTimeLevel.TOTAL_AND_APPS
                                            } else ScreenTimeLevel.TOTAL_ONLY
                                            onUpdateGrant(activeCircle.id, grant.id, grant.grantStatus(), nextLevel)
                                        },
                                        onTogglePause = {
                                            val nextStatus = if (grant.grantStatus() == ScreenTimeGrantStatus.ACCEPTED) {
                                                ScreenTimeGrantStatus.PAUSED
                                            } else ScreenTimeGrantStatus.ACCEPTED
                                            onUpdateGrant(activeCircle.id, grant.id, nextStatus, grant.grantLevel())
                                        },
                                        onRevoke = {
                                            onUpdateGrant(activeCircle.id, grant.id, ScreenTimeGrantStatus.REVOKED, grant.grantLevel())
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Circle Members' Screen Time (Request or View)
                if (otherMembers.isNotEmpty()) {
                    item(key = "st_peer_list") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SprintSectionHeader(title = "Members in ${activeCircle.name}")
                            SprintSurface(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                otherMembers.forEachIndexed { idx, peer ->
                                    val peerUid = peer.memberUid()
                                    val myViewerGrant = viewerGrantsInActiveCircle.firstOrNull { it.ownerUid == peerUid }
                                    val snapshot = peerSnapshots[peerUid]
                                    val status = myViewerGrant?.grantStatus()

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AvatarBadge(
                                                name = peer.displayName,
                                                colorHex = peer.avatarColor,
                                                photoUrl = peer.photoUrl,
                                                size = 38.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = peer.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary
                                                )
                                                Text(
                                                    text = when (status) {
                                                        ScreenTimeGrantStatus.ACCEPTED ->
                                                            if (myViewerGrant.grantLevel() == ScreenTimeLevel.TOTAL_AND_APPS) "Total + top apps"
                                                            else "Daily total only"
                                                        ScreenTimeGrantStatus.PENDING -> "Waiting for approval"
                                                        ScreenTimeGrantStatus.PAUSED -> "Paused by ${peer.displayName}"
                                                        else -> "Consent required"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            when (status) {
                                                ScreenTimeGrantStatus.ACCEPTED -> {
                                                    Text(
                                                        text = snapshot?.todayTotalMinutes?.let { PeriodUtils.formatDurationMinutes(it) } ?: "—",
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = tokens.accent
                                                    )
                                                }
                                                ScreenTimeGrantStatus.PENDING -> {
                                                    SprintStatusBadge(
                                                        label = "Pending",
                                                        icon = Icons.Rounded.HourglassTop,
                                                        tint = tokens.warning,
                                                        background = tokens.warningSubtle
                                                    )
                                                }
                                                ScreenTimeGrantStatus.PAUSED -> {
                                                    SprintStatusBadge(
                                                        label = "Paused",
                                                        tint = tokens.textSecondary,
                                                        background = tokens.surfaceVariant
                                                    )
                                                }
                                                else -> {
                                                    OutlinedButton(
                                                        onClick = { requestTarget = peer },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.testTag("screen_time_request_$peerUid")
                                                    ) {
                                                        Text("Request")
                                                    }
                                                }
                                            }
                                        }

                                        if (status == ScreenTimeGrantStatus.ACCEPTED &&
                                            myViewerGrant.grantLevel() == ScreenTimeLevel.TOTAL_AND_APPS
                                        ) {
                                            val peerApps = snapshot?.topApps.orEmpty().take(4)
                                            if (peerApps.isNotEmpty()) {
                                                Text(
                                                    text = peerApps.joinToString(" · ") {
                                                        "${it.appName} ${PeriodUtils.formatDurationMinutes(it.minutes)}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary,
                                                    modifier = Modifier.padding(start = 50.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (idx < otherMembers.lastIndex) {
                                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Request dialog with "Share mine too" checkbox + level picker
    requestTarget?.let { target ->
        if (activeCircle != null) {
            ScreenTimeConsentRequestDialog(
                targetName = target.displayName,
                onDismiss = { requestTarget = null },
                onSend = { shareMineToo, myLevel ->
                    onRequestScreenTime(activeCircle.id, target.memberUid(), target.displayName, shareMineToo, myLevel)
                    requestTarget = null
                }
            )
        }
    }
}

@Composable
private fun ScreenTimeConsentRequestDialog(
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
                    text = "$targetName decides whether to accept, can choose Total only or Total + top apps, and can pause or revoke anytime.",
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
