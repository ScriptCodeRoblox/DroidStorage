package com.droidstorage.app.util

import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

/**
 * Formats raw byte sizes and storage usage percentages using consistent, readable labels.
 * Uses binary-aligned labels (KiB/MiB logic formatted as familiar KB/MB/GB/TB units for
 * consumer clarity, or exact IEC option when requested).
 */
object ByteFormatter {

    private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
    private val IEC_UNITS = arrayOf("B", "KiB", "MiB", "GiB", "TiB", "PiB")

    fun format(bytes: Long, binary: Boolean = false, locale: Locale = Locale.US): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        val base = if (binary) 1024.0 else 1000.0
        val units = if (binary) IEC_UNITS else UNITS

        if (safeBytes < base.toLong()) {
            return "$safeBytes B"
        }

        val digitGroups = (log10(safeBytes.toDouble()) / log10(base))
            .toInt()
            .coerceIn(0, units.lastIndex)
        val value = safeBytes / base.pow(digitGroups.toDouble())

        val pattern = when {
            value >= 100.0 -> "%.0f %s"
            value >= 10.0 -> "%.1f %s"
            else -> "%.2f %s"
        }
        return String.format(locale, pattern, value, units[digitGroups])
    }

    fun formatExactBytes(bytes: Long, locale: Locale = Locale.US): String {
        return String.format(locale, "%,d bytes", bytes.coerceAtLeast(0L))
    }

    fun formatPercentage(part: Long, total: Long, locale: Locale = Locale.US): String {
        if (total <= 0L || part <= 0L) return "0%"
        val pct = ((part.toDouble() / total.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        return when {
            pct < 0.1 -> "<0.1%"
            pct < 10.0 -> String.format(locale, "%.1f%%", pct)
            else -> String.format(locale, "%.0f%%", pct)
        }
    }

    fun ratio(part: Long, total: Long): Float {
        if (total <= 0L || part <= 0L) return 0f
        return (part.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
    }
}
