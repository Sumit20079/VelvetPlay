package com.music.velvet

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.sources.TrackMatcher

/** Another recording of a song. */
data class Take(val song: Song, val kind: Kind) {
    enum class Kind { ORIGINAL, ACOUSTIC, LIVE, REMASTER, REMIX, COVER }

    /** What sets it apart, as its own title says it: "Live at Wembley". Empty where the title only says the kind. */
    val note: String get() = BRACKET.findAll(song.title).map { it.groupValues[1].trim() }.plus(song.title.substringAfter(" - ", "").trim())
        .firstOrNull { part -> part.length in 3..40 && WORDS.getValue(kind).any { it in part.lowercase() } && part.lowercase() !in WORDS.getValue(kind) }.orEmpty()

    companion object {
        private val BRACKET = Regex("[(\\[]([^)\\]]+)[)\\]]")
        private val WORDS = mapOf(
            Kind.ORIGINAL to emptyList(),
            Kind.ACOUSTIC to listOf("acoustic", "unplugged", "stripped", "piano"),
            Kind.LIVE to listOf("live", "concert", "coke studio", "session"),
            Kind.REMASTER to listOf("remaster"),
            Kind.REMIX to listOf("remix", "mix", "slowed", "sped up", "lofi", "lo-fi", "mashup", "version"),
            Kind.COVER to listOf("cover", "reprise"),
        )
        private val NOT_MUSIC = Regex("\\b(?:karaoke|instrumental|tutorial|lesson|reaction|ringtone|8d|status|how to play|tribute|made famous)\\b")

        /** What to ask YouTube for, to have some of each kind. */
        fun questions(song: Song): List<String> {
            val name = Taste.songKey(song.title, "").substringBefore("|"); val by = Taste.names(song.artist).firstOrNull().orEmpty()
            return listOf("$name $by", "$name $by live", "$name $by acoustic", "$name $by remastered", "$name cover")
        }

        /** The same name, however it is packed: without brackets, dashes and what kind of take it is. */
        private fun core(title: String, artist: String): String = TrackMatcher.parseTitle(title, artist).words.filter { word -> WORDS.values.none { word in it } }.joinToString("").ifEmpty { TrackMatcher.parseTitle(title, artist).core }

        /** Which of [found] are other recordings of [song], best known first, and what each of them is. */
        fun of(song: Song, found: List<Song>): List<Take> {
            val name = core(song.title, song.artist)
            val by = Taste.names(song.artist) + song.artists.map { Taste.key(it.name) }
            val seen = HashSet<Any>()
            val takes = found.mapNotNull { other ->
                val low = other.title.lowercase()
                if (NOT_MUSIC.containsMatchIn(low) || core(other.title, other.artist) != name) return@mapNotNull null
                // An hour of it on repeat is not a recording of it.
                if (other.durationMillis() > 15 * 60_000L) return@mapNotNull null
                val theirs = (Taste.names(other.artist) + other.artists.map { Taste.key(it.name) }).any { it in by }
                val said = said(other.title)
                val kind = when { !theirs || said == Kind.COVER -> Kind.COVER; said != null -> said; else -> Kind.ORIGINAL }
                Take(other, kind)
            }
            // One of each: the same recording is there on the single, the album and the best-of.
            val own = Take(song, takes.firstOrNull { it.song.videoId == song.videoId }?.kind ?: said(song.title) ?: Kind.ORIGINAL)
            return (listOf(own) + takes).filter { take ->
                val fresh = seen.add(take.song.videoId)
                val length = take.song.durationMillis() / 6_000
                fresh && if (take.kind == Kind.COVER) seen.add("c" + Taste.names(take.song.artist).firstOrNull()) else (seen.add(take.kind to length) && (take.kind != Kind.ORIGINAL || seen.add("one")))
            }.groupBy { it.kind }.toSortedMap().flatMap { (kind, all) -> all.take(if (kind == Kind.COVER) 8 else 5) }
        }

        /** The kind a title names, in brackets, behind a dash or at its very end. "Live" in the middle of a name is only a word. */
        private fun said(title: String): Kind? {
            val low = title.lowercase()
            return listOf(Kind.COVER, Kind.ACOUSTIC, Kind.LIVE, Kind.REMASTER, Kind.REMIX).firstOrNull { kind -> WORDS.getValue(kind).any { Regex("(?:[(\\[]|- )[^)\\]]*\\b${Regex.escape(it)}").containsMatchIn(low) || low.endsWith(" $it") } }
        }
    }
}

/** A part of a song that is gone over again and again. */
data class Loop(val song: String, val startMs: Long, val endMs: Long, val times: Int = 0) {
    /** One end moved to [at], and the other kept far enough from it. */
    fun start(at: Long) = copy(startMs = at.coerceIn(0, endMs - SHORTEST))
    fun end(at: Long, length: Long) = copy(endMs = at.coerceIn(startMs + SHORTEST, length.coerceAtLeast(startMs + SHORTEST)))

    companion object {
        const val SHORTEST = 1_500L
        private const val USUAL = 15_000L

        /** Round [at]: from the line being sung, if it is known where that begins, to the end of a line some way on. */
        fun around(song: String, at: Long, length: Long, lines: List<Long>): Loop {
            val from = lines.lastOrNull { it <= at + 300 && at - it < 12_000 } ?: (at - 3_000)
            val to = lines.firstOrNull { it >= from + 10_000 && it <= from + 30_000 } ?: (from + USUAL)
            val end = if (length > 0) to.coerceAtMost(length - 500) else to
            return Loop(song, from.coerceIn(0, (end - SHORTEST).coerceAtLeast(0)), end.coerceAtLeast(SHORTEST))
        }
    }
}
