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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppTimerAction
import com.example.ui.RemoteUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralPowerOff
import com.example.ui.theme.EmeraldReady
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    uiState: RemoteUiState,
    onStartAppTimer: (AppTimerAction, Int) -> Unit,
    onCancelAppTimer: () -> Unit,
    onSetNativeIrTimer: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val timerState = uiState.appTimerState
    val profile = uiState.settings.selectedProfile
    var selectedAction by remember { mutableStateOf(AppTimerAction.TURN_OFF) }
    var selectedMinutes by remember { mutableIntStateOf(60) }

    var nativeOnMins by remember { mutableIntStateOf(uiState.acState.nativeOnTimerMinutes) }
    var nativeOffMins by remember { mutableIntStateOf(uiState.acState.nativeOffTimerMinutes) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "AC Schedule & Timer",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Active countdown card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (timerState.isRunning) AmberWarning.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outline,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (timerState.isRunning) AmberWarning else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (timerState.isRunning) {
                                "Active Countdown: ${timerState.targetAction.label}"
                            } else {
                                "Phone-Managed IR Countdown"
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    if (timerState.isRunning) {
                        val mins = timerState.remainingSeconds / 60
                        val secs = timerState.remainingSeconds % 60
                        Text(
                            text = "%02d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.displayMedium,
                            color = AmberWarning,
                            modifier = Modifier.testTag("active_timer_countdown"),
                        )
                        OutlinedButton(
                            onClick = onCancelAppTimer,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralPowerOff),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cancel_timer_button"),
                        ) {
                            Icon(Icons.Rounded.TimerOff, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Cancel Active Timer")
                        }
                    } else {
                        Text(
                            text = "Action when timer expires:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppTimerAction.entries.forEach { action ->
                                FilterChip(
                                    selected = selectedAction == action,
                                    onClick = { selectedAction = action },
                                    label = { Text(action.label) },
                                    modifier = Modifier.testTag("timer_action_${action.name.lowercase()}"),
                                )
                            }
                        }

                        Text(
                            text = "Duration: ${formatMinutes(selectedMinutes)}",
                            style = MaterialTheme.typography.titleMedium,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(15, 30, 60, 120, 240, 480).forEach { preset ->
                                FilterChip(
                                    selected = selectedMinutes == preset,
                                    onClick = { selectedMinutes = preset },
                                    label = { Text(formatMinutes(preset)) },
                                )
                            }
                        }

                        Slider(
                            value = selectedMinutes.toFloat(),
                            onValueChange = { selectedMinutes = (it / 5f).roundToInt() * 5 },
                            valueRange = 5f..480f,
                        )

                        Button(
                            onClick = { onStartAppTimer(selectedAction, selectedMinutes) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_timer_button"),
                        ) {
                            Text("Schedule ${selectedAction.label} in ${formatMinutes(selectedMinutes)}")
                        }
                    }
                }
            }

            // Honest technical note on Android-based timers vs physical remote internal clock
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Android App Timer Behavior: Unlike a physical remote's internal hardware clock, this countdown runs on your phone. Your phone must stay powered on, awake/running, and aimed toward the AC unit's IR receiver when the timer fires.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Native IR Protocol Timer Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Native AC IR Timer (${profile.shortName})",
                        style = MaterialTheme.typography.titleLarge,
                    )

                    if (profile.supportsNativeTimer) {
                        Text(
                            text = "The Midea 48-bit protocol encodes ON/OFF timer half-hour counters directly inside the IR frame so the AC itself executes the schedule.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = "Native ON Timer: ${if (nativeOnMins == 0) "Off" else formatMinutes(nativeOnMins)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Slider(
                            value = nativeOnMins.toFloat(),
                            onValueChange = { nativeOnMins = (it / 30f).roundToInt() * 30 },
                            valueRange = 0f..720f,
                        )

                        Text(
                            text = "Native OFF Timer: ${if (nativeOffMins == 0) "Off" else formatMinutes(nativeOffMins)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Slider(
                            value = nativeOffMins.toFloat(),
                            onValueChange = { nativeOffMins = (it / 30f).roundToInt() * 30 },
                            valueRange = 0f..720f,
                        )

                        Button(
                            onClick = { onSetNativeIrTimer(nativeOnMins, nativeOffMins) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Transmit Native IR Timer")
                        }
                    } else {
                        Text(
                            text = "Native IR timer bytes are NOT confirmed for ${profile.shortName} (${profile.protocolFamily}) in public protocol documentation. To avoid inventing unverified IR codes, native IR timer programming is disabled for this profile—use the Phone-Managed IR Countdown above or switch to Midea 48-bit in Protocol Discovery if your unit supports it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
