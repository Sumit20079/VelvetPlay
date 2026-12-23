package com.music.velvet

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.runBlocking
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeRowsTest {
    private val now = 1_800_000_000_000L
    private fun song(n: Int, artist: String = "Artist $n") = Song("video$n", "Song $n", artist, null)
    private fun shelf(title: String) = HomeShelf(title, listOf(ShelfItem("t", "s", null, "v$title", null)))

    @BeforeTest fun blank() = Taste.open(null) {}

    @Test fun lovedAndNewTakeTurnsUnderRecents() {
        val rows = HomeRows.join(listOf(shelf("Recents"), shelf("Feed")), listOf(shelf("L1"), shelf("L2")), listOf(shelf("N1"), shelf("N2"), shelf("N3")), "Recents")
        assertEquals(listOf("Recents", "L1", "N1", "L2", "N2", "N3", "Feed"), rows.map { it.title })
    }

    @Test fun neverAgainLeavesEveryRow() {
        Taste.neverAgain(Taste.Artist("Loud Band"))
        val feed = listOf(HomeShelf("A", listOf(ShelfItem("x", "Loud Band", null, "1", null), ShelfItem("y", "Quiet Band", null, "2", null))), HomeShelf("B", listOf(ShelfItem("z", "Loud Band & Friend", null, "3", null))))
        val rows = HomeRows.join(feed, emptyList(), emptyList(), "Recents")
        assertEquals(listOf("A"), rows.map { it.title })
        assertEquals(listOf("y"), rows[0].items.map { it.title })
    }

    @Test fun noSongIsInTwoLovedRowsAndLateNightOnlyAtNight() {
        val heard = (1..30).map { Heard(song(it), plays = 31 - it, last = if (it % 3 == 0) now - 60 * Smart.DAY else now, lately = if (it <= 6) 3 else 0, late = if (it in 10..14) 3 else 0) }
        val day = HomeRows.loved(heard, emptyList(), "Songs you love", hour = 15, now = now)
        assertEquals(listOf("On repeat", "Songs you love", "Forgotten favourites"), day.map { it.title })
        val ids = day.flatMap { it.items }.map { it.videoId }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals("Late night", HomeRows.loved(heard, emptyList(), "Songs you love", hour = 23, now = now).first().title)
    }

    @Test fun aNewListenerGetsTheirPlaylists() {
        val rows = HomeRows.loved(emptyList(), (1..8).map { song(it) }, "Songs you love", hour = 12, now = now)
        assertEquals(listOf("Songs you love" to 8), rows.map { it.title to it.items.size })
        assertTrue(HomeRows.loved(emptyList(), emptyList(), "Songs you love", hour = 12, now = now).isEmpty())
    }

    @Test fun nearOffersNothingAlreadyKnown() = runBlocking {
        val known = listOf(song(1), song(2))
        val near = HomeRows.near(listOf("Artist 1" to song(1)), known) { listOf(song(1), Song("other", "Song 2 (Official Video)", "Artist 2", null)) + (3..9).map { song(it) } }
        assertEquals("Artist 1", near.single().because)
        assertEquals((3..9).map { "video$it" }, near.single().songs.map { it.videoId })
    }

    @Test fun aStationIsNotOneArtist() {
        val songs = (1..4).map { song(it, "Same") } + (5..8).map { song(it) }
        val mixed = Taste.mix(songs)
        assertEquals(songs.toSet(), mixed.toSet())
        assertEquals(1, mixed.take(3).count { it.artist == "Same" })
    }
}
