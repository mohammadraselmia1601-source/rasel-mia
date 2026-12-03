package com.example

import com.example.ir.IrProtocolEngine
import com.example.ir.protocols.Coolix24Protocol
import com.example.ir.protocols.ElectraYkrT111EProtocol
import com.example.ir.protocols.Midea48Protocol
import com.example.model.AcMode
import com.example.model.AcState
import com.example.model.CommandActionType
import com.example.model.FanSpeed
import com.example.model.RemoteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IrProtocolEngineTest {

    private val engine = IrProtocolEngine()

    @Test
    fun `electra ykr-t-111e encodes 13 bytes with valid checksum and 212 pulses`() {
        val state = AcState(
            isPowerOn = true,
            targetTempC = 24,
            mode = AcMode.COOL,
            fanSpeed = FanSpeed.MEDIUM,
            swingVertical = true,
            turboEnabled = true,
        )
        val frame = engine.encode(
            profile = RemoteProfile.YKR_T_111E,
            state = state,
            actionType = CommandActionType.POWER_ON,
        )

        assertEquals(38_000, frame.carrierFrequencyHz)
        assertEquals(104, frame.bitCount)
        assertEquals(212, frame.pulsePatternMicros.size)
        assertTrue(frame.pulsePatternMicros.all { it > 0 })
        assertEquals(ElectraYkrT111EProtocol.HDR_MARK, frame.pulsePatternMicros[0])
        assertEquals(ElectraYkrT111EProtocol.HDR_SPACE, frame.pulsePatternMicros[1])

        val bytes = frame.hexBytes.split(" ").map { it.toInt(16) }
        assertEquals(13, bytes.size)
        assertEquals(0xC3, bytes[0])
        // Temp 24 - 8 = 16 -> 16 << 3 = 0x80; SwingV ON = 0 -> 0x80
        assertEquals(0x80, bytes[1])
        // Fan MED = 2 -> 2 << 5 = 0x40
        assertEquals(0x40, bytes[4])
        // Turbo bit 6 = 0x40
        assertEquals(0x40, bytes[5])
        // Mode COOL = 1 -> 1 << 5 = 0x20
        assertEquals(0x20, bytes[6])
        // Power ON = bit 5 -> 0x20
        assertEquals(0x20, bytes[9])
        // Sum of bytes 0..11 mod 256 == bytes[12]
        val expectedSum = bytes.subList(0, 12).sum() and 0xFF
        assertEquals(expectedSum, bytes[12])
    }

    @Test
    fun `midea 48-bit checksum matches verified official IRremoteESP8266 toggle frames`() {
        // SwingV: 0xA201FFFFFF7C
        assertEquals(
            0x7C,
            Midea48Protocol.calcChecksum(
                byteArrayOf(0xA2.toByte(), 0x01, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
            ),
        )
        // Eco: 0xA202FFFFFF7E
        assertEquals(
            0x7E,
            Midea48Protocol.calcChecksum(
                byteArrayOf(0xA2.toByte(), 0x02, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
            ),
        )
        // Light: 0xA208FFFFFF75
        assertEquals(
            0x75,
            Midea48Protocol.calcChecksum(
                byteArrayOf(0xA2.toByte(), 0x08, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
            ),
        )
        // Turbo: 0xA209FFFFFF74
        assertEquals(
            0x74,
            Midea48Protocol.calcChecksum(
                byteArrayOf(0xA2.toByte(), 0x09, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
            ),
        )
        // SelfClean: 0xA20DFFFFFF70
        assertEquals(
            0x70,
            Midea48Protocol.calcChecksum(
                byteArrayOf(0xA2.toByte(), 0x0D, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
            ),
        )
    }

    @Test
    fun `midea 48-bit state frame produces doubled 200-pulse transmission`() {
        val state = AcState(
            isPowerOn = true,
            targetTempC = 22,
            mode = AcMode.COOL,
            fanSpeed = FanSpeed.HIGH,
        )
        val frame = engine.encode(
            profile = RemoteProfile.MIDEA_48,
            state = state,
            actionType = CommandActionType.TEMP_DOWN,
        )
        assertEquals(48, frame.bitCount)
        assertEquals(200, frame.pulsePatternMicros.size)
        assertTrue(frame.pulsePatternMicros.all { it > 0 })
        val bytes = frame.hexBytes.split(" ").map { it.toInt(16) }
        assertEquals(6, bytes.size)
        assertEquals(0xA1, bytes[0])
    }

    @Test
    fun `coolix 24-bit encodes power off command 0xB27BE0 with bitwise complements`() {
        val frame = engine.encode(
            profile = RemoteProfile.COOLIX_24,
            state = AcState(isPowerOn = false),
            actionType = CommandActionType.POWER_OFF,
        )
        assertEquals("B2 7B E0", frame.hexBytes)
        // 6 wire bytes -> 2 + 6*16 + 2 = 100 pulses
        assertEquals(100, frame.pulsePatternMicros.size)
        assertTrue(frame.pulsePatternMicros.all { it > 0 })
        assertEquals(Coolix24Protocol.HDR_MARK, frame.pulsePatternMicros[0])
    }
}
