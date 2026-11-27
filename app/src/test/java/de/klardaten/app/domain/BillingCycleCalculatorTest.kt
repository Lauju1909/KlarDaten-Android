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
    fun `vodafone gigaDepot rollover adds unused previous month volume plus bonus and passes`() {
        val vodafoneS = TariffCatalog.presets.first { it.id == "vf_gigamobil_s" }
        val config = ContractConfig().applyPreset(vodafoneS).copy(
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
    fun `all providers have at least one preset`() {
        Provider.entries.forEach { provider ->
            assertTrue(TariffCatalog.forProvider(provider).isNotEmpty())
        }
    }
}
