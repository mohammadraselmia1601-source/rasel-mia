package com.example.ui

import com.example.model.AcState
import com.example.model.AppSettings
import com.example.model.AppTimerState
import com.example.model.CommandActionType
import com.example.model.IrCompatibilityStatus
import com.example.model.IrHardwareInfo
import com.example.model.ProtocolFrame
import com.example.model.TransmissionLogEntry
import com.example.model.TransmissionStatus
import com.example.model.VerificationItem

data class PendingConfirmation(
    val title: String,
    val message: String,
    val actionLabel: String,
    val onConfirm: () -> Unit,
)

data class RemoteUiState(
    val acState: AcState = AcState(),
    val settings: AppSettings = AppSettings(),
    val hardwareInfo: IrHardwareInfo = IrHardwareInfo(
        manufacturer = "",
        model = "",
        androidVersion = "",
        sdkInt = 0,
        hasConsumerIrFeature = false,
        hasIrEmitter = false,
        supportedFrequenciesHz = emptyList(),
        compatibilityStatus = IrCompatibilityStatus.NO_IR_HARDWARE,
        statusSummary = "Checking IR hardware...",
        externalAdapterArchitectureNote = "",
    ),
    val lastTransmissionStatus: TransmissionStatus = TransmissionStatus.IDLE,
    val lastStatusMessage: String = "Estimated state (IR is one-way; AC does not report back)",
    val lastFrame: ProtocolFrame? = null,
    val transmissionPulseEpoch: Long = 0L,
    val isTransmitting: Boolean = false,
    val transmissionLogs: List<TransmissionLogEntry> = emptyList(),
    val appTimerState: AppTimerState = AppTimerState(),
    val verificationItems: List<VerificationItem> = defaultVerificationChecklist(),
    val pendingConfirmation: PendingConfirmation? = null,
)

fun defaultVerificationChecklist(): List<VerificationItem> = listOf(
    VerificationItem("power_on", "Power ON (Cool 24°C)", CommandActionType.POWER_ON),
    VerificationItem("power_off", "Power OFF", CommandActionType.POWER_OFF),
    VerificationItem("temp_up", "Temperature Increase (+1°C)", CommandActionType.TEMP_UP),
    VerificationItem("temp_down", "Temperature Decrease (-1°C)", CommandActionType.TEMP_DOWN),
    VerificationItem("mode_auto", "Mode: AUTO", CommandActionType.MODE_CHANGE),
    VerificationItem("mode_cool", "Mode: COOL", CommandActionType.MODE_CHANGE),
    VerificationItem("mode_dry", "Mode: DRY", CommandActionType.MODE_CHANGE),
    VerificationItem("mode_fan", "Mode: FAN", CommandActionType.MODE_CHANGE),
    VerificationItem("mode_heat", "Mode: HEAT", CommandActionType.MODE_CHANGE),
    VerificationItem("fan_speed", "Fan Speed Cycle (Auto/Low/Med/High)", CommandActionType.FAN_CHANGE),
    VerificationItem("swing_v", "Vertical Swing Toggle", CommandActionType.SWING_VERTICAL),
    VerificationItem("led_display", "LED / Display Toggle", CommandActionType.LED_DISPLAY_TOGGLE),
    VerificationItem("turbo_eco", "Turbo / Eco Toggle", CommandActionType.TURBO_TOGGLE),
    VerificationItem("timer", "Timer Function", CommandActionType.NATIVE_TIMER_SET),
)
