package de.klardaten.app.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object DataFormatters {
    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d. MMM", Locale.GERMANY)

    private fun formatOneDecimal(value: Double): String =
        String.format(Locale.GERMANY, "%.1f", value)

    private fun formatTwoDecimals(value: Double): String =
        String.format(Locale.GERMANY, "%.2f", value)

    fun formatBytesShort(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= BYTES_PER_GB -> "${formatOneDecimal(safe.toDouble() / BYTES_PER_GB)} GB"
            safe >= BYTES_PER_MB -> "${safe / BYTES_PER_MB} MB"
            safe >= BYTES_PER_KB -> "${safe / BYTES_PER_KB} KB"
            else -> "$safe B"
        }
    }

    /**
     * Gibt eine für TalkBack / Screenreader gut aussprechbare Zeichenkette zurück
     * (z.B. "8,4 Gigabyte" statt "8,4 GB").
     */
    fun formatBytesSpoken(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= BYTES_PER_GB -> "${formatOneDecimal(safe.toDouble() / BYTES_PER_GB)} Gigabyte"
            safe >= BYTES_PER_MB -> "${safe / BYTES_PER_MB} Megabyte"
            safe >= BYTES_PER_KB -> "${safe / BYTES_PER_KB} Kilobyte"
            else -> "$safe Byte"
        }
    }

    fun formatGbNumber(gb: Double): String {
        val safe = if (gb.isFinite()) gb.coerceAtLeast(0.0) else 0.0
        val rounded = if (safe % 1.0 == 0.0) safe.toLong().toString() else formatOneDecimal(safe)
        return "$rounded GB"
    }

    fun formatGbInput(gb: Double): String {
        val safe = if (gb.isFinite()) gb.coerceAtLeast(0.0) else 0.0
        return if (safe % 1.0 == 0.0) {
            safe.toLong().toString()
        } else {
            formatTwoDecimals(safe).trimEnd('0').trimEnd(',')
        }
    }

    fun parseGermanDouble(input: String): Double? {
        val normalized = input.trim().replace(',', '.')
        return normalized.toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() }
    }

    fun formatPeriodRange(startDate: LocalDate, endDateExclusive: LocalDate): String {
        val endInclusive = endDateExclusive.minusDays(1)
        return "${startDate.format(shortDateFormatter)} – ${endInclusive.format(shortDateFormatter)}"
    }

    fun formatDaysRemaining(days: Int): String {
        val safe = days.coerceAtLeast(1)
        return if (safe == 1) "1 Tag" else "$safe Tage"
    }
}
