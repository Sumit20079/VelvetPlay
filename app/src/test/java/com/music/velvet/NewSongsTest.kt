package com.music.velvet

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class NewSongsTest {
    private fun release(id: String, about: String) = ShelfItem(id, about, null, null, "MPREb_$id")
    private val page = listOf(HomeShelf("Albums", listOf(release("a", "Album • 2024"))), HomeShelf("Singles", listOf(release("b", "Single • 2026"), release("c", "2026"))))
    private val may = LocalDate.of(2026, 5, 1)

    @Test fun `the first look is only a look`() {
        val (news, known) = NewSongs.fresh(page, null, may)
        assertEquals(emptyList<ShelfItem>(), news)
        assertEquals(3, known.size)
        assertEquals(emptyList<ShelfItem>(), NewSongs.fresh(page, known, may).first)
    }

    @Test fun `new this year is news, old put up again is not`() {
        assertEquals(listOf("b"), NewSongs.fresh(page, setOf("MPREb_c"), may).first.map { it.title })
        assertEquals(listOf("a"), NewSongs.fresh(page, setOf("MPREb_b", "MPREb_c"), LocalDate.of(2025, 1, 3)).first.map { it.title })
    }

    @Test fun `what has gone from the page stays known`() {
        assertEquals(true, "MPREb_old" in NewSongs.fresh(page, setOf("MPREb_old"), may).second)
    }

    @Test fun `watches the asked for and the most played, never the unwanted`() {
        fun heard(artist: String, plays: Int) = Heard(Song(artist, "t", artist, null, null, artistId = "UC$artist"), plays, 0)
        val said = Taste.Said(artists = mapOf("w" to Taste.Artist("w", "UCw", vote = Taste.MORE), "l" to Taste.Artist("l", "UCl", vote = Taste.LESS)), neverArtists = listOf(Taste.Artist("n")))
        assertEquals(listOf("UCw", "UCb", "UCa"), NewSongs.watched(listOf(heard("a", 5), heard("b", 9), heard("l", 40), heard("n", 40), heard("x", 1)), said).keys.toList())
    }
}
