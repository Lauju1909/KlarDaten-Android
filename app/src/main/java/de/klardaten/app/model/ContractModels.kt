package de.klardaten.app.model

enum class Provider(
    val displayName: String,
    val rolloverFeatureName: String,
    val defaultBonusLabel: String,
    val shortDescription: String
) {
    VODAFONE(
        displayName = "Vodafone",
        rolloverFeatureName = "GigaDepot (Daten-Mitnahme)",
        defaultBonusLabel = "GigaKombi / App-Bonus",
        shortDescription = "GigaMobil & CallYa Tarife inkl. GigaDepot"
    ),
    TELEKOM(
        displayName = "Telekom",
        rolloverFeatureName = "Daten-Mitnahme",
        defaultBonusLabel = "Treue- / MagentaEINS-Bonus",
        shortDescription = "MagentaMobil & Prepaid Tarife inkl. Datenbonus"
    ),
    O2(
        displayName = "O2",
        rolloverFeatureName = "Daten-Mitnahme",
        defaultBonusLabel = "O2 Grow / Bonus-GB",
        shortDescription = "O2 Mobile Tarife mit flexiblem Volumen"
    ),
    CONGSTAR(
        displayName = "Congstar",
        rolloverFeatureName = "Daten-Mitnahme",
        defaultBonusLabel = "GB+ Treuebonus",
        shortDescription = "Allnet Flat Tarife mit jährlichem GB+"
    ),
    EINS_UND_EINS(
        displayName = "1&1",
        rolloverFeatureName = "Daten-Mitnahme",
        defaultBonusLabel = "Bonus-Datenvolumen",
        shortDescription = "1&1 All-Net-Flat Tarife"
    ),
    CUSTOM(
        displayName = "Eigener Tarif",
        rolloverFeatureName = "Daten-Mitnahme vom Vormonat",
        defaultBonusLabel = "Bonus-Datenvolumen",
        shortDescription = "Nur eigenes Datenvolumen in GB frei eingeben"
    )
}

data class TariffPreset(
    val id: String,
    val provider: Provider,
    val name: String,
    val monthlyBaseGb: Double,
    val isUnlimited: Boolean = false,
    val rolloverEnabled: Boolean = false,
    val rolloverMaxMultiplier: Double = 1.0,
    val defaultBonusGb: Double = 0.0,
    val defaultBonusLabel: String = provider.defaultBonusLabel,
    val roamingIncluded: Boolean = true,
    val roamingLimitGb: Double? = null,
    val summary: String
)

object TariffCatalog {
    val presets: List<TariffPreset> = listOf(
        // Vodafone
        TariffPreset(
            id = "vf_gigamobil_xs",
            provider = Provider.VODAFONE,
            name = "GigaMobil XS",
            monthlyBaseGb = 7.0,
            rolloverEnabled = true,
            summary = "7 GB pro Monat + GigaDepot (Restdaten werden übernommen)"
        ),
        TariffPreset(
            id = "vf_gigamobil_s",
            provider = Provider.VODAFONE,
            name = "GigaMobil S",
            monthlyBaseGb = 25.0,
            rolloverEnabled = true,
            summary = "25 GB pro Monat + GigaDepot"
        ),
        TariffPreset(
            id = "vf_gigamobil_m",
            provider = Provider.VODAFONE,
            name = "GigaMobil M",
            monthlyBaseGb = 50.0,
            rolloverEnabled = true,
            summary = "50 GB pro Monat + GigaDepot"
        ),
        TariffPreset(
            id = "vf_gigamobil_l",
            provider = Provider.VODAFONE,
            name = "GigaMobil L",
            monthlyBaseGb = 280.0,
            rolloverEnabled = true,
            roamingLimitGb = 75.0,
            summary = "280 GB pro Monat + GigaDepot, EU-Fair-Use-Limit"
        ),
        TariffPreset(
            id = "vf_gigamobil_xl",
            provider = Provider.VODAFONE,
            name = "GigaMobil XL",
            monthlyBaseGb = 0.0,
            isUnlimited = true,
            rolloverEnabled = false,
            roamingLimitGb = 85.0,
            summary = "Unbegrenztes Datenvolumen im Inland, EU-Roaming-Limit"
        ),
        TariffPreset(
            id = "vf_callya_s",
            provider = Provider.VODAFONE,
            name = "CallYa Allnet Flat S",
            monthlyBaseGb = 10.0,
            rolloverEnabled = false,
            defaultBonusGb = 1.0,
            defaultBonusLabel = "App-Bonus",
            summary = "10 GB Prepaid + optionaler App-Bonus"
        ),
        TariffPreset(
            id = "vf_callya_m",
            provider = Provider.VODAFONE,
            name = "CallYa Allnet Flat M",
            monthlyBaseGb = 20.0,
            rolloverEnabled = false,
            defaultBonusGb = 1.0,
            defaultBonusLabel = "App-Bonus",
            summary = "20 GB Prepaid + optionaler App-Bonus"
        ),

        // Telekom
        TariffPreset(
            id = "tk_magenta_s",
            provider = Provider.TELEKOM,
            name = "MagentaMobil S",
            monthlyBaseGb = 20.0,
            rolloverEnabled = false,
            defaultBonusGb = 0.0,
            summary = "20 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "tk_magenta_m",
            provider = Provider.TELEKOM,
            name = "MagentaMobil M",
            monthlyBaseGb = 40.0,
            rolloverEnabled = false,
            summary = "40 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "tk_magenta_l",
            provider = Provider.TELEKOM,
            name = "MagentaMobil L",
            monthlyBaseGb = 80.0,
            rolloverEnabled = false,
            summary = "80 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "tk_magenta_xl",
            provider = Provider.TELEKOM,
            name = "MagentaMobil XL",
            monthlyBaseGb = 0.0,
            isUnlimited = true,
            rolloverEnabled = false,
            roamingLimitGb = 90.0,
            summary = "Unbegrenzt im Inland, EU-Roaming-Limit"
        ),
        TariffPreset(
            id = "tk_prepaid_m",
            provider = Provider.TELEKOM,
            name = "MagentaMobil Prepaid M",
            monthlyBaseGb = 8.0,
            rolloverEnabled = true,
            defaultBonusGb = 1.0,
            defaultBonusLabel = "Datenbonus",
            summary = "8 GB + Daten-Mitnahme & Datenbonus"
        ),

        // O2
        TariffPreset(
            id = "o2_mobile_s",
            provider = Provider.O2,
            name = "O2 Mobile S",
            monthlyBaseGb = 10.0,
            rolloverEnabled = false,
            summary = "10 GB pro Monat (jährlich wachsend mit Grow)"
        ),
        TariffPreset(
            id = "o2_mobile_m",
            provider = Provider.O2,
            name = "O2 Mobile M",
            monthlyBaseGb = 30.0,
            rolloverEnabled = false,
            summary = "30 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "o2_mobile_l",
            provider = Provider.O2,
            name = "O2 Mobile L",
            monthlyBaseGb = 100.0,
            rolloverEnabled = false,
            summary = "100 GB pro Monat, EU-Roaming inklusive"
        ),

        // Congstar
        TariffPreset(
            id = "cg_allnet_s",
            provider = Provider.CONGSTAR,
            name = "Allnet Flat S",
            monthlyBaseGb = 10.0,
            rolloverEnabled = false,
            summary = "10 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "cg_allnet_m",
            provider = Provider.CONGSTAR,
            name = "Allnet Flat M",
            monthlyBaseGb = 30.0,
            rolloverEnabled = false,
            summary = "30 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "cg_allnet_l",
            provider = Provider.CONGSTAR,
            name = "Allnet Flat L",
            monthlyBaseGb = 50.0,
            rolloverEnabled = false,
            summary = "50 GB pro Monat, EU-Roaming inklusive"
        ),

        // 1&1
        TariffPreset(
            id = "1u1_s",
            provider = Provider.EINS_UND_EINS,
            name = "All-Net-Flat S",
            monthlyBaseGb = 10.0,
            rolloverEnabled = false,
            summary = "10 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "1u1_m",
            provider = Provider.EINS_UND_EINS,
            name = "All-Net-Flat M",
            monthlyBaseGb = 25.0,
            rolloverEnabled = false,
            summary = "25 GB pro Monat, EU-Roaming inklusive"
        ),
        TariffPreset(
            id = "1u1_l",
            provider = Provider.EINS_UND_EINS,
            name = "All-Net-Flat L",
            monthlyBaseGb = 50.0,
            rolloverEnabled = false,
            summary = "50 GB pro Monat, EU-Roaming inklusive"
        ),

        // Custom
        TariffPreset(
            id = "custom_manual",
            provider = Provider.CUSTOM,
            name = "Eigener Tarif (nur GB)",
            monthlyBaseGb = 15.0,
            rolloverEnabled = false,
            summary = "Freie Eingabe von GB, Bonus und Daten-Mitnahme"
        )
    )

    fun forProvider(provider: Provider): List<TariffPreset> =
        presets.filter { it.provider == provider }
}

data class DataPass(
    val id: String,
    val name: String,
    val amountGb: Double,
    val includesRoaming: Boolean = true
)

data class ContractConfig(
    val provider: Provider = Provider.VODAFONE,
    val tariffName: String = "GigaMobil S",
    val monthlyBaseGb: Double = 25.0,
    val isUnlimited: Boolean = false,
    val rolloverEnabled: Boolean = true,
    val rolloverMaxMultiplier: Double = 1.0,
    val autoCalculateRollover: Boolean = true,
    val manualRolloverGb: Double = 0.0,
    val bonusGb: Double = 0.0,
    val bonusLabel: String = "GigaKombi / App-Bonus",
    val dataPasses: List<DataPass> = emptyList(),
    val billingDayOfMonth: Int = 1,
    val trackingStartDateIso: String = "",
    val calibrationOffsetBytes: Long = 0L,
    val calibrationCycleStartIso: String = "",
    val roamingIncluded: Boolean = true,
    val roamingLimitGb: Double? = null,
    val warnAtPercent1: Int = 80,
    val warnAtPercent2: Int = 95,
    val warnOnRoaming: Boolean = true,
    val isContractConfigured: Boolean = false
) {
    fun applyPreset(preset: TariffPreset): ContractConfig = copy(
        provider = preset.provider,
        tariffName = preset.name,
        monthlyBaseGb = preset.monthlyBaseGb,
        isUnlimited = preset.isUnlimited,
        rolloverEnabled = preset.rolloverEnabled,
        rolloverMaxMultiplier = preset.rolloverMaxMultiplier,
        bonusGb = preset.defaultBonusGb,
        bonusLabel = preset.defaultBonusLabel,
        roamingIncluded = preset.roamingIncluded,
        roamingLimitGb = preset.roamingLimitGb,
        isContractConfigured = true
    )
}

data class AppSettings(
    val highContrastMode: Boolean = false,
    val largeTextMode: Boolean = false,
    val demoMode: Boolean = false,
    val notificationsEnabled: Boolean = true
)

enum class UsageFilter(val label: String, val spokenLabel: String) {
    MOBILE("Mobil", "Mobile Daten"),
    ROAMING("Roaming", "Roaming im Ausland"),
    WIFI("WLAN", "WLAN-Daten"),
    ALL("Gesamt", "Alle Daten zusammen")
}

data class AppUsageEntry(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val mobileDomesticBytes: Long,
    val roamingBytes: Long,
    val wifiBytes: Long,
    val isSystem: Boolean = false
) {
    val totalMobileBytes: Long get() = mobileDomesticBytes + roamingBytes
    val totalAllBytes: Long get() = totalMobileBytes + wifiBytes

    fun bytesFor(filter: UsageFilter): Long = when (filter) {
        UsageFilter.MOBILE -> totalMobileBytes
        UsageFilter.ROAMING -> roamingBytes
        UsageFilter.WIFI -> wifiBytes
        UsageFilter.ALL -> totalAllBytes
    }
}

data class UsageSnapshot(
    val mobileDomesticBytes: Long = 0L,
    val roamingBytes: Long = 0L,
    val wifiBytes: Long = 0L,
    val previousCycleMobileBytes: Long = 0L,
    val apps: List<AppUsageEntry> = emptyList(),
    val isDemoData: Boolean = false,
    val hasUsagePermission: Boolean = false,
    val lastUpdatedMillis: Long = 0L
) {
    val totalMobileBytes: Long get() = mobileDomesticBytes + roamingBytes
}
