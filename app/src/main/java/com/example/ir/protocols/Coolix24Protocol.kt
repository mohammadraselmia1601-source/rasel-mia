package com.example.ir.protocols

import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.CommandActionType
import com.example.model.FanSpeed
import com.example.model.ProtocolFrame
import com.example.model.RemoteProfile

/**
 * Verified implementation of the Coolix 24-bit byte-complemented protocol (IRCoolixAC),
 * used by many legacy Midea OEM units (R51M, RG51, Comfee, Beko, Carrier).
 *
 * Reference: IRremoteESP8266 ir_Coolix.h / ir_Coolix.cpp (crankyoldgit):
 * - Carrier: 38 kHz
 * - Timings (µs): Tick=276, HdrMark=4692, HdrSpace=4416, BitMark=552, OneSpace=1656, ZeroSpace=552, MinGap=5244
 * - Wire format: MSB byte first; each of the 3 bytes is sent normal (MSB-first),
 *   immediately followed by its bitwise inverse (~byte & 0xFF), producing 48 bits on wire.
 */
object Coolix24Protocol {

    const val CARRIER_HZ = 38_000
    const val HDR_MARK = 4692
    const val HDR_SPACE = 4416
    const val BIT_MARK = 552
    const val ONE_SPACE = 1656
    const val ZERO_SPACE = 552
    const val MIN_GAP = 5244

    private val TEMP_MAP = intArrayOf(
        0b0000, // 17C
        0b0001, // 18C
        0b0011, // 19C
        0b0010, // 20C
        0b0110, // 21C
        0b0111, // 22C
        0b0101, // 23C
        0b0100, // 24C
        0b1100, // 25C
        0b1101, // 26C
        0b1001, // 27C
        0b1000, // 28C
        0b1010, // 29C
        0b1011, // 30C
    )

    private const val CMD_OFF = 0xB27BE0
    private const val CMD_SWING = 0xB26BE0
    private const val CMD_TURBO = 0xB5F5A2
    private const val CMD_LED = 0xB5F5A5
    private const val CMD_CLEAN = 0xB5F5AA
    private const val CMD_SLEEP = 0xB2E003
    private const val FAN_TEMP_CODE = 0b1110

    fun encode(
        state: AcState,
        actionType: CommandActionType,
        carrierHz: Int = CARRIER_HZ,
    ): ProtocolFrame {
        val raw24: Int = when {
            !state.isPowerOn -> CMD_OFF
            actionType == CommandActionType.SWING_VERTICAL -> CMD_SWING
            actionType == CommandActionType.TURBO_TOGGLE -> CMD_TURBO
            actionType == CommandActionType.LED_DISPLAY_TOGGLE -> CMD_LED
            actionType == CommandActionType.SELF_CLEAN_TOGGLE -> CMD_CLEAN
            actionType == CommandActionType.SLEEP_TOGGLE -> CMD_SLEEP
            else -> buildStateWord(state)
        }

        val logicalBytes = byteArrayOf(
            ((raw24 shr 16) and 0xFF).toByte(),
            ((raw24 shr 8) and 0xFF).toByte(),
            (raw24 and 0xFF).toByte(),
        )
        // Expand each byte to [byte, ~byte] for wire transmission
        val wireBytes = ByteArray(6)
        for (i in 0..2) {
            val b = logicalBytes[i].toInt() and 0xFF
            wireBytes[i * 2] = b.toByte()
            wireBytes[i * 2 + 1] = (b xor 0xFF).toByte()
        }

        val pulses = PulseBuilder.encodePulseDistanceBytes(
            bytes = wireBytes,
            hdrMark = HDR_MARK,
            hdrSpace = HDR_SPACE,
            bitMark = BIT_MARK,
            oneSpace = ONE_SPACE,
            zeroSpace = ZERO_SPACE,
            lsbFirst = false,
            trailingSpace = MIN_GAP,
        )

        return ProtocolFrame(
            profile = RemoteProfile.COOLIX_24,
            protocolName = "COOLIX_24 (R51M / Midea OEM)",
            carrierFrequencyHz = carrierHz,
            pulsePatternMicros = pulses,
            hexBytes = PulseBuilder.formatHex(logicalBytes),
            checksumInfo = "Wire bytes complemented per byte: ${PulseBuilder.formatHex(wireBytes)}",
            bitCount = 48,
            frameDurationMs = pulses.sumOf { it.toLong() } / 1000.0,
            notes = "24-bit Coolix word (0x%06X) sent as 6 complemented bytes.".format(raw24),
            isSecondaryToggleCommand = actionType in setOf(
                CommandActionType.SWING_VERTICAL,
                CommandActionType.TURBO_TOGGLE,
                CommandActionType.LED_DISPLAY_TOGGLE,
                CommandActionType.SELF_CLEAN_TOGGLE,
                CommandActionType.SLEEP_TOGGLE,
            ),
        )
    }

    private fun buildStateWord(state: AcState): Int {
        val resolvedMode = if (!state.heatSupported && state.mode == AcMode.HEAT) {
            AcMode.AUTO
        } else {
            state.mode
        }
        val fanBits = when {
            resolvedMode == AcMode.DRY || resolvedMode == AcMode.AUTO -> 0b000
            else -> when (state.fanSpeed) {
                FanSpeed.AUTO -> 0b101
                FanSpeed.LOW -> 0b100
                FanSpeed.MEDIUM -> 0b010
                FanSpeed.HIGH -> 0b001
            }
        }
        val modeBits = when (resolvedMode) {
            AcMode.COOL -> 0b00
            AcMode.DRY -> 0b01
            AcMode.AUTO -> 0b10
            AcMode.HEAT -> 0b11
            AcMode.FAN -> 0b00 // Fan-only uses Temp=FAN_TEMP_CODE with Cool/Auto base
        }
        val tempBits = if (resolvedMode == AcMode.FAN) {
            FAN_TEMP_CODE
        } else {
            val idx = (state.targetTempC.coerceIn(17, 30) - 17)
            TEMP_MAP[idx]
        }

        // Byte 2: 0xB2
        val byte2 = 0xB2
        // Byte 1: Fan (bits 5..7) | SensorTemp ignore (0b11111 in bits 0..4)
        val byte1 = ((fanBits and 0x07) shl 5) or 0b11111
        // Byte 0: Temp (bits 4..7) | Mode (bits 2..3) | ZoneFollow1 (0) | 0
        val byte0 = ((tempBits and 0x0F) shl 4) or ((modeBits and 0x03) shl 2)

        return (byte2 shl 16) or (byte1 shl 8) or byte0
    }
}
