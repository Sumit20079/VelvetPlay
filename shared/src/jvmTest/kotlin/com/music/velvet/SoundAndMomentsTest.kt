package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SoundAndMomentsTest {
    private fun song(id: String, title: String = id) = Song(id, title, "Someone", null, null)

    @Test fun aChangeForOneSongEndsWithIt() {
        var kept: String? = "x"
        Sound.open(null) { kept = it }
        Sound.begins("a")
        Sound.set(Sound.Preset.SLOWED_ROOM.how)
        assertTrue(Sound.onlyThis); assertNull(kept)
        Sound.begins("a")
        assertEquals(.4f, Sound.how.value.room)
        Sound.begins("b")
        assertTrue(Sound.how.value.plain)
        Sound.set(Sound.Preset.SLOWED.how); Sound.always(true)
        Sound.begins("c")
        assertEquals(.87f, Sound.how.value.speed)
        assertFalse(Sound.onlyThis)
        val saved = kept
        Sound.open(saved) {}
        assertEquals(Sound.Preset.SLOWED.how, Sound.how.value)
        Sound.open(null) {}
    }

    @Test fun turnedSlowerIsNotTakenApart() {
        for (preset in Sound.Preset.entries) assertEquals(preset.how.speed, preset.how.factor)
        assertEquals(.5f, Sound.How(1f, -12f).factor)
    }

    @Test fun aNoteComesBackAnotherDayAndOnAnyUploadOfTheSong() {
        var saved = ""
        Moments.open(null) { saved = it }
        val day = 86_400_000L
        Moments.keep(song("a", "Kettle Song"), "  first  ", 10 * day)
        Moments.keep(song("a", "Kettle Song"), "   ", 11 * day)
        assertEquals(listOf("first"), Moments.all.value.map { it.text })
        assertNull(Moments.due(song("a", "Kettle Song"), 10 * day + 60_000))
        assertEquals("first", Moments.due(song("z", "Kettle Song (Official Video)"), 12 * day)?.text)
        assertNull(Moments.due(song("q", "Other"), 12 * day))
        Moments.open(saved) {}
        assertEquals("first", Moments.all.value.single().text)
        Moments.forget(Moments.all.value.single())
        assertTrue(Moments.all.value.isEmpty())
    }
}
