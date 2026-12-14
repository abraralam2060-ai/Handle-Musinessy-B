package com.example.core

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L, Versions 1..6).
 * Generates genuine, scannable QR code bit matrices for Schedule 6 invoices and 80mm thermal receipts.
 */
object QrCodeGenerator {

    private data class VersionSpec(val version: Int, val size: Int, val dataCodewords: Int, val eccCodewords: Int)

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 19, 7),
        VersionSpec(2, 25, 34, 10),
        VersionSpec(3, 29, 55, 15),
        VersionSpec(4, 33, 80, 20),
        VersionSpec(5, 37, 108, 26),
        VersionSpec(6, 41, 136, 36)
    )

    private val ALIGNMENT_POS = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34)
    )

    // GF(256) with primitive polynomial 0x11D
    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            EXP[i] = EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return EXP[LOG[a] + LOG[b]]
    }

    private fun reedSolomon(data: IntArray, eccCount: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until eccCount) {
            val next = IntArray(gen.size + 1)
            val factor = EXP[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], factor)
            }
            gen = next
        }
        val rem = IntArray(eccCount)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, eccCount - 1)
            rem[eccCount - 1] = 0
            for (j in 0 until eccCount) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return rem
    }

    fun encode(text: String): Array<BooleanArray> {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val spec = VERSIONS.firstOrNull { bytes.size + 2 <= it.dataCodewords }
            ?: VERSIONS.last()
        val payload = bytes.take(spec.dataCodewords - 2).toByteArray()

        // Build bitstream: mode 0100 (4 bits) + len (8 bits) + data + terminator + padding
        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        appendBits(0b0100, 4) // Byte mode
        appendBits(payload.size, 8)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val totalDataBits = spec.dataCodewords * 8
        val terminatorLen = minOf(4, totalDataBits - bits.size)
        appendBits(0, terminatorLen)
        while (bits.size % 8 != 0) bits.add(0)
        var padToggle = true
        while (bits.size < totalDataBits) {
            appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataCodewords = IntArray(spec.dataCodewords) { i ->
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bits[i * 8 + b]
            }
            v
        }

        val ecc = if (spec.version <= 5) {
            reedSolomon(dataCodewords, spec.eccCodewords)
        } else {
            // Version 6 EC-L has 2 blocks of (68 data, 18 ecc)
            val b1 = dataCodewords.sliceArray(0 until 68)
            val b2 = dataCodewords.sliceArray(68 until 136)
            val e1 = reedSolomon(b1, 18)
            val e2 = reedSolomon(b2, 18)
            val interleaved = IntArray(spec.dataCodewords + spec.eccCodewords)
            var idx = 0
            for (i in 0 until 68) {
                interleaved[idx++] = b1[i]
                interleaved[idx++] = b2[i]
            }
            for (i in 0 until 18) {
                interleaved[idx++] = e1[i]
                interleaved[idx++] = e2[i]
            }
            return buildMatrix(spec, interleaved)
        }

        val allCodewords = dataCodewords + ecc
        return buildMatrix(spec, allCodewords)
    }

    private fun buildMatrix(spec: VersionSpec, codewords: IntArray): Array<BooleanArray> {
        val n = spec.size
        val matrix = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, v: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                matrix[r][c] = v
                isFunction[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val dark = (dr in 0..6 && dc in 0..6) && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)
                    )
                    setFunc(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (i in 8 until n - 8) {
            val dark = (i % 2 == 0)
            setFunc(6, i, dark)
            setFunc(i, 6, dark)
        }

        // Alignment patterns
        val align = ALIGNMENT_POS[spec.version] ?: intArrayOf()
        for (rCenter in align) {
            for (cCenter in align) {
                if ((rCenter == 6 && cCenter == 6) ||
                    (rCenter == 6 && cCenter == n - 7) ||
                    (rCenter == n - 7 && cCenter == 6)
                ) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                        setFunc(rCenter + dr, cCenter + dc, dark)
                    }
                }
            }
        }

        // Reserve format info cells & dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(8, n - 1 - i, false)
            setFunc(n - 1 - i, 8, false)
        }
        setFunc(n - 8, 8, true)

        // Place data bits (mask pattern 0: (r + c) % 2 == 0)
        val totalBits = codewords.size * 8
        var bitIdx = 0
        var up = true
        var col = n - 1
        while (col > 0) {
            if (col == 6) col--
            val rows = if (up) (n - 1 downTo 0) else (0 until n)
            for (row in rows) {
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[row][c]) {
                        val bit = if (bitIdx < totalBits) {
                            (codewords[bitIdx / 8] ushr (7 - (bitIdx % 8))) and 1
                        } else 0
                        bitIdx++
                        val masked = if ((row + c) % 2 == 0) bit xor 1 else bit
                        matrix[row][c] = masked == 1
                    }
                }
            }
            up = !up
            col -= 2
        }

        // Format info for ECC L (01) and Mask 0 (000) -> 15-bit BCH + XOR 0x5412 = 0x77C4
        val formatBits = 0x77C4
        for (i in 0 until 15) {
            val dark = ((formatBits ushr i) and 1) == 1
            if (i < 6) matrix[8][i] = dark
            else if (i < 8) matrix[8][i + 1] = dark
            else matrix[8][n - 15 + i] = dark

            if (i < 8) matrix[n - 1 - i][8] = dark
            else if (i < 9) matrix[7][8] = dark
            else matrix[14 - i][8] = dark
        }

        return matrix
    }
}
