package com.music.velvet

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

/**
 * The loudest points of a few seconds of sound, in the form Shazam's song
 * finder reads: when each came, how high it was and how loud. No speech or
 * music can be got back out of it.
 *
 * Follows the way SongRec (github.com/marin-m/SongRec, GPL-3.0) works it out,
 * step for step, since the finder only knows a print made exactly so.
 */
class Fingerprint(
    /** 16-bit mono sound at [RATE] a second. */
    private val sound: ShortArray,
) {
    class Peak(val pass: Int, val loud: Int, val bin: Int)

    private val passes = ring { FloatArray(BINS) }
    private val spread = ring { FloatArray(BINS) }
    private var done = 0

    /** By band, low to high. */
    val peaks: List<List<Peak>>

    init {
        val found = List(4) { ArrayList<Peak>() }
        val window = FloatArray(SIZE)
        val held = ShortArray(SIZE)
        var at = 0
        for (from in 0..sound.size - HOP step HOP) {
            for (i in 0 until HOP) held[(at + i) % SIZE] = sound[from + i]
            at = (at + HOP) % SIZE
            for (i in 0 until SIZE) window[i] = held[(at + i) % SIZE] * HANN[i]
            Fft.power(window, passes[done and MASK])
            spreadOut()
            done++
            if (done >= 46) pick(found)
        }
        peaks = found
    }

    /** Each point as loud as the loudest near it, in pitch and then in time, so that a peak has to beat them all. */
    private fun spreadOut() {
        val now = passes[done and MASK]
        val out = spread[done and MASK]
        for (i in 0 until BINS) out[i] = if (i < BINS - 2) max(now[i], max(now[i + 1], now[i + 2])) else now[i]
        val before = intArrayOf(1, 3, 6).map { spread[(done - it) and MASK] }
        for (i in 0 until BINS) {
            var most = out[i]
            for (pass in before) { most = max(most, pass[i]); pass[i] = most }
        }
    }

    private fun pick(found: List<ArrayList<Peak>>) {
        val here = passes[(done - 46) and MASK]
        val near = spread[(done - 49) and MASK]
        for (bin in 10..1014) {
            val v = here[bin]
            if (v < FLOOR || v < near[bin - 1]) continue
            var most = 0f
            for (o in BESIDE) most = max(most, near[bin + o])
            if (v <= most) continue
            for (o in AROUND) most = max(most, spread[(done + o) and MASK][bin - 1])
            if (v <= most) continue
            val loud = level(v)
            val below = level(here[bin - 1])
            val above = level(here[bin + 1])
            // Where between the two bins beside it the peak really stands.
            val exact = bin * 64 + (above - below) * 32 / (loud * 2 - below - above)
            val hz = exact * (RATE / 2f / 1024f / 64f)
            val band = when {
                hz < 250 -> continue
                hz < 520 -> 0
                hz < 1450 -> 1
                hz < 3500 -> 2
                hz <= 5500 -> 3
                else -> continue
            }
            found[band] += Peak(done - 46, loud.toInt() and 0xFFFF, exact.toInt() and 0xFFFF)
        }
    }

    private fun level(v: Float) = ln(max(FLOOR, v)) * 1477.3f + 6144f

    val millis: Long get() = sound.size * 1000L / RATE

    fun encode(): ByteArray {
        val body = ByteArrayOutputStream()
        fun int(v: Int) = body.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array())
        for ((band, list) in peaks.withIndex()) {
            if (list.isEmpty()) continue
            val out = ByteArrayOutputStream()
            var pass = 0
            for (peak in list) {
                if (peak.pass - pass >= 255) {
                    out.write(0xFF)
                    out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(peak.pass).array())
                    pass = peak.pass
                }
                out.write(peak.pass - pass)
                out.write(peak.loud and 0xFF); out.write(peak.loud shr 8)
                out.write(peak.bin and 0xFF); out.write(peak.bin shr 8)
                pass = peak.pass
            }
            int(0x60030040 + band)
            int(out.size())
            body.write(out.toByteArray())
            repeat((4 - out.size() % 4) % 4) { body.write(0) }
        }
        val rest = body.toByteArray()
        val whole = ByteBuffer.allocate(48 + 8 + rest.size).order(ByteOrder.LITTLE_ENDIAN)
        whole.putInt(0xCAFE2580.toInt()).putInt(0).putInt(rest.size + 8).putInt(0x94119C00.toInt())
        whole.putInt(0).putInt(0).putInt(0).putInt(3 shl 27).putInt(0).putInt(0)
        whole.putInt((sound.size + RATE * .24f).toInt()).putInt((15 shl 19) + 0x40000)
        whole.putInt(0x40000000).putInt(rest.size + 8).put(rest)
        val bytes = whole.array()
        whole.putInt(4, CRC32().apply { update(bytes, 8, bytes.size - 8) }.value.toInt())
        return bytes
    }

    fun uri(): String = "data:audio/vnd.shazam.sig;base64," + Base64.getEncoder().encodeToString(encode())

    companion object {
        const val RATE = 16_000
        private const val SIZE = 2048
        private const val HOP = 128
        private const val BINS = 1025
        private const val MASK = 255
        private const val FLOOR = 1f / 64f
        private val BESIDE = intArrayOf(-10, -7, -4, -3, 1, 2, 5, 8)
        private val AROUND = intArrayOf(-53, -45, 165, 172, 179, 186, 193, 200, 214, 221, 228, 235, 242, 249)
        private val HANN = FloatArray(SIZE) { (.5 - .5 * cos(2 * PI * (it + 1) / (SIZE + 1))).toFloat() }
        private fun ring(one: () -> FloatArray) = Array(MASK + 1) { one() }
    }

    /** Squared strength of each pitch in 2048 samples, scaled down as the finder expects. */
    private object Fft {
        private const val BITS = 11
        private val COS = DoubleArray(SIZE / 2) { cos(-2 * PI * it / SIZE) }
        private val SIN = DoubleArray(SIZE / 2) { sin(-2 * PI * it / SIZE) }
        private val REV = IntArray(SIZE) { Integer.reverse(it) ushr (32 - BITS) }
        private val re = ThreadLocal.withInitial { DoubleArray(SIZE) }
        private val im = ThreadLocal.withInitial { DoubleArray(SIZE) }

        fun power(input: FloatArray, out: FloatArray) {
            val re = re.get()!!
            val im = im.get()!!
            for (i in 0 until SIZE) { re[REV[i]] = input[i].toDouble(); im[i] = 0.0 }
            var len = 2
            while (len <= SIZE) {
                val half = len / 2
                val step = SIZE / len
                for (start in 0 until SIZE step len) for (k in 0 until half) {
                    val c = COS[k * step]
                    val s = SIN[k * step]
                    val a = start + k
                    val b = a + half
                    val x = re[b] * c - im[b] * s
                    val y = re[b] * s + im[b] * c
                    re[b] = re[a] - x; im[b] = im[a] - y
                    re[a] += x; im[a] += y
                }
                len *= 2
            }
            for (i in 0 until BINS) out[i] = max(((re[i] * re[i] + im[i] * im[i]) / (1 shl 17)).toFloat(), 1e-10f)
        }
    }
}
