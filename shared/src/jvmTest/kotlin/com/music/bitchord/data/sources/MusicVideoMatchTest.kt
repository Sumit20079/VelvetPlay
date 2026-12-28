package com.music.bitchord.data.sources

import com.music.bitchord.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Switching to the video of "Gehra Hua" played a fan's still picture, for having the same length. */
class MusicVideoMatchTest {
    private val song = TrackMatcher.targetOf(Song("audio", "Gehra Hua (From \"Dhurandhar\")", "Shashwat Sachdev, Arijit Singh, Armaan Khan", null, "6:01"))
    private fun video(id: String, title: String, by: String, length: String) = Song(id, title, by, null, length, isVideo = true)
    private val fan = video("fan", "Gehra Hua (From \"Dhurandhar\")", "BeingPrisha", "6:02")

    @Test fun `a stranger's upload is not the video, whatever its length`() = assertNull(TrackMatcher.bestVideo(listOf(fan), song))

    /** Right for sound, which is what [TrackMatcher.best] is for, and what used to choose the video too. */
    @Test fun `the rule for sound does take it`() = assertEquals("fan", TrackMatcher.best(listOf(fan), song)?.videoId)

    @Test fun `the label's own, which names the singers, is`() =
        assertEquals("label", TrackMatcher.bestVideo(listOf(fan, video("label", "Gehra Hua - Full Video | Dhurandhar | Shashwat Sachdev, Arijit Singh", "Some Label", "5:10")), song)?.videoId)

    @Test fun `one credited to the artist comes before it`() =
        assertEquals("own", TrackMatcher.bestVideo(listOf(video("label", "Gehra Hua | Arijit Singh", "Some Label", "6:00"), video("own", "Gehra Hua", "Arijit Singh", "6:20")), song)?.videoId)

    @Test fun `a live take or another song is not`() =
        assertNull(TrackMatcher.bestVideo(listOf(video("live", "Gehra Hua (Live)", "Arijit Singh", "6:01"), video("other", "Kesariya", "Arijit Singh", "4:28")), song))
}
