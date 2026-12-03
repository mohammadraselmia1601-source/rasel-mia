package com.example.model

enum class RemoteProfile(
    val id: String,
    val displayName: String,
    val shortName: String,
    val protocolFamily: String,
    val defaultCarrierHz: Int,
    val defaultMinTempC: Int,
    val defaultMaxTempC: Int,
    val supportsHeatDefault: Boolean,
    val supportsHorizontalSwing: Boolean,
    val supportsTurbo: Boolean,
    val supportsEco: Boolean,
    val supportsSleep: Boolean,
    val supportsLedDisplay: Boolean,
    val supportsHealth: Boolean,
    val supportsIFeel: Boolean,
    val supportsSelfClean: Boolean,
    val supportsNativeTimer: Boolean,
    val description: String,
) {
    YKR_T_111E(
        id = "ykr_t_111e",
        displayName = "Midea / AUX YKR-T/111E (Electra 104-bit)",
        shortName = "YKR-T/111E",
        protocolFamily = "ELECTRA_AC (13-byte LSB-first)",
        defaultCarrierHz = 38000,
        defaultMinTempC = 16,
        defaultMaxTempC = 32,
        supportsHeatDefault = true,
        supportsHorizontalSwing = true,
        supportsTurbo = true,
        supportsEco = true,
        supportsSleep = false,
        supportsLedDisplay = true,
        supportsHealth = false,
        supportsIFeel = true,
        supportsSelfClean = true,
        supportsNativeTimer = false,
        description = "Matches physical YKR-T/111E remotes (AUX/Electra OEM protocol). Note: Sleep, Health, and native IR timer bits are unconfirmed in public ELECTRA_AC specs; app-managed timer is provided.",
    ),
    MIDEA_48(
        id = "midea_48",
        displayName = "Midea Native 48-bit (RG57 / Split AC)",
        shortName = "Midea 48-bit",
        protocolFamily = "MIDEA_48 (6-byte MSB + reversed checksum)",
        defaultCarrierHz = 38000,
        defaultMinTempC = 17,
        defaultMaxTempC = 30,
        supportsHeatDefault = true,
        supportsHorizontalSwing = false,
        supportsTurbo = true,
        supportsEco = true,
        supportsSleep = true,
        supportsLedDisplay = true,
        supportsHealth = false,
        supportsIFeel = true,
        supportsSelfClean = true,
        supportsNativeTimer = true,
        description = "Standard genuine Midea 48-bit protocol (IRMideaAC). Supports native half-hour ON/OFF IR timers, Follow-Me (iFeel), Sleep, and dedicated special toggles.",
    ),
    COOLIX_24(
        id = "coolix_24",
        displayName = "Midea OEM / Coolix 24-bit (R51M / RG51)",
        shortName = "Coolix 24-bit",
        protocolFamily = "COOLIX_24 (3-byte + bitwise complement)",
        defaultCarrierHz = 38000,
        defaultMinTempC = 17,
        defaultMaxTempC = 30,
        supportsHeatDefault = true,
        supportsHorizontalSwing = false,
        supportsTurbo = true,
        supportsEco = false,
        supportsSleep = true,
        supportsLedDisplay = true,
        supportsHealth = false,
        supportsIFeel = false,
        supportsSelfClean = true,
        supportsNativeTimer = false,
        description = "Legacy Midea OEM 24-bit byte-inverted protocol (IRCoolixAC). Used by older Midea, Comfee, Beko, and Carrier split units.",
    );

    companion object {
        fun fromId(id: String?): RemoteProfile =
            entries.firstOrNull { it.id == id } ?: YKR_T_111E
    }
}

enum class AcMode(val label: String) {
    AUTO("AUTO"),
    COOL("COOL"),
    DRY("DRY"),
    FAN("FAN"),
    HEAT("HEAT");

    fun next(includeHeat: Boolean): AcMode {
        val supported = if (includeHeat) entries else entries.filter { it != HEAT }
        val index = supported.indexOf(this)
        return supported[(index + 1) % supported.size]
    }
}

enum class FanSpeed(val label: String) {
    AUTO("AUTO"),
    LOW("LOW"),
    MEDIUM("MED"),
    HIGH("HIGH");

    fun next(): FanSpeed {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class TempUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F"),
}

enum class IrCompatibilityStatus {
    READY,
    NO_IR_HARDWARE,
    UNSUPPORTED_FREQUENCY,
    SERVICE_ERROR,
}

enum class TransmissionStatus(val label: String) {
    IDLE("Ready"),
    ENCODED_ONLY("Encoded Only (No IR Blaster)"),
    TRANSMITTED("Transmitted to IR Blaster"),
    VERIFIED_ON_AC("Verified on AC"),
    ERROR("Transmission Error"),
}

enum class VerificationStatus(val label: String) {
    UNTESTED("Untested"),
    TRANSMITTED_AWAITING_CHECK("Sent — Awaiting AC Check"),
    VERIFIED_WORKING("Verified on AC"),
    FAILED_NO_RESPONSE("No AC Response"),
}

enum class CommandActionType {
    POWER_ON,
    POWER_OFF,
    TEMP_UP,
    TEMP_DOWN,
    MODE_CHANGE,
    FAN_CHANGE,
    SWING_VERTICAL,
    SWING_HORIZONTAL,
    TURBO_TOGGLE,
    ECO_TOGGLE,
    SLEEP_TOGGLE,
    LED_DISPLAY_TOGGLE,
    I_FEEL_TOGGLE,
    SELF_CLEAN_TOGGLE,
    NATIVE_TIMER_SET,
    TEST_PROBE,
}

data class AcState(
    val isPowerOn: Boolean = false,
    val targetTempC: Int = 24,
    val mode: AcMode = AcMode.COOL,
    val fanSpeed: FanSpeed = FanSpeed.AUTO,
    val swingVertical: Boolean = false,
    val swingHorizontal: Boolean = false,
    val turboEnabled: Boolean = false,
    val ecoEnabled: Boolean = false,
    val sleepEnabled: Boolean = false,
    val ledDisplayOn: Boolean = true,
    val iFeelEnabled: Boolean = false,
    val iFeelAmbientTempC: Int = 25,
    val selfCleanEnabled: Boolean = false,
    val nativeOnTimerMinutes: Int = 0,
    val nativeOffTimerMinutes: Int = 0,
    val minTempC: Int = 16,
    val maxTempC: Int = 32,
    val heatSupported: Boolean = true,
) {
    fun clampedTemp(tempC: Int): Int = tempC.coerceIn(minTempC, maxTempC)
}

data class ProtocolFrame(
    val profile: RemoteProfile,
    val protocolName: String,
    val carrierFrequencyHz: Int,
    val pulsePatternMicros: IntArray,
    val hexBytes: String,
    val checksumInfo: String,
    val bitCount: Int,
    val frameDurationMs: Double,
    val notes: String,
    val isSecondaryToggleCommand: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ProtocolFrame) return false
        return profile == other.profile &&
            protocolName == other.protocolName &&
            carrierFrequencyHz == other.carrierFrequencyHz &&
            pulsePatternMicros.contentEquals(other.pulsePatternMicros) &&
            hexBytes == other.hexBytes &&
            checksumInfo == other.checksumInfo &&
            bitCount == other.bitCount &&
            isSecondaryToggleCommand == other.isSecondaryToggleCommand
    }

    override fun hashCode(): Int {
        var result = profile.hashCode()
        result = 31 * result + protocolName.hashCode()
        result = 31 * result + carrierFrequencyHz
        result = 31 * result + pulsePatternMicros.contentHashCode()
        result = 31 * result + hexBytes.hashCode()
        result = 31 * result + checksumInfo.hashCode()
        result = 31 * result + bitCount
        result = 31 * result + isSecondaryToggleCommand.hashCode()
        return result
    }
}

data class IrHardwareInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val hasConsumerIrFeature: Boolean,
    val hasIrEmitter: Boolean,
    val supportedFrequenciesHz: List<IntRange>,
    val compatibilityStatus: IrCompatibilityStatus,
    val statusSummary: String,
    val externalAdapterArchitectureNote: String,
)

data class TransmissionLogEntry(
    val id: Long,
    val timestampMillis: Long,
    val actionLabel: String,
    val protocolName: String,
    val carrierHz: Int,
    val hexBytes: String,
    val pulseCount: Int,
    val status: TransmissionStatus,
    val errorDetail: String? = null,
)

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark Navy"),
    LIGHT("Light"),
}

data class AppSettings(
    val selectedProfile: RemoteProfile = RemoteProfile.YKR_T_111E,
    val customCarrierHz: Int = 38000,
    val useAutoCarrierFrequency: Boolean = true,
    val repeatCount: Int = 0,
    val defaultTempC: Int = 24,
    val defaultMode: AcMode = AcMode.COOL,
    val defaultFanSpeed: FanSpeed = FanSpeed.AUTO,
    val minTempC: Int = 16,
    val maxTempC: Int = 32,
    val heatSupported: Boolean = true,
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val hapticFeedbackEnabled: Boolean = true,
    val buttonSoundEnabled: Boolean = false,
    val confirmAdvancedActions: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
)

data class AppTimerState(
    val targetAction: AppTimerAction = AppTimerAction.TURN_OFF,
    val totalMinutes: Int = 0,
    val remainingSeconds: Long = 0L,
    val isRunning: Boolean = false,
)

enum class AppTimerAction(val label: String) {
    TURN_ON("Power ON"),
    TURN_OFF("Power OFF"),
}

data class VerificationItem(
    val id: String,
    val title: String,
    val actionType: CommandActionType,
    val status: VerificationStatus = VerificationStatus.UNTESTED,
    val lastHex: String = "",
    val lastUpdatedMs: Long = 0L,
)
