package app.shilex.android.power

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.min

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L, Versions 1..6).
 * Generates real, scannable QR codes offline with zero external dependencies.
 * Supports up to 134 UTF-8 bytes.
 */
object QrGenerator {
    // Version capacity (Byte mode, EC Level L): Pair(dataCodewords, ecCodewordsPerBlock)
    private val VERSION_SPECS = mapOf(
        1 to (19 to 7),   // 21x21, max 17 bytes
        2 to (34 to 10),  // 25x25, max 32 bytes
        3 to (55 to 15),  // 29x29, max 53 bytes
        4 to (80 to 20),  // 33x33, max 78 bytes
        5 to (108 to 26), // 37x37, max 106 bytes
        6 to (136 to 18), // 41x41, 2 blocks of (68 data, 18 ec), max 134 bytes
    )

    private val ALIGN_POS = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34),
    )

    // Precomputed format info bits for EC Level L (01) and Mask 0..7 with BCH + XOR 0x5412
    private val FORMAT_INFO_L = intArrayOf(
        0x77C4, 0x72F3, 0x7DAA, 0x789D, 0x662F, 0x6318, 0x6C41, 0x6976,
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) GF_EXP[i] = GF_EXP[i - 255]
    }

    fun encode(text: String, pixelSize: Int = 512): Bitmap? {
        val raw = text.toByteArray(Charsets.UTF_8)
        if (raw.isEmpty() || raw.size > 134) return null
        val version = when {
            raw.size <= 17 -> 1
            raw.size <= 32 -> 2
            raw.size <= 53 -> 3
            raw.size <= 78 -> 4
            raw.size <= 106 -> 5
            else -> 6
        }
        val (totalDataCw, ecCwPerBlock) = VERSION_SPECS.getValue(version)
        val size = 17 + version * 4

        val bits = BitBuffer()
        bits.append(0b0100, 4) // Byte mode
        bits.append(raw.size, 8) // Char count (8 bits for versions 1-9)
        raw.forEach { bits.append(it.toInt() and 0xFF, 8) }

        val capacityBits = totalDataCw * 8
        bits.append(0, min(4, capacityBits - bits.size))
        while (bits.size % 8 != 0) bits.append(0, 1)
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < capacityBits) {
            bits.append(padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataBytes = bits.toBytes()
        val finalCodewords = if (version == 6) {
            // 2 interleaved blocks of 68 data + 18 EC
            val b1 = dataBytes.copyOfRange(0, 68)
            val b2 = dataBytes.copyOfRange(68, 136)
            val e1 = reedSolomonEc(b1, ecCwPerBlock)
            val e2 = reedSolomonEc(b2, ecCwPerBlock)
            val out = IntArray(136 + 36)
            var p = 0
            for (i in 0 until 68) {
                out[p++] = b1[i]
                out[p++] = b2[i]
            }
            for (i in 0 until ecCwPerBlock) {
                out[p++] = e1[i]
                out[p++] = e2[i]
            }
            out
        } else {
            val ec = reedSolomonEc(dataBytes, ecCwPerBlock)
            IntArray(dataBytes.size + ec.size) { i ->
                if (i < dataBytes.size) dataBytes[i] else ec[i - dataBytes.size]
            }
        }

        val matrix = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        // Finder patterns + separators
        drawFinder(matrix, reserved, 0, 0)
        drawFinder(matrix, reserved, size - 7, 0)
        drawFinder(matrix, reserved, 0, size - 7)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            matrix[6][i] = dark; reserved[6][i] = true
            matrix[i][6] = dark; reserved[i][6] = true
        }

        // Alignment patterns
        val align = ALIGN_POS.getValue(version)
        for (r in align) {
            for (c in align) {
                if ((r == 6 && c == 6) || (r == 6 && c == size - 7) || (r == size - 7 && c == 6)) continue
                drawAlignment(matrix, reserved, r, c)
            }
        }

        // Reserve format areas + dark module
        for (i in 0..8) {
            if (i < size) {
                reserved[8][i] = true
                reserved[i][8] = true
            }
        }
        for (i in 0..7) {
            reserved[8][size - 1 - i] = true
            reserved[size - 1 - i][8] = true
        }
        matrix[size - 8][8] = true
        reserved[size - 8][8] = true

        // Place data bits (zigzag)
        val dataBits = BitBuffer().apply {
            finalCodewords.forEach { append(it, 8) }
        }
        var bitIdx = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!reserved[row][c]) {
                        val bit = if (bitIdx < dataBits.size) dataBits[bitIdx++] else false
                        matrix[row][c] = bit
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Apply Mask 0: (row + col) % 2 == 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!reserved[r][c] && (r + c) % 2 == 0) {
                    matrix[r][c] = !matrix[r][c]
                }
            }
        }

        // Write format info for Mask 0, EC Level L
        val fmt = FORMAT_INFO_L[0]
        for (i in 0..5) setFormatBit(matrix, i, 8, (fmt shr i) and 1 == 1)
        setFormatBit(matrix, 7, 8, (fmt shr 6) and 1 == 1)
        setFormatBit(matrix, 8, 8, (fmt shr 7) and 1 == 1)
        setFormatBit(matrix, 8, 7, (fmt shr 8) and 1 == 1)
        for (i in 9..14) setFormatBit(matrix, 8, 14 - i, (fmt shr i) and 1 == 1)

        for (i in 0..7) setFormatBit(matrix, 8, size - 1 - i, (fmt shr i) and 1 == 1)
        for (i in 8..14) setFormatBit(matrix, size - 15 + i, 8, (fmt shr i) and 1 == 1)

        // Render to Bitmap with 4-module quiet zone
        val quiet = 4
        val totalModules = size + quiet * 2
        val scale = (pixelSize / totalModules).coerceAtLeast(4)
        val bmpSize = totalModules * scale
        val bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val pixels = IntArray(bmpSize * bmpSize) { Color.WHITE }
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (matrix[r][c]) {
                    val y0 = (r + quiet) * scale
                    val x0 = (c + quiet) * scale
                    for (dy in 0 until scale) {
                        val rowOff = (y0 + dy) * bmpSize + x0
                        for (dx in 0 until scale) pixels[rowOff + dx] = Color.BLACK
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, bmpSize, 0, 0, bmpSize, bmpSize)
        return bmp
    }

    private fun setFormatBit(m: Array<BooleanArray>, r: Int, c: Int, dark: Boolean) {
        m[r][c] = dark
    }

    private fun drawFinder(m: Array<BooleanArray>, res: Array<BooleanArray>, r0: Int, c0: Int) {
        val n = m.size
        for (dr in -1..7) {
            for (dc in -1..7) {
                val r = r0 + dr
                val c = c0 + dc
                if (r !in 0 until n || c !in 0 until n) continue
                val inBox = dr in 0..6 && dc in 0..6
                val dark = inBox && (
                    dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                        (dr in 2..4 && dc in 2..4)
                    )
                m[r][c] = dark
                res[r][c] = true
            }
        }
    }

    private fun drawAlignment(m: Array<BooleanArray>, res: Array<BooleanArray>, cr: Int, cc: Int) {
        for (dr in -2..2) {
            for (dc in -2..2) {
                val dark = dr == -2 || dr == 2 || dc == -2 || dc == 2 || (dr == 0 && dc == 0)
                m[cr + dr][cc + dc] = dark
                res[cr + dr][cc + dc] = true
            }
        }
    }

    private fun reedSolomonEc(data: IntArray, ecLen: Int): IntArray {
        val gen = IntArray(ecLen + 1)
        gen[0] = 1
        for (i in 0 until ecLen) {
            val root = GF_EXP[i]
            for (j in i + 1 downTo 1) {
                gen[j] = gen[j] xor gfMul(gen[j - 1], root)
            }
        }
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            for (j in 0 until ecLen) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return rem
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else GF_EXP[GF_LOG[a] + GF_LOG[b]]

    private class BitBuffer {
        private val list = ArrayList<Boolean>(256)
        val size: Int get() = list.size
        operator fun get(idx: Int): Boolean = list[idx]
        fun append(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) list.add(((value shr i) and 1) == 1)
        }
        fun toBytes(): IntArray {
            val count = list.size / 8
            return IntArray(count) { i ->
                var b = 0
                for (j in 0 until 8) {
                    b = (b shl 1) or (if (list[i * 8 + j]) 1 else 0)
                }
                b
            }
        }
    }
}
