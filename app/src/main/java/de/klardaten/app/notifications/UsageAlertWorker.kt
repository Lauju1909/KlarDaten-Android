package de.klardaten.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.klardaten.app.data.ContractRepository
import de.klardaten.app.data.DataUsageReader
import de.klardaten.app.domain.BillingCycleCalculator
import de.klardaten.app.domain.DataFormatters
import de.klardaten.app.domain.WarningLevel
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class UsageAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val repository = ContractRepository(applicationContext)
            val settings = repository.settingsFlow.first()
            if (!settings.notificationsEnabled) return Result.success()

            val contract = repository.contractFlow.first()
            val currentPeriod = BillingCycleCalculator.currentPeriod(contract.billingDayOfMonth)
            val previousPeriod = BillingCycleCalculator.previousPeriod(contract.billingDayOfMonth)
            val reader = DataUsageReader(applicationContext)
            val snapshot = reader.readUsage(currentPeriod, previousPeriod, settings.demoMode)

            if (!snapshot.hasUsagePermission && !snapshot.isDemoData) {
                return Result.success()
            }

            val summary = BillingCycleCalculator.summarize(contract, snapshot, currentPeriod)
            val cycleId = currentPeriod.startDate.toString()

            if (summary.warningLevel != WarningLevel.OK) {
                val alertKey = "${cycleId}_${summary.warningLevel.name}"
                if (repository.getLastAlertKey() != alertKey) {
                    val title = when (summary.warningLevel) {
                        WarningLevel.EXCEEDED -> "Datenvolumen aufgebraucht"
                        WarningLevel.CRITICAL -> "Achtung: ${summary.usagePercent} % Datenvolumen verbraucht"
                        WarningLevel.WARNING -> "Hinweis: ${summary.usagePercent} % Datenvolumen verbraucht"
                        WarningLevel.OK -> ""
                    }
                    val remainingPart = if (summary.remainingBytes <= 0L) {
                        "Dein Datenvolumen ist aufgebraucht."
                    } else {
                        "Noch ${DataFormatters.formatBytesShort(summary.remainingBytes)} übrig."
                    }
                    val body = "Du hast ${DataFormatters.formatBytesShort(summary.totalUsedMobileBytes)} " +
                        "von ${DataFormatters.formatBytesShort(summary.totalAvailableBytes)} verbraucht. " +
                        remainingPart
                    val shown = NotificationHelper.showUsageAlert(applicationContext, title, body)
                    if (shown) {
                        repository.setLastAlertKey(alertKey)
                    }
                }
            }

            if (summary.roamingAlertActive && repository.getLastRoamingAlertCycle() != cycleId) {
                val shown = NotificationHelper.showRoamingAlert(
                    context = applicationContext,
                    title = "Roaming-Datenverbrauch erkannt",
                    body = "Es wurden ${DataFormatters.formatBytesShort(summary.usedRoamingBytes)} im Roaming gemessen."
                )
                if (shown) {
                    repository.setLastRoamingAlertCycle(cycleId)
                }
            }

            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "klardaten_usage_alert_worker"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UsageAlertWorker>(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
