package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object Formatters {
    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        return String.format(
            Locale.US,
            "%.1f %s",
            bytes / 1024.0.pow(digitGroups.toDouble()),
            units[digitGroups]
        )
    }

    fun formatDelayMs(delayMs: Long): String {
        val sec = delayMs / 1000.0
        return String.format(Locale.US, "%+.1fs", sec)
    }

    fun formatDateGroupHeader(epochSec: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (epochSec <= 0L) return "Unknown Date"
        val itemMs = if (epochSec > 10_000_000_000L) epochSec else epochSec * 1000L

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val itemCal = Calendar.getInstance().apply { timeInMillis = itemMs }

        val sameYear = nowCal.get(Calendar.YEAR) == itemCal.get(Calendar.YEAR)
        val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - itemCal.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            sameYear && dayDiff in 2..6 -> "This Week"
            else -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(itemMs))
        }
    }

    fun formatFullDate(epochSec: Long): String {
        if (epochSec <= 0L) return "Unknown"
        val itemMs = if (epochSec > 10_000_000_000L) epochSec else epochSec * 1000L
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(itemMs))
    }
}
