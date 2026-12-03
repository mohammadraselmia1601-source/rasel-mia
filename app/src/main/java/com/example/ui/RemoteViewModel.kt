package com.example.ui

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RemotePreferencesRepository
import com.example.ir.AndroidConsumerIrTransmitter
import com.example.ir.IrHardwareUnavailableException
import com.example.ir.IrProtocolEngine
import com.example.ir.IrTransmitter
import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.AppTimerAction
import com.example.model.AppTimerState
import com.example.model.CommandActionType
import com.example.model.FanSpeed
import com.example.model.ProtocolFrame
import com.example.model.RemoteProfile
import com.example.model.TempUnit
import com.example.model.TransmissionLogEntry
import com.example.model.TransmissionStatus
import com.example.model.VerificationStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RemoteViewModel(
    application: Application,
    private val repository: RemotePreferencesRepository,
    private val irTransmitter: IrTransmitter,
    private val protocolEngine: IrProtocolEngine = IrProtocolEngine(),
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = RemotePreferencesRepository(application),
        irTransmitter = AndroidConsumerIrTransmitter(application),
        protocolEngine = IrProtocolEngine(),
    )

    private val _uiState = MutableStateFlow(RemoteUiState())
    val uiState: StateFlow<RemoteUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var lastCommandDispatchMs = 0L
    private var logSequence = 0L

    private val toneGenerator: ToneGenerator? by lazy {
        try {
            ToneGenerator(AudioManager.STREAM_SYSTEM, 35)
        } catch (_: Throwable) {
            null
        }
    }

    init {
        refreshHardwareInfo()
        viewModelScope.launch {
            val initialSettings = repository.settingsFlow.first()
            val initialState = repository.acStateFlow.first()
            val savedVerification = repository.verificationStatusFlow.first()
            _uiState.update { current ->
                current.copy(
                    settings = initialSettings,
                    acState = initialState.copy(
                        minTempC = initialSettings.minTempC,
                        maxTempC = initialSettings.maxTempC,
                        heatSupported = initialSettings.heatSupported,
                    ),
                    verificationItems = current.verificationItems.map { item ->
                        item.copy(status = savedVerification[item.id] ?: item.status)
                    },
                )
            }
        }
    }

    fun refreshHardwareInfo() {
        val hw = irTransmitter.inspectHardware()
        _uiState.update { state ->
            val msg = if (!hw.hasIrEmitter) {
                "No IR transmitter detected — commands encode only (cannot control AC)"
            } else {
                "IR Ready • Estimated state (one-way IR)"
            }
            state.copy(
                hardwareInfo = hw,
                lastStatusMessage = msg,
            )
        }
    }

    fun togglePower() {
        val current = _uiState.value.acState
        val nextPower = !current.isPowerOn
        val nextState = current.copy(isPowerOn = nextPower)
        val action = if (nextPower) CommandActionType.POWER_ON else CommandActionType.POWER_OFF
        val label = if (nextPower) "Power ON" else "Power OFF"
        applyAndTransmit(nextState, action, label)
    }

    fun increaseTemperature() {
        val current = _uiState.value.acState
        if (current.mode == AcMode.FAN) {
            setStatusFeedback("Temperature locked in FAN-only mode", TransmissionStatus.IDLE)
            return
        }
        val nextTemp = (current.targetTempC + 1).coerceIn(current.minTempC, current.maxTempC)
        if (nextTemp == current.targetTempC) {
            setStatusFeedback("Maximum target temperature (${current.maxTempC}°C) reached", TransmissionStatus.IDLE)
            return
        }
        val nextState = current.copy(isPowerOn = true, targetTempC = nextTemp)
        applyAndTransmit(nextState, CommandActionType.TEMP_UP, "Temp ${nextTemp}°C")
    }

    fun decreaseTemperature() {
        val current = _uiState.value.acState
        if (current.mode == AcMode.FAN) {
            setStatusFeedback("Temperature locked in FAN-only mode", TransmissionStatus.IDLE)
            return
        }
        val nextTemp = (current.targetTempC - 1).coerceIn(current.minTempC, current.maxTempC)
        if (nextTemp == current.targetTempC) {
            setStatusFeedback("Minimum target temperature (${current.minTempC}°C) reached", TransmissionStatus.IDLE)
            return
        }
        val nextState = current.copy(isPowerOn = true, targetTempC = nextTemp)
        applyAndTransmit(nextState, CommandActionType.TEMP_DOWN, "Temp ${nextTemp}°C")
    }

    fun cycleMode() {
        val current = _uiState.value.acState
        val nextMode = current.mode.next(includeHeat = current.heatSupported)
        selectMode(nextMode)
    }

    fun selectMode(mode: AcMode) {
        val current = _uiState.value.acState
        if (mode == AcMode.HEAT && !current.heatSupported) {
            setStatusFeedback("HEAT mode is disabled in Settings for cool-only units", TransmissionStatus.IDLE)
            return
        }
        val nextState = current.copy(
            isPowerOn = true,
            mode = mode,
            turboEnabled = if (mode == AcMode.DRY || mode == AcMode.FAN) false else current.turboEnabled,
        )
        applyAndTransmit(nextState, CommandActionType.MODE_CHANGE, "Mode ${mode.label}")
    }

    fun cycleFanSpeed() {
        val current = _uiState.value.acState
        val nextFan = current.fanSpeed.next()
        val nextState = current.copy(isPowerOn = true, fanSpeed = nextFan)
        applyAndTransmit(nextState, CommandActionType.FAN_CHANGE, "Fan ${nextFan.label}")
    }

    fun toggleVerticalSwing() {
        val current = _uiState.value.acState
        val nextState = current.copy(
            isPowerOn = true,
            swingVertical = !current.swingVertical,
        )
        applyAndTransmit(
            nextState,
            CommandActionType.SWING_VERTICAL,
            if (nextState.swingVertical) "Vertical Swing ON" else "Vertical Swing OFF",
        )
    }

    fun toggleHorizontalSwing() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsHorizontalSwing) {
            setStatusFeedback("Horizontal swing is not supported on ${profile.shortName}", TransmissionStatus.IDLE)
            return
        }
        val current = _uiState.value.acState
        val nextState = current.copy(
            isPowerOn = true,
            swingHorizontal = !current.swingHorizontal,
        )
        applyAndTransmit(
            nextState,
            CommandActionType.SWING_HORIZONTAL,
            if (nextState.swingHorizontal) "Horizontal Swing ON" else "Horizontal Swing OFF",
        )
    }

    fun toggleTurbo() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsTurbo) return
        val current = _uiState.value.acState
        val nextTurbo = !current.turboEnabled
        val nextState = current.copy(
            isPowerOn = true,
            turboEnabled = nextTurbo,
            ecoEnabled = if (nextTurbo) false else current.ecoEnabled,
        )
        applyAndTransmit(
            nextState,
            CommandActionType.TURBO_TOGGLE,
            if (nextTurbo) "Turbo ON" else "Turbo OFF",
        )
    }

    fun toggleEco() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsEco) return
        val current = _uiState.value.acState
        val nextEco = !current.ecoEnabled
        val nextState = current.copy(
            isPowerOn = true,
            ecoEnabled = nextEco,
            turboEnabled = if (nextEco) false else current.turboEnabled,
        )
        applyAndTransmit(
            nextState,
            CommandActionType.ECO_TOGGLE,
            if (nextEco) "Eco ON" else "Eco OFF",
        )
    }

    fun toggleSleep() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsSleep) {
            setStatusFeedback("Sleep bit is unconfirmed on ${profile.shortName}", TransmissionStatus.IDLE)
            return
        }
        val current = _uiState.value.acState
        val nextSleep = !current.sleepEnabled
        val nextState = current.copy(isPowerOn = true, sleepEnabled = nextSleep)
        applyAndTransmit(
            nextState,
            CommandActionType.SLEEP_TOGGLE,
            if (nextSleep) "Sleep ON" else "Sleep OFF",
        )
    }

    fun toggleLedDisplay() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsLedDisplay) return
        val current = _uiState.value.acState
        val nextLed = !current.ledDisplayOn
        val nextState = current.copy(ledDisplayOn = nextLed)
        applyAndTransmit(
            nextState,
            CommandActionType.LED_DISPLAY_TOGGLE,
            if (nextLed) "LED Display ON" else "LED Display OFF",
        )
    }

    fun toggleIFeel() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsIFeel) return
        val current = _uiState.value.acState
        val nextIFeel = !current.iFeelEnabled
        val nextState = current.copy(isPowerOn = true, iFeelEnabled = nextIFeel)
        applyAndTransmit(
            nextState,
            CommandActionType.I_FEEL_TOGGLE,
            if (nextIFeel) "iFeel Follow-Me ON" else "iFeel Follow-Me OFF",
        )
    }

    fun requestSelfCleanToggle() {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsSelfClean) return
        val current = _uiState.value.acState
        val nextClean = !current.selfCleanEnabled
        val execute = {
            val nextState = current.copy(isPowerOn = true, selfCleanEnabled = nextClean)
            applyAndTransmit(
                nextState,
                CommandActionType.SELF_CLEAN_TOGGLE,
                if (nextClean) "Self Clean ON" else "Self Clean OFF",
            )
        }
        if (_uiState.value.settings.confirmAdvancedActions && nextClean) {
            _uiState.update {
                it.copy(
                    pendingConfirmation = PendingConfirmation(
                        title = "Start Self Clean Cycle?",
                        message = "Self Clean runs an evaporator drying/cleaning sequence on supported indoor units. Confirm to transmit IR command.",
                        actionLabel = "Transmit Self Clean",
                        onConfirm = execute,
                    )
                )
            }
        } else {
            execute()
        }
    }

    fun dismissConfirmation() {
        _uiState.update { it.copy(pendingConfirmation = null) }
    }

    fun confirmPendingAction() {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        pending.onConfirm()
    }

    fun startAppTimer(action: AppTimerAction, durationMinutes: Int) {
        if (durationMinutes <= 0) return
        timerJob?.cancel()
        val totalSeconds = durationMinutes * 60L
        _uiState.update {
            it.copy(
                appTimerState = AppTimerState(
                    targetAction = action,
                    totalMinutes = durationMinutes,
                    remainingSeconds = totalSeconds,
                    isRunning = true,
                )
            )
        }
        timerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _uiState.update { state ->
                    state.copy(
                        appTimerState = state.appTimerState.copy(remainingSeconds = remaining)
                    )
                }
            }
            // Timer completed: execute the scheduled power action via IR
            val current = _uiState.value.acState
            val nextPower = action == AppTimerAction.TURN_ON
            val nextState = current.copy(isPowerOn = nextPower)
            _uiState.update {
                it.copy(appTimerState = AppTimerState(isRunning = false))
            }
            applyAndTransmit(
                nextState,
                if (nextPower) CommandActionType.POWER_ON else CommandActionType.POWER_OFF,
                "Scheduled ${action.label} triggered",
            )
        }
    }

    fun cancelAppTimer() {
        timerJob?.cancel()
        _uiState.update { it.copy(appTimerState = AppTimerState()) }
    }

    fun setNativeIrTimer(onMinutes: Int, offMinutes: Int) {
        val profile = _uiState.value.settings.selectedProfile
        if (!profile.supportsNativeTimer) {
            setStatusFeedback(
                "${profile.shortName} does not have confirmed native IR timer bytes; use the App Countdown Timer instead.",
                TransmissionStatus.IDLE,
            )
            return
        }
        val current = _uiState.value.acState
        val nextState = current.copy(
            nativeOnTimerMinutes = onMinutes.coerceIn(0, 1440),
            nativeOffTimerMinutes = offMinutes.coerceIn(0, 1440),
        )
        applyAndTransmit(
            nextState,
            CommandActionType.NATIVE_TIMER_SET,
            "Native IR Timer (ON=${onMinutes}m, OFF=${offMinutes}m)",
        )
    }

    fun sendProtocolDiscoveryProbe(
        profile: RemoteProfile,
        powerOn: Boolean,
        tempC: Int = 24,
        mode: AcMode = AcMode.COOL,
        carrierHz: Int = profile.defaultCarrierHz,
    ) {
        val probeState = _uiState.value.acState.copy(
            isPowerOn = powerOn,
            targetTempC = tempC.coerceIn(profile.defaultMinTempC, profile.defaultMaxTempC),
            mode = mode,
            fanSpeed = FanSpeed.AUTO,
            minTempC = profile.defaultMinTempC,
            maxTempC = profile.defaultMaxTempC,
        )
        val label = "Probe ${profile.shortName}: ${if (powerOn) "ON ${tempC}°C ${mode.label}" else "OFF"}"
        viewModelScope.launch {
            val frame = protocolEngine.encode(
                profile = profile,
                state = probeState,
                actionType = if (powerOn) CommandActionType.POWER_ON else CommandActionType.POWER_OFF,
                displayUnit = _uiState.value.settings.tempUnit,
                carrierHz = carrierHz,
            )
            transmitFrameInternal(
                frame = frame,
                actionLabel = label,
                actionType = CommandActionType.TEST_PROBE,
            )
        }
    }

    fun sendTestTransmission() {
        val settings = _uiState.value.settings
        val current = _uiState.value.acState
        val label = "IR Test (${settings.selectedProfile.shortName} @ ${resolvedCarrierHz(settings)}Hz)"
        viewModelScope.launch {
            val frame = protocolEngine.encode(
                profile = settings.selectedProfile,
                state = current,
                actionType = CommandActionType.TEST_PROBE,
                displayUnit = settings.tempUnit,
                carrierHz = resolvedCarrierHz(settings),
            )
            transmitFrameInternal(frame, label, CommandActionType.TEST_PROBE)
        }
    }

    fun markVerificationStatus(itemId: String, status: VerificationStatus) {
        viewModelScope.launch {
            val updatedItems = _uiState.value.verificationItems.map { item ->
                if (item.id == itemId) {
                    item.copy(status = status, lastUpdatedMs = System.currentTimeMillis())
                } else item
            }
            _uiState.update { it.copy(verificationItems = updatedItems) }
            repository.saveVerificationMap(updatedItems.associate { it.id to it.status })
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val oldSettings = _uiState.value.settings
            var newSettings = transform(oldSettings)

            // Adjust bounds cleanly if profile switched
            if (newSettings.selectedProfile != oldSettings.selectedProfile) {
                val p = newSettings.selectedProfile
                newSettings = newSettings.copy(
                    minTempC = p.defaultMinTempC,
                    maxTempC = p.defaultMaxTempC,
                    customCarrierHz = p.defaultCarrierHz,
                    defaultTempC = newSettings.defaultTempC.coerceIn(p.defaultMinTempC, p.defaultMaxTempC),
                )
            }
            if (newSettings.minTempC >= newSettings.maxTempC) {
                newSettings = newSettings.copy(maxTempC = newSettings.minTempC + 1)
            }

            repository.saveSettings(newSettings)
            val currentAc = _uiState.value.acState
            val clampedAc = currentAc.copy(
                minTempC = newSettings.minTempC,
                maxTempC = newSettings.maxTempC,
                heatSupported = newSettings.heatSupported,
                targetTempC = currentAc.targetTempC.coerceIn(newSettings.minTempC, newSettings.maxTempC),
                mode = if (!newSettings.heatSupported && currentAc.mode == AcMode.HEAT) {
                    AcMode.AUTO
                } else currentAc.mode,
            )
            repository.saveAcState(clampedAc)

            _uiState.update {
                it.copy(
                    settings = newSettings,
                    acState = clampedAc,
                )
            }
        }
    }

    fun applyDefaultPresetToRemote() {
        val s = _uiState.value.settings
        val next = _uiState.value.acState.copy(
            isPowerOn = true,
            targetTempC = s.defaultTempC.coerceIn(s.minTempC, s.maxTempC),
            mode = if (!s.heatSupported && s.defaultMode == AcMode.HEAT) AcMode.AUTO else s.defaultMode,
            fanSpeed = s.defaultFanSpeed,
            minTempC = s.minTempC,
            maxTempC = s.maxTempC,
            heatSupported = s.heatSupported,
        )
        applyAndTransmit(next, CommandActionType.POWER_ON, "Apply Default Preset")
    }

    private fun applyAndTransmit(
        nextState: AcState,
        actionType: CommandActionType,
        actionLabel: String,
    ) {
        val now = System.currentTimeMillis()
        if (now - lastCommandDispatchMs < 110L) {
            return
        }
        lastCommandDispatchMs = now

        triggerButtonFeedback()
        _uiState.update { it.copy(acState = nextState) }

        viewModelScope.launch {
            repository.saveAcState(nextState)
        }

        viewModelScope.launch {
            val settings = _uiState.value.settings
            val frame = protocolEngine.encode(
                profile = settings.selectedProfile,
                state = nextState,
                actionType = actionType,
                displayUnit = settings.tempUnit,
                carrierHz = resolvedCarrierHz(settings),
            )
            transmitFrameInternal(frame, actionLabel, actionType)
        }
    }

    private suspend fun transmitFrameInternal(
        frame: ProtocolFrame,
        actionLabel: String,
        actionType: CommandActionType,
    ) {
        _uiState.update {
            it.copy(
                isTransmitting = true,
                lastFrame = frame,
            )
        }

        val repeats = _uiState.value.settings.repeatCount
        val result = irTransmitter.transmit(
            frequencyHz = frame.carrierFrequencyHz,
            patternMicros = frame.pulsePatternMicros,
            repeats = repeats,
        )

        val (status, statusText, errorDetail) = result.fold(
            onSuccess = { report ->
                Triple(
                    TransmissionStatus.TRANSMITTED,
                    "Transmitted $actionLabel (${report.actualFrequencyHz / 1000} kHz • ${report.framesSent} frame)",
                    null,
                )
            },
            onFailure = { err ->
                if (err is IrHardwareUnavailableException) {
                    Triple(
                        TransmissionStatus.ENCODED_ONLY,
                        "Encoded $actionLabel — NOT sent (No IR blaster on this phone)",
                        err.message,
                    )
                } else {
                    Triple(
                        TransmissionStatus.ERROR,
                        "Transmission error: ${err.message ?: "Unknown IR failure"}",
                        err.message,
                    )
                }
            },
        )

        val logEntry = TransmissionLogEntry(
            id = ++logSequence,
            timestampMillis = System.currentTimeMillis(),
            actionLabel = actionLabel,
            protocolName = frame.protocolName,
            carrierHz = frame.carrierFrequencyHz,
            hexBytes = frame.hexBytes,
            pulseCount = frame.pulsePatternMicros.size,
            status = status,
            errorDetail = errorDetail,
        )

        _uiState.update { current ->
            val updatedChecklist = current.verificationItems.map { item ->
                val matches = item.actionType == actionType
                if (matches && status == TransmissionStatus.TRANSMITTED &&
                    item.status == VerificationStatus.UNTESTED
                ) {
                    item.copy(
                        status = VerificationStatus.TRANSMITTED_AWAITING_CHECK,
                        lastHex = frame.hexBytes,
                        lastUpdatedMs = System.currentTimeMillis(),
                    )
                } else if (matches) {
                    item.copy(lastHex = frame.hexBytes)
                } else {
                    item
                }
            }
            current.copy(
                isTransmitting = false,
                lastTransmissionStatus = status,
                lastStatusMessage = statusText,
                transmissionPulseEpoch = current.transmissionPulseEpoch + 1L,
                transmissionLogs = (listOf(logEntry) + current.transmissionLogs).take(30),
                verificationItems = updatedChecklist,
            )
        }
    }

    private fun resolvedCarrierHz(settings: AppSettings): Int =
        if (settings.useAutoCarrierFrequency) {
            settings.selectedProfile.defaultCarrierHz
        } else {
            settings.customCarrierHz
        }

    private fun setStatusFeedback(message: String, status: TransmissionStatus) {
        _uiState.update {
            it.copy(
                lastStatusMessage = message,
                lastTransmissionStatus = status,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerButtonFeedback() {
        val settings = _uiState.value.settings
        val appContext = getApplication<Application>()

        if (settings.hapticFeedbackEnabled) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (vibrator?.hasVibrator() == true) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(
                            VibrationEffect.createOneShot(24L, VibrationEffect.DEFAULT_AMPLITUDE)
                        )
                    } else {
                        vibrator.vibrate(24L)
                    }
                }
            } catch (_: Throwable) {
                // Ignore vibration failures on devices without vibrator
            }
        }

        if (settings.buttonSoundEnabled) {
            try {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 28)
            } catch (_: Throwable) {
                // Ignore audio tone failures
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        }
    }
}
