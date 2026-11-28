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
                refreshUsage(contract, settings)
            }
        }
    }

    fun refreshUsage() {
        val state = _uiState.value
        viewModelScope.launch {
            refreshUsage(state.contract, state.settings)
        }
    }

    private suspend fun refreshUsage(contract: ContractConfig, settings: AppSettings) {
        _uiState.update { it.copy(isRefreshing = true) }
        val currentPeriod = BillingCycleCalculator.currentPeriod(contract.billingDayOfMonth)
        val previousPeriod = BillingCycleCalculator.previousPeriod(contract.billingDayOfMonth)
        val snapshot = usageReader.readUsage(
            currentPeriod = currentPeriod,
            previousPeriod = previousPeriod,
            demoMode = settings.demoMode
        )
        val summary = BillingCycleCalculator.summarize(contract, snapshot, currentPeriod)
        _uiState.update {
            it.copy(
                period = currentPeriod,
                snapshot = snapshot,
                summary = summary,
                isRefreshing = false
            )
        }
    }

    fun updateContract(transform: (ContractConfig) -> ContractConfig) {
        val updated = transform(_uiState.value.contract)
        viewModelScope.launch {
            repository.saveContract(updated)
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
        val updated = transform(_uiState.value.settings)
        viewModelScope.launch {
            repository.saveSettings(updated)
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
