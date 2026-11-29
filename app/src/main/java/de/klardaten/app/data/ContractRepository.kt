package de.klardaten.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.klardaten.app.model.AppSettings
import de.klardaten.app.model.ContractConfig
import de.klardaten.app.model.DataPass
import de.klardaten.app.model.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "klardaten_prefs")

class ContractRepository(private val context: Context) {

    private object Keys {
        val PROVIDER = stringPreferencesKey("contract_provider")
        val TARIFF_NAME = stringPreferencesKey("contract_tariff_name")
        val MONTHLY_BASE_GB = doublePreferencesKey("contract_monthly_base_gb")
        val IS_UNLIMITED = booleanPreferencesKey("contract_is_unlimited")
        val ROLLOVER_ENABLED = booleanPreferencesKey("contract_rollover_enabled")
        val ROLLOVER_MULTIPLIER = doublePreferencesKey("contract_rollover_multiplier")
        val AUTO_ROLLOVER = booleanPreferencesKey("contract_auto_rollover")
        val MANUAL_ROLLOVER_GB = doublePreferencesKey("contract_manual_rollover_gb")
        val BONUS_GB = doublePreferencesKey("contract_bonus_gb")
        val BONUS_LABEL = stringPreferencesKey("contract_bonus_label")
        val DATA_PASSES = stringPreferencesKey("contract_data_passes")
        val BILLING_DAY = intPreferencesKey("contract_billing_day")
        val TRACKING_START_DATE = stringPreferencesKey("contract_tracking_start_date")
        val CALIBRATION_OFFSET_BYTES = longPreferencesKey("contract_calibration_offset_bytes")
        val CALIBRATION_CYCLE_START = stringPreferencesKey("contract_calibration_cycle_start")
        val ROAMING_INCLUDED = booleanPreferencesKey("contract_roaming_included")
        val ROAMING_LIMIT_GB = doublePreferencesKey("contract_roaming_limit_gb")
        val HAS_ROAMING_LIMIT = booleanPreferencesKey("contract_has_roaming_limit")
        val WARN_PERCENT_1 = intPreferencesKey("contract_warn_percent_1")
        val WARN_PERCENT_2 = intPreferencesKey("contract_warn_percent_2")
        val WARN_ON_ROAMING = booleanPreferencesKey("contract_warn_on_roaming")
        val CONTRACT_CONFIGURED = booleanPreferencesKey("contract_configured")

        val HIGH_CONTRAST = booleanPreferencesKey("settings_high_contrast")
        val LARGE_TEXT = booleanPreferencesKey("settings_large_text")
        val DEMO_MODE = booleanPreferencesKey("settings_demo_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("settings_notifications_enabled")

        val LAST_ALERT_KEY = stringPreferencesKey("notifications_last_alert_key")
        val LAST_ROAMING_ALERT_CYCLE = stringPreferencesKey("notifications_last_roaming_cycle")
    }

    val contractFlow: Flow<ContractConfig> = context.dataStore.data.map { prefs ->
        val provider = prefs[Keys.PROVIDER]?.let { name ->
            runCatching { Provider.valueOf(name) }.getOrNull()
        } ?: Provider.VODAFONE

        val hasRoamingLimit = prefs[Keys.HAS_ROAMING_LIMIT] ?: false
        val roamingLimit = if (hasRoamingLimit) prefs[Keys.ROAMING_LIMIT_GB] else null

        val warn1 = (prefs[Keys.WARN_PERCENT_1] ?: 80).coerceIn(10, 99)
        val warn2 = (prefs[Keys.WARN_PERCENT_2] ?: 95).coerceIn(warn1, 100)

        val isConfigured = prefs[Keys.CONTRACT_CONFIGURED]
            ?: (prefs[Keys.MONTHLY_BASE_GB] != null ||
                prefs[Keys.TARIFF_NAME] != null ||
                prefs[Keys.PROVIDER] != null)

        ContractConfig(
            provider = provider,
            tariffName = prefs[Keys.TARIFF_NAME] ?: "GigaMobil S",
            monthlyBaseGb = (prefs[Keys.MONTHLY_BASE_GB] ?: 25.0).coerceAtLeast(0.0),
            isUnlimited = prefs[Keys.IS_UNLIMITED] ?: false,
            rolloverEnabled = prefs[Keys.ROLLOVER_ENABLED] ?: true,
            rolloverMaxMultiplier = (prefs[Keys.ROLLOVER_MULTIPLIER] ?: 1.0).coerceAtLeast(0.0),
            autoCalculateRollover = prefs[Keys.AUTO_ROLLOVER] ?: true,
            manualRolloverGb = (prefs[Keys.MANUAL_ROLLOVER_GB] ?: 0.0).coerceAtLeast(0.0),
            bonusGb = (prefs[Keys.BONUS_GB] ?: 0.0).coerceAtLeast(0.0),
            bonusLabel = prefs[Keys.BONUS_LABEL] ?: provider.defaultBonusLabel,
            dataPasses = decodePasses(prefs[Keys.DATA_PASSES]),
            billingDayOfMonth = (prefs[Keys.BILLING_DAY] ?: 1).coerceIn(1, 28),
            trackingStartDateIso = prefs[Keys.TRACKING_START_DATE] ?: "",
            calibrationOffsetBytes = prefs[Keys.CALIBRATION_OFFSET_BYTES] ?: 0L,
            calibrationCycleStartIso = prefs[Keys.CALIBRATION_CYCLE_START] ?: "",
            roamingIncluded = prefs[Keys.ROAMING_INCLUDED] ?: true,
            roamingLimitGb = roamingLimit?.coerceAtLeast(0.0),
            warnAtPercent1 = warn1,
            warnAtPercent2 = warn2,
            warnOnRoaming = prefs[Keys.WARN_ON_ROAMING] ?: true,
            isContractConfigured = isConfigured
        )
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            highContrastMode = prefs[Keys.HIGH_CONTRAST] ?: false,
            largeTextMode = prefs[Keys.LARGE_TEXT] ?: false,
            demoMode = prefs[Keys.DEMO_MODE] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
        )
    }

    suspend fun ensureTrackingStartDate(todayIso: String) {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.TRACKING_START_DATE].isNullOrBlank()) {
                prefs[Keys.TRACKING_START_DATE] = todayIso
            }
        }
    }

    suspend fun saveContract(config: ContractConfig) {
        val safeWarn1 = config.warnAtPercent1.coerceIn(10, 99)
        val safeWarn2 = config.warnAtPercent2.coerceIn(safeWarn1, 100)
        context.dataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = config.provider.name
            prefs[Keys.TARIFF_NAME] = config.tariffName
            prefs[Keys.MONTHLY_BASE_GB] = config.monthlyBaseGb.coerceAtLeast(0.0)
            prefs[Keys.IS_UNLIMITED] = config.isUnlimited
            prefs[Keys.ROLLOVER_ENABLED] = config.rolloverEnabled
            prefs[Keys.ROLLOVER_MULTIPLIER] = config.rolloverMaxMultiplier.coerceAtLeast(0.0)
            prefs[Keys.AUTO_ROLLOVER] = config.autoCalculateRollover
            prefs[Keys.MANUAL_ROLLOVER_GB] = config.manualRolloverGb.coerceAtLeast(0.0)
            prefs[Keys.BONUS_GB] = config.bonusGb.coerceAtLeast(0.0)
            prefs[Keys.BONUS_LABEL] = config.bonusLabel
            prefs[Keys.DATA_PASSES] = encodePasses(config.dataPasses)
            prefs[Keys.BILLING_DAY] = config.billingDayOfMonth.coerceIn(1, 28)
            if (config.trackingStartDateIso.isNotBlank()) {
                prefs[Keys.TRACKING_START_DATE] = config.trackingStartDateIso
            }
            prefs[Keys.CALIBRATION_OFFSET_BYTES] = config.calibrationOffsetBytes
            prefs[Keys.CALIBRATION_CYCLE_START] = config.calibrationCycleStartIso
            prefs[Keys.ROAMING_INCLUDED] = config.roamingIncluded
            if (config.roamingLimitGb != null) {
                prefs[Keys.HAS_ROAMING_LIMIT] = true
                prefs[Keys.ROAMING_LIMIT_GB] = config.roamingLimitGb.coerceAtLeast(0.0)
            } else {
                prefs[Keys.HAS_ROAMING_LIMIT] = false
                prefs.remove(Keys.ROAMING_LIMIT_GB)
            }
            prefs[Keys.WARN_PERCENT_1] = safeWarn1
            prefs[Keys.WARN_PERCENT_2] = safeWarn2
            prefs[Keys.WARN_ON_ROAMING] = config.warnOnRoaming
            prefs[Keys.CONTRACT_CONFIGURED] = true
        }
    }

    suspend fun saveSettings(settings: AppSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIGH_CONTRAST] = settings.highContrastMode
            prefs[Keys.LARGE_TEXT] = settings.largeTextMode
            prefs[Keys.DEMO_MODE] = settings.demoMode
            prefs[Keys.NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
        }
    }

    suspend fun getLastAlertKey(): String? = context.dataStore.data.first()[Keys.LAST_ALERT_KEY]

    suspend fun setLastAlertKey(key: String) {
        context.dataStore.edit { it[Keys.LAST_ALERT_KEY] = key }
    }

    suspend fun getLastRoamingAlertCycle(): String? =
        context.dataStore.data.first()[Keys.LAST_ROAMING_ALERT_CYCLE]

    suspend fun setLastRoamingAlertCycle(cycleKey: String) {
        context.dataStore.edit { it[Keys.LAST_ROAMING_ALERT_CYCLE] = cycleKey }
    }

    companion object {
        fun encodePasses(passes: List<DataPass>): String {
            return passes.joinToString(separator = "\n") { pass ->
                val safeName = pass.name
                    .replace("|", " ")
                    .replace("\r", " ")
                    .replace("\n", " ")
                    .trim()
                "${pass.id}|$safeName|${pass.amountGb}|${pass.includesRoaming}"
            }
        }

        fun decodePasses(raw: String?): List<DataPass> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.lines().mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 4) return@mapNotNull null
                val amount = parts[2].toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
                    ?: return@mapNotNull null
                DataPass(
                    id = parts[0],
                    name = parts[1],
                    amountGb = amount,
                    includesRoaming = parts[3].toBooleanStrictOrNull() ?: true
                )
            }
        }
    }
}
