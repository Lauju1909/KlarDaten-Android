package de.klardaten.app.domain

import de.klardaten.app.model.ContractConfig
import de.klardaten.app.model.UsageSnapshot
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val BYTES_PER_KB: Long = 1_024L
const val BYTES_PER_MB: Long = 1_024L * 1_024L
const val BYTES_PER_GB: Long = 1_024L * 1_024L * 1_024L

data class BillingPeriod(
    val startDate: LocalDate,
    val endDateExclusive: LocalDate,
    val startMillis: Long,
    val endMillis: Long,
    val daysRemaining: Int,
    val totalDays: Int
)

enum class WarningLevel {
    OK,
    WARNING,
    CRITICAL,
    EXCEEDED
}

data class VolumeSummary(
    val baseBytes: Long,
    val rolloverBytes: Long,
    val rolloverPendingFirstMonth: Boolean,
    val bonusBytes: Long,
    val passesBytes: Long,
    val totalAvailableBytes: Long,
    val usedMobileDomesticBytes: Long,
    val usedRoamingBytes: Long,
    val usedWifiBytes: Long,
    val totalUsedMobileBytes: Long,
    val remainingBytes: Long,
    val usagePercent: Int,
    val dailyBudgetBytes: Long,
    val warningLevel: WarningLevel,
    val roamingAlertActive: Boolean,
    val roamingLimitBytes: Long?,
    val roamingPercent: Int,
    val isUnlimited: Boolean,
    val isCalibratedForCurrentCycle: Boolean = false
)

object BillingCycleCalculator {

    fun currentPeriod(
        billingDayOfMonth: Int,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BillingPeriod {
        val safeDay = billingDayOfMonth.coerceIn(1, 28)
        val startDate = if (today.dayOfMonth >= safeDay) {
            today.withDayOfMonth(safeDay)
        } else {
            today.minusMonths(1).withDayOfMonth(safeDay)
        }
        val endDateExclusive = startDate.plusMonths(1)
        val totalDays = ChronoUnit.DAYS.between(startDate, endDateExclusive).toInt().coerceAtLeast(1)
        val daysRemaining = ChronoUnit.DAYS.between(today, endDateExclusive).toInt().coerceAtLeast(1)

        return BillingPeriod(
            startDate = startDate,
            endDateExclusive = endDateExclusive,
            startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            endMillis = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            daysRemaining = daysRemaining,
            totalDays = totalDays
        )
    }

    fun previousPeriod(
        billingDayOfMonth: Int,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BillingPeriod {
        val current = currentPeriod(billingDayOfMonth, today, zoneId)
        val prevStart = current.startDate.minusMonths(1)
        val prevEndExclusive = current.startDate
        val totalDays = ChronoUnit.DAYS.between(prevStart, prevEndExclusive).toInt().coerceAtLeast(1)

        return BillingPeriod(
            startDate = prevStart,
            endDateExclusive = prevEndExclusive,
            startMillis = prevStart.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            endMillis = prevEndExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            daysRemaining = 0,
            totalDays = totalDays
        )
    }

    private const val MAX_GB_VALUE: Double = 1_000_000.0

    fun gbToBytes(gb: Double): Long {
        if (!gb.isFinite()) return 0L
        return (gb.coerceIn(0.0, MAX_GB_VALUE) * BYTES_PER_GB).toLong()
    }

    /**
     * Prüft, ob die automatische Daten-Mitnahme sich noch im allerersten Monat befindet.
     * Solange der Starttag der Messung im aktuellen Abrechnungszeitraum liegt (oder noch nicht gesetzt ist),
     * startet die Übernahme vom Vormonat strikt bei 0 GB – erst ab dem nächsten Monat wird gezählt.
     */
    fun isFirstTrackedCycle(config: ContractConfig, currentPeriod: BillingPeriod): Boolean {
        val startDate = runCatching {
            if (config.trackingStartDateIso.isBlank()) null
            else LocalDate.parse(config.trackingStartDateIso)
        }.getOrNull() ?: return true

        return !startDate.isBefore(currentPeriod.startDate)
    }

    fun calculateRolloverBytes(
        config: ContractConfig,
        previousCycleMobileBytes: Long,
        currentPeriod: BillingPeriod,
        hasRealData: Boolean = true,
        isDemoData: Boolean = false
    ): Long {
        if (!config.rolloverEnabled || config.isUnlimited) return 0L
        val baseBytes = gbToBytes(config.monthlyBaseGb)
        val safeMultiplier = if (config.rolloverMaxMultiplier.isFinite()) {
            config.rolloverMaxMultiplier.coerceIn(0.0, 10.0)
        } else {
            1.0
        }
        val maxRollover = (baseBytes * safeMultiplier).toLong()
        return if (config.autoCalculateRollover) {
            if (!hasRealData || (!isDemoData && isFirstTrackedCycle(config, currentPeriod))) {
                0L
            } else {
                val unusedPrevious = max(0L, baseBytes - previousCycleMobileBytes.coerceAtLeast(0L))
                min(unusedPrevious, maxRollover)
            }
        } else {
            gbToBytes(config.manualRolloverGb)
        }
    }

    fun summarize(
        config: ContractConfig,
        snapshot: UsageSnapshot,
        period: BillingPeriod
    ): VolumeSummary {
        val baseBytes = if (config.isUnlimited) 0L else gbToBytes(config.monthlyBaseGb)
        val hasRealData = snapshot.hasUsagePermission || snapshot.isDemoData
        val rolloverPendingFirstMonth = config.rolloverEnabled &&
            !config.isUnlimited &&
            config.autoCalculateRollover &&
            !snapshot.isDemoData &&
            isFirstTrackedCycle(config, period)
        val rolloverBytes = calculateRolloverBytes(
            config = config,
            previousCycleMobileBytes = snapshot.previousCycleMobileBytes,
            currentPeriod = period,
            hasRealData = hasRealData,
            isDemoData = snapshot.isDemoData
        )
        val bonusBytes = if (config.isUnlimited) 0L else gbToBytes(config.bonusGb)
        val passesBytes = if (config.isUnlimited) 0L else config.dataPasses.sumOf { gbToBytes(it.amountGb) }
        val totalAvailable = baseBytes + rolloverBytes + bonusBytes + passesBytes

        val usedDomestic = snapshot.mobileDomesticBytes.coerceAtLeast(0L)
        val usedRoaming = snapshot.roamingBytes.coerceAtLeast(0L)
        val usedWifi = snapshot.wifiBytes.coerceAtLeast(0L)

        val isCalibrated = config.calibrationCycleStartIso == period.startDate.toString() &&
            config.calibrationOffsetBytes != 0L
        val effectiveOffset = if (isCalibrated) config.calibrationOffsetBytes else 0L
        val totalUsedMobile = ((usedDomestic + usedRoaming) + effectiveOffset).coerceAtLeast(0L)
        val remaining = if (config.isUnlimited) 0L else max(0L, totalAvailable - totalUsedMobile)

        val usagePercent = if (config.isUnlimited || totalAvailable <= 0L) {
            0
        } else {
            val rawPercent = ((totalUsedMobile.toDouble() / totalAvailable.toDouble()) * 100.0)
                .roundToInt()
                .coerceAtLeast(0)
            if (totalUsedMobile < totalAvailable) rawPercent.coerceAtMost(99) else rawPercent.coerceAtLeast(100)
        }

        val dailyBudget = if (config.isUnlimited) {
            0L
        } else {
            remaining / period.daysRemaining.coerceAtLeast(1)
        }

        val warningLevel = when {
            config.isUnlimited -> WarningLevel.OK
            totalAvailable <= 0L -> WarningLevel.OK
            totalUsedMobile >= totalAvailable -> WarningLevel.EXCEEDED
            usagePercent >= config.warnAtPercent2 -> WarningLevel.CRITICAL
            usagePercent >= config.warnAtPercent1 -> WarningLevel.WARNING
            else -> WarningLevel.OK
        }

        val roamingLimitBytes = config.roamingLimitGb?.let { gbToBytes(it) }
        val roamingPercent = if (roamingLimitBytes != null && roamingLimitBytes > 0L) {
            ((usedRoaming.toDouble() / roamingLimitBytes.toDouble()) * 100.0).roundToInt().coerceAtLeast(0)
        } else if (!config.isUnlimited && totalAvailable > 0L) {
            ((usedRoaming.toDouble() / totalAvailable.toDouble()) * 100.0).roundToInt().coerceAtLeast(0)
        } else {
            0
        }

        val roamingAlertActive = config.warnOnRoaming && usedRoaming > 0L

        return VolumeSummary(
            baseBytes = baseBytes,
            rolloverBytes = rolloverBytes,
            rolloverPendingFirstMonth = rolloverPendingFirstMonth,
            bonusBytes = bonusBytes,
            passesBytes = passesBytes,
            totalAvailableBytes = totalAvailable,
            usedMobileDomesticBytes = usedDomestic,
            usedRoamingBytes = usedRoaming,
            usedWifiBytes = usedWifi,
            totalUsedMobileBytes = totalUsedMobile,
            remainingBytes = remaining,
            usagePercent = usagePercent,
            dailyBudgetBytes = dailyBudget,
            warningLevel = warningLevel,
            roamingAlertActive = roamingAlertActive,
            roamingLimitBytes = roamingLimitBytes,
            roamingPercent = roamingPercent,
            isUnlimited = config.isUnlimited,
            isCalibratedForCurrentCycle = isCalibrated
        )
    }
}
