package com.music.bitchord.data

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.SpotifyImporter
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistTasteTest {
    private var n = 0
    private fun song(artist: String, id: String? = "UC_$artist") =
        Song(videoId = "v%010d".format(n++), title = "t$n", artist = artist, thumbnailUrl = null, artistId = id)

    @Test
    fun aNewListenerIsRankedByTheirPlaylists() {
        val saved = PlaylistTaste.artistsIn(List(5) { song("Anupam") } + List(2) { song("Rupam") } + song("Nobody", null))
        assertEquals(listOf("Anupam" to 5, "Rupam" to 2), saved.map { it.first.name to it.second })
        assertEquals(listOf("Anupam", "Rupam"), TopPicks.rankArtists(emptyList(), emptyList(), saved = saved).map { it.name })
    }

    @Test
    fun savingMovesTheRankingAndIsLearned() {
        val history = listOf(song("Played"), song("Saved"))
        val saved = listOf(ArtistRef("Saved", "UC_Saved") to 10)
        assertEquals("Played", TopPicks.rankArtists(history, emptyList()).first().name)
        assertEquals("Saved", TopPicks.rankArtists(history, emptyList(), saved = saved).first().name)
        val learned = TopPicks.updateAffinity(emptyMap(), history, TopPicks.LocalTaste(playlistArtists = saved))
        assertTrue(learned.getValue("UC_Saved") > learned.getValue("UC_Played"))
    }

    @Test
    fun oneImportedDiscographyIsCapped() {
        fun affinity(songs: Int) = TopPicks.updateAffinity(
            emptyMap(), emptyList(), TopPicks.LocalTaste(playlistArtists = listOf(ArtistRef("A", "UC_A") to songs)),
        ).getValue("UC_A")
        assertEquals(affinity(20), affinity(900))
    }

    @Test
    fun aRowAlwaysHasSomeoneFromThePlaylists() {
        val strangers = (1..3).map { ArtistRef("H$it", "UC_H$it") }
        val saved = listOf(ArtistRef("Saved", "UC_Saved"))
        val row = TopPicks.withPlaylistArtist(strangers, saved, emptySet(), Random(1))
        assertEquals(3, row.size)
        assertTrue(saved.first() in row)
        assertEquals(strangers, TopPicks.withPlaylistArtist(strangers, emptyList(), emptySet(), Random(1)))
    }

    @Test
    fun storedTasteSurvivesARoundTrip() {
        val stored = PlaylistTaste.Stored("me", 5L, mapOf("PL1" to PlaylistTaste.tracksOf(listOf(song("অনুপম")))))
        assertEquals(stored, PlaylistTaste.decode(PlaylistTaste.encode(stored)))
        assertNull(PlaylistTaste.decode("not json"))
    }

    @Test
    fun youtubePlaylistLinksAreRead() {
        val id = "PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"
        listOf(
            "https://music.youtube.com/playlist?list=$id&si=abc",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=$id&index=2",
            "https://youtu.be/dQw4w9WgXcQ?list=$id",
            "Listen to this: https://youtube.com/playlist?list=$id",
        ).forEach { assertEquals(id, youtubePlaylistId(it), it) }
        listOf(
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVMdQw4w9WgXcQ",
            "https://notyoutube.com/playlist?list=$id",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/playlist?list=WL",
            "hello", "",
        ).forEach { assertNull(youtubePlaylistId(it), it) }
    }

    @Test
    fun aSpotifyLinkIsFoundInsideSharedText() {
        val id = "37i9dQZF1DXcBWIGoYBM5M"
        assertEquals(id, SpotifyImporter.extractPlaylistId("Check this out https://open.spotify.com/playlist/$id?si=1"))
    }
}
