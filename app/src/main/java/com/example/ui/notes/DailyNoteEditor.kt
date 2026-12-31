package com.example.ui.notes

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.ui.components.SprintSurface
import com.example.ui.theme.LocalSprintTokens

enum class NoteBlockKind {
    H1, H2, BULLET, CHECK_OPEN, CHECK_DONE, QUOTE, DIVIDER, BODY
}

data class NoteBlock(
    val lineIndex: Int,
    val kind: NoteBlockKind,
    val text: String
)

/**
 * Pure parser/formatter for structured Daily Notes (unit-tested without Android).
 */
object DailyNoteParser {
    fun parse(raw: String): List<NoteBlock> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapIndexedNotNull { idx, line ->
            val trimmed = line.trimEnd()
            when {
                trimmed.isBlank() -> null
                trimmed.trim() == "---" -> NoteBlock(idx, NoteBlockKind.DIVIDER, "")
                trimmed.startsWith("## ") -> NoteBlock(idx, NoteBlockKind.H2, trimmed.removePrefix("## ").trim())
                trimmed.startsWith("# ") -> NoteBlock(idx, NoteBlockKind.H1, trimmed.removePrefix("# ").trim())
                trimmed.startsWith("[x] ", ignoreCase = true) || trimmed.startsWith("- [x] ", ignoreCase = true) ->
                    NoteBlock(idx, NoteBlockKind.CHECK_DONE, trimmed.replaceFirst(Regex("^(- )?\\[[xX]] "), "").trim())
                trimmed.startsWith("[ ] ") || trimmed.startsWith("- [ ] ") ->
                    NoteBlock(idx, NoteBlockKind.CHECK_OPEN, trimmed.replaceFirst(Regex("^(- )?\\[ ] "), "").trim())
                trimmed.startsWith("• ") || trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
                    NoteBlock(idx, NoteBlockKind.BULLET, trimmed.substring(2).trim())
                trimmed.startsWith("> ") -> NoteBlock(idx, NoteBlockKind.QUOTE, trimmed.removePrefix("> ").trim())
                else -> NoteBlock(idx, NoteBlockKind.BODY, trimmed)
            }
        }
    }

    fun toggleCheckbox(raw: String, lineIndex: Int): String {
        val lines = raw.lines().toMutableList()
        if (lineIndex !in lines.indices) return raw
        val line = lines[lineIndex]
        lines[lineIndex] = when {
            line.startsWith("[ ] ") -> line.replaceFirst("[ ] ", "[x] ")
            line.startsWith("- [ ] ") -> line.replaceFirst("- [ ] ", "- [x] ")
            line.startsWith("[x] ", ignoreCase = true) -> line.replaceFirst(Regex("^\\[[xX]] "), "[ ] ")
            line.startsWith("- [x] ", ignoreCase = true) -> line.replaceFirst(Regex("^- \\[[xX]] "), "- [ ] ")
            else -> line
        }
        return lines.joinToString("\n")
    }

    fun appendPrefix(raw: String, prefix: String): String {
        if (raw.isEmpty()) return prefix
        return if (raw.endsWith("\n")) "$raw$prefix" else "$raw\n$prefix"
    }

    fun extractConvertibleTitle(block: NoteBlock): String =
        block.text.trim().take(80)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyNoteCard(
    noteText: String,
    enabled: Boolean,
    onNoteChange: (String) -> Unit,
    onSaveNow: () -> Unit,
    onConvertToHabit: (String) -> Unit,
    onConvertToGoal: (String) -> Unit,
    onConvertToTask: (String) -> Unit
) {
    val tokens = LocalSprintTokens.current
    var previewMode by remember { mutableStateOf(noteText.isNotBlank()) }
    var expanded by remember { mutableStateOf(noteText.isNotBlank()) }
    val blocks = remember(noteText) { DailyNoteParser.parse(noteText) }

    SprintSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        text = "Daily Note",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = if (blocks.isEmpty()) "Titles, bullets & action items · E2EE private"
                        else "${blocks.size} blocks · tap convert icon to turn into Goal / Habit / Task",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide" else if (blocks.isEmpty()) "Write" else "Open", color = tokens.accent)
            }
        }

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!previewMode && enabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        ToolbarIcon(Icons.Rounded.Title, "H1 Title") {
                            onNoteChange(DailyNoteParser.appendPrefix(noteText, "# "))
                        }
                        TextButton(
                            onClick = { onNoteChange(DailyNoteParser.appendPrefix(noteText, "## ")) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) { Text("H2", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tokens.textPrimary) }
                        ToolbarIcon(Icons.Rounded.FormatListBulleted, "Bullet") {
                            onNoteChange(DailyNoteParser.appendPrefix(noteText, "• "))
                        }
                        ToolbarIcon(Icons.Rounded.CheckBoxOutlineBlank, "Checklist") {
                            onNoteChange(DailyNoteParser.appendPrefix(noteText, "[ ] "))
                        }
                        ToolbarIcon(Icons.Rounded.FormatQuote, "Quote") {
                            onNoteChange(DailyNoteParser.appendPrefix(noteText, "> "))
                        }
                        ToolbarIcon(Icons.Rounded.HorizontalRule, "Divider") {
                            onNoteChange(DailyNoteParser.appendPrefix(noteText, "---\n"))
                        }
                    }
                } else {
                    Text(
                        text = "Structured preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
                TextButton(
                    onClick = {
                        if (!previewMode) onSaveNow()
                        previewMode = !previewMode
                    },
                    modifier = Modifier.testTag("daily_note_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (previewMode) Icons.Rounded.EditNote else Icons.Rounded.Preview,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = tokens.accent
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (previewMode) "Edit" else "Done", color = tokens.accent)
                }
            }

            if (!previewMode) {
                OutlinedTextField(
                    value = noteText,
                    enabled = enabled,
                    onValueChange = { onNoteChange(it.take(4000)) },
                    placeholder = {
                        Text(
                            "# Focus for today\n• Read 20 pages\n[ ] Plan next sprint\n> Progress over perfection"
                        )
                    },
                    minLines = 5,
                    maxLines = 12,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_note_editor_input")
                )
            } else if (blocks.isEmpty()) {
                Text(
                    text = "No notes yet for this day. Tap Edit to add headings, bullets, or checklists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    blocks.forEach { block ->
                        NoteBlockRow(
                            block = block,
                            enabled = enabled,
                            onToggleCheck = {
                                onNoteChange(DailyNoteParser.toggleCheckbox(noteText, block.lineIndex))
                                onSaveNow()
                            },
                            onConvertToHabit = { onConvertToHabit(DailyNoteParser.extractConvertibleTitle(block)) },
                            onConvertToGoal = { onConvertToGoal(DailyNoteParser.extractConvertibleTitle(block)) },
                            onConvertToTask = { onConvertToTask(DailyNoteParser.extractConvertibleTitle(block)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
        Icon(icon, contentDescription = desc, tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun NoteBlockRow(
    block: NoteBlock,
    enabled: Boolean,
    onToggleCheck: () -> Unit,
    onConvertToHabit: () -> Unit,
    onConvertToGoal: () -> Unit,
    onConvertToTask: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    var convertMenu by remember { mutableStateOf(false) }

    if (block.kind == NoteBlockKind.DIVIDER) {
        HorizontalDivider(color = tokens.divider, modifier = Modifier.padding(vertical = 4.dp))
        return
    }

    val convertible = block.text.isNotBlank()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (block.kind) {
                NoteBlockKind.H1 -> Text(
                    text = block.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                NoteBlockKind.H2 -> Text(
                    text = block.text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent
                )
                NoteBlockKind.BULLET -> {
                    Text("•", color = tokens.accent, fontWeight = FontWeight.Bold)
                    Text(block.text, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                }
                NoteBlockKind.CHECK_OPEN -> {
                    Icon(
                        Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = "Mark done",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp).clickable(enabled = enabled, onClick = onToggleCheck)
                    )
                    Text(block.text, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                }
                NoteBlockKind.CHECK_DONE -> {
                    Icon(
                        Icons.Rounded.CheckBox,
                        contentDescription = "Mark undone",
                        tint = tokens.success,
                        modifier = Modifier.size(18.dp).clickable(enabled = enabled, onClick = onToggleCheck)
                    )
                    Text(
                        block.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        textDecoration = TextDecoration.LineThrough
                    )
                }
                NoteBlockKind.QUOTE -> {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(20.dp)
                            .background(tokens.accent, RoundedCornerShape(2.dp))
                    )
                    Text(
                        block.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = tokens.textSecondary
                    )
                }
                NoteBlockKind.BODY -> Text(
                    block.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary
                )
                NoteBlockKind.DIVIDER -> Unit
            }
        }

        if (convertible) {
            Box {
                IconButton(
                    onClick = { convertMenu = true },
                    modifier = Modifier.size(28.dp).testTag("note_convert_button_${block.lineIndex}")
                ) {
                    Icon(
                        Icons.Rounded.Transform,
                        contentDescription = "Convert note to goal, habit, or task",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                DropdownMenu(expanded = convertMenu, onDismissRequest = { convertMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Convert to Task") },
                        leadingIcon = { Icon(Icons.Rounded.AddTask, null) },
                        onClick = { convertMenu = false; onConvertToTask() }
                    )
                    DropdownMenuItem(
                        text = { Text("Convert to Habit") },
                        leadingIcon = { Icon(Icons.Rounded.Loop, null) },
                        onClick = { convertMenu = false; onConvertToHabit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Convert to Weekly Goal") },
                        leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                        onClick = { convertMenu = false; onConvertToGoal() }
                    )
                }
            }
        }
    }
}
