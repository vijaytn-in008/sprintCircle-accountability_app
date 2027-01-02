package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

/**
 * Dynamically swaps the launcher icon alias to match the selected [AccentStyle]
 * without killing the app process ([PackageManager.DONT_KILL_APP]).
 */
object AppIconManager {
    private const val TAG = "AppIconManager"

    fun applyIcon(context: Context, style: AccentStyle) {
        val pm = context.packageManager
        val pkg = context.packageName
        val targetAlias = "com.example.${style.aliasSuffix}"

        AccentStyle.entries.forEach { entry ->
            val aliasName = "com.example.${entry.aliasSuffix}"
            val component = ComponentName(pkg, aliasName)
            val newState = if (aliasName == targetAlias) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                val current = pm.getComponentEnabledSetting(component)
                if (current != newState) {
                    pm.setComponentEnabledSetting(
                        component,
                        newState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }.onFailure { err ->
                Log.w(TAG, "Unable to switch icon alias $aliasName: ${err.message}")
            }
        }
    }
}
