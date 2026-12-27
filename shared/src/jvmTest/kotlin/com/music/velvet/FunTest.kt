package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FunTest {
    private fun song(id: String, title: String = "Song $id", artist: String = "Somebody") = Song(id.padEnd(11, '_'), title, artist, null)
    private fun heard(song: Song, plays: Int) = Heard(song, plays, 0)

    @Test fun reasonsAreOnlyWhatIsKnown() {
        val new = song("n", "Glass Weather", "Riverline, Isolde Marr")
        val history = listOf(heard(song("a", "Long Way South", "Riverline"), 9), heard(song("b"), 1))
        val why = Why.of(new, history, Taste.Said(), after = song("p", "Paper Boats"), picked = false)
        assertEquals(listOf(Reason.Kind.LOVES, Reason.Kind.AFTER, Reason.Kind.NEVER), why.map { it.kind })
        assertEquals("Riverline", why[0].name)
        assertEquals(9, why[0].count)
        assertEquals(listOf(Reason.Kind.PICKED), Why.of(new, emptyList(), Taste.Said(), null, picked = true).map { it.kind })
    }

    @Test fun aSongNothingIsKnownOfCameFromTheRadio() {
        val s = song("x")
        assertEquals(listOf(Reason.Kind.RADIO), Why.of(s, listOf(heard(s, 1)), Taste.Said(), null, false).map { it.kind })
    }

    @Test fun aRoundHasTenSongsAndFourAnswersEach() {
        val songs = (1..40).map { song("s$it", "Title number $it (Official Video)") }
        val round = Guess.questions(songs, Random(3))!!
        assertEquals(10, round.size)
        assertEquals(10, round.map { it.song }.distinct().size)
        for (q in round) { assertEquals(4, q.answers.distinct().size); assertTrue(q.song in q.answers) }
        assertEquals("Title number 1", Guess.short(songs[0]))
        assertNull(Guess.questions(songs.take(5)))
        // Files on the phone only where there is too little else.
        val files = List(9) { Song("content://media/$it", "File $it", "Me", null, localUri = "content://media/$it") }
        assertTrue(Guess.questions(songs + files, Random(1))!!.all { Guess.sendable(it.song) })
        assertTrue(Guess.questions(songs.take(3) + files, Random(1))!!.any { !Guess.sendable(it.song) })
    }

    @Test fun answersKeepToOneLanguageWhereTheyCan() {
        val bengali = (1..6).map { song("b$it", "বৃষ্টি গান $it", "Mitali Sen") }
        val english = (1..20).map { song("e$it", "Harbour $it") }
        val q = Guess.questions(bengali + english, Random(1))!!.filter { it.song in bengali }
        for (one in q) assertTrue(one.answers.all { it in bengali })
    }

    @Test fun theSky() {
        val all = Sky.entries.toSet()
        assertEquals(Sky.RAIN, Sky.of(61, 27.0, 12, all))
        assertEquals(Sky.STORM, Sky.of(95, 27.0, 12, all))
        assertEquals(Sky.RAIN, Sky.of(95, 27.0, 12, all - Sky.STORM))
        assertEquals(Sky.HOT, Sky.of(0, 36.0, 14, all))
        assertEquals(Sky.NIGHT, Sky.of(0, 36.0, 1, all))
        assertNull(Sky.of(0, 36.0, 1, setOf(Sky.RAIN)))
        assertNull(Sky.of(73, -2.0, 12, all))
        assertTrue(Sky.RAIN.fits(song("a", "বৃষ্টির চিঠি")) || Sky.RAIN.fits(song("a", "Ei brishti bheja raate")))
        assertTrue(!Sky.RAIN.fits(song("a", "Train to Brainerd")))
    }

    @Test fun theBestPartIsNeverTooShortOrTooLong() {
        val flat = List(100) { .2f }
        assertEquals(60_000L..102_000L, Best.part(60_000, emptyList(), 0, 200_000))
        val hill = List(100) { if (it in 40..60) 1f else .1f }
        assertEquals(80_000L..122_000L, Best.part(80_000, hill, 2_000, 200_000))
        val long = Best.part(0, flat, 2_000, 200_000)
        assertEquals(60_000L, long.last - long.first)
        assertEquals(200_000L, Best.part(190_000, emptyList(), 0, 200_000).last)
    }
}
