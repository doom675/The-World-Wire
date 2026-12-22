package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {

    fun relativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "—"
        val diff = (nowMs - timestampMs).coerceAtLeast(0L)
        val seconds = diff / 1_000L
        val minutes = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L
        return when {
            seconds < 5 -> "Just now"
            seconds < 60 -> "${seconds}s ago"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "1d ago"
            days < 7 -> "${days}d ago"
            else -> SimpleDateFormat("MMM d", Locale.US).format(Date(timestampMs))
        }
    }

    fun clockTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "—"
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
    }

    fun dateline(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(Date(timestampMs))
    }

    fun formatPercentChange(pct: Double): String {
        val sign = if (pct >= 0) "+" else ""
        return "$sign${String.format(Locale.US, "%.2f", pct)}%"
    }
}
