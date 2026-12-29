package com.music.velvet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BlackBarsTest {
    private fun frame(above: Int, below: Int, rows: Int = 120, width: Int = 8) =
        IntArray(rows * width) { val row = it / width; if (row < above || row >= rows - below) 0xFF0A0A0A.toInt() else 0xFF80A0C0.toInt() }

    private fun after(vararg frames: IntArray) = BlackBars().apply { frames.forEach { see(it, 8) } }.zoom

    @Test fun cutsTheBarsOfAWideFilm() {
        // 2.39:1 inside 16:9, as on the phone that showed it: 15 rows of 120 on either side.
        val zoom = after(frame(15, 15), frame(15, 15), frame(15, 15))
        assertTrue(120 * zoom * (1 - 2 * 15 / 120f) >= 120f, "still showing: $zoom")
        assertTrue(zoom < 1.45f, "$zoom")
    }

    @Test fun leavesAWholePictureAlone() = assertEquals(1f, after(frame(0, 0), frame(0, 0), frame(0, 0), frame(0, 0)))

    @Test fun waitsUntilItIsSure() = assertEquals(1f, after(frame(15, 15), frame(15, 15)))

    @Test fun isNotFooledByTheDark() {
        assertEquals(1f, after(frame(120, 0), frame(120, 0), frame(120, 0), frame(120, 0)), "a fade to black")
        assertEquals(1f, after(frame(30, 0), frame(30, 0), frame(30, 0)), "a night sky")
        assertEquals(1f, after(frame(20, 20), frame(20, 20), frame(20, 20), frame(0, 0)), "dark at first, then a whole picture")
    }
}
