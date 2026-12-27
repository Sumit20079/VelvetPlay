package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlin.random.Random

/** One reason a song is playing. What it says is put into words where it is shown. */
data class Reason(val kind: Kind, val name: String = "", val count: Int = 0, val art: String? = null) {
    enum class Kind { PICKED, ASKED, LOVES, AFTER, TONGUE, MOOD, AGAIN, NEVER, RADIO }
}

/** Why a song was put forward: only what the app really knows, and never a guess at how it sounds. */
object Why {
    /**
     * [after] is the song it was put after, where the app chose it by itself.
     * [picked] is set for one that was chosen by hand.
     */
    fun of(song: Song, heard: List<Heard>, said: Taste.Said, after: Song?, picked: Boolean): List<Reason> = buildList {
        if (picked) add(Reason(Reason.Kind.PICKED, art = song.thumbnailUrl))
        val names = Taste.names(song.artist)
        val asked = said.artists.entries.firstOrNull { it.key in names && it.value.vote > 0 }
        if (asked != null) add(Reason(Reason.Kind.ASKED, asked.value.name, art = asked.value.art ?: song.thumbnailUrl))
        // Loved is judged against the rest of what they play, so that a handful of plays isn't called love.
        val plays = HashMap<String, Int>()
        for (h in heard) for (name in Taste.names(h.song.artist)) plays.merge(name, h.plays, Int::plus)
        val top = plays.entries.sortedByDescending { it.value }.take(12).filter { it.value >= 5 }
        val loved = top.firstOrNull { it.key in names }?.takeIf { it.key != asked?.key }
        if (loved != null) {
            val best = heard.filter { loved.key in Taste.names(it.song.artist) }.maxBy { it.plays }.song
            add(Reason(Reason.Kind.LOVES, spelled(song, loved.key), loved.value, best.thumbnailUrl))
        }
        if (after != null && after.videoId != song.videoId) add(Reason(Reason.Kind.AFTER, after.title, art = after.thumbnailUrl))
        val tongue = Tongue.of(song.title, song.artist)
        if ((said.tongues[tongue] ?: 0) > 0) add(Reason(Reason.Kind.TONGUE, tongue.label, art = song.thumbnailUrl))
        Mood.of(song.title, song.albumName).firstOrNull { (said.moods[it] ?: 0) > 0 }?.let { add(Reason(Reason.Kind.MOOD, it.label, art = song.thumbnailUrl)) }
        val before = heard.filter { it.song.videoId == song.videoId || Taste.songKey(it.song.title, it.song.artist) == Taste.songKey(song.title, song.artist) }.sumOf { it.plays }
        if (before == 0 && !picked) add(Reason(Reason.Kind.NEVER, art = song.thumbnailUrl)) else if (before >= 3) add(Reason(Reason.Kind.AGAIN, count = before, art = song.thumbnailUrl))
        if (isEmpty()) add(Reason(Reason.Kind.RADIO, art = song.thumbnailUrl))
    }.take(3)

    /** The artist's name as the song writes it. */
    private fun spelled(song: Song, key: String) = song.artist.split(Regex("\\s*(?:,|&| feat\\.? | ft\\.? | x )\\s*")).firstOrNull { Taste.key(it) == key } ?: song.artist
}

/** Ten songs to name from three seconds of each. */
data class Round(val ids: List<String>, /** What whoever sent it got, and who that is. Null for one of their own. */ val points: Int? = null, val by: String = "") {
    companion object { const val SONGS = 10; const val FEWEST = 8 }
}

/** One question: the song playing, among others that it might be. */
data class Question(val song: Song, val answers: List<Song>)

object Guess {
    /** A round out of [songs], best known first. Null where there are too few to choose between. */
    fun questions(songs: List<Song>, random: Random = Random): List<Question>? {
        val each = songs.distinctBy { Taste.songKey(it.title, it.artist) }.distinctBy { short(it).lowercase() }
        // Files on the phone can't be sent to a friend to guess, so they are for when there is nothing else.
        val known = each.filter(::sendable).takeIf { it.size >= Round.FEWEST } ?: each
        if (known.size < Round.FEWEST) return null
        // From the best known sixty, so a round isn't the same ten every time.
        val chosen = known.take(60).shuffled(random).take(Round.SONGS)
        return chosen.map { ask(it, known, random) }
    }

    /** Whether a friend could hear it too. */
    fun sendable(song: Song) = song.videoId.length == 11 && song.localUri == null

    /** The questions of a round that was sent, whose songs are [songs]. */
    fun again(songs: List<Song>, random: Random = Random): List<Question> = songs.map { ask(it, songs, random) }

    private fun ask(song: Song, from: List<Song>, random: Random): Question {
        val tongue = Tongue.of(song.title, song.artist)
        // The rest in the same language where there are enough: one name in another script gives it away.
        val others = from.filter { it != song }.shuffled(random).sortedBy { Tongue.of(it.title, it.artist) != tongue }.take(3)
        return Question(song, (others + song).shuffled(random))
    }

    /** A title without what it was a version of, which is only noise on a button. */
    fun short(song: Song) = song.title.substringBefore(" (").substringBefore(" [").substringBefore(" | ").ifBlank { song.title }
}

/** What the sky is doing, as far as songs are concerned. */
enum class Sky(internal vararg val words: String) {
    STORM("storm", "thunder", "jhor", "toofan", "ঝড়"),
    RAIN("rain", "raindrops", "rainy", "brishti", "bristi", "barsaat", "barish", "baarish", "sawan", "megh", "monsoon", "বৃষ্টি", "মেঘ", "बारिश"),
    HOT("summer", "sun", "sunshine", "beach", "sunny", "garmi"),
    NIGHT("night", "raat", "midnight", "moon", "chand", "রাত", "চাঁদ");

    fun fits(song: Song): Boolean { val words = song.title.lowercase().split(Regex("[^\\p{L}\\p{M}]+")); return this.words.any { mine -> words.any { it == mine || mine[0].code > 0x24F && it.startsWith(mine) } } }

    companion object {
        /** [code] is the World Meteorological Organization's number for the weather, [heat] in degrees. */
        fun of(code: Int?, heat: Double?, hour: Int, wanted: Set<Sky>): Sky? = when {
            code != null && code >= 95 && STORM in wanted -> STORM
            code != null && (code in 51..67 || code in 80..82 || code >= 95) -> RAIN
            heat != null && heat >= 33 && hour in 9..18 && HOT in wanted -> HOT
            (hour >= 23 || hour < 4) && NIGHT in wanted -> NIGHT
            else -> null
        }
    }
}

/** The stretch of a song that people go back to. */
object Best {
    private const val LEAST = 28_000L
    private const val MOST = 60_000L

    /** From [startMs] for as long as [heat], one number for every [stepMs], stays up. */
    fun part(startMs: Long, heat: List<Float>, stepMs: Long, lengthMs: Long): LongRange {
        val start = startMs.coerceAtLeast(0)
        var end = start + 42_000
        if (heat.isNotEmpty() && stepMs > 0) {
            val from = (start / stepMs).toInt().coerceIn(0, heat.lastIndex)
            val high = heat.subList(from, minOf(heat.size, from + (30_000 / stepMs).toInt() + 1)).max()
            var i = from + (LEAST / stepMs).toInt()
            while (i < heat.size && heat[i] >= high * .62f) i++
            end = i * stepMs
        }
        end = end.coerceIn(start + LEAST, start + MOST)
        return start..if (lengthMs > 0) end.coerceAtMost(lengthMs) else end
    }
}
