package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AcMode
import com.example.model.TransmissionStatus
import com.example.ui.RemoteUiState
import com.example.ui.components.TactileRemoteButton
import com.example.ui.components.TemperatureLcdPanel
import com.example.ui.components.modeAccentColor
import com.example.ui.components.modeIcon
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralHeat
import com.example.ui.theme.CoralPowerOff
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.IceBluePrimary
import com.example.ui.theme.VioletEco

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteScreen(
    uiState: RemoteUiState,
    onTogglePower: () -> Unit,
    onTempUp: () -> Unit,
    onTempDown: () -> Unit,
    onCycleMode: () -> Unit,
    onSelectMode: (AcMode) -> Unit,
    onCycleFan: () -> Unit,
    onToggleSwingV: () -> Unit,
    onToggleSwingH: () -> Unit,
    onToggleTurbo: () -> Unit,
    onToggleEco: () -> Unit,
    onToggleSleep: () -> Unit,
    onToggleLed: () -> Unit,
    onToggleIFeel: () -> Unit,
    onToggleSelfClean: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenProtocolDiscovery: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHardware: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ac = uiState.acState
    val profile = uiState.settings.selectedProfile
    val hasIr = uiState.hardwareInfo.hasIrEmitter
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // TOP SECTION: Midea branding, IR availability pill, Profile badge, Settings button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.brand_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenProtocolDiscovery)
                                .testTag("profile_badge"),
                        ) {
                            Text(
                                text = profile.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = "AC Infrared Controller",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = onOpenHardware,
                        shape = RoundedCornerShape(20.dp),
                        color = if (hasIr) EmeraldReady.copy(alpha = 0.14f)
                        else AmberWarning.copy(alpha = 0.14f),
                        border = BorderStroke(
                            1.dp,
                            if (hasIr) EmeraldReady.copy(alpha = 0.45f)
                            else AmberWarning.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ir_availability_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (hasIr) Icons.Rounded.SettingsInputAntenna
                                else Icons.Rounded.WarningAmber,
                                contentDescription = stringResource(R.string.cd_hardware_button),
                                tint = if (hasIr) EmeraldReady else AmberWarning,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (hasIr) R.string.ir_status_ready
                                    else R.string.ir_status_unavailable
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasIr) EmeraldReady else AmberWarning,
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings_button),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            // Explicit Hardware Compatibility Warning when no IR blaster is present
            if (!hasIr) {
                Surface(
                    onClick = onOpenHardware,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("no_ir_warning_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.no_ir_banner_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.no_ir_banner_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // CENTER SECTION: Large Machined LCD Temperature & State Panel
            TemperatureLcdPanel(
                acState = ac,
                tempUnit = uiState.settings.tempUnit,
                hasIrHardware = hasIr,
                transmissionPulseEpoch = uiState.transmissionPulseEpoch,
                timerState = uiState.appTimerState,
                onTempUp = onTempUp,
                onTempDown = onTempDown,
            )

            // PRIMARY ACTION DECK: Prominent Power + Mode + Fan + Swing V
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val powerBg by animateColorAsState(
                    targetValue = if (ac.isPowerOn) EmeraldReady.copy(alpha = 0.22f)
                    else CoralPowerOff.copy(alpha = 0.16f),
                    label = "powerBg",
                )
                val powerBorder by animateColorAsState(
                    targetValue = if (ac.isPowerOn) EmeraldReady else CoralPowerOff,
                    label = "powerBorder",
                )

                Surface(
                    onClick = onTogglePower,
                    shape = RoundedCornerShape(20.dp),
                    color = powerBg,
                    border = BorderStroke(1.5.dp, powerBorder),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(74.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("power_button"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = stringResource(R.string.cd_power_button),
                            tint = powerBorder,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (ac.isPowerOn) "TURN OFF" else "TURN ON",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                TactileRemoteButton(
                    label = "MODE",
                    subtitle = ac.mode.label,
                    icon = modeIcon(ac.mode),
                    isActive = ac.isPowerOn,
                    activeColor = modeAccentColor(ac.mode, ac.isPowerOn),
                    onClick = onCycleMode,
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .testTag("mode_button"),
                )

                TactileRemoteButton(
                    label = "FAN",
                    subtitle = ac.fanSpeed.label,
                    icon = Icons.Rounded.Air,
                    isActive = ac.isPowerOn,
                    activeColor = IceBluePrimary,
                    onClick = onCycleFan,
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .testTag("fan_button"),
                )

                TactileRemoteButton(
                    label = "SWING",
                    subtitle = if (ac.swingVertical) "ON" else "OFF",
                    icon = Icons.Rounded.SwapVert,
                    isActive = ac.swingVertical,
                    activeColor = IceBluePrimary,
                    onClick = onToggleSwingV,
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .testTag("swing_v_button"),
                )
            }

            // QUICK MODE SELECTOR ROW
            val availableModes = if (ac.heatSupported) {
                AcMode.entries
            } else {
                AcMode.entries.filter { it != AcMode.HEAT }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableModes.forEach { mode ->
                    val selected = ac.isPowerOn && ac.mode == mode
                    val modeColor = modeAccentColor(mode, true)
                    Surface(
                        onClick = { onSelectMode(mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) modeColor.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) modeColor else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("mode_chip_${mode.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = modeIcon(mode),
                                contentDescription = mode.label,
                                tint = if (selected) modeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // SECONDARY FEATURE DECK (Only functions confirmed supported by selected profile)
            Text(
                text = "REMOTE FUNCTIONS (${profile.shortName})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 3,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (profile.supportsHorizontalSwing) {
                    TactileRemoteButton(
                        label = "L/R SWING",
                        subtitle = if (ac.swingHorizontal) "ON" else "OFF",
                        icon = Icons.Rounded.SwapHoriz,
                        isActive = ac.swingHorizontal,
                        onClick = onToggleSwingH,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("swing_h_button"),
                    )
                }
                if (profile.supportsTurbo) {
                    TactileRemoteButton(
                        label = "TURBO",
                        subtitle = if (ac.turboEnabled) "ON" else "OFF",
                        icon = Icons.Rounded.Bolt,
                        isActive = ac.turboEnabled,
                        activeColor = CoralHeat,
                        onClick = onToggleTurbo,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("turbo_button"),
                    )
                }
                if (profile.supportsEco) {
                    TactileRemoteButton(
                        label = "ECO",
                        subtitle = if (ac.ecoEnabled) "ON" else "OFF",
                        icon = Icons.Rounded.Eco,
                        isActive = ac.ecoEnabled,
                        activeColor = EmeraldReady,
                        onClick = onToggleEco,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eco_button"),
                    )
                }
                if (profile.supportsSleep) {
                    TactileRemoteButton(
                        label = "SLEEP",
                        subtitle = if (ac.sleepEnabled) "ON" else "OFF",
                        icon = Icons.Rounded.Bedtime,
                        isActive = ac.sleepEnabled,
                        activeColor = VioletEco,
                        onClick = onToggleSleep,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_button"),
                    )
                }
                TactileRemoteButton(
                    label = "TIMER",
                    subtitle = if (uiState.appTimerState.isRunning) {
                        "${(uiState.appTimerState.remainingSeconds / 60).coerceAtLeast(1)}m"
                    } else "SET",
                    icon = Icons.Rounded.Timer,
                    isActive = uiState.appTimerState.isRunning,
                    activeColor = AmberWarning,
                    onClick = onOpenTimer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_button"),
                )
                if (profile.supportsLedDisplay) {
                    TactileRemoteButton(
                        label = "LED / DISP",
                        subtitle = if (ac.ledDisplayOn) "ON" else "OFF",
                        icon = Icons.Rounded.Lightbulb,
                        isActive = ac.ledDisplayOn,
                        activeColor = IceBluePrimary,
                        onClick = onToggleLed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("led_button"),
                    )
                }
                if (profile.supportsIFeel) {
                    TactileRemoteButton(
                        label = "iFEEL",
                        subtitle = if (ac.iFeelEnabled) "${ac.iFeelAmbientTempC}°C" else "OFF",
                        icon = Icons.Rounded.Sensors,
                        isActive = ac.iFeelEnabled,
                        activeColor = IceBluePrimary,
                        onClick = onToggleIFeel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ifeel_button"),
                    )
                }
                if (profile.supportsSelfClean) {
                    TactileRemoteButton(
                        label = "SELF CLEAN",
                        subtitle = if (ac.selfCleanEnabled) "ON" else "OFF",
                        icon = Icons.Rounded.CleaningServices,
                        isActive = ac.selfCleanEnabled,
                        activeColor = EmeraldReady,
                        onClick = onToggleSelfClean,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("self_clean_button"),
                    )
                }
            }

            // LIVE TELEMETRY / ENCODER FEEDBACK FOOTER
            Surface(
                onClick = onOpenProtocolDiscovery,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("telemetry_footer"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val badgeColor = when (uiState.lastTransmissionStatus) {
                            TransmissionStatus.TRANSMITTED,
                            TransmissionStatus.VERIFIED_ON_AC -> EmeraldReady
                            TransmissionStatus.ENCODED_ONLY -> AmberWarning
                            TransmissionStatus.ERROR -> CoralPowerOff
                            TransmissionStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor),
                            )
                            Text(
                                text = uiState.lastStatusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val frame = uiState.lastFrame
                        if (frame != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${frame.protocolName} • ${frame.hexBytes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Inspect protocol frame",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
