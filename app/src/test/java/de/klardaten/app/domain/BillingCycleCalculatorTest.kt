package de.klardaten.app.domain

import de.klardaten.app.data.ContractRepository
import de.klardaten.app.model.ContractConfig
import de.klardaten.app.model.DataPass
import de.klardaten.app.model.Provider
import de.klardaten.app.model.TariffCatalog
import de.klardaten.app.model.UsageSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BillingCycleCalculatorTest {

    @Test
    fun `currentPeriod computes exact cycle when today is after billing day`() {
        val today = LocalDate.of(2026, 11, 20)
        val period = BillingCycleCalculator.currentPeriod(
            billingDayOfMonth = 15,
            today = today,
            zoneId = ZoneOffset.UTC
        )
        assertEquals(LocalDate.of(2026, 11, 15), period.startDate)
        assertEquals(LocalDate.of(2026, 12, 15), period.endDateExclusive)
        assertEquals(25, period.daysRemaining)
    }

    @Test
    fun `currentPeriod computes previous month start when today is before billing day`() {
        val today = LocalDate.of(2026, 11, 10)
        val period = BillingCycleCalculator.currentPeriod(
            billingDayOfMonth = 15,
            today = today,
            zoneId = ZoneOffset.UTC
        )
        assertEquals(LocalDate.of(2026, 10, 15), period.startDate)
        assertEquals(LocalDate.of(2026, 11, 15), period.endDateExclusive)
        assertEquals(5, period.daysRemaining)
    }

    @Test
    fun `first month starts rollover strictly at zero even if previous cycle usage is zero`() {
        val vodafoneS = TariffCatalog.presets.first { it.id == "vf_gigamobil_s" }
        // Nutzer startet mitten im November (z. B. 15.11.) -> erster Abrechnungsmonat
        val config = ContractConfig().applyPreset(vodafoneS).copy(
            trackingStartDateIso = "2026-11-15"
        )
        val snapshot = UsageSnapshot(
            mobileDomesticBytes = 3 * BYTES_PER_GB,
            roamingBytes = 0L,
            wifiBytes = 5 * BYTES_PER_GB,
            previousCycleMobileBytes = 0L,
            hasUsagePermission = true
        )
        val period = BillingCycleCalculator.currentPeriod(1, LocalDate.of(2026, 11, 20), ZoneOffset.UTC)
        val summary = BillingCycleCalculator.summarize(config, snapshot, period)

        assertEquals(0L, summary.rolloverBytes)
        assertTrue(summary.rolloverPendingFirstMonth)
        assertEquals(25 * BYTES_PER_GB, summary.totalAvailableBytes)
        assertEquals(22 * BYTES_PER_GB, summary.remainingBytes)
    }

    @Test
    fun `vodafone gigaDepot rollover counts accurately starting in the next month`() {
        val vodafoneS = TariffCatalog.presets.first { it.id == "vf_gigamobil_s" }
        // Start war im Vormonat (Oktober) -> im November zählt die Übernahme richtig
        val config = ContractConfig().applyPreset(vodafoneS).copy(
            trackingStartDateIso = "2026-10-15",
            bonusGb = 5.0,
            dataPasses = listOf(DataPass(id = "p1", name = "SpeedOn", amountGb = 2.0))
        )
        // Base: 25 GB, Previous used: 20 GB -> Rollover: 5 GB, Bonus: 5 GB, Pass: 2 GB => Total 37 GB
        val snapshot = UsageSnapshot(
            mobileDomesticBytes = 30 * BYTES_PER_GB,
            roamingBytes = 1 * BYTES_PER_GB,
            wifiBytes = 12 * BYTES_PER_GB,
            previousCycleMobileBytes = 20 * BYTES_PER_GB,
            hasUsagePermission = true
        )
        val period = BillingCycleCalculator.currentPeriod(1, LocalDate.of(2026, 11, 15), ZoneOffset.UTC)
        val summary = BillingCycleCalculator.summarize(config, snapshot, period)

        assertEquals(25 * BYTES_PER_GB, summary.baseBytes)
        assertEquals(5 * BYTES_PER_GB, summary.rolloverBytes)
        assertEquals(false, summary.rolloverPendingFirstMonth)
        assertEquals(5 * BYTES_PER_GB, summary.bonusBytes)
        assertEquals(2 * BYTES_PER_GB, summary.passesBytes)
        assertEquals(37 * BYTES_PER_GB, summary.totalAvailableBytes)
        assertEquals(31 * BYTES_PER_GB, summary.totalUsedMobileBytes)
        assertEquals(6 * BYTES_PER_GB, summary.remainingBytes)
        assertEquals(84, summary.usagePercent)
        assertEquals(WarningLevel.WARNING, summary.warningLevel)
        assertTrue(summary.roamingAlertActive)
    }

    @Test
    fun `data passes encode and decode roundtrip`() {
        val passes = listOf(
            DataPass("1", "SpeedOn 5 GB", 5.0, true),
            DataPass("2", "Travel Pass", 2.5, false)
        )
        val encoded = ContractRepository.encodePasses(passes)
        val decoded = ContractRepository.decodePasses(encoded)
        assertEquals(passes, decoded)
    }

    @Test
    fun `spoken formatter expands units cleanly in German`() {
        assertEquals("8,5 Gigabyte", DataFormatters.formatBytesSpoken((8.5 * BYTES_PER_GB).toLong()))
        assertEquals("450 Megabyte", DataFormatters.formatBytesSpoken(450 * BYTES_PER_MB))
    }

    @Test
    fun `binary 1024-based gigabyte constant matches provider calculation`() {
        assertEquals(1_073_741_824L, BYTES_PER_GB)
        assertEquals(1_048_576L, BYTES_PER_MB)
    }

    @Test
    fun `provider calibration adjusts remaining bytes for current cycle and resets next cycle`() {
        val periodNov = BillingCycleCalculator.currentPeriod(1, LocalDate.of(2026, 11, 20), ZoneOffset.UTC)
        val periodDec = BillingCycleCalculator.currentPeriod(1, LocalDate.of(2026, 12, 5), ZoneOffset.UTC)

        // Android misst 13,7 GB verbraucht (11,3 GB übrig), MeinVodafone sagt 11,7 GB übrig -> Offset -0,4 GB
        val offsetBytes = -(0.4 * BYTES_PER_GB).toLong()
        val config = ContractConfig(
            monthlyBaseGb = 25.0,
            rolloverEnabled = false,
            calibrationOffsetBytes = offsetBytes,
            calibrationCycleStartIso = periodNov.startDate.toString()
        )
        val snapshot = UsageSnapshot(
            mobileDomesticBytes = (13.7 * BYTES_PER_GB).toLong(),
            hasUsagePermission = true
        )

        val novSummary = BillingCycleCalculator.summarize(config, snapshot, periodNov)
        assertTrue(novSummary.isCalibratedForCurrentCycle)
        assertEquals("11,7 GB", DataFormatters.formatBytesShort(novSummary.remainingBytes))

        // Im nächsten Monat (Dezember) gilt der November-Abgleich automatisch nicht mehr!
        val decSummary = BillingCycleCalculator.summarize(config, snapshot, periodDec)
        assertEquals(false, decSummary.isCalibratedForCurrentCycle)
        assertEquals("11,3 GB", DataFormatters.formatBytesShort(decSummary.remainingBytes))
    }

    @Test
    fun `all providers have at least one preset`() {
        Provider.entries.forEach { provider ->
            assertTrue(TariffCatalog.forProvider(provider).isNotEmpty())
        }
    }
}
