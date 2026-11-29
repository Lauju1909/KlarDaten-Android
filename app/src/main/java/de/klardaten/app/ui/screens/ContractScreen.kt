package de.klardaten.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.klardaten.app.domain.DataFormatters
import de.klardaten.app.model.ContractConfig
import de.klardaten.app.model.Provider
import de.klardaten.app.model.TariffCatalog
import de.klardaten.app.model.TariffPreset
import de.klardaten.app.ui.KlarDatenUiState
import de.klardaten.app.ui.components.AccessibleCard
import de.klardaten.app.ui.components.AccessibleSectionHeader
import de.klardaten.app.ui.components.AccessibleStepperRow
import de.klardaten.app.ui.components.AccessibleToggleRow
import de.klardaten.app.ui.components.LargeActionButton

@Composable
fun ContractScreen(
    state: KlarDatenUiState,
    onApplyPreset: (TariffPreset) -> Unit,
    onUpdateContract: ((ContractConfig) -> ContractConfig) -> Unit,
    onAddDataPass: (name: String, amountGb: Double, includesRoaming: Boolean) -> Unit,
    onRemoveDataPass: (String) -> Unit
) {
    val contract = state.contract
    val highContrast = state.settings.highContrastMode

    var baseGbInput by remember { mutableStateOf(DataFormatters.formatGbInput(contract.monthlyBaseGb)) }
    var bonusGbInput by remember { mutableStateOf(DataFormatters.formatGbInput(contract.bonusGb)) }
    var bonusLabelInput by remember { mutableStateOf(contract.bonusLabel) }
    var manualRolloverInput by remember { mutableStateOf(DataFormatters.formatGbInput(contract.manualRolloverGb)) }
    var roamingLimitInput by remember {
        mutableStateOf(contract.roamingLimitGb?.let { DataFormatters.formatGbInput(it) } ?: "")
    }
    var showAddPassDialog by remember { mutableStateOf(false) }

    // Synchronisiere Textfelder nur bei Tarifwechsel oder externem Laden (nicht während des Tippens)
    LaunchedEffect(contract.provider, contract.tariffName) {
        baseGbInput = DataFormatters.formatGbInput(contract.monthlyBaseGb)
        bonusGbInput = DataFormatters.formatGbInput(contract.bonusGb)
        bonusLabelInput = contract.bonusLabel
        roamingLimitInput = contract.roamingLimitGb?.let { DataFormatters.formatGbInput(it) } ?: ""
    }
    LaunchedEffect(contract.monthlyBaseGb) {
        if (DataFormatters.parseGermanDouble(baseGbInput) != contract.monthlyBaseGb) {
            baseGbInput = DataFormatters.formatGbInput(contract.monthlyBaseGb)
        }
    }
    LaunchedEffect(contract.bonusGb) {
        if (DataFormatters.parseGermanDouble(bonusGbInput) != contract.bonusGb) {
            bonusGbInput = DataFormatters.formatGbInput(contract.bonusGb)
        }
    }
    LaunchedEffect(contract.manualRolloverGb) {
        if (DataFormatters.parseGermanDouble(manualRolloverInput) != contract.manualRolloverGb) {
            manualRolloverInput = DataFormatters.formatGbInput(contract.manualRolloverGb)
        }
    }
    LaunchedEffect(contract.roamingLimitGb) {
        val currentParsed = if (roamingLimitInput.isBlank()) null else DataFormatters.parseGermanDouble(roamingLimitInput)
        if (currentParsed != contract.roamingLimitGb) {
            roamingLimitInput = contract.roamingLimitGb?.let { DataFormatters.formatGbInput(it) } ?: ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Anbieter auswählen
        item {
            AccessibleSectionHeader(title = "1. Anbieter wählen")
            Text(
                text = "Wähle deinen Anbieter für passende Tarif-Vorlagen – oder „Eigener Tarif“, wenn du nur deine GB-Zahl eingeben möchtest.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Provider.entries.chunked(2).forEach { rowProviders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowProviders.forEach { provider ->
                            val isSelected = contract.provider == provider
                            OutlinedButton(
                                onClick = {
                                    val firstPreset = TariffCatalog.forProvider(provider).firstOrNull()
                                    if (firstPreset != null) {
                                        onApplyPreset(firstPreset)
                                    } else {
                                        onUpdateContract { it.copy(provider = provider) }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .clearAndSetSemantics {
                                        role = Role.Button
                                        selected = isSelected
                                        contentDescription = provider.displayName
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Text(
                                    text = provider.displayName,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Tarif-Vorlage auswählen
        item {
            val presets = TariffCatalog.forProvider(contract.provider)
            AccessibleSectionHeader(title = "2. Tarif bei ${contract.provider.displayName}")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    val isSelected = contract.tariffName == preset.name && contract.provider == preset.provider
                    OutlinedButton(
                        onClick = { onApplyPreset(preset) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clearAndSetSemantics {
                                role = Role.Button
                                selected = isSelected
                                contentDescription = "${preset.name}. ${preset.summary}"
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = preset.summary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Monatliches Grundvolumen
        item {
            AccessibleSectionHeader(title = "3. Monatliches Datenvolumen")
            AccessibleCard(highContrastBorder = highContrast) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccessibleToggleRow(
                        title = "Unbegrenztes Datenvolumen",
                        description = "Für Unlimited-Tarife ohne festes GB-Limit im Inland",
                        checked = contract.isUnlimited,
                        onCheckedChange = { unlimited ->
                            onUpdateContract { it.copy(isUnlimited = unlimited) }
                        }
                    )

                    if (!contract.isUnlimited) {
                        OutlinedTextField(
                            value = baseGbInput,
                            onValueChange = { input ->
                                baseGbInput = input
                                DataFormatters.parseGermanDouble(input)?.let { value ->
                                    onUpdateContract { it.copy(monthlyBaseGb = value) }
                                }
                            },
                            label = { Text("Monatliches Grundvolumen (in GB)") },
                            placeholder = { Text("z. B. 25") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    HorizontalDivider()

                    AccessibleStepperRow(
                        title = "Abrechnungstag im Monat",
                        valueLabel = "Jeden ${contract.billingDayOfMonth}. des Monats",
                        onDecrement = {
                            val next = (contract.billingDayOfMonth - 1).coerceAtLeast(1)
                            onUpdateContract { it.copy(billingDayOfMonth = next) }
                        },
                        onIncrement = {
                            val next = (contract.billingDayOfMonth + 1).coerceAtMost(28)
                            onUpdateContract { it.copy(billingDayOfMonth = next) }
                        },
                        decrementLabel = "Abrechnungstag um einen Tag verringern",
                        incrementLabel = "Abrechnungstag um einen Tag erhöhen"
                    )
                }
            }
        }

        // 4. Daten-Mitnahme vom Vormonat (z.B. GigaDepot)
        if (!contract.isUnlimited) {
            item {
                AccessibleSectionHeader(title = "4. Daten vom letzten Monat übernehmen")
                AccessibleCard(highContrastBorder = highContrast) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccessibleToggleRow(
                            title = contract.provider.rolloverFeatureName,
                            description = "Nicht verbrauchte GB vom Vormonat werden in diesen Monat mitgenommen",
                            checked = contract.rolloverEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateContract { it.copy(rolloverEnabled = enabled) }
                            }
                        )

                        if (contract.rolloverEnabled) {
                            HorizontalDivider()
                            AccessibleToggleRow(
                                title = "Automatisch vom Vormonat berechnen",
                                description = "Berechnet dein Restvolumen automatisch aus dem gemessenen Verbrauch des letzten Monats",
                                checked = contract.autoCalculateRollover,
                                onCheckedChange = { auto ->
                                    onUpdateContract { it.copy(autoCalculateRollover = auto) }
                                }
                            )

                            if (!contract.autoCalculateRollover) {
                                OutlinedTextField(
                                    value = manualRolloverInput,
                                    onValueChange = { input ->
                                        manualRolloverInput = input
                                        DataFormatters.parseGermanDouble(input)?.let { value ->
                                            onUpdateContract { it.copy(manualRolloverGb = value) }
                                        }
                                    },
                                    label = { Text("Übernommene GB vom letzten Monat") },
                                    placeholder = { Text("z. B. 4,5") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            } else {
                                Text(
                                    text = if (state.summary.rolloverPendingFirstMonth) {
                                        "Aktuell 0 GB (erster Monat). Ab dem nächsten Abrechnungsmonat wird dein ungenutztes Volumen automatisch mitgenommen."
                                    } else {
                                        "Aktuell berechnet: +${DataFormatters.formatBytesShort(state.summary.rolloverBytes)} aus dem Vormonat"
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // 5. Bonus-Datenvolumen & Datenpässe
            item {
                AccessibleSectionHeader(title = "5. Bonus & Zusatz-Datenpässe")
                AccessibleCard(highContrastBorder = highContrast) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Monatlicher Bonus (z. B. GigaKombi, App-Bonus, Treuebonus)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = bonusLabelInput,
                            onValueChange = { input ->
                                bonusLabelInput = input
                                onUpdateContract { it.copy(bonusLabel = input) }
                            },
                            label = { Text("Name des Bonus") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = bonusGbInput,
                            onValueChange = { input ->
                                bonusGbInput = input
                                DataFormatters.parseGermanDouble(input)?.let { value ->
                                    onUpdateContract { it.copy(bonusGb = value) }
                                }
                            },
                            label = { Text("Bonus-Volumen (in GB)") },
                            placeholder = { Text("z. B. 5") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        HorizontalDivider()

                        Text(
                            text = "Einmalige Datenpässe (z. B. SpeedOn, Travel-Pass)",
                            style = MaterialTheme.typography.titleMedium
                        )

                        if (contract.dataPasses.isEmpty()) {
                            Text(
                                text = "Noch keine zusätzlichen Datenpässe eingetragen.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            contract.dataPasses.forEach { pass ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pass.name,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "+${DataFormatters.formatGbNumber(pass.amountGb)}" +
                                                if (pass.includesRoaming) " · inkl. Roaming" else " · nur Inland",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onRemoveDataPass(pass.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Datenpass ${pass.name} entfernen",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        LargeActionButton(
                            text = "Datenpass hinzufügen",
                            icon = Icons.Default.Add,
                            outlined = true,
                            onClick = { showAddPassDialog = true }
                        )
                    }
                }
            }
        }

        // 6. Roaming-Optionen
        item {
            AccessibleSectionHeader(title = "6. Roaming-Optionen")
            AccessibleCard(highContrastBorder = highContrast) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccessibleToggleRow(
                        title = "EU-Roaming im Tarif enthalten",
                        description = "Dein Datenvolumen gilt auch im EU-Ausland",
                        checked = contract.roamingIncluded,
                        onCheckedChange = { included ->
                            onUpdateContract { it.copy(roamingIncluded = included) }
                        }
                    )

                    OutlinedTextField(
                        value = roamingLimitInput,
                        onValueChange = { input ->
                            roamingLimitInput = input
                            if (input.isBlank()) {
                                onUpdateContract { it.copy(roamingLimitGb = null) }
                            } else {
                                DataFormatters.parseGermanDouble(input)?.let { value ->
                                    onUpdateContract { it.copy(roamingLimitGb = value) }
                                }
                            }
                        },
                        label = { Text("Eigenes Roaming-Limit in GB (optional)") },
                        placeholder = { Text("Leer lassen für volles Volumen") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showAddPassDialog) {
        AddDataPassDialog(
            onDismiss = { showAddPassDialog = false },
            onConfirm = { name, gb, includesRoaming ->
                onAddDataPass(name, gb, includesRoaming)
                showAddPassDialog = false
            }
        )
    }
}

@Composable
private fun AddDataPassDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, amountGb: Double, includesRoaming: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("SpeedOn / Extra-Daten") }
    var gbInput by remember { mutableStateOf("5") }
    var includesRoaming by remember { mutableStateOf(true) }
    var gbError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Datenpass hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bezeichnung") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gbInput,
                    onValueChange = {
                        gbInput = it
                        gbError = false
                    },
                    label = { Text("Zusätzliche GB") },
                    isError = gbError,
                    supportingText = if (gbError) {
                        { Text("Bitte eine Zahl größer als 0 eingeben.") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccessibleToggleRow(
                    title = "Gilt auch im Roaming",
                    description = "Datenpass im EU-Ausland nutzbar",
                    checked = includesRoaming,
                    onCheckedChange = { includesRoaming = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = DataFormatters.parseGermanDouble(gbInput) ?: 0.0
                    if (amount > 0.0) {
                        onConfirm(name, amount, includesRoaming)
                    } else {
                        gbError = true
                    }
                }
            ) {
                Text("Hinzufügen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}
