package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VersionsTest {
    private var n = 0
    private fun s(title: String, artist: String, length: String = "3:4${n % 10}") = Song("v${n++}", title, artist, null, length)

    @Test fun tellsThemApart() {
        val song = s("Tum Hi Ho", "Arijit Singh, Mithoon", "4:22")
        val takes = Take.of(
            song,
            listOf(
                s("Tum Hi Ho", "Arijit Singh", "4:22"), s("Tum Hi Ho (Live at Kolkata)", "Arijit Singh", "5:18"), s("Tum Hi Ho - Acoustic", "Arijit Singh", "3:58"),
                s("Tum Hi Ho (Remastered 2023)", "Arijit Singh", "4:20"), s("Tum Hi Ho (Cover)", "Neha", "3:10"), s("Tum Hi Ho", "Rahul", "4:01"), s("Tum Hi Ho", "Rahul", "4:03"),
                s("Tum Hi Ho (Karaoke)", "Sing It", "4:22"), s("Tum Hi Ho 1 hour loop", "Arijit Singh", "1:00:00"), s("Chahun Main Ya Naa", "Arijit Singh", "5:04"), s("Tum Hi Ho (DJ Remix)", "Arijit Singh", "3:30"),
            ),
        )
        assertEquals(listOf(Take.Kind.ORIGINAL, Take.Kind.ACOUSTIC, Take.Kind.LIVE, Take.Kind.REMASTER, Take.Kind.REMIX, Take.Kind.COVER, Take.Kind.COVER), takes.map { it.kind })
        assertEquals(song.videoId, takes.first().song.videoId, "the one asked about is the original")
        assertEquals("Live at Kolkata", takes[2].note)
        assertEquals("", takes[1].note, "nothing but the kind")
        assertEquals(listOf("Neha", "Rahul"), takes.takeLast(2).map { it.song.artist })
    }

    @Test fun aWordInItsNameIsNotAKind() {
        val song = s("Live Forever", "Oasis")
        assertEquals(Take.Kind.ORIGINAL, Take.of(song, emptyList()).single().kind)
        assertEquals(Take.Kind.LIVE, Take.of(song, listOf(s("Live Forever (Live)", "Oasis", "5:00"))).last().kind)
    }

    @Test fun aLiveOneKnowsWhatItIs() = assertEquals(Take.Kind.LIVE, Take.of(s("Yellow (Live in Buenos Aires)", "Coldplay"), listOf(s("Yellow", "Coldplay", "4:26"))).last().kind)

    @Test fun otherScripts() {
        val takes = Take.of(s("আমার পরান যাহা চায়", "Arko", "4:00"), listOf(s("আমার পরান যাহা চায়", "Mitali", "3:30"), s("আমার সোনার বাংলা", "Mitali", "3:30")))
        assertEquals(listOf(Take.Kind.ORIGINAL, Take.Kind.COVER), takes.map { it.kind })
    }

    @Test fun aPartBeginsWithALine() {
        val lines = listOf(10_000L, 14_000, 19_000, 25_000, 31_000)
        assertEquals(14_000L to 25_000L, Loop.around("a", 15_500, 200_000, lines).let { it.startMs to it.endMs })
        assertEquals(97_000L to 112_000L, Loop.around("a", 100_000, 200_000, emptyList()).let { it.startMs to it.endMs })
        val last = Loop.around("a", 199_000, 200_000, emptyList())
        assertTrue(last.endMs <= 200_000 && last.startMs < last.endMs)
        assertEquals(23_500L, Loop("a", 1_000, 25_000).start(60_000).startMs, "the two ends never cross")
        assertEquals(2_500L, Loop("a", 1_000, 25_000).end(0, 200_000).endMs)
    }
}
