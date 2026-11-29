package de.klardaten.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.klardaten.app.domain.DataFormatters
import de.klardaten.app.model.AppUsageEntry
import de.klardaten.app.model.UsageFilter
import de.klardaten.app.ui.KlarDatenUiState
import de.klardaten.app.ui.components.AccessibleCard
import de.klardaten.app.ui.components.AccessibleProgressBar
import de.klardaten.app.ui.components.AccessibleSectionHeader
import de.klardaten.app.ui.components.LargeActionButton
import kotlin.math.roundToInt

@Composable
fun AppUsageScreen(
    state: KlarDatenUiState,
    onSelectFilter: (UsageFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onEnableDemoMode: () -> Unit
) {
    val filter = state.selectedFilter
    val highContrast = state.settings.highContrastMode

    val filteredApps = state.snapshot.apps
        .filter { entry ->
            entry.bytesFor(filter) > 0L && (
                state.appSearchQuery.isBlank() ||
                    entry.appName.contains(state.appSearchQuery, ignoreCase = true)
                )
        }
        .sortedByDescending { it.bytesFor(filter) }

    val totalForFilter = filteredApps.sumOf { it.bytesFor(filter) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.snapshot.hasUsagePermission && !state.snapshot.isDemoData) {
            item {
                AccessibleCard(
                    highContrastBorder = true,
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "App-Liste braucht Nutzungszugriff",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Erlaube den Nutzungszugriff, damit Android den Verbrauch jeder einzelnen App anzeigen darf.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        LargeActionButton(
                            text = "Berechtigung öffnen",
                            icon = Icons.Default.LockOpen,
                            onClick = onOpenUsageAccessSettings
                        )
                        LargeActionButton(
                            text = "Mit Beispieldaten testen",
                            icon = Icons.Default.Info,
                            outlined = true,
                            onClick = onEnableDemoMode
                        )
                    }
                }
            }
        }

        // Filter-Auswahl (Mobil / Roaming / WLAN / Gesamt) – große 2x2 Buttons für perfekte Barrierefreiheit
        item {
            AccessibleSectionHeader(title = "Datenart wählen")
            Spacer(modifier = Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChoiceButton(
                        filter = UsageFilter.MOBILE,
                        isSelected = filter == UsageFilter.MOBILE,
                        onClick = { onSelectFilter(UsageFilter.MOBILE) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChoiceButton(
                        filter = UsageFilter.ROAMING,
                        isSelected = filter == UsageFilter.ROAMING,
                        onClick = { onSelectFilter(UsageFilter.ROAMING) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChoiceButton(
                        filter = UsageFilter.WIFI,
                        isSelected = filter == UsageFilter.WIFI,
                        onClick = { onSelectFilter(UsageFilter.WIFI) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChoiceButton(
                        filter = UsageFilter.ALL,
                        isSelected = filter == UsageFilter.ALL,
                        onClick = { onSelectFilter(UsageFilter.ALL) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Suche
        item {
            OutlinedTextField(
                value = state.appSearchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("App suchen") },
                placeholder = { Text("z. B. YouTube oder WhatsApp") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (state.appSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Suche löschen"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }

        // Zusammenfassung der aktuellen Auswahl (Live-Region für TalkBack)
        item {
            val summaryText = "${filteredApps.size} Apps · Gesamt (${filter.label}): ${DataFormatters.formatBytesShort(totalForFilter)}"
            val spokenSummary = "${filter.spokenLabel} ausgewählt. ${filteredApps.size} Apps gefunden. " +
                "Gesamtverbrauch: ${DataFormatters.formatBytesSpoken(totalForFilter)}."
            Text(
                text = summaryText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = spokenSummary
                    }
            )
        }

        if (filteredApps.isEmpty()) {
            item {
                AccessibleCard(highContrastBorder = highContrast) {
                    Text(
                        text = if (state.appSearchQuery.isNotBlank()) {
                            "Keine App mit „${state.appSearchQuery}“ gefunden."
                        } else {
                            "Für ${filter.spokenLabel} wurde in diesem Zeitraum noch kein Verbrauch gemessen."
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            items(filteredApps, key = { "${it.uid}_${it.packageName}" }) { app ->
                AppUsageRowCard(
                    app = app,
                    filter = filter,
                    totalForFilter = totalForFilter,
                    highContrast = highContrast
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun FilterChoiceButton(
    filter: UsageFilter,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clearAndSetSemantics {
                role = Role.Button
                selected = isSelected
                contentDescription = filter.spokenLabel
            },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Text(
            text = filter.label,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun AppUsageRowCard(
    app: AppUsageEntry,
    filter: UsageFilter,
    totalForFilter: Long,
    highContrast: Boolean
) {
    val bytes = app.bytesFor(filter)
    val sharePercent = if (totalForFilter > 0L) {
        ((bytes.toDouble() / totalForFilter.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val initial = app.appName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

    val spokenText = buildString {
        append("${app.appName}: ${DataFormatters.formatBytesSpoken(bytes)} (${filter.spokenLabel}), ")
        append("das sind $sharePercent Prozent. ")
        if (filter == UsageFilter.ALL) {
            append("Davon Mobil ${DataFormatters.formatBytesSpoken(app.totalMobileBytes)}, ")
            append("Roaming ${DataFormatters.formatBytesSpoken(app.roamingBytes)}, ")
            append("WLAN ${DataFormatters.formatBytesSpoken(app.wifiBytes)}.")
        }
    }

    AccessibleCard(highContrastBorder = highContrast) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {
                    contentDescription = spokenText
                },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$sharePercent % Anteil",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = DataFormatters.formatBytesShort(bytes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AccessibleProgressBar(
                progress = sharePercent / 100f,
                fillColor = when (filter) {
                    UsageFilter.MOBILE -> MaterialTheme.colorScheme.primary
                    UsageFilter.ROAMING -> MaterialTheme.colorScheme.tertiary
                    UsageFilter.WIFI -> MaterialTheme.colorScheme.secondary
                    UsageFilter.ALL -> MaterialTheme.colorScheme.primary
                },
                spokenDescription = "$sharePercent Prozent"
            )

            if (app.roamingBytes > 0L && filter == UsageFilter.MOBILE) {
                Text(
                    text = "Davon Roaming: ${DataFormatters.formatBytesShort(app.roamingBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
