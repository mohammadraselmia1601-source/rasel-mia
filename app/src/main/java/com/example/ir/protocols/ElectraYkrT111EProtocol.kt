package com.example.ir.protocols

import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.CommandActionType
import com.example.model.FanSpeed
import com.example.model.ProtocolFrame
import com.example.model.RemoteProfile

/**
 * Verified implementation of the Electra / AUX YKR-T/111E (ELECTRA_AC) 13-byte (104-bit) protocol.
 *
 * Reference: IRremoteESP8266 ir_Electra.h / ir_Electra.cpp (crankyoldgit):
 * - Carrier: 38 kHz
 * - Bit order: LSB-first per byte
 * - Timings (µs): HdrMark=9166, HdrSpace=4470, BitMark=646, OneSpace=1647, ZeroSpace=547
 * - Byte 0: 0xC3
 * - Byte 1: bits 0..2 = SwingV (0b000=On, 0b111=Off), bits 3..7 = Temp - 8 (16..32°C)
 * - Byte 2: bits 5..7 = SwingH (0b000=On, 0b111=Off)
 * - Byte 3: bit 6 = SensorUpdate
 * - Byte 4: bits 5..7 = Fan (5=Auto, 3=Low, 2=Med, 1=High)
 * - Byte 5: bit 6 = Turbo, bit 7 = Quiet/Eco
 * - Byte 6: bit 3 = IFeel, bits 5..7 = Mode (0=Auto, 1=Cool, 2=Dry, 4=Heat, 6=Fan)
 * - Byte 7: SensorTemp (ambient °C, 0..50)
 * - Byte 9: bit 2 = Clean, bit 5 = Power (1=On, 0=Off)
 * - Byte 11: LightToggle (0x15=Toggle/On, 0x08=Off/NoChange)
 * - Byte 12: Sum = sumBytes(bytes[0..11]) & 0xFF
 */
object ElectraYkrT111EProtocol {

    const val CARRIER_HZ = 38_000
    const val HDR_MARK = 9166
    const val HDR_SPACE = 4470
    const val BIT_MARK = 646
    const val ONE_SPACE = 1647
    const val ZERO_SPACE = 547
    const val MESSAGE_GAP = 10_000

    private const val HEADER_BYTE_0 = 0xC3
    private const val TEMP_DELTA = 8
    private const val SWING_ON = 0b000
    private const val SWING_OFF = 0b111
    private const val LIGHT_TOGGLE_ON = 0x15
    private const val LIGHT_TOGGLE_OFF = 0x08

    fun encode(
        state: AcState,
        actionType: CommandActionType,
        carrierHz: Int = CARRIER_HZ,
    ): ProtocolFrame {
        val raw = ByteArray(13)
        raw[0] = HEADER_BYTE_0.toByte()

        val clampedTemp = state.targetTempC.coerceIn(16, 32)
        val encodedTemp = (clampedTemp - TEMP_DELTA) and 0x1F
        val swingV = if (state.swingVertical) SWING_ON else SWING_OFF
        raw[1] = ((encodedTemp shl 3) or (swingV and 0x07)).toByte()

        val swingH = if (state.swingHorizontal) SWING_ON else SWING_OFF
        raw[2] = ((swingH and 0x07) shl 5).toByte()

        val sensorUpdate = if (state.iFeelEnabled && actionType == CommandActionType.I_FEEL_TOGGLE) 1 else 0
        raw[3] = ((sensorUpdate and 0x01) shl 6).toByte()

        val fanBits = when (state.fanSpeed) {
            FanSpeed.AUTO -> 0b101
            FanSpeed.LOW -> 0b011
            FanSpeed.MEDIUM -> 0b010
            FanSpeed.HIGH -> 0b001
        }
        raw[4] = ((fanBits and 0x07) shl 5).toByte()

        val turboBit = if (state.turboEnabled) 1 else 0
        val ecoQuietBit = if (state.ecoEnabled) 1 else 0
        raw[5] = ((ecoQuietBit shl 7) or (turboBit shl 6)).toByte()

        val resolvedMode = if (!state.heatSupported && state.mode == AcMode.HEAT) {
            AcMode.AUTO
        } else {
            state.mode
        }
        val modeBits = when (resolvedMode) {
            AcMode.AUTO -> 0b000
            AcMode.COOL -> 0b001
            AcMode.DRY -> 0b010
            AcMode.HEAT -> 0b100
            AcMode.FAN -> 0b110
        }
        val iFeelBit = if (state.iFeelEnabled) 1 else 0
        raw[6] = (((modeBits and 0x07) shl 5) or (iFeelBit shl 3)).toByte()

        val sensorTemp = if (state.iFeelEnabled) state.iFeelAmbientTempC.coerceIn(0, 50) else 0
        raw[7] = (sensorTemp and 0xFF).toByte()

        raw[8] = 0x00

        val cleanBit = if (state.selfCleanEnabled) 1 else 0
        val powerBit = if (state.isPowerOn) 1 else 0
        raw[9] = ((powerBit shl 5) or (cleanBit shl 2)).toByte()

        raw[10] = 0x00

        raw[11] = if (actionType == CommandActionType.LED_DISPLAY_TOGGLE || !state.ledDisplayOn) {
            LIGHT_TOGGLE_ON.toByte()
        } else {
            LIGHT_TOGGLE_OFF.toByte()
        }

        val checksum = calcChecksum(raw)
        raw[12] = checksum.toByte()

        val pulses = PulseBuilder.encodePulseDistanceBytes(
            bytes = raw,
            hdrMark = HDR_MARK,
            hdrSpace = HDR_SPACE,
            bitMark = BIT_MARK,
            oneSpace = ONE_SPACE,
            zeroSpace = ZERO_SPACE,
            lsbFirst = true,
            trailingSpace = MESSAGE_GAP,
        )

        val durationMs = pulses.sumOf { it.toLong() } / 1000.0
        return ProtocolFrame(
            profile = RemoteProfile.YKR_T_111E,
            protocolName = "ELECTRA_AC (YKR-T/111E)",
            carrierFrequencyHz = carrierHz,
            pulsePatternMicros = pulses,
            hexBytes = PulseBuilder.formatHex(raw),
            checksumInfo = "Byte[12] = sum(Byte[0..11]) & 0xFF = 0x%02X".format(checksum),
            bitCount = 104,
            frameDurationMs = durationMs,
            notes = "13-byte LSB-first state frame. Power=${state.isPowerOn}, Temp=${clampedTemp}°C, Mode=${resolvedMode.label}, Fan=${state.fanSpeed.label}.",
        )
    }

    fun calcChecksum(state: ByteArray): Int {
        var sum = 0
        for (i in 0 until (state.size - 1)) {
            sum += state[i].toInt() and 0xFF
        }
        return sum and 0xFF
    }
}
