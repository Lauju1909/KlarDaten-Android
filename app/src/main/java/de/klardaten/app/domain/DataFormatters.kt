package de.klardaten.app.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object DataFormatters {
    private val germanSymbols = DecimalFormatSymbols(Locale.GERMANY)
    private val oneDecimal = DecimalFormat("0.0", germanSymbols)
    private val twoDecimals = DecimalFormat("0.00", germanSymbols)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMANY)

    fun formatBytesShort(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= BYTES_PER_GB -> "${oneDecimal.format(safe.toDouble() / BYTES_PER_GB)} GB"
            safe >= BYTES_PER_MB -> "${(safe / BYTES_PER_MB)} MB"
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
            safe >= BYTES_PER_GB -> "${oneDecimal.format(safe.toDouble() / BYTES_PER_GB)} Gigabyte"
            safe >= BYTES_PER_MB -> "${(safe / BYTES_PER_MB)} Megabyte"
            safe >= BYTES_PER_KB -> "${safe / BYTES_PER_KB} Kilobyte"
            else -> "$safe Byte"
        }
    }

    fun formatGbNumber(gb: Double): String {
        val rounded = if (gb % 1.0 == 0.0) gb.toInt().toString() else oneDecimal.format(gb)
        return "$rounded GB"
    }

    fun formatGbInput(gb: Double): String {
        return if (gb % 1.0 == 0.0) {
            gb.toInt().toString()
        } else {
            twoDecimals.format(gb).trimEnd('0').trimEnd(',')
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
}
