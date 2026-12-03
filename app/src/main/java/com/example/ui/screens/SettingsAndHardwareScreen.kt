package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AcMode
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.FanSpeed
import com.example.model.IrCompatibilityStatus
import com.example.model.RemoteProfile
import com.example.model.TempUnit
import com.example.ui.RemoteUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldReady

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAndHardwareScreen(
    uiState: RemoteUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSendTestTransmission: () -> Unit,
    onApplyDefaultPreset: () -> Unit,
    onRefreshHardware: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hw = uiState.hardwareInfo
    val settings = uiState.settings

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Settings & Hardware Diagnostics",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // HARDWARE DETECTION & COMPATIBILITY CARD
            val ready = hw.compatibilityStatus == IrCompatibilityStatus.READY
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (ready) EmeraldReady.copy(alpha = 0.5f) else AmberWarning.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("hardware_diagnostics_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = if (ready) EmeraldReady else AmberWarning,
                            )
                            Text(
                                text = "Hardware Compatibility",
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        IconButton(onClick = onRefreshHardware) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh hardware diagnostics")
                        }
                    }

                    DiagnosticRow("Manufacturer", hw.manufacturer)
                    DiagnosticRow("Device Model", hw.model)
                    DiagnosticRow("Android Version", "Android ${hw.androidVersion} (API ${hw.sdkInt})")
                    DiagnosticRow(
                        "FEATURE_CONSUMER_IR",
                        if (hw.hasConsumerIrFeature) "Present" else "Not Declared",
                    )
                    DiagnosticRow(
                        "IR Emitter Available",
                        if (hw.hasIrEmitter) "Yes (Hardware Ready)" else "No IR Emitter",
                    )
                    val freqText = if (hw.supportedFrequenciesHz.isEmpty()) {
                        "None reported"
                    } else {
                        hw.supportedFrequenciesHz.joinToString(", ") { "${it.first}–${it.last} Hz" }
                    }
                    DiagnosticRow("Supported Carriers", freqText)
                    DiagnosticRow("Compatibility Status", hw.compatibilityStatus.name)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (ready) EmeraldReady.copy(alpha = 0.12f)
                        else AmberWarning.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (ready) EmeraldReady else AmberWarning,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = hw.statusSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (!ready) {
                                    Text(
                                        text = hw.externalAdapterArchitectureNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onSendTestTransmission,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ir_test_button"),
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null)
                            Spacer(Modifier.padding(3.dp))
                            Text("IR Test Send")
                        }
                        OutlinedButton(
                            onClick = onApplyDefaultPreset,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Apply Defaults")
                        }
                    }
                }
            }

            // REMOTE PROFILE & IR TRANSMISSION SETTINGS
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("IR Profile & Signal Parameters", style = MaterialTheme.typography.titleLarge)

                    Text("Remote Control Model", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RemoteProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = settings.selectedProfile == profile,
                                onClick = {
                                    onUpdateSettings { it.copy(selectedProfile = profile) }
                                },
                                label = { Text(profile.displayName) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                    SettingsSwitchRow(
                        title = "Auto Carrier Frequency",
                        subtitle = "Use protocol default (${settings.selectedProfile.defaultCarrierHz} Hz)",
                        checked = settings.useAutoCarrierFrequency,
                        onCheckedChange = { auto ->
                            onUpdateSettings { it.copy(useAutoCarrierFrequency = auto) }
                        },
                    )

                    if (!settings.useAutoCarrierFrequency) {
                        Text("Custom IR Carrier Frequency", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(36_000, 38_000, 40_000, 56_000).forEach { freq ->
                                FilterChip(
                                    selected = settings.customCarrierHz == freq,
                                    onClick = { onUpdateSettings { it.copy(customCarrierHz = freq) } },
                                    label = { Text("${freq / 1000} kHz") },
                                )
                            }
                        }
                    }

                    Text("Extra Transmission Repeats: ${settings.repeatCount}", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0..3).forEach { rep ->
                            FilterChip(
                                selected = settings.repeatCount == rep,
                                onClick = { onUpdateSettings { it.copy(repeatCount = rep) } },
                                label = { Text(if (rep == 0) "1x (Default)" else "+$rep Repeat") },
                            )
                        }
                    }
                }
            }

            // AC DEFAULTS & RANGE CONFIGURATION
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("AC Range & Defaults", style = MaterialTheme.typography.titleLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Min Temp: ${settings.minTempC}°C", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(minTempC = (it.minTempC - 1).coerceAtLeast(16))
                                    }
                                },
                            ) { Text("-") }
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(minTempC = (it.minTempC + 1).coerceAtMost(it.maxTempC - 1))
                                    }
                                },
                            ) { Text("+") }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Max Temp: ${settings.maxTempC}°C", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(maxTempC = (it.maxTempC - 1).coerceAtLeast(it.minTempC + 1))
                                    }
                                },
                            ) { Text("-") }
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(maxTempC = (it.maxTempC + 1).coerceAtMost(32))
                                    }
                                },
                            ) { Text("+") }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Default Temp: ${settings.defaultTempC}°C", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(defaultTempC = (it.defaultTempC - 1).coerceAtLeast(it.minTempC))
                                    }
                                },
                            ) { Text("-") }
                            OutlinedButton(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(defaultTempC = (it.defaultTempC + 1).coerceAtMost(it.maxTempC))
                                    }
                                },
                            ) { Text("+") }
                        }
                    }

                    Text("Default Mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AcMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.defaultMode == mode,
                                onClick = { onUpdateSettings { it.copy(defaultMode = mode) } },
                                label = { Text(mode.label) },
                            )
                        }
                    }

                    Text("Default Fan Speed", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FanSpeed.entries.forEach { fan ->
                            FilterChip(
                                selected = settings.defaultFanSpeed == fan,
                                onClick = { onUpdateSettings { it.copy(defaultFanSpeed = fan) } },
                                label = { Text(fan.label) },
                            )
                        }
                    }

                    SettingsSwitchRow(
                        title = "Heat Mode Supported",
                        subtitle = "Enable HEAT mode for heat-pump / reverse-cycle AC units",
                        checked = settings.heatSupported,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(heatSupported = enabled) }
                        },
                    )

                    Text("Temperature Display Unit", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TempUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = settings.tempUnit == unit,
                                onClick = { onUpdateSettings { it.copy(tempUnit = unit) } },
                                label = { Text(if (unit == TempUnit.CELSIUS) "Celsius (°C)" else "Fahrenheit (°F)") },
                                modifier = Modifier.testTag("unit_chip_${unit.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // INTERACTION & THEME SETTINGS
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Feedback & Appearance", style = MaterialTheme.typography.titleLarge)

                    SettingsSwitchRow(
                        title = "Haptic Vibration Feedback",
                        subtitle = "Vibrate briefly when an IR command is sent",
                        checked = settings.hapticFeedbackEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(hapticFeedbackEnabled = enabled) }
                        },
                    )
                    SettingsSwitchRow(
                        title = "Button Sound Feedback",
                        subtitle = "Play a crisp click tone on remote button press",
                        checked = settings.buttonSoundEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(buttonSoundEnabled = enabled) }
                        },
                    )
                    SettingsSwitchRow(
                        title = "Confirm Advanced Functions",
                        subtitle = "Prompt before triggering Self Clean cycles",
                        checked = settings.confirmAdvancedActions,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(confirmAdvancedActions = enabled) }
                        },
                    )

                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
