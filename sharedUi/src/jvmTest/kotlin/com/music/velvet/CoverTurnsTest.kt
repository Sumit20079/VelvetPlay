package com.music.velvet

import com.music.bitchord.data.model.Song
import com.music.velvet.ui.COVER_TURNS
import com.music.velvet.ui.coverAt
import com.music.velvet.ui.coverWait
import com.music.velvet.ui.still
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A cover that failed once stayed blank for as long as the song played. */
class CoverTurnsTest {
    private val url = "https://lh3.googleusercontent.com/abc=w120-h120-l90-rj"

    @Test fun `big first, then as it came, then YouTube's own, then round again`() {
        val spare = Song("dQw4w9WgXcQ", "t", "a", url).still()
        assertEquals(listOf("w1080-h1080" to true, "w120-h120" to true, "hqdefault" to true, "w1080-h1080" to true), (0..3).map { turn ->
            val want = listOf("w1080-h1080", "w120-h120", "hqdefault")[turn % 3]
            want to (coverAt(url, spare, turn, 1080)!!.contains(want))
        })
    }

    @Test fun `a song without a cover shows YouTube's own at once`() = assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", coverAt(null, Song("dQw4w9WgXcQ", "t", "a", null).still(), 0, 1080))

    @Test fun `a file on the phone has none there`() = assertNull(Song("content://media/1", "t", "a", null).still())

    @Test fun `it gives up after about a minute`() = assertEquals(63_000L, (1..COVER_TURNS).sumOf { coverWait(it) })
}
