package com.example.ir.protocols

import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.CommandActionType
import com.example.model.FanSpeed
import com.example.model.ProtocolFrame
import com.example.model.RemoteProfile
import com.example.model.TempUnit

/**
 * Verified implementation of the Midea 48-bit (6-byte) AC IR protocol (IRMideaAC).
 *
 * Reference: IRremoteESP8266 ir_Midea.h / ir_Midea.cpp (crankyoldgit):
 * - Carrier: 38 kHz
 * - Timings (µs): HdrMark=4400, HdrSpace=4400, BitMark=560, OneSpace=1690, ZeroSpace=560
 * - Byte order on wire: MSB byte first (Byte 5 down to Byte 0), MSB bit first per byte
 * - Byte 5: Header (0b10100 << 3) | Type (1=Command, 2=Special, 4=FollowMe)
 * - Byte 4: Power(bit7) | Sleep(bit6) | 0(bit5) | Fan(bits 3..4) | Mode(bits 0..2)
 * - Byte 3: useFahrenheit(bit5) | Temp(bits 0..4, TempC - 17 or TempF - 62)
 * - Byte 2: BeepDisable(bit7) | OffTimer(bits 1..6, 0x3F=Off) | 0(bit0)  [0xFF when unused]
 * - Byte 1: disableSensor(bit7) | SensorTemp/OnTimer(bits 0..6)         [0xFF when unused]
 * - Byte 0: Sum = reverseBits((256 - sum_{i=1..5}(reverseBits(byte[i]))) & 0xFF)
 * - Special dedicated toggle codes (verified against checksum):
 *   SwingV=0xA201FFFFFF7C, Eco=0xA202FFFFFF7E, Light=0xA208FFFFFF75,
 *   Turbo=0xA209FFFFFF74, SelfClean=0xA20DFFFFFF70
 */
object Midea48Protocol {

    const val CARRIER_HZ = 38_000
    const val HDR_MARK = 4400
    const val HDR_SPACE = 4400
    const val BIT_MARK = 560
    const val ONE_SPACE = 1690
    const val ZERO_SPACE = 560
    const val FRAME_GAP = 5200

    private const val HEADER_COMMAND = 0xA1 // Header 0b10100 (bits 3..7) + Type 0b001 (Command)
    private const val HEADER_FOLLOW = 0xA4  // Header 0b10100 (bits 3..7) + Type 0b100 (FollowMe)

    // Verified 48-bit special toggle payloads (Byte5..Byte0)
    private val TOGGLE_SWING_V = byteArrayOf(0xA2.toByte(), 0x01, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x7C)
    private val TOGGLE_ECO = byteArrayOf(0xA2.toByte(), 0x02, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x7E)
    private val TOGGLE_LIGHT = byteArrayOf(0xA2.toByte(), 0x08, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x75)
    private val TOGGLE_TURBO = byteArrayOf(0xA2.toByte(), 0x09, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x74)
    private val TOGGLE_SELF_CLEAN = byteArrayOf(0xA2.toByte(), 0x0D, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x70)

    fun encode(
        state: AcState,
        actionType: CommandActionType,
        displayUnit: TempUnit = TempUnit.CELSIUS,
        carrierHz: Int = CARRIER_HZ,
    ): ProtocolFrame {
        val specialBytes = when (actionType) {
            CommandActionType.SWING_VERTICAL -> TOGGLE_SWING_V
            CommandActionType.ECO_TOGGLE -> TOGGLE_ECO
            CommandActionType.LED_DISPLAY_TOGGLE -> TOGGLE_LIGHT
            CommandActionType.TURBO_TOGGLE -> TOGGLE_TURBO
            CommandActionType.SELF_CLEAN_TOGGLE -> TOGGLE_SELF_CLEAN
            else -> null
        }

        if (specialBytes != null) {
            val pulses = buildDoubleFramePulses(specialBytes)
            return ProtocolFrame(
                profile = RemoteProfile.MIDEA_48,
                protocolName = "MIDEA_48 (Special Toggle)",
                carrierFrequencyHz = carrierHz,
                pulsePatternMicros = pulses,
                hexBytes = PulseBuilder.formatHex(specialBytes),
                checksumInfo = "Byte[0] = 0x%02X (bit-reversed complement sum)".format(specialBytes[5].toInt() and 0xFF),
                bitCount = 48,
                frameDurationMs = pulses.sumOf { it.toLong() } / 1000.0,
                notes = "Midea dedicated special command (${actionType.name}) sent with redundant repeat frame.",
                isSecondaryToggleCommand = true,
            )
        }

        // Standard 48-bit state frame: wireBytes[0] = Byte5 (MSB), wireBytes[5] = Byte0 (Sum)
        val wireBytes = ByteArray(6)
        val isFollowMe = state.iFeelEnabled && actionType == CommandActionType.I_FEEL_TOGGLE
        wireBytes[0] = (if (isFollowMe) HEADER_FOLLOW else HEADER_COMMAND).toByte()

        val resolvedMode = if (!state.heatSupported && state.mode == AcMode.HEAT) {
            AcMode.AUTO
        } else {
            state.mode
        }
        val modeBits = when (resolvedMode) {
            AcMode.COOL -> 0b000
            AcMode.DRY -> 0b001
            AcMode.AUTO -> 0b010
            AcMode.HEAT -> 0b011
            AcMode.FAN -> 0b100
        }
        val fanBits = when (state.fanSpeed) {
            FanSpeed.AUTO -> 0b00
            FanSpeed.LOW -> 0b01
            FanSpeed.MEDIUM -> 0b10
            FanSpeed.HIGH -> 0b11
        }
        val powerBit = if (state.isPowerOn) 1 else 0
        val sleepBit = if (state.sleepEnabled) 1 else 0
        wireBytes[1] = (
            (powerBit shl 7) or
                (sleepBit shl 6) or
                ((fanBits and 0x03) shl 3) or
                (modeBits and 0x07)
            ).toByte()

        val useF = displayUnit == TempUnit.FAHRENHEIT
        val tempValue = if (useF) {
            val f = ((state.targetTempC * 9) / 5) + 32
            (f.coerceIn(62, 86) - 62) and 0x1F
        } else {
            (state.targetTempC.coerceIn(17, 30) - 17) and 0x1F
        }
        val fBit = if (useF) 1 else 0
        wireBytes[2] = ((fBit shl 5) or tempValue).toByte()

        // Byte 2: OffTimer / BeepDisable (0xFF when unused)
        val offHalfHours = (state.nativeOffTimerMinutes / 30).coerceIn(0, 48)
        wireBytes[3] = if (state.nativeOffTimerMinutes > 0 && offHalfHours > 0) {
            // Bit 7 = BeepDisable (0 = beep enabled), Bits 1..6 = half-hours
            ((offHalfHours and 0x3F) shl 1).toByte()
        } else {
            0xFF.toByte()
        }

        // Byte 1: SensorTemp / OnTimer (0xFF when unused)
        val onHalfHours = (state.nativeOnTimerMinutes / 30).coerceIn(0, 48)
        wireBytes[4] = when {
            state.iFeelEnabled -> {
                // Bit 7 = disableSensor (0 = active), bits 0..6 = ambient C + 1
                (state.iFeelAmbientTempC.coerceIn(0, 50) + 1).toByte()
            }
            state.nativeOnTimerMinutes > 0 && onHalfHours > 0 -> {
                // Bit 7 = 1 (sensor disabled), bits 1..6 = OnTimer half-hours
                (0x80 or ((onHalfHours and 0x3F) shl 1)).toByte()
            }
            else -> 0xFF.toByte()
        }

        val checksum = calcChecksum(wireBytes)
        wireBytes[5] = checksum.toByte()

        val pulses = buildDoubleFramePulses(wireBytes)
        return ProtocolFrame(
            profile = RemoteProfile.MIDEA_48,
            protocolName = "MIDEA_48 (State Frame)",
            carrierFrequencyHz = carrierHz,
            pulsePatternMicros = pulses,
            hexBytes = PulseBuilder.formatHex(wireBytes),
            checksumInfo = "Sum = rev((256 - sum(rev(Byte[5..1]))) & 0xFF) = 0x%02X".format(checksum),
            bitCount = 48,
            frameDurationMs = pulses.sumOf { it.toLong() } / 1000.0,
            notes = "48-bit state frame + redundant repeat. Power=${state.isPowerOn}, Temp=${state.targetTempC}°C, Mode=${resolvedMode.label}.",
        )
    }

    /**
     * Computes Midea 48-bit checksum byte across wireBytes[0..4] (Bytes 5..1).
     * Verified against official toggles: 0xA201FFFFFF -> 0x7C, 0xA209FFFFFF -> 0x74, etc.
     */
    fun calcChecksum(wireBytes: ByteArray): Int {
        var sumRev = 0
        for (i in 0..4) {
            sumRev += PulseBuilder.reverseBits(wireBytes[i].toInt() and 0xFF)
        }
        val complement = (256 - (sumRev and 0xFF)) and 0xFF
        return PulseBuilder.reverseBits(complement)
    }

    private fun buildDoubleFramePulses(wireBytes: ByteArray): IntArray {
        val singleFrame = PulseBuilder.encodePulseDistanceBytes(
            bytes = wireBytes,
            hdrMark = HDR_MARK,
            hdrSpace = HDR_SPACE,
            bitMark = BIT_MARK,
            oneSpace = ONE_SPACE,
            zeroSpace = ZERO_SPACE,
            lsbFirst = false,
            trailingSpace = FRAME_GAP,
        )
        // Standard Midea transmits the 48-bit frame twice back-to-back
        val doubled = IntArray(singleFrame.size * 2)
        singleFrame.copyInto(doubled, 0)
        singleFrame.copyInto(doubled, singleFrame.size)
        return doubled
    }
}
