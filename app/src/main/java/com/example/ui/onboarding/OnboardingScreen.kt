package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.AppConfig
import com.example.data.model.CircleMember
import com.example.data.model.ShareMode
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPillButton
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AvatarPaletteHex
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun OnboardingScreen(
    userProfile: UserProfile,
    hasCircle: Boolean,
    busy: Boolean,
    pdfImporting: Boolean,
    isGuest: Boolean = false,
    onSaveProfile: (displayName: String, avatarColor: String) -> Unit,
    onCreateCircle: (name: String, onDone: () -> Unit) -> Unit,
    onJoinCircle: (code: String, onDone: () -> Unit) -> Unit,
    onPickPdf: () -> Unit,
    onOpenAiCreator: () -> Unit = {},
    onSaveIdentity: (com.example.data.model.PersonalIdentity) -> Unit = {},
    initialIdentity: com.example.data.model.PersonalIdentity = com.example.data.model.PersonalIdentity(),
    onOpenFindPeople: () -> Unit = {},
    onFinishOnboarding: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    val includeIdentity = com.example.AppConfig.ENABLE_IDENTITY
    val totalSteps = if (includeIdentity) 5 else 3
    var step by rememberSaveable { mutableIntStateOf(0) }
    var displayName by rememberSaveable(userProfile.uid) {
        mutableStateOf(userProfile.displayName.ifBlank { "" })
    }
    var selectedColor by rememberSaveable(userProfile.uid) {
        mutableStateOf(userProfile.avatarColor.ifBlank { AvatarPaletteHex.first() })
    }
    var currentIdStatement by rememberSaveable { mutableStateOf(initialIdentity.currentStatement) }
    var desiredIdStatement by rememberSaveable { mutableStateOf(initialIdentity.desiredStatement) }
    var circleMode by rememberSaveable { mutableStateOf<String?>(null) } // "CREATE" or "JOIN"
    var circleName by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = step > 0) {
        step -= 1
    }

    LiquidBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Step bar & back button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        IconButton(
                            onClick = { step -= 1 },
                            modifier = Modifier.testTag("onboarding_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary
                            )
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(totalSteps) { idx ->
                            val active = idx <= step
                            Box(
                                modifier = Modifier
                                    .width(if (idx == step) 30.dp else 10.dp)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) tokens.accent
                                        else tokens.divider
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${step + 1}/$totalSteps",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = tokens.textSecondary,
                        modifier = Modifier.width(48.dp),
                        textAlign = TextAlign.End
                    )
                }

                Spacer(Modifier.height(18.dp))

                AnimatedContent(targetState = step, label = "onboarding_step") { currentStep ->
                    when {
                        currentStep == 0 -> StepOneProfile(
                            displayName = displayName,
                            photoUrl = userProfile.photoUrl,
                            selectedColor = selectedColor,
                            onNameChange = { displayName = it.take(60) },
                            onColorSelect = { selectedColor = it },
                            onContinue = {
                                val finalName = displayName.trim().ifBlank { "Member" }
                                displayName = finalName
                                onSaveProfile(finalName, selectedColor)
                                step = 1
                            }
                        )

                        includeIdentity && currentStep == 1 -> StepIdentityPrompt(
                            title = "Who are you now?",
                            subtitle = "Private and encrypted. Only you see this.",
                            label = "Right now I am someone who…",
                            value = currentIdStatement,
                            onValueChange = { currentIdStatement = it.take(280) },
                            onContinue = {
                                if (currentIdStatement.isNotBlank()) {
                                    val cps = com.example.data.model.PersonalIdentity.appendCheckpointIfChanged(
                                        initialIdentity.checkpoints, "CURRENT", initialIdentity.currentStatement, currentIdStatement
                                    )
                                    onSaveIdentity(initialIdentity.copy(currentStatement = currentIdStatement.trim(), checkpoints = cps))
                                }
                                step = 2
                            },
                            onSkip = { step = 2 }
                        )

                        includeIdentity && currentStep == 2 -> StepIdentityPrompt(
                            title = "Who do you want to become?",
                            subtitle = "This guides your weekly alignment and long-term goals.",
                            label = "I want to become someone who…",
                            value = desiredIdStatement,
                            onValueChange = { desiredIdStatement = it.take(280) },
                            onContinue = {
                                if (desiredIdStatement.isNotBlank()) {
                                    var cps = com.example.data.model.PersonalIdentity.appendCheckpointIfChanged(
                                        initialIdentity.checkpoints, "CURRENT", initialIdentity.currentStatement, currentIdStatement
                                    )
                                    cps = com.example.data.model.PersonalIdentity.appendCheckpointIfChanged(
                                        cps, "DESIRED", initialIdentity.desiredStatement, desiredIdStatement
                                    )
                                    onSaveIdentity(
                                        initialIdentity.copy(
                                            currentStatement = currentIdStatement.trim(),
                                            desiredStatement = desiredIdStatement.trim(),
                                            checkpoints = cps
                                        )
                                    )
                                }
                                step = 3
                            },
                            onSkip = { step = 3 }
                        )

                        currentStep == (if (includeIdentity) 3 else 1) -> StepTwoCircle(
                            isGuest = isGuest,
                            hasCircle = hasCircle,
                            circleMode = circleMode,
                            circleName = circleName,
                            inviteCode = inviteCode,
                            busy = busy,
                            onSelectMode = { circleMode = it },
                            onCircleNameChange = { circleName = it.take(60) },
                            onInviteCodeChange = { raw ->
                                inviteCode = AppConfig.sanitizeInviteCodeInput(raw)
                            },
                            onCreate = {
                                onCreateCircle(circleName.trim()) { step = if (includeIdentity) 4 else 2 }
                            },
                            onJoin = {
                                onJoinCircle(inviteCode) { step = if (includeIdentity) 4 else 2 }
                            },
                            onOpenFindPeople = onOpenFindPeople,
                            onSkip = { step = if (includeIdentity) 4 else 2 }
                        )

                        else -> StepThreeHabits(
                            pdfImporting = pdfImporting,
                            onPickPdf = onPickPdf,
                            onOpenAiCreator = onOpenAiCreator,
                            onAddManually = onFinishOnboarding,
                            onSkip = onFinishOnboarding
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepIdentityPrompt(
    title: String,
    subtitle: String,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Continue", maxLines = 1, softWrap = false)
        }
        TextButton(onClick = onSkip) {
            Text("Skip", maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun StepOneProfile(
    displayName: String,
    photoUrl: String?,
    selectedColor: String,
    onNameChange: (String) -> Unit,
    onColorSelect: (String) -> Unit,
    onContinue: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        AvatarBadge(
            name = displayName.ifBlank { "You" },
            colorHex = selectedColor,
            photoUrl = photoUrl,
            size = 86.dp
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "What should we call you?",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Your habits stay private to you. Pick a display name and badge color for any circles you join.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
            OutlinedTextField(
                value = displayName,
                onValueChange = onNameChange,
                label = { Text("Your name") },
                placeholder = { Text("Enter your name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Pick your avatar vibe",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(AvatarPaletteHex) { hex ->
                    val isSelected = hex.equals(selectedColor, ignoreCase = true)
                    val swatch = parseHexColor(hex)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable { onColorSelect(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected color",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        GradientPillButton(
            text = "Continue",
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            onClick = onContinue,
            enabled = displayName.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_step1_continue")
        )
    }
}

@Composable
private fun StepTwoCircle(
    isGuest: Boolean,
    hasCircle: Boolean,
    circleMode: String?,
    circleName: String,
    inviteCode: String,
    busy: Boolean,
    onSelectMode: (String) -> Unit,
    onCircleNameChange: (String) -> Unit,
    onInviteCodeChange: (String) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onOpenFindPeople: () -> Unit = {},
    onSkip: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (isGuest) "Track solo as Guest" else "Join or create a circle",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isGuest) {
                "Your habits and daily check-ins stay safely on this device. Circles require a Google Account — you can connect one anytime in Profile."
            } else {
                "You own your habits privately and log each day once. Circles let you mutually share progress with friends, partners, or study groups — or skip for now."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )

        if (isGuest) {
            GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
                Text(
                    text = "Local Guest Mode active",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.accent
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Everything you build right now automatically transfers if you connect a Google Account later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                Spacer(Modifier.height(14.dp))
                GradientPillButton(
                    text = "Continue solo as Guest",
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = onSkip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_guest_continue_circles")
                )
            }
            return
        }

        if (hasCircle) {
            GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
                Text(
                    text = "You're already in a circle!",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.accent
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "You can create or join more circles anytime from the Circle tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                Spacer(Modifier.height(14.dp))
                GradientPillButton(
                    text = "Next: Set up your habits",
                    onClick = onSkip,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return
        }

        // Option A: Create a circle
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_create_circle_card"),
            strong = circleMode == "CREATE",
            onClick = { onSelectMode("CREATE") }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = tokens.accentSubtle,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = tokens.accent
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Create a circle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        "Start a fresh group and invite people with a code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            if (circleMode == "CREATE") {
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = circleName,
                    onValueChange = onCircleNameChange,
                    label = { Text("Circle name") },
                    placeholder = { Text("e.g. Morning Crew, Running Buddies") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_circle_name_input")
                )
                Spacer(Modifier.height(12.dp))
                GradientPillButton(
                    text = "Create circle",
                    onClick = onCreate,
                    enabled = circleName.trim().isNotEmpty(),
                    loading = busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_create_circle_submit")
                )
            }
        }

        // Option B: Join with invite code
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_join_circle_card"),
            strong = circleMode == "JOIN",
            onClick = { onSelectMode("JOIN") }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = tokens.surfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = null,
                            tint = tokens.accentSecondary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Join with invite code",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        "Got a 6-character code? Paste or type it below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            if (circleMode == "JOIN") {
                val lookalikes = remember(inviteCode) { AppConfig.findLookalikeChars(inviteCode) }
                val isValidCode = remember(inviteCode) { AppConfig.isValidInviteCodeFormat(inviteCode) }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = onInviteCodeChange,
                    label = { Text("6-character invite code") },
                    placeholder = { Text("ABC234") },
                    singleLine = true,
                    isError = lookalikes.isNotEmpty(),
                    supportingText = {
                        val hint = if (lookalikes.isNotEmpty()) {
                            "Codes never contain ${lookalikes.sorted().joinToString(", ")}. Double-check the invite code you received."
                        } else {
                            "Enter the 6-character code from a friend (0, O, 1, I are never used)."
                        }
                        Text(hint)
                    },
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_invite_code_input")
                )
                Spacer(Modifier.height(12.dp))
                GradientPillButton(
                    text = "Join circle",
                    onClick = onJoin,
                    enabled = isValidCode,
                    loading = busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_join_circle_submit")
                )
            }
        }

        if (com.example.AppConfig.ENABLE_DIRECT_INVITES) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Find people by @handle",
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Know a friend already using SprintCircle? Search their @handle or browse public accounts anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = onOpenFindPeople,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_find_people_button")
                ) {
                    Text("Find people")
                }
            }
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier.testTag("onboarding_skip_circle_button")
        ) {
            Text("Skip for now — track solo first")
        }
    }
}

@Composable
private fun StepThreeHabits(
    pdfImporting: Boolean,
    onPickPdf: () -> Unit,
    onOpenAiCreator: () -> Unit,
    onAddManually: () -> Unit,
    onSkip: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Set up your habits",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Describe or speak what you want to track, import any existing spreadsheet or document, or add habits manually. Your habits are encrypted end-to-end.",
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_ai_creator_card"),
            strong = true
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = tokens.accentSubtle,
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = tokens.accent
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Create with AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        "Speak or type your routine in plain language and AI builds your sprint & habits automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GradientPillButton(
                text = "Create with voice or text",
                icon = Icons.Rounded.AutoAwesome,
                onClick = onOpenAiCreator,
                enabled = !pdfImporting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_ai_creator_button")
            )
        }

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_import_pdf_card"),
            strong = false
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = tokens.accentSubtle,
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = tokens.accentSecondary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Import any tracker file",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        "Supports Excel (.xlsx, .csv), Word (.docx), PDF, text notes, or photos of your tracker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GradientPillButton(
                text = if (pdfImporting) "Reading your file…" else "Choose any file",
                icon = Icons.Rounded.Description,
                onClick = onPickPdf,
                loading = pdfImporting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_import_pdf_button")
            )
        }

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_add_manually_card"),
            onClick = onAddManually
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = tokens.surfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircleOutline,
                            contentDescription = null,
                            tint = tokens.accentSecondary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Add manually",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        "Jump straight to Today and type your habits in the quick-add bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier.testTag("onboarding_skip_habits_button")
        ) {
            Text("Skip for now", color = tokens.accent)
        }
    }
}

/**
 * Reusable plain-language Mutual Sharing Setup / Editor UI.
 * Shown automatically the very first time a user enters ANY circle (sharingConfigured == false),
 * and also accessible anytime from Circle settings or Privacy Center.
 */
@Composable
fun MutualSharingSetupCard(
    circleName: String,
    myMember: CircleMember,
    otherMembers: List<CircleMember>,
    isFirstTimeGate: Boolean,
    onSaveSharing: (
        shareProgress: ShareMode,
        shareProgressWith: List<String>,
        shareReflections: ShareMode,
        shareReflectionsWith: List<String>
    ) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val glass = LocalLiquidGlass.current
    var progressMode by remember(myMember.uid, myMember.shareProgress) {
        mutableStateOf(
            if (isFirstTimeGate) ShareMode.ALL else myMember.progressShareMode()
        )
    }
    var progressSelected by remember(myMember.uid, myMember.shareProgressWith) {
        mutableStateOf(myMember.shareProgressWith.toSet())
    }
    var reflectionsMode by remember(myMember.uid, myMember.shareReflections) {
        mutableStateOf(
            if (isFirstTimeGate) ShareMode.NONE else myMember.reflectionsShareMode()
        )
    }
    var reflectionsSelected by remember(myMember.uid, myMember.shareReflectionsWith) {
        mutableStateOf(myMember.shareReflectionsWith.toSet())
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mutual_sharing_setup_card"),
        strong = true
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFirstTimeGate) "How sharing works in $circleName" else "Sharing in $circleName",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Sharing is mutual — you only see someone's progress or reflections if you share that same category with them too.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Plain-language pill note
        Surface(
            color = glass.pursueChipBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Private habits are never shared, and Masked habits only show as \"Private habit\". You can change this anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Category 1: Progress
        ShareCategorySelector(
            title = "Habit Progress",
            subtitle = "Daily check-ins, completion %, streak, and sprint grid",
            selectedMode = progressMode,
            onModeChange = { progressMode = it },
            otherMembers = otherMembers,
            selectedMemberUids = progressSelected,
            onToggleMember = { uid ->
                progressSelected = if (uid in progressSelected) progressSelected - uid else progressSelected + uid
            },
            tagPrefix = "share_progress"
        )

        Spacer(Modifier.height(16.dp))

        // Category 2: Reflections
        ShareCategorySelector(
            title = "Daily Reflections",
            subtitle = "After-sleep freshness, overall day rating, and small daily win",
            selectedMode = reflectionsMode,
            onModeChange = { reflectionsMode = it },
            otherMembers = otherMembers,
            selectedMemberUids = reflectionsSelected,
            onToggleMember = { uid ->
                reflectionsSelected = if (uid in reflectionsSelected) reflectionsSelected - uid else reflectionsSelected + uid
            },
            tagPrefix = "share_reflections"
        )

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onCancel != null) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(28.dp)
                ) {
                    Text("Cancel")
                }
            }
            GradientPillButton(
                text = if (isFirstTimeGate) "Enter circle" else "Apply sharing",
                onClick = {
                    onSaveSharing(
                        progressMode,
                        progressSelected.toList(),
                        reflectionsMode,
                        reflectionsSelected.toList()
                    )
                },
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("confirm_circle_sharing_button")
            )
        }
    }
}

@Composable
private fun ShareCategorySelector(
    title: String,
    subtitle: String,
    selectedMode: ShareMode,
    onModeChange: (ShareMode) -> Unit,
    otherMembers: List<CircleMember>,
    selectedMemberUids: Set<String>,
    onToggleMember: (String) -> Unit,
    tagPrefix: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (selectedMode == ShareMode.NONE) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(ShareMode.ALL, ShareMode.SELECTED, ShareMode.NONE).forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { onModeChange(mode) },
                    label = { Text(mode.shortLabel) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_${mode.name.lowercase()}")
                )
            }
        }

        if (selectedMode == ShareMode.SELECTED) {
            Spacer(Modifier.height(8.dp))
            if (otherMembers.isEmpty()) {
                Text(
                    text = "Once others join this circle, you can pick exactly who sees this.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    otherMembers.forEach { member ->
                        val uid = member.memberUid()
                        val checked = uid in selectedMemberUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleMember(uid) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleMember(uid) }
                            )
                            AvatarBadge(
                                name = member.displayName,
                                colorHex = member.avatarColor,
                                photoUrl = member.photoUrl,
                                size = 30.dp
                            )
                            Text(
                                text = member.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
