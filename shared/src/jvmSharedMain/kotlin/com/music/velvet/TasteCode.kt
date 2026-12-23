package com.music.velvet

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/** Somebody's taste, small enough to send in a message: their name, and who and what they play most, first first. */
data class TasteCode(val name: String, val artists: List<String>, val songs: List<Pair<String, String>>, val tongues: List<Tongue>) {

    fun encode(): String {
        val text = listOf(
            name.clean(), artists.take(ARTISTS).joinToString(CELL) { it.clean() },
            songs.take(SONGS).joinToString(CELL) { (title, artist) -> title.clean() + PAIR + artist.clean() },
            tongues.joinToString(CELL) { it.name },
        ).joinToString(ROW)
        val out = ByteArrayOutputStream()
        val deflater = Deflater(9, true).apply { setInput(text.toByteArray()); finish() }
        val buffer = ByteArray(1024)
        while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
        deflater.end()
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** How alike two people are, 0 to 100, and why. */
    data class Match(val percent: Int, val artists: List<String>, val songs: List<Pair<String, String>>, val tongues: List<Tongue>)

    fun match(other: TasteCode): Match {
        // Shared favourites count for more the higher they stand on both lists.
        fun <T> alike(a: List<T>, b: List<T>, key: (T) -> String): Pair<Double, List<T>> {
            if (a.isEmpty() || b.isEmpty()) return 0.0 to emptyList()
            val at = b.withIndex().associate { (i, v) -> key(v) to i }
            fun worth(i: Int) = 1.0 / (1 + i * .12)
            val shared = a.withIndex().filter { key(it.value) in at }
            val got = shared.sumOf { (i, v) -> worth(i) * worth(at.getValue(key(v))) }
            val most = (0 until minOf(a.size, b.size)).sumOf { worth(it) * worth(it) }
            return got / most to shared.sortedBy { (i, v) -> i + at.getValue(key(v)) }.map { it.value }
        }
        val (byArtist, artists) = alike(artists, other.artists) { Taste.key(it) }
        val (bySong, songs) = alike(songs, other.songs) { Taste.songKey(it.first, it.second) }
        val common = tongues.filter { it in other.tongues }
        val byTongue = if (tongues.isEmpty() || other.tongues.isEmpty()) 0.0 else common.size.toDouble() / minOf(tongues.size, other.tongues.size)
        // Two people rarely share more than a few of thirty artists, so a little in common is already a lot.
        fun lift(share: Double) = Math.sqrt(share.coerceIn(0.0, 1.0))
        val percent = (lift(byArtist) * 62 + lift(bySong) * 20 + byTongue * 18).toInt().coerceIn(0, 100)
        return Match(percent, artists, songs, common)
    }

    companion object {
        private const val PREFIX = "VELVET-"
        private const val ARTISTS = 30
        private const val SONGS = 20
        private const val ROW = "\u001E"
        private const val CELL = "\u001F"
        private const val PAIR = "\u001D"
        private const val MOST_BYTES = 16_384

        private fun String.clean() = filter { it >= ' ' }.take(60)

        /** Finds the code wherever it is in [text]: people paste the whole message. Null if there is none, or it was cut. */
        fun decode(text: String): TasteCode? = runCatching {
            val code = Regex("$PREFIX([A-Za-z0-9_-]+)").find(text)!!.groupValues[1]
            val inflater = Inflater(true).apply { setInput(Base64.getUrlDecoder().decode(code)) }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (!inflater.finished()) {
                val n = inflater.inflate(buffer)
                // Cut short, or made to swell: neither is a code of ours.
                if (n == 0 || out.size() > MOST_BYTES) return null
                out.write(buffer, 0, n)
            }
            inflater.end()
            val rows = out.toString("UTF-8").split(ROW)
            fun cells(i: Int) = rows[i].split(CELL).filter { it.isNotBlank() }
            TasteCode(
                rows[0], cells(1), cells(2).map { it.substringBefore(PAIR) to it.substringAfter(PAIR, "") },
                cells(3).mapNotNull { n -> Tongue.entries.firstOrNull { it.name == n } },
            )
        }.getOrNull()
    }
}
