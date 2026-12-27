package com.music.velvet

import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TasteTest {
    private var kept = ""
    @BeforeTest fun fresh() = Taste.open(null) { kept = it }

    private fun song(title: String, artist: String, id: String = title) = Song(videoId = id, title = title, artist = artist, thumbnailUrl = null, durationText = null)
    private fun artist(name: String) = Taste.Artist(name)

    @Test fun languagesByScriptAndByWord() {
        assertEquals(Tongue.BENGALI, Tongue.of("বৃষ্টির চিঠি"))
        assertEquals(Tongue.BENGALI, Tongue.of("Ami Sudhu Cheyechi Tomay"))
        assertEquals(Tongue.BENGALI, Tongue.of("Tomake Chai"))
        assertEquals(Tongue.HINDI, Tongue.of("Tum Hi Ho"))
        assertEquals(Tongue.HINDI, Tongue.of("Kabhi Jo Baadal Barse"))
        assertEquals(Tongue.HINDI, Tongue.of("तुम ही हो"))
        assertEquals(Tongue.KOREAN, Tongue.of("봄날"))
        assertEquals(Tongue.JAPANESE, Tongue.of("Lemon", "よねづけんし"))
        for (title in listOf("Blinding Lights", "Main Street Lights Tonight", "Shape of You", "Hello", "Let Her Go", "Mon Soon Season Is Here", "Na Na Na", "Ho Hey", "Hi")) {
            assertEquals(Tongue.ENGLISH, Tongue.of(title), title)
        }
    }

    /** Titles that say nothing by themselves, which most Hindi and Bengali ones don't. */
    @Test fun languagesByWhoSingsThem() {
        for ((title, by) in listOf("Kesariya" to "Pritam, Arijit Singh & Amitabh Bhattacharya", "Kabira" to "Pritam", "Iktara" to "Amit Trivedi", "Faasle" to "Aditya Rikhari", "Masakali" to "Mohit Chauhan", "Tere Bina" to "A.R. Rahman", "Ajab Si" to "Vishal-Shekhar")) assertEquals(Tongue.HINDI, Tongue.of(title, by), title)
        for ((title, by) in listOf("Boba Tunnel" to "Anupam Roy", "Bishakto Manush" to "Rupam Islam & Fossils", "Mon Majhi Re" to "Arijit Singh", "Tumi Jake Bhalobaso (From \"Praktan\")" to "Iman Chakraborty", "Tomake Chai" to "Arijit Singh", "Ke Tui Bol" to "Arijit Singh")) assertEquals(Tongue.BENGALI, Tongue.of(title, by), title)
        assertEquals(Tongue.PUNJABI, Tongue.of("Excuses", "AP Dhillon, Gurinder Gill"))
        for ((title, by) in listOf("Blinding Lights" to "The Weeknd", "Pon de Replay" to "Rihanna", "Oh, Pretty Woman" to "Roy Orbison", "Get Busy" to "Sean Paul", "Layla" to "Derek & The Dominos")) assertEquals(Tongue.ENGLISH, Tongue.of(title, by), title)
    }

    @Test fun languagesLearntFromTheirOtherSongs() {
        assertEquals(Tongue.ENGLISH, Tongue.of("Silence", "Nobody Known"))
        Singers.learn(listOf("Tum Hi Ho", "Tera Mera Dil", "Kabhi Jo Baadal Barse").map { song(it, "Nobody Known") })
        assertEquals(Tongue.HINDI, Tongue.of("Silence", "Nobody Known"))
        Singers.learn(emptyList())
    }

    @Test fun moodsAreNotReadOffAFilmsName() {
        assertTrue(Mood.of("Kesariya", "Brahmastra (Original Motion Picture Soundtrack)").isEmpty())
        assertTrue(Mood.of("Twist", "Love Aaj Kal").isEmpty())
        assertEquals(setOf(Mood.CALM), Mood.of("Raabta", "Lofi Flip"))
        assertEquals(setOf(Mood.LOVE), Mood.of("Love Story", "Fearless"))
    }

    @Test fun lessMeansNotPutForward() {
        Taste.vote(artist("Tired of"), Taste.LESS)
        assertFalse(Taste.welcomes(song("X", "Somebody, Tired Of")))
        assertTrue(Taste.allows(song("X", "Tired Of")))
        assertFalse(Taste.welcomes("Tired of"))
        assertTrue(Taste.welcomes("Loved"))
    }

    @Test fun pickingAgainLetsGoOfWhatIsNoLongerPicked() {
        Taste.start(setOf(Tongue.BENGALI, Tongue.ENGLISH), listOf(artist("One"), artist("Two")))
        Taste.vote(artist("Three"), Taste.LESS)
        Taste.later()
        assertEquals(setOf("One", "Two"), Taste.asked().mapTo(HashSet()) { it.name })
        Taste.start(setOf(Tongue.BENGALI), listOf(artist("Two")))
        assertEquals(listOf("Two"), Taste.asked().map { it.name })
        assertEquals(setOf(Tongue.BENGALI), Taste.said.value.tongues.filterValues { it > 0 }.keys)
        assertEquals(Taste.LESS, Taste.said.value.artists["three"]?.vote)
    }

    @Test fun neverAgainCoversOtherUploadsAndNothingElse() {
        Taste.neverAgain(song("Tin Roof (Official Video)", "Riverline", "aaa"))
        assertFalse(Taste.allows(song("Tin Roof", "Riverline", "bbb")))
        assertFalse(Taste.allows(song("Tin Roof [4K]", "Riverline, Mitali Sen", "ccc")))
        assertTrue(Taste.allows(song("Tin Roof", "Somebody Else", "ddd")))
        assertTrue(Taste.allows(song("Long Way South", "Riverline", "eee")))
        Taste.forgive(Taste.said.value.neverSongs.single())
        assertTrue(Taste.allows(song("Tin Roof", "Riverline", "aaa")))
    }

    @Test fun neverAgainArtistCoversFeaturesAndTheirOwnCard() {
        Taste.neverAgain(artist("The Weeknd"))
        assertFalse(Taste.allows(song("X", "Weeknd")))
        assertFalse(Taste.allows(song("X", "Ariana Grande feat. The Weeknd")))
        assertTrue(Taste.allows(song("The Weeknd was here", "Another")))
        assertFalse(Taste.allows(ShelfItem("The Weeknd", "Artist", null, null, "UC1")))
        assertTrue(Taste.allows(ShelfItem("Something", "Album • Else", null, null, "MP1")))
    }

    @Test fun arrangesByWhatWasSaid() {
        Taste.vote(artist("Loved"), Taste.MORE)
        Taste.vote(artist("Tired of"), Taste.LESS)
        Taste.vote(Tongue.BENGALI, Taste.MORE)
        val plain = song("Plain", "Nobody")
        val songs = listOf(plain, song("Meh", "Tired of"), song("Amar Mon", "Someone"), song("Yes", "Loved"))
        assertEquals(listOf("Yes", "Amar Mon", "Plain", "Meh"), Taste.arrange(songs).map { it.title })
        assertEquals(listOf("Yes", "Amar Mon", "Plain"), Taste.arrange(songs, atLeast = 3).map { it.title })
    }

    @Test fun survivesBeingKept() {
        Taste.start(setOf(Tongue.BENGALI), listOf(artist("Loved")))
        Taste.neverAgain(song("Gone", "X"))
        val before = Taste.said.value
        Taste.open(kept) {}
        assertEquals(before, Taste.said.value)
        Taste.open("{broken", {})
        assertEquals(Taste.Said(), Taste.said.value)
    }

    @Test fun smartPlaylists() {
        val now = 1_000L * Smart.DAY
        fun heard(title: String, plays: Int, daysAgo: Int, lately: Int = 0, late: Int = 0) = Heard(song(title, "A $title"), plays, now - daysAgo * Smart.DAY, lately, late)
        val all = listOf(heard("fresh", 9, 1, lately = 5), heard("old love", 9, 90), heard("once", 1, 200), heard("night", 3, 2, lately = 1, late = 3))
        assertEquals(listOf("fresh"), Smart.REPEAT.of(all, now).map { it.title })
        assertEquals(listOf("old love"), Smart.FORGOTTEN.of(all, now).map { it.title })
        assertEquals(listOf("night"), Smart.LATE.of(all, now).map { it.title })
        assertEquals(listOf("fresh", "old love"), Smart.top(all, 2, now).map { it.title })
        assertTrue(Smart.entries.all { it.of(emptyList(), now).isEmpty() })
    }

    @Test fun findsRepeatsButKeepsTheFirstAndOtherTakes() {
        val songs = listOf(song("One", "A", "1"), song("Two", "A", "2"), song("One (Lyrics)", "A", "3"), song("Two", "A", "2"), song("One", "B", "4"), song("One (Live)", "A", "5"), song("One [Remix Video]", "A", "6"))
        assertEquals(listOf("3", "2"), Untidy.of(songs.map { it to false }).repeats.map { it.videoId })
        // The first copy no longer plays, so the second is the one to keep.
        val broken = Untidy.of(songs.mapIndexed { i, s -> s to (i == 0) })
        assertEquals(listOf("1"), broken.gone.map { it.videoId })
        assertEquals(listOf("2"), broken.repeats.map { it.videoId })
    }

    @Test fun codesTravelInAMessage() {
        val me = TasteCode("Sumit", listOf("Arijit Singh", "Anupam Roy", "Coldplay"), listOf("Tum Hi Ho" to "Arijit Singh", "বোঝে না" to "অরিজিৎ সিং"), listOf(Tongue.BENGALI, Tongue.HINDI))
        val sent = "hey try this: ${me.encode()} 🎧"
        assertEquals(me, TasteCode.decode(sent))
        assertNull(TasteCode.decode("hello"))
        assertNull(TasteCode.decode(me.encode().dropLast(12)))
        assertEquals(100, me.match(me).percent)
        val other = TasteCode("X", listOf("Metallica"), listOf("One" to "Metallica"), listOf(Tongue.ENGLISH))
        assertEquals(0, me.match(other).percent)
        val near = TasteCode("Y", listOf("Coldplay", "arijit singh", "Adele"), emptyList(), listOf(Tongue.HINDI))
        val match = me.match(near)
        assertEquals(listOf("Arijit Singh", "Coldplay"), match.artists)
        assertTrue(match.percent in 45..90, "${match.percent}")
        // Whichever of the two asks.
        assertEquals(match.percent, near.match(me).percent)
    }
}
