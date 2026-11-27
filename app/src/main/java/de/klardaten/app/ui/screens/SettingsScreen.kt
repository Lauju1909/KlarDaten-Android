package de.klardaten.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.klardaten.app.model.AppSettings
import de.klardaten.app.model.ContractConfig
import de.klardaten.app.ui.KlarDatenUiState
import de.klardaten.app.ui.components.AccessibleCard
import de.klardaten.app.ui.components.AccessibleSectionHeader
import de.klardaten.app.ui.components.AccessibleStepperRow
import de.klardaten.app.ui.components.AccessibleToggleRow
import de.klardaten.app.ui.components.LargeActionButton

@Composable
fun SettingsScreen(
    state: KlarDatenUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateContract: ((ContractConfig) -> ContractConfig) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val settings = state.settings
    val contract = state.contract
    val highContrast = settings.highContrastMode

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Barrierefreiheit
        item {
            AccessibleSectionHeader(title = "Barrierefreiheit")
            AccessibleCard(highContrastBorder = highContrast) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccessibleToggleRow(
                        title = "Hoher Kontrast",
                        description = "Schwarzer Hintergrund, weiße Schrift und deutliche Rahmen für beste Lesbarkeit",
                        checked = settings.highContrastMode,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(highContrastMode = enabled) }
                        }
                    )
                    HorizontalDivider()
                    AccessibleToggleRow(
                        title = "Extra große Schrift",
                        description = "Vergrößert alle Texte zusätzlich zur Android-Schriftgröße",
                        checked = settings.largeTextMode,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(largeTextMode = enabled) }
                        }
                    )
                    HorizontalDivider()
                    Text(
                        text = "TalkBack / Screenreader ist automatisch unterstützt: Alle Karten, Balken und App-Einträge werden als klare deutsche Sätze vorgelesen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Warnungen
        item {
            AccessibleSectionHeader(title = "Automatische Warnungen")
            AccessibleCard(highContrastBorder = highContrast) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccessibleToggleRow(
                        title = "Benachrichtigungen aktivieren",
                        description = "Warnt dich automatisch im Hintergrund bei hohem Verbrauch oder Roaming",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(notificationsEnabled = enabled) }
                            if (enabled) {
                                onRequestNotificationPermission()
                            }
                        }
                    )
                    HorizontalDivider()
                    AccessibleStepperRow(
                        title = "Erste Warnung",
                        valueLabel = "bei ${contract.warnAtPercent1} % Verbrauch",
                        onDecrement = {
                            val next = (contract.warnAtPercent1 - 5).coerceAtLeast(50)
                            onUpdateContract { it.copy(warnAtPercent1 = next) }
                        },
                        onIncrement = {
                            val maxVal = (contract.warnAtPercent2 - 5).coerceAtLeast(50)
                            val next = (contract.warnAtPercent1 + 5).coerceAtMost(maxVal)
                            onUpdateContract { it.copy(warnAtPercent1 = next) }
                        },
                        decrementLabel = "Erste Warnung um 5 Prozent verringern",
                        incrementLabel = "Erste Warnung um 5 Prozent erhöhen"
                    )
                    HorizontalDivider()
                    AccessibleStepperRow(
                        title = "Zweite Warnung (dringend)",
                        valueLabel = "bei ${contract.warnAtPercent2} % Verbrauch",
                        onDecrement = {
                            val minVal = (contract.warnAtPercent1 + 5).coerceAtMost(100)
                            val next = (contract.warnAtPercent2 - 5).coerceAtLeast(minVal)
                            onUpdateContract { it.copy(warnAtPercent2 = next) }
                        },
                        onIncrement = {
                            val next = (contract.warnAtPercent2 + 5).coerceAtMost(100)
                            onUpdateContract { it.copy(warnAtPercent2 = next) }
                        },
                        decrementLabel = "Zweite Warnung um 5 Prozent verringern",
                        incrementLabel = "Zweite Warnung um 5 Prozent erhöhen"
                    )
                    HorizontalDivider()
                    AccessibleToggleRow(
                        title = "Sofort bei Roaming warnen",
                        description = "Zeigt eine deutliche Warnung, sobald Daten im Ausland verbraucht werden",
                        checked = contract.warnOnRoaming,
                        onCheckedChange = { enabled ->
                            onUpdateContract { it.copy(warnOnRoaming = enabled) }
                        }
                    )
                    LargeActionButton(
                        text = "Benachrichtigungs-Erlaubnis prüfen",
                        icon = Icons.Default.Notifications,
                        outlined = true,
                        onClick = onRequestNotificationPermission
                    )
                }
            }
        }

        // Berechtigungen & Datenquelle
        item {
            AccessibleSectionHeader(title = "Datenquelle & Berechtigung")
            AccessibleCard(highContrastBorder = highContrast) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (state.snapshot.hasUsagePermission) {
                            "Nutzungszugriff: Erlaubt"
                        } else {
                            "Nutzungszugriff: Noch nicht erlaubt"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.snapshot.hasUsagePermission) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    LargeActionButton(
                        text = "Android-Nutzungszugriff öffnen",
                        icon = Icons.Default.LockOpen,
                        outlined = true,
                        onClick = onOpenUsageAccessSettings
                    )
                    HorizontalDivider()
                    AccessibleToggleRow(
                        title = "Demo-Modus (Beispieldaten)",
                        description = "Zeigt realistische Beispieldaten zum Ausprobieren ohne echte SIM-Karte",
                        checked = settings.demoMode,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(demoMode = enabled) }
                        }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
