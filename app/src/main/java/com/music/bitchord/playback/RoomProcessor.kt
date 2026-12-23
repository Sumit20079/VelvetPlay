package com.music.bitchord.playback

import com.music.bitchord.playback.audio.AudioBlock
import com.music.velvet.Sound
import kotlin.math.abs

/**
 * The reverb in "slowed + reverb": Schroeder and Moorer's room as Freeverb has
 * it, eight combs into four all-passes for each ear. Nothing is read or written
 * while it is off.
 */
class RoomProcessor(private val wanted: () -> Float = { Sound.how.value.room }) {
    private var channels = 0
    private var ears = emptyArray<Ear>()
    private var level = 0f
    private var step = 0f

    /** Adds to what goes through it, so the limiter has to be watching. */
    val isOn: Boolean get() = level > 0f || wanted() > 0f

    fun configure(sampleRate: Int, channelCount: Int) {
        channels = channelCount
        level = 0f
        if (sampleRate <= 0 || channelCount !in 1..2) { ears = emptyArray(); return }
        // From nothing to all of it in a tenth of a second: moved at once, it clicks.
        step = 10f / sampleRate
        ears = Array(channelCount) { Ear(sampleRate, it * 23) }
    }

    fun process(block: AudioBlock) {
        if (ears.isEmpty() || block.channelCount != channels) return
        val target = wanted().coerceIn(0f, 1f)
        if (target == 0f && level == 0f) return
        val out = block.samples
        var at = 0
        repeat(block.frameCount) {
            if (level != target) level = if (abs(target - level) <= step) target else if (level < target) level + step else level - step
            val dry = 1f - level * .3f
            val left = out[at]
            if (channels == 1) {
                out[at++] = left * dry + ears[0].next(left) * level
            } else {
                val right = out[at + 1]
                // One room for both ears, a little nearer to its own side.
                val mid = (left + right) * .5f
                out[at++] = left * dry + ears[0].next(mid * .7f + left * .3f) * level
                out[at++] = right * dry + ears[1].next(mid * .7f + right * .3f) * level
            }
        }
        if (level == 0f) flush()
    }

    fun flush() = ears.forEach { it.clear() }

    fun reset() { ears = emptyArray(); channels = 0; level = 0f }

    private class Ear(sampleRate: Int, spread: Int) {
        private val scale = sampleRate / 44_100f
        private val combs = Array(COMBS.size) { FloatArray(((COMBS[it] + spread) * scale).toInt()) }
        private val passes = Array(PASSES.size) { FloatArray(((PASSES[it] + spread) * scale).toInt()) }
        private val combAt = IntArray(COMBS.size)
        private val passAt = IntArray(PASSES.size)
        private val dull = FloatArray(COMBS.size)
        private val bass = 1f - kotlin.math.exp(-2f * Math.PI.toFloat() * 220f / sampleRate)
        private var low = 0f

        fun next(sample: Float): Float {
            // The bass stays out of the room: echoing on itself it is only mud, and by far the loudest thing in there.
            low += (sample - low) * bass
            val input = sample - low
            var sum = 0f
            for (i in combs.indices) {
                val line = combs[i]
                val at = combAt[i]
                val heard = line[at]
                // Each time round the room it loses a little of its brightness. The tiny constant keeps the last of it from slowing the processor down.
                dull[i] = heard * (1f - DULL) + dull[i] * DULL + 1e-18f
                line[at] = input + dull[i] * LONG
                combAt[i] = if (at + 1 == line.size) 0 else at + 1
                sum += heard
            }
            var out = sum * GAIN
            for (i in passes.indices) {
                val line = passes[i]
                val at = passAt[i]
                val held = line[at]
                line[at] = out + held * .5f
                passAt[i] = if (at + 1 == line.size) 0 else at + 1
                out = held - out
            }
            return out
        }

        fun clear() {
            combs.forEach { it.fill(0f) }
            passes.forEach { it.fill(0f) }
            dull.fill(0f)
            low = 0f
        }
    }

    private companion object {
        // Freeverb's own lengths, in samples at 44.1 kHz: none a multiple of another, so no note rings.
        val COMBS = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
        val PASSES = intArrayOf(556, 441, 341, 225)
        const val DULL = .28f
        const val LONG = .88f
        /** As loud as what went in, for music. See RoomProcessorTest. */
        const val GAIN = .042f
    }
}
