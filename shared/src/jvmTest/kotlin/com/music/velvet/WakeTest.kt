package com.music.velvet

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WakeTest {
    private val kolkata = ZoneId.of("Asia/Kolkata")
    // A Sunday.
    private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, kolkata)

    @Test fun ringsOnItsDays() {
        val weekdays = Wake(on = true, hour = 6, minute = 30)
        assertEquals(at(28, 6, 30), weekdays.next(at(27, 23, 18)))
        assertEquals(at(28, 6, 30), weekdays.next(at(28, 6, 29)))
        assertEquals(at(29, 6, 30), weekdays.next(at(28, 6, 30)), "not again in the minute it rang")
        assertEquals(at(28, 6, 30).plusDays(7), weekdays.next(ZonedDateTime.of(2027, 1, 1, 7, 0, 0, 0, kolkata)), "past the weekend and the year")
    }

    @Test fun ringsOnceWithNoDays() {
        val once = Wake(days = emptySet(), hour = 6, minute = 30)
        assertEquals(at(27, 6, 30), once.next(at(27, 5)))
        assertEquals(at(28, 6, 30), once.next(at(27, 8)))
        assertEquals(at(27, 6, 30).plusDays(7), Wake(days = setOf(7)).next(at(27, 8)), "a week on, when it is the only day")
    }

    @Test fun clocksThatChangeDontMoveIt() {
        val york = ZoneId.of("America/New_York")
        val before = ZonedDateTime.of(2027, 3, 13, 22, 0, 0, 0, york)
        assertEquals(6, Wake(days = setOf(7)).next(before).hour)
        assertEquals(30, Wake(days = setOf(7)).next(before).minute)
    }

    @Test fun growsLouder() {
        assertTrue(Wake.loud(0, true) in .01f..0.05f)
        assertTrue(Wake.loud(20_000, true) < Wake.loud(40_000, true))
        assertEquals(1f, Wake.loud(60_000, true))
        assertEquals(1f, Wake.loud(0, false))
    }

    @Test fun anotherSongEachMorning() {
        val loved = List(4) { Packed("$it", "T$it", "A") }
        repeat(30) { assertEquals("3", Wake.pick(loved, listOf("0", "1", "2"))?.id) }
        assertTrue(Wake.pick(loved.take(1), listOf("0")) != null, "the only one there is, again")
    }
}
