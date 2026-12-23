package com.music.velvet

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FingerprintTest {
    /** A few seconds of plucked notes. */
    private fun tune(seconds: Int): ShortArray {
        val out = DoubleArray(seconds * Fingerprint.RATE)
        for (i in 0 until seconds * 4) for (k in 0 until 8000) {
            val at = i * 4000 + k
            if (at < out.size) for (h in 1..5) out[at] += sin(2 * PI * (220 + 55 * (i * 3 % 7)) * h * k / Fingerprint.RATE) * exp(-k / 2500.0) / h
        }
        return ShortArray(out.size) { (out[it] * 7000).toInt().toShort() }
    }

    @Test fun wellFormed() {
        val print = Fingerprint(tune(6))
        assertTrue(print.peaks.sumOf { it.size } > 30)
        val bytes = print.encode()
        val head = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0xCAFE2580.toInt(), head.getInt(0))
        assertEquals(CRC32().apply { update(bytes, 8, bytes.size - 8) }.value.toInt(), head.getInt(4))
        assertEquals(bytes.size - 48, head.getInt(8))
        assertEquals(6000, print.millis)
        for (band in print.peaks) assertEquals(band.map { it.pass }.sorted(), band.map { it.pass })
    }

    @Test fun silenceHasNoPeaks() = assertEquals(0, Fingerprint(ShortArray(Fingerprint.RATE * 4)).peaks.sumOf { it.size })

    /** Writes the print of a recording, to be held against another program's. Only when asked, with PRINT_OF=<file of raw sound>. */
    @Test fun printOf() {
        val file = System.getenv("PRINT_OF") ?: return
        val raw = ByteBuffer.wrap(File(file).readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        File("$file.out").writeText(Fingerprint(ShortArray(raw.remaining()).also { raw.get(it) }).uri())
    }
}
