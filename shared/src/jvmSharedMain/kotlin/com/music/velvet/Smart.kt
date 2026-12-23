package com.music.velvet

import com.music.bitchord.data.model.Song

/** One song and how it has been listened to. */
data class Heard(
    val song: Song,
    val plays: Int,
    /** When it was last played, in milliseconds. */
    val last: Long,
    /** Plays within the last two weeks. */
    val lately: Int = 0,
    /** Plays begun between eleven at night and four in the morning. */
    val late: Int = 0,
)

/** Playlists that fill themselves from what is listened to. */
enum class Smart(val id: String, val label: String, val detail: String) {
    REPEAT("velvet:repeat", "On repeat", "What you can't stop playing these two weeks"),
    FORGOTTEN("velvet:forgotten", "Forgotten favourites", "Songs you loved and haven't played in a while"),
    LATE("velvet:late", "Late night", "What you play after eleven");

    fun of(heard: List<Heard>, now: Long = System.currentTimeMillis()): List<Song> = when (this) {
        REPEAT -> heard.filter { it.lately >= 2 }.sortedByDescending { it.lately }
        // Loved is judged against the listener's own numbers: two plays is a lot for some, and nothing for others.
        FORGOTTEN -> {
            val loved = heard.map { it.plays }.sorted().let { if (it.isEmpty()) 0 else it[it.size * 2 / 3] }.coerceIn(2, 8)
            heard.filter { it.plays >= loved && now - it.last > MONTH }.sortedByDescending { it.plays }
        }
        LATE -> heard.filter { it.late >= 2 }.sortedByDescending { it.late }
    }.map { it.song }.filter(Taste::allows).distinctBy { Taste.songKey(it.title, it.artist) }.take(MOST)

    companion object {
        private const val MOST = 50
        const val DAY = 24L * 60 * 60 * 1000
        const val MONTH = 30 * DAY

        fun ofId(id: String): Smart? = entries.firstOrNull { it.id == id }

        /** The songs played most, with the last three months counting double: what is worth keeping on the phone. */
        fun top(heard: List<Heard>, count: Int, now: Long = System.currentTimeMillis()): List<Song> = heard
            .filter { it.plays > 0 && Taste.allows(it.song) }
            .sortedByDescending { it.plays * (if (now - it.last < 3 * MONTH) 2 else 1) + it.lately }
            .map { it.song }.distinctBy { Taste.songKey(it.title, it.artist) }.take(count)
    }
}

/** A playlist's own faults. */
data class Untidy(
    /** The later copies of songs that are in it twice or more. */
    val repeats: List<Song>,
    /** Those that can't be played any more. */
    val gone: List<Song>,
) {
    companion object {
        /** [rows] are its songs in order, each with whether it can't be played any more. */
        fun of(rows: List<Pair<Song, Boolean>>): Untidy {
            val seen = HashSet<String>()
            val (gone, here) = rows.partition { it.second }
            // One that is gone is no first copy: the one that still plays is the one to keep.
            val repeats = here.map { it.first }.filter { song ->
                val new = seen.add("id:" + song.videoId)
                !(seen.add(Taste.songKey(song.title, song.artist)) && new)
            }
            return Untidy(repeats, gone.map { it.first })
        }
    }
}
