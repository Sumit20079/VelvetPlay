package com.music.bitchord.playback

import com.music.bitchord.playback.audio.AudioBlock
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class RoomProcessorTest {
    private var room = 0f
    private val processor = RoomProcessor { room }

    /** One block of [frames] through it, in stereo. */
    private fun run(frames: Int, sample: (Int) -> Float): FloatArray {
        val out = FloatArray(frames * 2)
        var at = 0
        while (at < frames) {
            val n = minOf(1024, frames - at)
            val block = AudioBlock(2, 1024)
            block.reset(n)
            for (i in 0 until n * 2) block.samples[i] = sample(at * 2 + i)
            processor.process(block)
            block.samples.copyInto(out, at * 2, 0, n * 2)
            at += n
        }
        return out
    }

    private fun loud(x: FloatArray, from: Int = 0) = sqrt(x.drop(from).sumOf { (it * it).toDouble() } / (x.size - from))

    @Test fun `off, it leaves every sample alone`() {
        processor.configure(48_000, 2)
        val noise = FloatArray(48_000) { Random(1).nextFloat() - .5f }
        assertArrayEquals(noise, run(24_000) { noise[it] }, 0f)
    }

    @Test fun `on, it is about as loud as what goes in, and dies away`() {
        for (rate in listOf(44_100, 48_000, 96_000)) {
            processor.configure(rate, 2)
            room = 1f
            val random = Random(2)
            // Browner than white, as music is.
            var last = 0f
            val noise = FloatArray(rate * 8) { last = last * .96f + (random.nextFloat() - .5f) * .1f; last }
            val out = run(rate * 4) { noise[it] }
            val ratio = loud(out, rate * 4) / loud(noise, rate * 4)
            println("ROOM $rate $ratio")
            assertTrue("$rate: $ratio", ratio in .8..1.5)
            val tail = run(rate * 6) { 0f }
            assertTrue(loud(tail.copyOfRange(0, rate)) > loud(noise) * .03)
            assertTrue(loud(tail, rate * 10) < loud(noise) * .001)
        }
    }

    @Test fun `turned off, it stops by itself`() {
        processor.configure(48_000, 2)
        room = 1f
        run(48_000) { .3f }
        room = 0f
        run(9_600) { 0f }
        assertTrue(!processor.isOn)
        assertTrue(run(2_000) { 0f }.all { it == 0f })
    }
}
