package com.example.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.local.ReminderSettings
import com.example.data.model.AppUpdateInfo
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.HabitPrivacy
import com.example.data.model.PeriodUtils
import com.example.data.model.PersonalHabit
import com.example.data.model.PersonalScreenTime
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.model.ShareMode
import com.example.data.model.SprintStats
import com.example.data.model.UserProfile
import com.example.data.notifications.SprintCircleNotificationChannels
import com.example.ui.components.AvatarBadge
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintPrimaryButton
import com.example.ui.components.SprintSecondaryButton
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintSegmentedControl
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AccentStyle
import com.example.ui.theme.AvatarPaletteHex
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ActiveScreenTimeViewer
import kotlinx.coroutines.delay

/**
 * 5th Primary Tab: Profile & Settings.
 * Houses Personal Profile Hero + Productivity Summary, Quick Access Hub to Sprint Analytics /
 * Screen Time / Privacy Center, and clean grouped Settings sections.
 */
@Composable
fun SettingsScreen(
    userProfile: UserProfile,
    activeHabits: List<PersonalHabit>,
    circles: List<Circle>,
    membersByCircle: Map<String, List<CircleMember>>,
    themeMode: ThemeMode,
    accentStyle: AccentStyle,
    myStats: SprintStats = SprintStats(0, 0, 0, 0, 0, 0, 0),
    hasUsageAccess: Boolean = false,
    todayScreenTime: PersonalScreenTime? = null,
    reminderSettings: ReminderSettings = ReminderSettings(),
    activeScreenTimeViewers: List<ActiveScreenTimeViewer> = emptyList(),
    ownerScreenTimeGrantsByCircle: Map<String, List<ScreenTimeGrant>> = emptyMap(),
    busy: Boolean,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenSprintAnalytics: () -> Unit = {},
    onOpenScreenTime: () -> Unit = {},
    onOpenPrivacyCenter: () -> Unit = {},
    onOpenIdentity: () -> Unit = {},
    onUpdateReminderSettings: ((ReminderSettings) -> ReminderSettings) -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    identitySummary: String = "",
    onSetAccountVisibility: (com.example.data.model.AccountVisibility) -> Unit = {},
    onClaimHandle: (String) -> Unit = {},
    onSaveProfile: (displayName: String, avatarColor: String) -> Unit,
    onSetHabitPrivacy: (habitId: String, privacy: HabitPrivacy, visibleToUids: List<String>) -> Unit = { _, _, _ -> },
    onUpdateCircleSharing: (
        circleId: String,
        shareProgress: ShareMode,
        shareProgressWith: List<String>,
        shareReflections: ShareMode,
        shareReflectionsWith: List<String>
    ) -> Unit = { _, _, _, _, _ -> },
    onUpdateScreenTimeGrant: (circleId: String, grantId: String, status: ScreenTimeGrantStatus, level: ScreenTimeLevel) -> Unit = { _, _, _, _ -> },
    onUpdateDailyReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit = { _, _, _ -> },
    onUpdatePeerCompletionAlerts: (enabled: Boolean) -> Unit = {},
    chatNotificationsEnabled: Boolean = true,
    onToggleChatNotifications: (Boolean) -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentStyle: (AccentStyle) -> Unit,
    onImportPdf: () -> Unit,
    onOpenAiCreator: () -> Unit = {},
    isGuest: Boolean = false,
    availableAppUpdate: AppUpdateInfo? = null,
    checkingAppUpdate: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    onOpenHelpBot: () -> Unit = {},
    onConnectGoogleAccount: () -> Unit = {},
    onExitGuestMode: (wipeLocalData: Boolean) -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccountAndData: (ownedCircleTransfers: Map<String, String?>) -> Unit
) {
    val tokens = LocalSprintTokens.current
    val context = LocalContext.current
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingNotificationAction?.invoke()
        }
        pendingNotificationAction = null
    }
    val runWithNotificationPermission: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !SprintCircleNotificationChannels.hasNotificationPermission(context)
        ) {
            pendingNotificationAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    var displayName by remember(userProfile.uid) { mutableStateOf(userProfile.displayName) }
    var avatarColor by remember(userProfile.uid) { mutableStateOf(userProfile.avatarColor) }
    var editingProfile by remember { mutableStateOf(false) }

    // Auto-save profile changes with brief debounce
    LaunchedEffect(displayName, avatarColor) {
        if (displayName.trim().isNotEmpty() &&
            (displayName != userProfile.displayName || avatarColor != userProfile.avatarColor)
        ) {
            delay(500)
            onSaveProfile(displayName.trim(), avatarColor)
        }
    }

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showExitGuestDialog by remember { mutableStateOf(false) }

    val ownedCircles = remember(circles, userProfile.uid) {
        circles.filter { it.ownerUid == userProfile.uid }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Header
            item(key = "profile_top_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
                            }
                        }
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                    }
                    Surface(
                        color = tokens.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.divider),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { editingProfile = !editingProfile }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (editingProfile) "Done" else "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary
                            )
                        }
                    }
                }
            }

            // 2. Profile Hero + Real Productivity Summary
            item(key = "settings_profile_hero") {
                SprintSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AvatarBadge(
                            name = displayName.ifBlank { "You" },
                            colorHex = avatarColor,
                            photoUrl = userProfile.photoUrl,
                            size = 62.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = displayName.ifBlank { "SprintCircle Member" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                                if (isGuest) {
                                    SprintStatusBadge(
                                        label = "Guest",
                                        tint = tokens.accent,
                                        background = tokens.accentSubtle
                                    )
                                }
                            }
                            Text(
                                text = if (isGuest) {
                                    "${activeHabits.size} active habits · Stored on this device"
                                } else {
                                    "${activeHabits.size} active habits · ${circles.size} ${if (circles.size == 1) "circle" else "circles"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    AnimatedVisibility(visible = editingProfile) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it.take(60) },
                                label = { Text("Display name (auto-saves)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_name_input")
                            )
                            Spacer(Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AvatarPaletteHex) { hex ->
                                    val selected = hex.equals(avatarColor, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(hex))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) tokens.textPrimary else Color.White.copy(alpha = 0.35f),
                                                shape = CircleShape
                                            )
                                            .clickable { avatarColor = hex },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    SprintDivider()
                    Spacer(Modifier.height(14.dp))

                    // Real Personal Productivity Summary Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileStatColumn("SPRINT", "${myStats.overallRatePercent}%", tokens.accent)
                        ProfileStatColumn("TODAY", "${myStats.todayPercent}%", tokens.textPrimary)
                        ProfileStatColumn("STREAK", "${myStats.currentStreak}d", tokens.success)
                        ProfileStatColumn("CIRCLES", "${circles.size}", tokens.warning)
                    }
                }
            }

            // 3. Quick Access Hub (Sprint Analytics, Screen Time, Privacy Center)
            item(key = "profile_quick_hub") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SprintSectionHeader(title = "Productivity & Privacy Hub")
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        HubNavRow(
                            icon = Icons.Rounded.Insights,
                            iconTint = tokens.accent,
                            iconBg = tokens.accentSubtle,
                            title = "Sprint Analytics",
                            subtitle = "Contribution heatmap, matrix & reflections",
                            trailingBadge = "${myStats.overallRatePercent}%",
                            onClick = onOpenSprintAnalytics,
                            modifier = Modifier.testTag("profile_open_sprint_analytics")
                        )
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        HubNavRow(
                            icon = Icons.Rounded.Smartphone,
                            iconTint = tokens.accentSecondary,
                            iconBg = tokens.accentSubtle,
                            title = "Screen Time",
                            subtitle = if (hasUsageAccess) {
                                "Today ${PeriodUtils.formatDurationMinutes(todayScreenTime?.totalMinutes ?: 0)} · 7-day breakdown"
                            } else {
                                "Optional digital wellness & consent sharing"
                            },
                            trailingBadge = if (hasUsageAccess) PeriodUtils.formatDurationMinutes(todayScreenTime?.totalMinutes ?: 0) else "Off",
                            onClick = onOpenScreenTime,
                            modifier = Modifier.testTag("profile_open_screen_time")
                        )
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        HubNavRow(
                            icon = Icons.Rounded.Shield,
                            iconTint = tokens.success,
                            iconBg = tokens.successSubtle,
                            title = "Privacy Center",
                            subtitle = "Mutual visibility matrix, habit privacy & consent",
                            trailingBadge = if (activeScreenTimeViewers.isEmpty()) "Private" else "${activeScreenTimeViewers.size} ST",
                            onClick = onOpenPrivacyCenter,
                            modifier = Modifier.testTag("profile_open_privacy_center")
                        )
                        if (com.example.AppConfig.ENABLE_IDENTITY) {
                            SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            HubNavRow(
                                icon = Icons.Rounded.Person,
                                iconTint = tokens.accent,
                                iconBg = tokens.accentSubtle,
                                title = "My identity",
                                subtitle = identitySummary.ifBlank { "Current & desired statements, pillars & timeline" },
                                trailingBadge = if (identitySummary.isBlank()) "Set" else "Edit",
                                onClick = onOpenIdentity,
                                modifier = Modifier.testTag("profile_open_identity")
                            )
                        }
                    }
                }
            }

            // 3b. Phase 2: Account Visibility & @handle (optional, PRIVATE by default)
            if (!isGuest && com.example.AppConfig.ENABLE_PUBLIC_ACCOUNTS) {
                item(key = "settings_account_visibility") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(title = "Account & Handle")
                        com.example.ui.visibility.AccountAndHandleCard(
                            currentHandle = userProfile.handle,
                            visibility = com.example.data.model.AccountVisibility.fromRaw(userProfile.accountVisibility),
                            busy = busy,
                            onSetVisibility = onSetAccountVisibility,
                            onClaimHandle = onClaimHandle
                        )
                    }
                }
            }

            // 4. Appearance
            item(key = "settings_appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SprintSectionHeader(title = "Appearance")
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        SprintSegmentedControl(
                            options = ThemeMode.entries,
                            selected = themeMode,
                            labelFor = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                            onSelect = onSetThemeMode
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Color Palette & App Icon",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccentStyle.entries.forEach { style ->
                                val selected = accentStyle == style
                                Surface(
                                    color = if (selected) style.primaryHex.copy(alpha = 0.18f) else tokens.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) style.primaryHex else tokens.divider
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetAccentStyle(style) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(style.primaryHex)
                                        )
                                        Text(
                                            text = style.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) tokens.textPrimary else tokens.textSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Notifications & Reminders
            item(key = "settings_reminders") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SprintSectionHeader(title = "Reminders")
                    if (com.example.AppConfig.ENABLE_ENHANCED_REMINDERS) {
                        EnhancedRemindersCard(
                            settings = reminderSettings,
                            onUpdateSettings = onUpdateReminderSettings,
                            onRequestNotificationPermission = { runWithNotificationPermission {} },
                            onSendTestNotification = {
                                runWithNotificationPermission { onSendTestNotification() }
                            }
                        )
                    }
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Circle completion alerts",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Notify when mutually shared circle members finish their day.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Switch(
                                checked = reminderSettings.peerCompletionAlertsEnabled,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        runWithNotificationPermission {
                                            onUpdatePeerCompletionAlerts(true)
                                        }
                                    } else {
                                        onUpdatePeerCompletionAlerts(false)
                                    }
                                },
                                modifier = Modifier.testTag("settings_peer_alerts_switch")
                            )
                        }
                    }
                }
            }

            // 5b. Phase 3: Messages
            if (com.example.AppConfig.ENABLE_CIRCLE_CHAT) {
                item(key = "settings_messages") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SprintSectionHeader(title = "Messages")
                        com.example.ui.chat.MessagesSettingsCard(
                            isGuest = isGuest,
                            notificationsEnabled = chatNotificationsEnabled,
                            onToggleNotifications = onToggleChatNotifications
                        )
                    }
                }
            }

            // 6. Data Management & About
            item(key = "settings_data_about") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SprintSectionHeader(title = "Data & About")
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        HubNavRow(
                            icon = Icons.Rounded.AutoAwesome,
                            iconTint = tokens.accent,
                            iconBg = tokens.accentSubtle,
                            title = "Create Habits with AI",
                            subtitle = "Speak or type your routine to build habits",
                            trailingBadge = "Voice/Text",
                            onClick = onOpenAiCreator,
                            modifier = Modifier.testTag("settings_ai_creator_button")
                        )
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        HubNavRow(
                            icon = Icons.Rounded.Description,
                            iconTint = tokens.accentSecondary,
                            iconBg = tokens.accentSubtle,
                            title = "Import Habits (Any File)",
                            subtitle = "Excel, Word, PDF, CSV, or text with AI",
                            trailingBadge = null,
                            onClick = onImportPdf,
                            modifier = Modifier.testTag("settings_import_pdf_button")
                        )
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        HubNavRow(
                            icon = Icons.Rounded.SystemUpdate,
                            iconTint = if (availableAppUpdate != null) tokens.accent else tokens.textSecondary,
                            iconBg = if (availableAppUpdate != null) tokens.accentSubtle else tokens.surfaceVariant,
                            title = "App version & updates",
                            subtitle = when {
                                availableAppUpdate != null ->
                                    "Update v${availableAppUpdate.latestVersionName} available · Tap to download"
                                checkingAppUpdate ->
                                    "Checking for updates..."
                                else ->
                                    "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · Tap to check"
                            },
                            trailingBadge = if (availableAppUpdate != null) "Update" else "v${BuildConfig.VERSION_NAME}",
                            onClick = onCheckForUpdates,
                            modifier = Modifier.testTag("settings_check_updates_button")
                        )
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        HubNavRow(
                            icon = Icons.Rounded.Info,
                            iconTint = tokens.accent,
                            iconBg = tokens.accentSubtle,
                            title = "Help Assistant (Offline)",
                            subtitle = "Local step-by-step guide · no API keys or internet needed",
                            trailingBadge = "Help",
                            onClick = onOpenHelpBot,
                            modifier = Modifier.testTag("settings_open_help_bot_button")
                        )
                        SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = tokens.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "About SprintCircle",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Private-first personal productivity & mutual circle accountability · Offline-ready.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 7. Account Actions
            item(key = "settings_account") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SprintSectionHeader(title = "Account")
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        if (isGuest) {
                            Text(
                                text = "Connect a Google Account to back up your habits end-to-end and join accountability circles. Your Guest data transfers automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                            Spacer(Modifier.height(12.dp))
                            SprintPrimaryButton(
                                text = "Connect Google Account",
                                icon = Icons.AutoMirrored.Rounded.Login,
                                enabled = !busy,
                                onClick = onConnectGoogleAccount,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_connect_google_button")
                            )
                            Spacer(Modifier.height(10.dp))
                            SprintSecondaryButton(
                                text = "Exit Guest Mode",
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                enabled = !busy,
                                onClick = { showExitGuestDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_exit_guest_button")
                            )
                        } else {
                            SprintSecondaryButton(
                                text = "Sign out",
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                enabled = !busy,
                                onClick = onSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_sign_out_button")
                            )
                            Spacer(Modifier.height(10.dp))
                            SprintSecondaryButton(
                                text = "Delete my account and data",
                                icon = Icons.Rounded.DeleteForever,
                                destructive = true,
                                enabled = !busy,
                                onClick = { showDeleteAccountDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_delete_account_button")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExitGuestDialog) {
        AlertDialog(
            onDismissRequest = { showExitGuestDialog = false },
            title = { Text("Exit Guest Mode?") },
            text = {
                Text(
                    "You can keep your Guest habits on this device for later or clear them before returning to the welcome screen.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitGuestDialog = false
                        onExitGuestMode(false)
                    }
                ) { Text("Keep & exit") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExitGuestDialog = false
                        onExitGuestMode(true)
                    }
                ) { Text("Clear data & exit", color = MaterialTheme.colorScheme.error) }
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountTransferOrDeleteDialog(
            ownedCircles = ownedCircles,
            membersByCircle = membersByCircle,
            currentUid = userProfile.uid,
            onDismiss = { showDeleteAccountDialog = false },
            onConfirmDelete = { transfers ->
                showDeleteAccountDialog = false
                onDeleteAccountAndData(transfers)
            }
        )
    }
}

@Composable
private fun ProfileStatColumn(label: String, value: String, color: Color) {
    val tokens = LocalSprintTokens.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.5.sp),
            color = tokens.textSecondary
        )
    }
}

@Composable
private fun HubNavRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    trailingBadge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = iconBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
        if (trailingBadge != null) {
            SprintStatusBadge(
                label = trailingBadge,
                tint = tokens.textPrimary,
                background = tokens.surfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DeleteAccountTransferOrDeleteDialog(
    ownedCircles: List<Circle>,
    membersByCircle: Map<String, List<CircleMember>>,
    currentUid: String,
    onDismiss: () -> Unit,
    onConfirmDelete: (ownedCircleTransfers: Map<String, String?>) -> Unit
) {
    val choices = remember(ownedCircles) {
        mutableStateMapOf<String, String?>().apply {
            ownedCircles.forEach { put(it.id, null) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete account and data?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This permanently deletes your private sprints, habits, check-ins, and all of your memberships and published data across every circle.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (ownedCircles.isNotEmpty()) {
                    Text(
                        text = "Choose what to do with circles you own:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    ownedCircles.forEach { circle ->
                        val candidates = membersByCircle[circle.id]
                            .orEmpty()
                            .filter { it.memberUid() != currentUid }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(circle.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { choices[circle.id] = null }
                            ) {
                                RadioButton(
                                    selected = choices[circle.id] == null,
                                    onClick = { choices[circle.id] = null }
                                )
                                Text("Delete this circle", style = MaterialTheme.typography.bodySmall)
                            }
                            candidates.forEach { member ->
                                val uid = member.memberUid()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { choices[circle.id] = uid }
                                ) {
                                    RadioButton(
                                        selected = choices[circle.id] == uid,
                                        onClick = { choices[circle.id] = uid }
                                    )
                                    Text(
                                        text = "Transfer ownership to ${member.displayName}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirmDelete(choices.toMap()) }) {
                Text("Delete permanently", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
