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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AcMode
import com.example.model.RemoteProfile
import com.example.model.TransmissionStatus
import com.example.model.VerificationStatus
import com.example.ui.RemoteUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralPowerOff
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.IceBluePrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProtocolDiscoveryScreen(
    uiState: RemoteUiState,
    onSelectProfile: (RemoteProfile) -> Unit,
    onSendProbe: (RemoteProfile, Boolean) -> Unit,
    onMarkVerification: (String, VerificationStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProfile = uiState.settings.selectedProfile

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
                text = "Protocol Discovery & Verification",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Research disclosure explaining YKR-T/111E vs Midea48 vs Coolix24
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "YKR-T/111E Protocol Verification Note",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = "The physical remote model YKR-T/111E corresponds to the AUX / Electra 104-bit protocol (ELECTRA_AC) in open-source IR databases, whereas genuine Midea indoor units typically use Midea 48-bit (IRMideaAC) or Coolix 24-bit (IRCoolixAC). Use the probes below aimed at your AC to confirm which protocol your indoor unit responds to, and note that Health and native IR Timer bits on ELECTRA_AC remain unconfirmed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Protocol Probe & Profile Switcher Cards
            RemoteProfile.entries.forEach { profile ->
                val isSelected = profile == activeProfile
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) IceBluePrimary else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier.testTag("discovery_profile_${profile.id}"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${profile.protocolFamily} • ${profile.defaultCarrierHz / 1000} kHz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectProfile(profile) },
                                label = { Text(if (isSelected) "Active" else "Use") },
                                modifier = Modifier.testTag("select_profile_${profile.id}"),
                            )
                        }

                        Text(
                            text = profile.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { onSendProbe(profile, true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("probe_on_${profile.id}"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.padding(2.dp))
                                Text("Probe ON 24°C")
                            }
                            OutlinedButton(
                                onClick = { onSendProbe(profile, false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("probe_off_${profile.id}"),
                            ) {
                                Icon(Icons.Rounded.PowerOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.padding(2.dp))
                                Text("Probe OFF")
                            }
                        }
                    }
                }
            }

            // Live Encoded Frame & Pulse Timing Inspector
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeveloperMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Last Encoded IR Frame Inspector",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    val frame = uiState.lastFrame
                    if (frame == null) {
                        Text(
                            text = "Press any remote button or probe above to inspect exact bytes, checksum calculation, and microsecond pulse timings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text("Protocol: ${frame.protocolName}", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "Carrier: ${frame.carrierFrequencyHz} Hz • ${frame.bitCount} bits • ${"%.1f".format(frame.frameDurationMs)} ms (${frame.pulsePatternMicros.size} pulses)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Payload Hex: ${frame.hexBytes}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            text = "Checksum: ${frame.checksumInfo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val previewPulses = frame.pulsePatternMicros.take(24).joinToString(", ")
                        Text(
                            text = "Mark/Space (µs): [$previewPulses${if (frame.pulsePatternMicros.size > 24) ", ..." else ""}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Physical AC Verification Matrix (Distinguishes Encoded vs Transmitted vs Verified on AC)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Physical AC Verification Checklist",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Android API transmission does not prove the AC reacted. Mark each command Verified only after observing the physical AC unit respond.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    uiState.verificationItems.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                val statusColor = when (item.status) {
                                    VerificationStatus.VERIFIED_WORKING -> EmeraldReady
                                    VerificationStatus.TRANSMITTED_AWAITING_CHECK -> IceBluePrimary
                                    VerificationStatus.FAILED_NO_RESPONSE -> CoralPowerOff
                                    VerificationStatus.UNTESTED -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Text(
                                    text = item.status.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        onMarkVerification(item.id, VerificationStatus.VERIFIED_WORKING)
                                    },
                                    modifier = Modifier.testTag("verify_pass_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Mark ${item.title} verified on AC",
                                        tint = if (item.status == VerificationStatus.VERIFIED_WORKING) {
                                            EmeraldReady
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onMarkVerification(item.id, VerificationStatus.FAILED_NO_RESPONSE)
                                    },
                                    modifier = Modifier.testTag("verify_fail_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Mark ${item.title} no response",
                                        tint = if (item.status == VerificationStatus.FAILED_NO_RESPONSE) {
                                            CoralPowerOff
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Transmission Audit Log
            if (uiState.transmissionLogs.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Recent Transmission Audit Log",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        uiState.transmissionLogs.take(8).forEach { entry ->
                            val statusColor = when (entry.status) {
                                TransmissionStatus.TRANSMITTED,
                                TransmissionStatus.VERIFIED_ON_AC -> EmeraldReady
                                TransmissionStatus.ENCODED_ONLY -> AmberWarning
                                TransmissionStatus.ERROR -> CoralPowerOff
                                TransmissionStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(entry.actionLabel, style = MaterialTheme.typography.labelLarge)
                                    Text(entry.status.label, style = MaterialTheme.typography.labelMedium, color = statusColor)
                                }
                                Text(
                                    text = "${entry.protocolName} (${entry.carrierHz} Hz) • ${entry.hexBytes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
