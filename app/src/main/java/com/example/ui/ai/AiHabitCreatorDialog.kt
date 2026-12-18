package com.example.ui.ai

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.components.SprintCanvas
import com.example.ui.components.SprintDivider
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.io.File

private data class HabitDesignTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector
)

private val DESIGN_TEMPLATES = listOf(
    HabitDesignTemplate(
        id = "athlete",
        title = "Morning Athlete",
        subtitle = "Workout 45m · 2L water · 8k steps · Quit sugar",
        prompt = "Workout 45 mins, drink 2L water, walk 8k steps, quit added sugar",
        icon = Icons.Rounded.FitnessCenter
    ),
    HabitDesignTemplate(
        id = "focus",
        title = "Deep Focus & Study",
        subtitle = "2h deep work · Read 20 pages · No doomscrolling",
        prompt = "2 hours deep work before noon, read 20 pages daily, quit doomscrolling",
        icon = Icons.Rounded.MenuBook
    ),
    HabitDesignTemplate(
        id = "reset",
        title = "Sleep & Reset",
        subtitle = "No screens after 10pm · Stretch 10m · Log 3 wins",
        prompt = "No screens after 10pm, stretch 10 mins, write 3 daily wins, sleep by 11pm",
        icon = Icons.Rounded.Bedtime
    ),
    HabitDesignTemplate(
        id = "calm",
        title = "Balanced Routine",
        subtitle = "Meditate 10m · Track meals · Sunlight walk",
        prompt = "Meditate 10 mins in the morning, 20 min sunlight walk, track healthy meals, quit late-night snacking",
        icon = Icons.Rounded.SelfImprovement
    )
)

private const val SIMPLE_FILE_TEMPLATE =
    "Habit, Type, Target, Category\n" +
        "Morning Workout, Build, 45 mins, Fitness\n" +
        "Read Book, Build, 20 pages, Learning\n" +
        "Added Sugar, Quit, 0g, Nutrition"

@Composable
fun AiHabitCreatorDialog(
    hasActiveSprint: Boolean,
    activeSprintTitle: String?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (textPrompt: String, audioBytes: ByteArray?, addToActiveSprint: Boolean) -> Unit,
    onPickFile: () -> Unit
) {
    AiHabitCreatorScreen(
        hasActiveSprint = hasActiveSprint,
        activeSprintTitle = activeSprintTitle,
        busy = busy,
        onDismiss = onDismiss,
        onGenerate = onGenerate,
        onPickFile = onPickFile
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHabitCreatorScreen(
    hasActiveSprint: Boolean,
    activeSprintTitle: String?,
    busy: Boolean,
    isOffline: Boolean = false,
    onDismiss: () -> Unit,
    onGenerate: (textPrompt: String, audioBytes: ByteArray?, addToActiveSprint: Boolean) -> Unit,
    onPickFile: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalSprintTokens.current
    val haptic = LocalHapticFeedback.current

    var promptText by remember { mutableStateOf("") }
    var addToActiveSprint by remember(hasActiveSprint) { mutableStateOf(hasActiveSprint) }
    var showPlusSheet by remember { mutableStateOf(false) }
    var templateCopiedNotice by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordedAudioBytes by remember { mutableStateOf<ByteArray?>(null) }
    var recordedAudioSeconds by remember { mutableIntStateOf(0) }
    var recorderError by remember { mutableStateOf<String?>(null) }

    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var tempAudioFile by remember { mutableStateOf<File?>(null) }

    fun stopAndFinalizeRecording(discard: Boolean = false) {
        val activeRecorder = recorder
        recorder = null
        isRecording = false
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }
        val file = tempAudioFile
        tempAudioFile = null
        if (file != null) {
            if (!discard && file.exists() && file.length() > 0L) {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    recordedAudioBytes = bytes
                    recordedAudioSeconds = recordingSeconds.coerceAtLeast(1)
                    recorderError = null
                }
            }
            runCatching { file.delete() }
        }
    }

    fun startRecording() {
        recorderError = null
        recordedAudioBytes = null
        recordingSeconds = 0
        val outFile = File(context.cacheDir, "gemini_voice_${System.currentTimeMillis()}.m4a")
        tempAudioFile = outFile
        try {
            val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = newRecorder
            isRecording = true
        } catch (_: Exception) {
            runCatching { outFile.delete() }
            tempAudioFile = null
            recorder = null
            isRecording = false
            recorderError = "Microphone couldn't start on this device. You can type or import a file instead."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            recorderError = "Microphone permission was declined. You can still type or import a file."
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                delay(1000)
                recordingSeconds += 1
                if (recordingSeconds >= 120) {
                    stopAndFinalizeRecording(discard = false)
                }
            }
        }
    }

    LaunchedEffect(templateCopiedNotice) {
        if (templateCopiedNotice) {
            delay(2800)
            templateCopiedNotice = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopAndFinalizeRecording(discard = true)
        }
    }

    BackHandler(enabled = !busy) {
        stopAndFinalizeRecording(discard = true)
        onDismiss()
    }

    val canSend = !busy && !isRecording && !isOffline && (promptText.isNotBlank() || recordedAudioBytes != null)

    SprintCanvas {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp)
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (!busy) {
                                stopAndFinalizeRecording(discard = true)
                                onDismiss()
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.testTag("ai_creator_cancel_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.textPrimary
                        )
                    }

                    Surface(
                        color = tokens.accentSubtle,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ask Gemini",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Prompt, speak, or import files into structured habits",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                SprintDivider()

                // Scrollable Interactive Guide + Templates
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Destination Segmented Switcher (equal weights — never wraps vertically)
                    if (hasActiveSprint) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "DESTINATION",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textSecondary.copy(alpha = 0.75f)
                            )
                            Surface(
                                color = tokens.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, tokens.divider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    DestinationPill(
                                        label = activeSprintTitle?.let { "Add to $it" } ?: "Current sprint",
                                        selected = addToActiveSprint,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            addToActiveSprint = true
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ai_creator_dest_active")
                                    )
                                    DestinationPill(
                                        label = "New sprint",
                                        selected = !addToActiveSprint,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            addToActiveSprint = false
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ai_creator_dest_new")
                                    )
                                }
                            }
                        }
                    }

                    if (isOffline) {
                        Surface(
                            color = tokens.warningSubtle,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You're offline. Reconnect to send prompts or voice notes to Gemini, or close and add habits manually on the Today tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.warning,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    // Welcoming Prompt Card + Usage & Privacy Statement
                    SprintSurface(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Describe your routine naturally",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tell Gemini the habits you want to build or quit, targets like minutes or pages, or tap + below to import an Excel, PDF, Word, CSV, or image tracker.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = tokens.bgSecondary,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Gemini Usage & Privacy: Powered by Firebase AI Logic. Only the prompt, voice clip (max 2m), or file (max 18 MB) you attach here goes to Gemini to draft habits—your encrypted vault, daily logs, and circle data stay private. You always review drafts before saving.",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Simple Design Templates
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SIMPLE DESIGN TEMPLATES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textSecondary.copy(alpha = 0.75f)
                        )
                        DESIGN_TEMPLATES.forEach { template ->
                            val isApplied = promptText.trim() == template.prompt
                            Surface(
                                color = if (isApplied) tokens.accentSubtle else tokens.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isApplied) tokens.accent.copy(alpha = 0.65f) else tokens.divider
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        promptText = template.prompt
                                    }
                                    .testTag("ai_template_${template.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = if (isApplied) tokens.accent else tokens.surfaceVariant,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = template.icon,
                                                contentDescription = null,
                                                tint = if (isApplied) Color.White else tokens.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = template.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = template.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isApplied) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected template",
                                            tint = tokens.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Recording / Attached Voice Status Banner
                AnimatedVisibility(
                    visible = isRecording || recordedAudioBytes != null || !recorderError.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isRecording || recordedAudioBytes != null) {
                            val infiniteTransition = rememberInfiniteTransition(label = "rec_pulse")
                            val pulseAlpha by infiniteTransition.animateFloat(
                                initialValue = 0.35f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(650),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "rec_alpha"
                            )
                            Surface(
                                color = if (isRecording) tokens.dangerSubtle else tokens.accentSubtle,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isRecording) tokens.danger.copy(alpha = 0.55f) else tokens.accent.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isRecording) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .alpha(pulseAlpha)
                                                .clip(CircleShape)
                                                .background(tokens.danger)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isRecording) {
                                                "Listening… ${formatSeconds(recordingSeconds)}"
                                            } else {
                                                "Voice prompt attached (${formatSeconds(recordedAudioSeconds)})"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = if (isRecording) {
                                                "Speak your habits & targets, then tap Stop."
                                            } else {
                                                "Tap Send in the bottom-left to craft your habits."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }

                                    if (isRecording) {
                                        TextButton(
                                            onClick = { stopAndFinalizeRecording(discard = false) }
                                        ) {
                                            Text("Stop", color = tokens.danger, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                recordedAudioBytes = null
                                                recordedAudioSeconds = 0
                                            },
                                            modifier = Modifier.testTag("ai_creator_clear_audio")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Clear voice clip",
                                                tint = tokens.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!recorderError.isNullOrBlank()) {
                            Text(
                                text = recorderError.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.warning,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                // Bottom Composer Card: Textarea + Left-Corner [Send] [Mic] [+] Action Row
                Surface(
                    color = tokens.surface,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                    border = BorderStroke(
                        width = if (isRecording || promptText.isNotBlank()) 1.5.dp else 1.dp,
                        color = when {
                            isRecording -> tokens.danger.copy(alpha = 0.7f)
                            promptText.isNotBlank() || recordedAudioBytes != null -> tokens.accent.copy(alpha = 0.6f)
                            else -> tokens.divider
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp)
                        ) {
                            if (promptText.isEmpty()) {
                                Text(
                                    text = "Describe your habits (e.g., Run 5k 3x a week, read 20 pages daily, quit sugar)…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary.copy(alpha = 0.75f)
                                )
                            }
                            BasicTextField(
                                value = promptText,
                                onValueChange = { promptText = it.take(800) },
                                enabled = !busy,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                                cursorBrush = SolidColor(tokens.accent),
                                minLines = 2,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_creator_prompt_input")
                            )
                        }

                        // Left-corner action strip inside textarea: Send -> Mic -> Plus (+)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // 1. Send button in the left corner
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onGenerate(promptText.trim(), recordedAudioBytes, addToActiveSprint)
                                    },
                                    enabled = canSend,
                                    modifier = Modifier.testTag("ai_creator_submit_button")
                                ) {
                                    Surface(
                                        color = if (canSend) tokens.accent else tokens.surfaceVariant,
                                        shape = CircleShape,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Send prompt to Gemini",
                                                tint = if (canSend) Color.White else tokens.textSecondary.copy(alpha = 0.75f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // 2. Mic icon to speak up
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (isRecording) {
                                            stopAndFinalizeRecording(discard = false)
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                startRecording()
                                            } else {
                                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("ai_creator_mic_button")
                                ) {
                                    Surface(
                                        color = if (isRecording) tokens.danger else tokens.accentSubtle,
                                        shape = CircleShape,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                                contentDescription = if (isRecording) "Stop recording" else "Speak habits with mic",
                                                tint = if (isRecording) Color.White else tokens.accent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }

                                // 3. Plus (+) icon to import files or open simple design templates
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showPlusSheet = true
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("ai_creator_plus_button")
                                ) {
                                    Surface(
                                        color = tokens.surfaceVariant,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, tokens.divider),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Import files or choose a habit template",
                                                tint = tokens.textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (promptText.isNotEmpty()) {
                                Text(
                                    text = "${promptText.length}/800",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = tokens.textSecondary.copy(alpha = 0.75f),
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlusSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlusSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Import Files & Habit Templates",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                Text(
                    text = "Upload an existing tracker file or start with a simple design template.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )

                // File import action card
                Surface(
                    color = tokens.accentSubtle,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showPlusSheet = false
                            stopAndFinalizeRecording(discard = true)
                            onDismiss()
                            onPickFile()
                        }
                        .testTag("ai_creator_pick_file_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = tokens.accent,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import file for habits",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Excel (.xlsx, .xls), CSV, PDF, Word (.docx), Text, or Photo",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }

                // Simple Design Template preview card (for spreadsheet/file import or quick edit)
                Surface(
                    color = tokens.bgSecondary,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, tokens.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TableChart,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Simple Design Template",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary
                            )
                        }

                        Surface(
                            color = tokens.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = SIMPLE_FILE_TEMPLATE,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Habit Template", SIMPLE_FILE_TEMPLATE))
                                    templateCopiedNotice = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (templateCopiedNotice) "Copied!" else "Copy CSV template")
                            }

                            TextButton(
                                onClick = {
                                    promptText = SIMPLE_FILE_TEMPLATE
                                    showPlusSheet = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_creator_use_template_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Use in prompt")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DestinationPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalSprintTokens.current
    Surface(
        color = if (selected) tokens.accent else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatSeconds(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}
