package com.example.ui.components

import android.content.Context
import android.content.Intent
import java.util.Locale

fun formatBytesToGb(bytes: Long): String {
    if (bytes <= 0L) return "0.0 GB"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f GB", gb)
}

fun formatTimeoutLabel(seconds: Int?): String {
    if (seconds == null) return "—"
    return when {
        seconds < 60 -> "${seconds}s"
        seconds % 60 == 0 -> "${seconds / 60}m"
        else -> "${seconds / 60}m ${seconds % 60}s"
    }
}

fun launchSystemSettings(
    context: Context,
    action: String,
    fallbackAction: String? = null,
): Boolean {
    val candidates = listOfNotNull(action, fallbackAction, android.provider.Settings.ACTION_SETTINGS)
    for (candidate in candidates) {
        val intent = Intent(candidate).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
    return false
}
