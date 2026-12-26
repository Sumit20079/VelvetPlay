package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UsefulTest {
    private fun song(id: String, title: String = "Song $id", length: String? = "4:00") = Song(id, title, "Somebody", null, length)
    private val day = 24L * 60 * 60 * 1000

    @Test fun aTripIsFilledFromEveryPoolInTurn() {
        val bag = Trip.pack(listOf((1..50).map { song("a$it") }, (1..50).map { song("b$it", "Other $it") }), 40)
        assertEquals(10, bag.size)
        assertEquals(5, bag.count { it.videoId.startsWith("a") })
        assertEquals(40 * 60_000L, Trip.length(bag))
    }

    @Test fun nothingIsPackedTwiceAndNoHourLongMix() {
        val bag = Trip.pack(listOf(listOf(song("a", "Same"), song("mix", "Mix", "1:02:00"), song("c"))  , listOf(song("b", "Same"), song("d"))), 600)
        assertEquals(listOf("a", "d", "c"), bag.map { it.videoId })
    }

    @Test fun dataIsKeptByDay() {
        val days = DataDays().plus("2026-12-24", 10).plus("2026-12-25", 5).plus("2026-12-25", 7)
        assertEquals(mapOf("2026-12-24" to 10L, "2026-12-25" to 12L), DataDays.of(days.text()).days)
        val many = (1..60).fold(DataDays()) { d, i -> d.plus("2026-%02d-%02d".format(1 + i / 28, 1 + i % 28), 1) }
        assertEquals(31, many.days.size)
        assertEquals(emptyMap(), DataDays.of("nonsense").days)
    }

    @Test fun onlyWhatIsLongUnheardCanGo() {
        val now = 1000 * day
        fun file(id: String, saved: Long) = Stale.Companion.File(song(id), 5, now - saved * day)
        val files = listOf(file("a", 200), file("b", 200), file("c", 200), file("d", 10), file("e", 300))
        val played = mapOf("a" to now - 100 * day, "b" to now - 2 * day, "c" to now - 90 * day)
        val out = Stale.of(files, listOf(Stale.Companion.Release("r", "Old trip", null, listOf("a", "c")), Stale.Companion.Release("q", "Still on", null, listOf("b", "a"))), played, now)
        assertEquals(setOf("r", "e"), out.map { it.id }.toSet())
        assertEquals(now - 90 * day, out.first { it.id == "r" }.last)
        assertTrue(out.first { it.id == "e" }.last == null)
    }
}
