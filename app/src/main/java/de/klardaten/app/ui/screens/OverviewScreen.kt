package de.klardaten.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.klardaten.app.domain.BYTES_PER_GB
import de.klardaten.app.domain.DataFormatters
import de.klardaten.app.domain.WarningLevel
import de.klardaten.app.ui.KlarDatenUiState
import de.klardaten.app.ui.components.AccessibleCard
import de.klardaten.app.ui.components.AccessibleProgressBar
import de.klardaten.app.ui.components.AccessibleSectionHeader
import de.klardaten.app.ui.components.AlertBanner
import de.klardaten.app.ui.components.LargeActionButton

@Composable
fun OverviewScreen(
    state: KlarDatenUiState,
    onRefresh: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onEnableDemoMode: () -> Unit,
    onCalibrateRemainingGb: (Double) -> Unit,
    onResetCalibration: () -> Unit,
    onOpenContractTab: () -> Unit,
    onOpenAppsTab: () -> Unit
) {
    val summary = state.summary
    val contract = state.contract
    val highContrast = state.settings.highContrastMode
    val periodText = DataFormatters.formatPeriodRange(state.period.startDate, state.period.endDateExclusive)
    var showCalibrateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Berechtigungs-Hinweis, falls noch kein Nutzungszugriff erteilt wurde
        if (!state.snapshot.hasUsagePermission && !state.snapshot.isDemoData) {
            item {
                AccessibleCard(
                    highContrastBorder = true,
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Nutzungszugriff benötigt",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Damit KlarDaten deinen echten Datenverbrauch pro App, Roaming und WLAN messen kann, erlaube bitte einmalig den Nutzungszugriff in den Android-Einstellungen.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        LargeActionButton(
                            text = "Berechtigung in Einstellungen öffnen",
                            icon = Icons.Default.LockOpen,
                            onClick = onOpenUsageAccessSettings
                        )
                        LargeActionButton(
                            text = "Erstmal mit Beispieldaten testen",
                            icon = Icons.Default.Info,
                            outlined = true,
                            onClick = onEnableDemoMode
                        )
                    }
                }
            }
        }

        // Demo-Modus Hinweis
        if (state.snapshot.isDemoData) {
            item {
                AlertBanner(
                    icon = Icons.Default.Info,
                    title = "Demo-Modus aktiv",
                    message = "Du siehst gerade Beispieldaten. In den Einstellungen kannst du jederzeit auf deine echten Gerätedaten umschalten.",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    borderColor = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Verbrauchswarnung
        if (summary.warningLevel != WarningLevel.OK) {
            item {
                val (icon, title, msg) = when (summary.warningLevel) {
                    WarningLevel.EXCEEDED -> Triple(
                        Icons.Default.Error,
                        "Datenvolumen aufgebraucht",
                        "Du hast ${DataFormatters.formatBytesShort(summary.totalUsedMobileBytes)} von ${DataFormatters.formatBytesShort(summary.totalAvailableBytes)} verbraucht."
                    )
                    WarningLevel.CRITICAL -> Triple(
                        Icons.Default.Error,
                        "Achtung: ${summary.usagePercent} % verbraucht",
                        "Nur noch ${DataFormatters.formatBytesShort(summary.remainingBytes)} für ${state.period.daysRemaining} Tage übrig."
                    )
                    WarningLevel.WARNING -> Triple(
                        Icons.Default.Warning,
                        "Hinweis: ${summary.usagePercent} % verbraucht",
                        "Noch ${DataFormatters.formatBytesShort(summary.remainingBytes)} verfügbar."
                    )
                    WarningLevel.OK -> Triple(Icons.Default.CheckCircle, "", "")
                }
                AlertBanner(
                    icon = icon,
                    title = title,
                    message = msg,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    borderColor = MaterialTheme.colorScheme.error
                )
            }
        }

        // Roaming-Warnung
        if (summary.roamingAlertActive) {
            item {
                AlertBanner(
                    icon = Icons.Default.Public,
                    title = "Roaming aktiv (${DataFormatters.formatBytesShort(summary.usedRoamingBytes)})",
                    message = if (contract.roamingIncluded) {
                        "Es wurde mobiler Datenverbrauch im Ausland gemessen. EU-Roaming ist in deinem Tarif enthalten."
                    } else {
                        "Achtung: Es wurde Datenverbrauch im Ausland gemessen. Prüfe deine Roaming-Kosten."
                    },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    borderColor = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        // Hauptkarte: Mobile Daten
        item {
            AccessibleSectionHeader(title = "Mobile Daten")
        }

        item {
            val statusColor = when (summary.warningLevel) {
                WarningLevel.OK -> MaterialTheme.colorScheme.primary
                WarningLevel.WARNING -> MaterialTheme.colorScheme.tertiary
                WarningLevel.CRITICAL, WarningLevel.EXCEEDED -> MaterialTheme.colorScheme.error
            }
            val spokenMain = if (summary.isUnlimited) {
                "Mobile Daten im Tarif ${contract.provider.displayName} ${contract.tariffName}. " +
                    "Unbegrenztes Datenvolumen. Bisher ${DataFormatters.formatBytesSpoken(summary.totalUsedMobileBytes)} verbraucht. " +
                    "Abrechnungszeitraum $periodText, noch ${state.period.daysRemaining} Tage übrig."
            } else {
                "Mobile Daten im Tarif ${contract.provider.displayName} ${contract.tariffName}. " +
                    "${DataFormatters.formatBytesSpoken(summary.totalUsedMobileBytes)} von " +
                    "${DataFormatters.formatBytesSpoken(summary.totalAvailableBytes)} verbraucht, " +
                    "das sind ${summary.usagePercent} Prozent. " +
                    "Noch ${DataFormatters.formatBytesSpoken(summary.remainingBytes)} übrig. " +
                    "Das entspricht etwa ${DataFormatters.formatBytesSpoken(summary.dailyBudgetBytes)} pro Tag für die nächsten ${state.period.daysRemaining} Tage."
            }

            AccessibleCard(highContrastBorder = highContrast) {
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = spokenMain
                    },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SignalCellularAlt,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${contract.provider.displayName} · ${contract.tariffName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (summary.isUnlimited) {
                        Text(
                            text = "${DataFormatters.formatBytesShort(summary.totalUsedMobileBytes)} verbraucht",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Unbegrenztes Datenvolumen im Inland",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "${DataFormatters.formatBytesShort(summary.totalUsedMobileBytes)} von ${DataFormatters.formatBytesShort(summary.totalAvailableBytes)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AccessibleProgressBar(
                            progress = summary.usagePercent / 100f,
                            fillColor = statusColor,
                            spokenDescription = "${summary.usagePercent} Prozent verbraucht"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${summary.usagePercent} % verbraucht",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                            Text(
                                text = "Noch ${DataFormatters.formatBytesShort(summary.remainingBytes)} frei",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Tagesbudget: ca. ${DataFormatters.formatBytesShort(summary.dailyBudgetBytes)} pro Tag",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    Text(
                        text = "Zeitraum: $periodText · noch ${state.period.daysRemaining} Tage",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.isCalibratedForCurrentCycle) {
                        Text(
                            text = "Mit Anbieter-App abgeglichen (gilt für diesen Monat)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Aufschlüsselung des verfügbaren Datenvolumens (Grundvolumen + Übernahme + Bonus + Pässe)
        if (!summary.isUnlimited) {
            item {
                AccessibleSectionHeader(title = "Zusammensetzung deines Volumens")
            }

            item {
                AccessibleCard(highContrastBorder = highContrast) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        VolumeBreakdownRow(
                            label = "Tarif-Grundvolumen",
                            bytes = summary.baseBytes
                        )
                        if (contract.rolloverEnabled) {
                            VolumeBreakdownRow(
                                label = "${contract.provider.rolloverFeatureName} (Vormonat)",
                                bytes = summary.rolloverBytes,
                                prefix = "+ "
                            )
                            if (summary.rolloverPendingFirstMonth) {
                                Text(
                                    text = "Startet im ersten Monat bei 0 GB – ab dem nächsten Abrechnungsmonat wird dein Restvolumen automatisch übernommen.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (summary.bonusBytes > 0L) {
                            VolumeBreakdownRow(
                                label = contract.bonusLabel.ifBlank { "Bonus-Datenvolumen" },
                                bytes = summary.bonusBytes,
                                prefix = "+ "
                            )
                        }
                        if (summary.passesBytes > 0L) {
                            VolumeBreakdownRow(
                                label = "Datenpässe (${contract.dataPasses.size})",
                                bytes = summary.passesBytes,
                                prefix = "+ "
                            )
                        }
                        HorizontalDivider()
                        VolumeBreakdownRow(
                            label = "Gesamt verfügbar",
                            bytes = summary.totalAvailableBytes,
                            emphasized = true
                        )
                    }
                }
            }
        }

        // Roaming & WLAN getrennt
        item {
            AccessibleSectionHeader(title = "Roaming und WLAN")
        }

        item {
            val roamingSpoken = buildString {
                append("Roaming im Ausland: ${DataFormatters.formatBytesSpoken(summary.usedRoamingBytes)} verbraucht. ")
                if (summary.roamingLimitBytes != null) {
                    append("Roaming-Limit: ${DataFormatters.formatBytesSpoken(summary.roamingLimitBytes)}, das sind ${summary.roamingPercent} Prozent. ")
                } else if (contract.roamingIncluded) {
                    append("EU-Roaming ist in deinem Tarif enthalten.")
                } else {
                    append("Roaming ist nicht im Tarif enthalten.")
                }
            }
            AccessibleCard(highContrastBorder = highContrast) {
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = roamingSpoken
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Roaming (Ausland)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = DataFormatters.formatBytesShort(summary.usedRoamingBytes),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    if (summary.roamingLimitBytes != null) {
                        AccessibleProgressBar(
                            progress = summary.roamingPercent / 100f,
                            fillColor = MaterialTheme.colorScheme.tertiary,
                            spokenDescription = "${summary.roamingPercent} Prozent vom Roaming-Limit"
                        )
                        Text(
                            text = "Limit: ${DataFormatters.formatBytesShort(summary.roamingLimitBytes)} (${summary.roamingPercent} %)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = if (contract.roamingIncluded) {
                                "EU-Roaming nutzt dein normales Datenvolumen"
                            } else {
                                "Kein Inklusiv-Roaming eingestellt"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            val wifiSpoken = "WLAN-Verbrauch in diesem Zeitraum: ${DataFormatters.formatBytesSpoken(summary.usedWifiBytes)}. WLAN wird nicht von deinem mobilen Datenvolumen abgezogen."
            AccessibleCard(highContrastBorder = highContrast) {
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = wifiSpoken
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "WLAN",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = DataFormatters.formatBytesShort(summary.usedWifiBytes),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Zählt nicht zu deinem mobilen Datenvolumen",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Schnellzugriffe
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LargeActionButton(
                    text = if (state.isRefreshing) "Wird aktualisiert…" else "Daten jetzt aktualisieren",
                    icon = Icons.Default.Refresh,
                    onClick = onRefresh
                )
                if (!summary.isUnlimited) {
                    LargeActionButton(
                        text = "Mit Anbieter abgleichen (z. B. MeinVodafone)",
                        icon = Icons.Default.Tune,
                        outlined = true,
                        onClick = { showCalibrateDialog = true }
                    )
                }
                LargeActionButton(
                    text = "Verbrauch pro App ansehen",
                    icon = Icons.Default.Apps,
                    outlined = true,
                    onClick = onOpenAppsTab
                )
                LargeActionButton(
                    text = "Vertrag, Bonus & Übernahme anpassen",
                    icon = Icons.Default.Settings,
                    outlined = true,
                    onClick = onOpenContractTab
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showCalibrateDialog) {
        CalibrateProviderDialog(
            currentRemainingGb = summary.remainingBytes.toDouble() / BYTES_PER_GB.toDouble(),
            totalAvailableGb = summary.totalAvailableBytes.toDouble() / BYTES_PER_GB.toDouble(),
            isCalibrated = summary.isCalibratedForCurrentCycle,
            onDismiss = { showCalibrateDialog = false },
            onConfirm = { remainingGb ->
                onCalibrateRemainingGb(remainingGb)
                showCalibrateDialog = false
            },
            onReset = {
                onResetCalibration()
                showCalibrateDialog = false
            }
        )
    }
}

@Composable
private fun CalibrateProviderDialog(
    currentRemainingGb: Double,
    totalAvailableGb: Double,
    isCalibrated: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
    onReset: () -> Unit
) {
    var remainingInput by remember {
        mutableStateOf(DataFormatters.formatGbInput(currentRemainingGb))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mit Anbieter abgleichen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Gib ein, wie viel GB laut deiner Anbieter-App (z. B. MeinVodafone) noch übrig sind. KlarDaten übernimmt diesen Stand für diesen Monat und zählt ab da genau weiter.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = remainingInput,
                    onValueChange = { remainingInput = it },
                    label = { Text("Noch übriges Volumen (in GB)") },
                    placeholder = { Text("z. B. 11,7") },
                    supportingText = {
                        Text("Maximal ${DataFormatters.formatGbNumber(totalAvailableGb)}")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isCalibrated) {
                    TextButton(onClick = onReset) {
                        Text("Abgleich für diesen Monat zurücksetzen")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = DataFormatters.parseGermanDouble(remainingInput)
                    if (value != null) {
                        onConfirm(value)
                    }
                }
            ) {
                Text("Übernehmen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
private fun VolumeBreakdownRow(
    label: String,
    bytes: Long,
    prefix: String = "",
    emphasized: Boolean = false
) {
    val valueText = "$prefix${DataFormatters.formatBytesShort(bytes)}"
    val spoken = "$label: ${DataFormatters.formatBytesSpoken(bytes)}"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
