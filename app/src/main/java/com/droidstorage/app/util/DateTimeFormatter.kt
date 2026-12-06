package com.droidstorage.app.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter as JavaDateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Formats epoch millisecond timestamps into concise relative labels and absolute metadata strings.
 */
object DateTimeFormatter {

    private val ABSOLUTE_SHORT = JavaDateTimeFormatter
        .ofPattern("MMM d, yyyy", Locale.US)

    private val ABSOLUTE_FULL = JavaDateTimeFormatter
        .ofPattern("MMM d, yyyy · HH:mm", Locale.US)

    fun formatRelative(
        epochMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (epochMillis <= 0L) return "Unknown"
        val diff = nowMillis - epochMillis
        if (diff < 0 && abs(diff) > 60_000L) {
            return formatShortDate(epochMillis, zoneId)
        }
        val seconds = (diff.coerceAtLeast(0L)) / 1000L
        return when {
            seconds < 45L -> "Just now"
            seconds < 90L -> "1 min ago"
            seconds < 3600L -> "${seconds / 60L} min ago"
            seconds < 5400L -> "1 hr ago"
            seconds < 86_400L -> "${seconds / 3600L} hr ago"
            seconds < 172_800L -> "Yesterday"
            seconds < 604_800L -> "${seconds / 86_400L} days ago"
            else -> formatShortDate(epochMillis, zoneId)
        }
    }

    fun formatShortDate(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (epochMillis <= 0L) return "Unknown"
        return Instant.ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .format(ABSOLUTE_SHORT)
    }

    fun formatFullDateTime(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (epochMillis <= 0L) return "Unknown"
        return Instant.ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .format(ABSOLUTE_FULL)
    }
}
