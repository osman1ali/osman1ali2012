package com.panasonic.rxed50remote.ir

/**
 * Panasonic (Matsushita) Kaseikyo 48-bit IR protocol encoder.
 *
 * Frame layout (6 bytes, LSB-first per byte):
 *  - Byte 0: 0x02 (Manufacturer ID LSB)
 *  - Byte 1: 0x20 (Manufacturer ID MSB)
 *  - Byte 2: 0xE0 | (subdevice & 0x0F) (Vendor parity + subdevice)
 *  - Byte 3: device (0xA0 = 160 for Panasonic Audio/Stereo)
 *  - Byte 4: command (function code)
 *  - Byte 5: byte2 ^ byte3 ^ byte4 (XOR checksum)
 *
 * Timing (T = 432 us, carrier = 36,700 Hz):
 *  - Header: 3456 us mark, 1728 us space
 *  - Bit 0:  432 us mark,  432 us space
 *  - Bit 1:  432 us mark, 1296 us space
 *  - Stop:   432 us mark
 */
object KaseikyoProtocol {

    const val CARRIER_FREQUENCY_HZ = 36700
    private const val T = 432
    private const val HEADER_MARK = 8 * T   // 3456 us
    private const val HEADER_SPACE = 4 * T  // 1728 us
    private const val BIT_MARK = T          // 432 us
    private const val ZERO_SPACE = T        // 432 us
    private const val ONE_SPACE = 3 * T     // 1296 us
    private const val FRAME_GAP = 74000     // 74 ms between repeats

    fun buildFrameBytes(device: Int, subdevice: Int, command: Int): IntArray {
        val b0 = 0x02
        val b1 = 0x20
        val b2 = 0xE0 or (subdevice and 0x0F)
        val b3 = device and 0xFF
        val b4 = command and 0xFF
        val b5 = (b2 xor b3 xor b4) and 0xFF
        return intArrayOf(b0, b1, b2, b3, b4, b5)
    }

    fun formatHex(device: Int, subdevice: Int, command: Int): String {
        val bytes = buildFrameBytes(device, subdevice, command)
        return bytes.joinToString(" ") { "%02X".format(it) }
    }

    /**
     * Encodes the 48-bit Kaseikyo frame into alternating mark/space durations in microseconds.
     * @param repeats Number of times to transmit the frame (2 is standard for reliable reception).
     */
    fun encodeMicros(
        device: Int,
        subdevice: Int,
        command: Int,
        repeats: Int = 2
    ): IntArray {
        val bytes = buildFrameBytes(device, subdevice, command)
        // Each repeat: 2 (header) + 48*2 (bits) + 2 (stop mark + gap) = 100 ints
        val result = IntArray(repeats * 100)
        var idx = 0

        repeat(repeats) { r ->
            result[idx++] = HEADER_MARK
            result[idx++] = HEADER_SPACE

            for (byteVal in bytes) {
                for (bit in 0 until 8) {
                    val isOne = ((byteVal shr bit) and 1) == 1
                    result[idx++] = BIT_MARK
                    result[idx++] = if (isOne) ONE_SPACE else ZERO_SPACE
                }
            }

            result[idx++] = BIT_MARK
            result[idx++] = if (r < repeats - 1) FRAME_GAP else 10000
        }

        return result
    }
}
