package de.klardaten.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.klardaten.app.data.ContractRepository
import de.klardaten.app.data.DataUsageReader
import de.klardaten.app.domain.BillingCycleCalculator
import de.klardaten.app.domain.BillingPeriod
import de.klardaten.app.domain.VolumeSummary
import de.klardaten.app.model.AppSettings
import de.klardaten.app.model.ContractConfig
import de.klardaten.app.model.DataPass
import de.klardaten.app.model.TariffPreset
import de.klardaten.app.model.UsageFilter
import de.klardaten.app.model.UsageSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class KlarDatenUiState(
    val contract: ContractConfig = ContractConfig(),
    val settings: AppSettings = AppSettings(),
    val period: BillingPeriod = BillingCycleCalculator.currentPeriod(1),
    val snapshot: UsageSnapshot = UsageSnapshot(),
    val summary: VolumeSummary = BillingCycleCalculator.summarize(
        ContractConfig(),
        UsageSnapshot(),
        BillingCycleCalculator.currentPeriod(1)
    ),
    val selectedFilter: UsageFilter = UsageFilter.MOBILE,
    val appSearchQuery: String = "",
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null
)

class KlarDatenViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ContractRepository(application)
    private val usageReader = DataUsageReader(application)

    private val _uiState = MutableStateFlow(KlarDatenUiState())
    val uiState: StateFlow<KlarDatenUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var hasLoadedInitialConfig: Boolean = false
    private var lastRefreshedBillingDay: Int? = null
    private var lastRefreshedDemoMode: Boolean? = null

    init {
        viewModelScope.launch {
            repository.ensureTrackingStartDate(LocalDate.now().toString())
            combine(
                repository.contractFlow,
                repository.settingsFlow
            ) { contract, settings ->
                contract to settings
            }.collect { (contract, settings) ->
                val period = BillingCycleCalculator.currentPeriod(contract.billingDayOfMonth)
                _uiState.update { current ->
                    current.copy(
                        contract = contract,
                        settings = settings,
                        period = period,
                        summary = BillingCycleCalculator.summarize(contract, current.snapshot, period)
                    )
                }
                val needsUsageReload = !hasLoadedInitialConfig ||
                    lastRefreshedBillingDay != contract.billingDayOfMonth ||
                    lastRefreshedDemoMode != settings.demoMode
                hasLoadedInitialConfig = true
                if (needsUsageReload) {
                    scheduleRefresh(contract, settings)
                }
            }
        }
    }

    fun refreshUsage() {
        if (!hasLoadedInitialConfig) return
        val state = _uiState.value
        scheduleRefresh(state.contract, state.settings)
    }

    private fun scheduleRefresh(contract: ContractConfig, settings: AppSettings) {
        lastRefreshedBillingDay = contract.billingDayOfMonth
        lastRefreshedDemoMode = settings.demoMode
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val currentPeriod = BillingCycleCalculator.currentPeriod(contract.billingDayOfMonth)
            val previousPeriod = BillingCycleCalculator.previousPeriod(contract.billingDayOfMonth)
            val snapshot = usageReader.readUsage(
                currentPeriod = currentPeriod,
                previousPeriod = previousPeriod,
                demoMode = settings.demoMode
            )
            _uiState.update { current ->
                val latestPeriod = BillingCycleCalculator.currentPeriod(current.contract.billingDayOfMonth)
                val summary = BillingCycleCalculator.summarize(current.contract, snapshot, latestPeriod)
                current.copy(
                    period = latestPeriod,
                    snapshot = snapshot,
                    summary = summary,
                    isRefreshing = false
                )
            }
        }
    }

    fun updateContract(transform: (ContractConfig) -> ContractConfig) {
        var updatedContract: ContractConfig? = null
        _uiState.update { current ->
            val updated = transform(current.contract).copy(isContractConfigured = true)
            updatedContract = updated
            val period = BillingCycleCalculator.currentPeriod(updated.billingDayOfMonth)
            current.copy(
                contract = updated,
                period = period,
                summary = BillingCycleCalculator.summarize(updated, current.snapshot, period)
            )
        }
        val toSave = updatedContract ?: return
        viewModelScope.launch {
            repository.saveContract(toSave)
        }
    }

    fun applyTariffPreset(preset: TariffPreset) {
        updateContract { it.applyPreset(preset) }
        setStatusMessage("Tarif ${preset.provider.displayName} ${preset.name} übernommen.")
    }

    fun addDataPass(name: String, amountGb: Double, includesRoaming: Boolean) {
        val trimmed = name.trim().ifEmpty { "Zusatz-Datenpass" }
        val pass = DataPass(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            amountGb = amountGb,
            includesRoaming = includesRoaming
        )
        updateContract { it.copy(dataPasses = it.dataPasses + pass) }
        setStatusMessage("Datenpass $trimmed hinzugefügt.")
    }

    fun removeDataPass(passId: String) {
        updateContract { config ->
            config.copy(dataPasses = config.dataPasses.filterNot { it.id == passId })
        }
        setStatusMessage("Datenpass entfernt.")
    }

    fun calibrateRemainingGb(remainingGbFromProvider: Double) {
        val state = _uiState.value
        val totalAvailable = state.summary.totalAvailableBytes
        if (state.contract.isUnlimited || totalAvailable <= 0L) return

        val desiredRemaining = BillingCycleCalculator.gbToBytes(remainingGbFromProvider)
            .coerceIn(0L, totalAvailable)
        val desiredUsed = totalAvailable - desiredRemaining
        val rawUsed = state.snapshot.totalMobileBytes.coerceAtLeast(0L)
        val offsetBytes = desiredUsed - rawUsed
        val cycleKey = state.period.startDate.toString()

        updateContract {
            it.copy(
                calibrationOffsetBytes = offsetBytes,
                calibrationCycleStartIso = cycleKey
            )
        }
        setStatusMessage("Stand mit Anbieter abgeglichen.")
    }

    fun resetCalibration() {
        updateContract {
            it.copy(
                calibrationOffsetBytes = 0L,
                calibrationCycleStartIso = ""
            )
        }
        setStatusMessage("Anbieter-Abgleich zurückgesetzt.")
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        var updatedSettings: AppSettings? = null
        _uiState.update { current ->
            val updated = transform(current.settings)
            updatedSettings = updated
            current.copy(settings = updated)
        }
        val toSave = updatedSettings ?: return
        viewModelScope.launch {
            repository.saveSettings(toSave)
        }
    }

    fun selectFilter(filter: UsageFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun updateAppSearch(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun setStatusMessage(message: String?) {
        _uiState.update { it.copy(statusMessage = message) }
    }
}
