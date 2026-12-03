package com.example.ir.protocols

/**
 * Utility for building valid Android ConsumerIrManager alternating [mark, space, mark, space, ...]
 * microsecond pulse arrays with exact bit-level ordering.
 */
object PulseBuilder {

    fun encodePulseDistanceBytes(
        bytes: ByteArray,
        hdrMark: Int,
        hdrSpace: Int,
        bitMark: Int,
        oneSpace: Int,
        zeroSpace: Int,
        lsbFirst: Boolean,
        trailingSpace: Int = 5_000,
    ): IntArray {
        // Header (2) + 8 bits * 2 per byte + stop mark (1) + trailing space (1)
        val pulses = ArrayList<Int>(2 + bytes.size * 16 + 2)
        pulses.add(hdrMark)
        pulses.add(hdrSpace)

        for (b in bytes) {
            val value = b.toInt() and 0xFF
            for (bitIdx in 0..7) {
                val shift = if (lsbFirst) bitIdx else (7 - bitIdx)
                val isOne = ((value shr shift) and 1) == 1
                pulses.add(bitMark)
                pulses.add(if (isOne) oneSpace else zeroSpace)
            }
        }

        pulses.add(bitMark)
        pulses.add(trailingSpace)
        return pulses.toIntArray()
    }

    fun formatHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    fun reverseBits(byteVal: Int): Int {
        var b = byteVal and 0xFF
        var rev = 0
        for (i in 0..7) {
            rev = (rev shl 1) or (b and 1)
            b = b shr 1
        }
        return rev and 0xFF
    }
}
