package de.klardaten.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.klardaten.app.ui.KlarDatenViewModel
import de.klardaten.app.ui.screens.AppUsageScreen
import de.klardaten.app.ui.screens.ContractScreen
import de.klardaten.app.ui.screens.OverviewScreen
import de.klardaten.app.ui.screens.SettingsScreen
import de.klardaten.app.ui.theme.KlarDatenTheme

enum class AppDestination(
    val label: String,
    val title: String,
    val icon: ImageVector
) {
    OVERVIEW("Übersicht", "KlarDaten – Übersicht", Icons.Default.DataUsage),
    APPS("Apps", "Verbrauch pro App", Icons.Default.Apps),
    CONTRACT("Vertrag", "Mein Vertrag & Bonus", Icons.Default.Description),
    SETTINGS("Einstellungen", "Einstellungen", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    private val viewModel: KlarDatenViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (!granted) {
                    viewModel.setStatusMessage("Benachrichtigungen wurden nicht erlaubt.")
                }
            }

            KlarDatenTheme(
                highContrastMode = state.settings.highContrastMode,
                largeTextMode = state.settings.largeTextMode
            ) {
                KlarDatenAppShell(
                    viewModel = viewModel,
                    onOpenUsageAccessSettings = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Nach Rückkehr aus den Android-Berechtigungseinstellungen sofort neu laden
        viewModel.refreshUsage()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KlarDatenAppShell(
    viewModel: KlarDatenViewModel,
    onOpenUsageAccessSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.OVERVIEW) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.setStatusMessage(null)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentTab.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                AppDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentTab == destination,
                        onClick = { currentTab = destination },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppDestination.OVERVIEW -> OverviewScreen(
                    state = state,
                    onRefresh = { viewModel.refreshUsage() },
                    onOpenUsageAccessSettings = onOpenUsageAccessSettings,
                    onEnableDemoMode = {
                        viewModel.updateSettings { it.copy(demoMode = true) }
                        viewModel.setStatusMessage("Demo-Modus mit Beispieldaten eingeschaltet.")
                    },
                    onCalibrateRemainingGb = viewModel::calibrateRemainingGb,
                    onResetCalibration = viewModel::resetCalibration,
                    onOpenContractTab = { currentTab = AppDestination.CONTRACT },
                    onOpenAppsTab = { currentTab = AppDestination.APPS }
                )

                AppDestination.APPS -> AppUsageScreen(
                    state = state,
                    onSelectFilter = viewModel::selectFilter,
                    onSearchChange = viewModel::updateAppSearch,
                    onOpenUsageAccessSettings = onOpenUsageAccessSettings,
                    onEnableDemoMode = {
                        viewModel.updateSettings { it.copy(demoMode = true) }
                    }
                )

                AppDestination.CONTRACT -> ContractScreen(
                    state = state,
                    onApplyPreset = viewModel::applyTariffPreset,
                    onUpdateContract = viewModel::updateContract,
                    onAddDataPass = viewModel::addDataPass,
                    onRemoveDataPass = viewModel::removeDataPass
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    state = state,
                    onUpdateSettings = viewModel::updateSettings,
                    onUpdateContract = viewModel::updateContract,
                    onOpenUsageAccessSettings = onOpenUsageAccessSettings,
                    onRequestNotificationPermission = onRequestNotificationPermission
                )
            }
        }
    }
}
