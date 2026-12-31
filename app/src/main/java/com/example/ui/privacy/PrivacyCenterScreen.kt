package com.example.ui.privacy

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Circle
import com.example.data.model.CircleMember
import com.example.data.model.HabitPrivacy
import com.example.data.model.PersonalHabit
import com.example.data.model.ScreenTimeGrant
import com.example.data.model.ScreenTimeGrantStatus
import com.example.data.model.ScreenTimeLevel
import com.example.data.model.ShareMode
import com.example.data.model.SharingEvaluator
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintSectionHeader
import com.example.ui.components.SprintStatusBadge
import com.example.ui.components.SprintSurface
import com.example.ui.onboarding.MutualSharingSetupCard
import com.example.ui.screentime.OwnerGrantManageRow
import com.example.ui.screentime.ScreenTimeActiveViewersBanner
import com.example.ui.components.HabitVisibilitySheet
import com.example.ui.components.extractCircleMemberOptions
import com.example.ui.components.habitPrivacyDisplayLabel
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.today.privacyIcon
import com.example.ui.today.privacyTintBg
import com.example.ui.today.privacyTintFg
import com.example.ui.viewmodel.ActiveScreenTimeViewer

@Composable
fun PrivacyCenterScreen(
    userProfile: UserProfile,
    activeHabits: List<PersonalHabit>,
    circles: List<Circle>,
    membersByCircle: Map<String, List<CircleMember>>,
    activeScreenTimeViewers: List<ActiveScreenTimeViewer>,
    ownerScreenTimeGrantsByCircle: Map<String, List<ScreenTimeGrant>>,
    isGuest: Boolean = false,
    hasVaultBackup: Boolean = false,
    hasGoogleKeyBackup: Boolean = false,
    busyVaultAction: Boolean = false,
    onBackupKeyToGoogle: () -> Unit = {},
    onConnectGoogleAccount: () -> Unit = {},
    onSaveVaultBackup: (passphrase: String) -> Unit = {},
    onExportRecoveryKey: () -> String? = { null },
    onImportRecoveryKey: (key: String) -> Unit = {},
    syncedLogsCount: Int = 0,
    syncedTodosCount: Int = 0,
    syncedGoalsCount: Int = 0,
    syncedScheduleCount: Int = 0,
    syncedReviewsCount: Int = 0,
    onExportFullBackupJson: (() -> String)? = null,
    onBack: () -> Unit,
    onSetHabitPrivacy: (habitId: String, privacy: HabitPrivacy, visibleToUids: List<String>) -> Unit,
    onUpdateCircleSharing: (
        circleId: String,
        shareProgress: ShareMode,
        shareProgressWith: List<String>,
        shareReflections: ShareMode,
        shareReflectionsWith: List<String>
    ) -> Unit,
    onUpdateScreenTimeGrant: (circleId: String, grantId: String, status: ScreenTimeGrantStatus, level: ScreenTimeLevel) -> Unit,
    identitySharing: com.example.data.model.IdentitySharingSettings = com.example.data.model.IdentitySharingSettings(),
    onSaveIdentitySharing: (com.example.data.model.IdentitySharingSettings) -> Unit = {},
    onUnpublishPublicIdentity: () -> Unit = {}
) {
    val tokens = LocalSprintTokens.current
    val context = LocalContext.current
    var editingSharingCircleId by remember { mutableStateOf<String?>(null) }
    var editingHabitVisibility by remember { mutableStateOf<PersonalHabit?>(null) }
    var showIdentityAudienceDialog by remember { mutableStateOf(false) }
    var showPassphraseDialog by remember { mutableStateOf(false) }
    var showRecoveryKeyDialog by remember { mutableStateOf(false) }

    val memberOptions = remember(userProfile.uid, circles, membersByCircle) {
        extractCircleMemberOptions(userProfile.uid, circles, membersByCircle)
    }
    val sharedHabitsCount = remember(activeHabits) {
        activeHabits.count { it.habitPrivacy() == HabitPrivacy.SHARED || it.habitPrivacy() == HabitPrivacy.SELECTED }
    }
    val maskedHabitsCount = remember(activeHabits) { activeHabits.count { it.habitPrivacy() == HabitPrivacy.MASKED } }
    val privateHabitsCount = remember(activeHabits) { activeHabits.count { it.habitPrivacy() == HabitPrivacy.PRIVATE } }

    val allManagedGrants = remember(ownerScreenTimeGrantsByCircle, circles) {
        val nameById = circles.associate { it.id to it.name }
        ownerScreenTimeGrantsByCircle.flatMap { (cid, list) ->
            list.filter {
                it.grantStatus() == ScreenTimeGrantStatus.ACCEPTED ||
                    it.grantStatus() == ScreenTimeGrantStatus.PAUSED
            }.map { grant -> Triple(cid, nameById[cid] ?: "Circle", grant) }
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Header
            item(key = "pc_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("privacy_center_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Privacy Center",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Mutual visibility · you own every record",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                    Surface(
                        color = tokens.successSubtle,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = tokens.success,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Quick Privacy Posture Strip
            item(key = "pc_posture_strip") {
                SprintSurface(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PostureStat("SHARED", "$sharedHabitsCount", tokens.success)
                        PostureStat("MASKED", "$maskedHabitsCount", tokens.warning)
                        PostureStat("PRIVATE", "$privateHabitsCount", tokens.textSecondary)
                        PostureStat("ST VIEWERS", "${activeScreenTimeViewers.size}", tokens.accent)
                    }
                }
            }

            // 2a. Phase 2: Who can see my identity
            if (!isGuest && com.example.AppConfig.ENABLE_IDENTITY_SHARING) {
                item(key = "pc_identity_visibility") {
                    com.example.ui.visibility.IdentityVisibilityOverviewCard(
                        settings = identitySharing,
                        onManage = { showIdentityAudienceDialog = true },
                        onUnpublishPublic = onUnpublishPublicIdentity
                    )
                }
            }

            // 2b. Google-Style Encrypted Backup (Block Store + Google Password Manager + Backup PIN)
            item(key = "pc_e2ee_vault") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val trailingStatus = when {
                        isGuest -> "Device-only"
                        hasGoogleKeyBackup && hasVaultBackup -> "Google + PIN"
                        hasGoogleKeyBackup -> "Saved to Google"
                        hasVaultBackup -> "PIN Backup"
                        else -> "Auto on device"
                    }
                    SprintSectionHeader(
                        title = "Encrypted Backup",
                        trailingText = trailingStatus
                    )
                    SprintSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EnhancedEncryption,
                                contentDescription = null,
                                tint = tokens.success,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGuest) "Guest Mode (On This Device)" else "End-to-End Encrypted Backup",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = if (isGuest) {
                                        "Guest items stay on this device. Connect Google to automatically back up all habits, logs, tasks, goals, and schedule blocks."
                                    } else {
                                        "All habits, logs, tasks, goals, schedule blocks & reviews auto-sync encrypted to your Google account. Backing up your key once restores everything on any new phone."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${activeHabits.size} habits · $syncedLogsCount logs · $syncedTodosCount tasks · $syncedGoalsCount goals · $syncedScheduleCount blocks · $syncedReviewsCount reviews",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = tokens.accent
                        )
                        Spacer(Modifier.height(12.dp))
                        if (isGuest) {
                            OutlinedButton(
                                onClick = onConnectGoogleAccount,
                                enabled = !busyVaultAction,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pc_connect_google_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Connect Google Account")
                            }
                        } else {
                            var showMoreBackupOptions by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = onBackupKeyToGoogle,
                                enabled = !busyVaultAction,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pc_google_backup_button")
                            ) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (hasGoogleKeyBackup) {
                                        "Google Backup active · Tap to refresh"
                                    } else {
                                        "Back up to Google"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            TextButton(
                                onClick = { showMoreBackupOptions = !showMoreBackupOptions },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (showMoreBackupOptions) "Hide extra backup options" else "Backup PIN, key code & offline copy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                            }
                            if (showMoreBackupOptions) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { showPassphraseDialog = true },
                                        enabled = !busyVaultAction,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pc_vault_backup_button")
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (hasVaultBackup) "Update PIN" else "Backup PIN",
                                            maxLines = 1
                                        )
                                    }
                                    TextButton(
                                        onClick = { showRecoveryKeyDialog = true },
                                        enabled = !busyVaultAction,
                                        modifier = Modifier.testTag("pc_vault_recovery_key_button")
                                    ) {
                                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Key code", maxLines = 1)
                                    }
                                }
                                if (onExportFullBackupJson != null) {
                                    Spacer(Modifier.height(6.dp))
                                    TextButton(
                                        onClick = {
                                            val json = onExportFullBackupJson()
                                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(android.content.Intent.EXTRA_SUBJECT, "SprintCircle Backup")
                                                putExtra(android.content.Intent.EXTRA_TEXT, json)
                                            }
                                            context.startActivity(
                                                android.content.Intent.createChooser(intent, "Save offline backup copy")
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Save offline JSON copy (optional)")
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Note: Firestore Console shows \"•\" placeholders because everything is zero-knowledge encrypted with your key.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 3. Per-Circle Bidirectional Visibility Matrix
            item(key = "pc_circle_matrix") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SprintSectionHeader(
                        title = "Circle Visibility Matrix",
                        trailingText = "${circles.size} circles"
                    )
                    if (circles.isEmpty()) {
                        SprintSurface(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "You aren't in any circles yet — 100% of your habits, reflections, goals, and schedule stay strictly private to your account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            circles.forEach { circle ->
                                val members = membersByCircle[circle.id].orEmpty()
                                val me = members.firstOrNull { it.memberUid() == userProfile.uid }
                                val others = members.filter { it.memberUid() != userProfile.uid }

                                if (editingSharingCircleId == circle.id && me != null) {
                                    MutualSharingSetupCard(
                                        circleName = circle.name,
                                        myMember = me,
                                        otherMembers = others,
                                        isFirstTimeGate = false,
                                        onSaveSharing = { pm, pw, rm, rw ->
                                            onUpdateCircleSharing(circle.id, pm, pw, rm, rw)
                                            editingSharingCircleId = null
                                        },
                                        onCancel = { editingSharingCircleId = null }
                                    )
                                } else {
                                    SprintSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = circle.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.textPrimary
                                            )
                                            TextButton(onClick = { editingSharingCircleId = circle.id }) {
                                                Text("Edit sharing", color = tokens.accent)
                                            }
                                        }

                                        if (me != null) {
                                            // Category status badges
                                            Column(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    SprintStatusBadge(
                                                        label = "Progress: ${me.progressShareMode().shortLabel}",
                                                        tint = if (me.progressShareMode() == ShareMode.NONE) tokens.textSecondary else tokens.success,
                                                        background = if (me.progressShareMode() == ShareMode.NONE) tokens.surfaceVariant else tokens.successSubtle
                                                    )
                                                    SprintStatusBadge(
                                                        label = "Reflections: ${me.reflectionsShareMode().shortLabel}",
                                                        tint = if (me.reflectionsShareMode() == ShareMode.NONE) tokens.textSecondary else tokens.accent,
                                                        background = if (me.reflectionsShareMode() == ShareMode.NONE) tokens.surfaceVariant else tokens.accentSubtle
                                                    )
                                                }
                                                Text(
                                                    text = "Goals: ${me.goalsShareMode().shortLabel} · Reviews: ${me.reviewsShareMode().shortLabel} · Schedule: ${me.scheduleShareMode().shortLabel} · Board: ${if (me.leaderboardOptIn) "On" else "Off"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary
                                                )
                                            }

                                            Spacer(Modifier.height(8.dp))
                                            SprintDivider()

                                            if (others.isEmpty()) {
                                                Text(
                                                    text = "No other members in this circle yet.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary,
                                                    modifier = Modifier.padding(16.dp)
                                                )
                                            } else {
                                                others.forEachIndexed { idx, peer ->
                                                    val prog = SharingEvaluator.evaluateProgress(me, peer)
                                                    val refl = SharingEvaluator.evaluateReflections(me, peer)
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                                        verticalAlignment = Alignment.Top,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        AvatarBadge(
                                                            name = peer.displayName,
                                                            colorHex = peer.avatarColor,
                                                            photoUrl = peer.photoUrl,
                                                            size = 34.dp
                                                        )
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Text(
                                                                text = peer.displayName,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = tokens.textPrimary
                                                            )
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                SprintStatusBadge(
                                                                    label = if (prog.canView) "Progress Mutual" else "Progress Locked",
                                                                    icon = if (prog.canView) Icons.Rounded.Visibility else Icons.Rounded.Lock,
                                                                    tint = if (prog.canView) tokens.success else tokens.textSecondary,
                                                                    background = if (prog.canView) tokens.successSubtle else tokens.surfaceVariant
                                                                )
                                                                SprintStatusBadge(
                                                                    label = if (refl.canView) "Reflections Mutual" else "Reflections Locked",
                                                                    tint = if (refl.canView) tokens.accent else tokens.textSecondary,
                                                                    background = if (refl.canView) tokens.accentSubtle else tokens.surfaceVariant
                                                                )
                                                            }
                                                            if (!prog.canView) {
                                                                Text(
                                                                    text = prog.reason,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = tokens.textSecondary
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (idx < others.lastIndex) {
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
                }
            }

            // 4. Per-Habit Privacy Quick Controls
            item(key = "pc_habit_privacy") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SprintSectionHeader(
                        title = "Habit Privacy",
                        trailingText = "Tap badge to choose"
                    )
                    SprintSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        if (activeHabits.isEmpty()) {
                            Text(
                                text = "No active habits in your current sprint yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            activeHabits.forEachIndexed { idx, habit ->
                                val privacy = habit.habitPrivacy()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = habit.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                                    )
                                    Surface(
                                        color = privacyTintBg(privacy),
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(9.dp))
                                            .clickable { editingHabitVisibility = habit }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = privacyIcon(privacy),
                                                contentDescription = privacy.label,
                                                tint = privacyTintFg(privacy),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = habitPrivacyDisplayLabel(privacy, habit.visibleToUids, habit.sharedLocked),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = privacyTintFg(privacy)
                                            )
                                        }
                                    }
                                }
                                if (idx < activeHabits.lastIndex) {
                                    SprintDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 5. Screen Time Permissions Across All Circles
            item(key = "pc_screen_time") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SprintSectionHeader(title = "Screen Time Permissions")
                    ScreenTimeActiveViewersBanner(activeViewers = activeScreenTimeViewers)
                    if (allManagedGrants.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            allManagedGrants.forEach { (cid, cName, grant) ->
                                OwnerGrantManageRow(
                                    grant = grant,
                                    circleLabel = cName,
                                    onToggleLevel = {
                                        val nextLevel = if (grant.grantLevel() == ScreenTimeLevel.TOTAL_ONLY) {
                                            ScreenTimeLevel.TOTAL_AND_APPS
                                        } else ScreenTimeLevel.TOTAL_ONLY
                                        onUpdateScreenTimeGrant(cid, grant.id, grant.grantStatus(), nextLevel)
                                    },
                                    onTogglePause = {
                                        val nextStatus = if (grant.grantStatus() == ScreenTimeGrantStatus.ACCEPTED) {
                                            ScreenTimeGrantStatus.PAUSED
                                        } else ScreenTimeGrantStatus.ACCEPTED
                                        onUpdateScreenTimeGrant(cid, grant.id, nextStatus, grant.grantLevel())
                                    },
                                    onRevoke = {
                                        onUpdateScreenTimeGrant(cid, grant.id, ScreenTimeGrantStatus.REVOKED, grant.grantLevel())
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 6. Plain-language Spark Plan Trust Note
            item(key = "pc_trust_note") {
                Surface(
                    color = tokens.bgSecondary,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tokens.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Zero-Knowledge Security Note: Personal habits, check-ins, reflections, to-dos, schedule events, goals, reviews, screen time, and shared circle payloads are encrypted on your device with AES-256-GCM before upload. Even the Firebase project owner only sees unreadable ciphertext in Google Cloud—only structural IDs, membership roles, and your circle ECDH public key are stored unencrypted so routing and mutual access rules can function.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }

    if (showPassphraseDialog) {
        var pass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        val valid = pass.length >= 6 && pass == confirmPass

        AlertDialog(
            onDismissRequest = { showPassphraseDialog = false },
            title = { Text(if (hasVaultBackup) "Update Backup PIN" else "Set 6-digit Backup PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your Backup PIN (or passphrase) locks your encryption key on-device before backing it up. SprintCircle never sees your PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Backup PIN or passphrase (min 6)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        label = { Text("Confirm Backup PIN / passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = confirmPass.isNotEmpty() && pass != confirmPass,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPassphraseDialog = false
                        onSaveVaultBackup(pass)
                    },
                    enabled = valid
                ) { Text("Save backup") }
            },
            dismissButton = {
                TextButton(onClick = { showPassphraseDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showIdentityAudienceDialog) {
        val memberOpts = extractCircleMemberOptions(userProfile.uid, circles, membersByCircle)
        com.example.ui.visibility.IdentityAudienceDialog(
            initial = identitySharing,
            circles = circles,
            memberOptions = memberOpts,
            onDismiss = { showIdentityAudienceDialog = false },
            onSave = { next ->
                onSaveIdentitySharing(next)
                showIdentityAudienceDialog = false
            }
        )
    }

    if (showRecoveryKeyDialog) {
        val currentKey = remember(showRecoveryKeyDialog) { onExportRecoveryKey().orEmpty() }
        var importKeyText by remember { mutableStateOf("") }
        var copiedNotice by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showRecoveryKeyDialog = false },
            title = { Text("Master Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Keep this key somewhere safe (like a password manager). Anyone with this key can decrypt your vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    if (currentKey.isNotBlank()) {
                        Surface(
                            color = tokens.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = currentKey,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = tokens.textPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                TextButton(
                                    onClick = {
                                        val cm = context.getSystemService(ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newPlainText("SprintCircle Recovery Key", currentKey))
                                        copiedNotice = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copiedNotice) "Copied!" else "Copy recovery key")
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = importKeyText,
                        onValueChange = { importKeyText = it.trim() },
                        label = { Text("Or paste SCKEY1:... key to restore") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRecoveryKeyDialog = false
                        onImportRecoveryKey(importKeyText)
                    },
                    enabled = importKeyText.startsWith("SCKEY1:")
                ) { Text("Import key") }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryKeyDialog = false }) { Text("Done") }
            }
        )
    }

    editingHabitVisibility?.let { habit ->
        HabitVisibilitySheet(
            habitName = habit.name,
            initialPrivacy = habit.habitPrivacy(),
            initialVisibleToUids = habit.visibleToUids,
            sharedLocked = habit.sharedLocked,
            memberOptions = memberOptions,
            onSave = { privacy, visibleToUids ->
                onSetHabitPrivacy(habit.id, privacy, visibleToUids)
                editingHabitVisibility = null
            },
            onDismiss = { editingHabitVisibility = null }
        )
    }
}

@Composable
private fun PostureStat(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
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
