package com.example.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.LocalSprintTokens

object WhatsNewPrefs {
    private const val PREFS = "sprintcircle_whats_new"
    private const val KEY_LAST_SEEN = "last_seen_version_code"

    fun shouldShow(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_LAST_SEEN, 0)
        return last < BuildConfig.VERSION_CODE
    }

    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_SEEN, BuildConfig.VERSION_CODE)
            .apply()
    }
}

@Composable
fun WhatsNewDialog(
    needsIdentitySetup: Boolean,
    onSetupIdentity: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSprintTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent) },
        title = {
            Text(
                text = "What's new in v${BuildConfig.VERSION_NAME}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Welcome to the latest SprintCircle! Here's what's new for you:",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                WhatsNewRow(Icons.Rounded.Person, "My Identity", "Set who you are now & who you're becoming (private E2EE).")
                WhatsNewRow(Icons.Rounded.Flag, "Long-Term Goals", "Track 3m, 6m & 1y goals linked to habits, tasks & blocks.")
                WhatsNewRow(Icons.Rounded.EditNote, "Daily Notes → Goals", "Write titled/bulleted notes & convert any line in 1 tap.")
                WhatsNewRow(Icons.Rounded.Forum, "Circle Chat & Discovery", "Encrypted group chat, @handles, invites & Find people.")
                WhatsNewRow(Icons.Rounded.SupportAgent, "Offline Help Assistant", "Tap Profile → Help Assistant anytime (no API keys).")
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Habit stats now also respect weekday, weekend & custom repeat days.",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accent
                )
            }
        },
        confirmButton = {
            if (needsIdentitySetup) {
                Button(onClick = onSetupIdentity) { Text("Set my identity") }
            } else {
                Button(onClick = onDismiss) { Text("Got it") }
            }
        },
        dismissButton = {
            if (needsIdentitySetup) {
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    )
}

@Composable
private fun WhatsNewRow(icon: ImageVector, title: String, subtitle: String) {
    val tokens = LocalSprintTokens.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
    }
}
