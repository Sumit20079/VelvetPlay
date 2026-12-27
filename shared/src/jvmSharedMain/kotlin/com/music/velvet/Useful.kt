package com.music.velvet

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import kotlinx.serialization.Serializable

/** What can go in the bag for a trip. */
enum class Packing { LIKED, NEW, CALM, LOUD, TONGUE }

/** A song put by for a trip, as much of it as is needed to fetch it later. */
@Serializable
data class Packed(val id: String, val title: String, val artist: String, val art: String? = null, val length: String? = null, val artistId: String? = null, val albumId: String? = null, val album: String? = null) {
    fun song() = Song(videoId = id, title = title, artist = artist, thumbnailUrl = art, durationText = length, artistId = artistId, albumId = albumId, albumName = album, localUri = id.takeIf { "://" in it })
    companion object { fun of(song: Song) = Packed(song.videoId, song.title, song.artist, song.thumbnailUrl, song.durationText, song.artistId, song.albumId, song.albumName) }
}

object Trip {
    /** For a song that doesn't say. */
    private const val USUAL = 4 * 60_000L

    fun length(song: Song): Long = song.durationMillis().takeIf { it > 0 } ?: USUAL
    fun length(songs: List<Song>): Long = songs.sumOf(::length)

    /** Enough songs for [minutes], some from each of [pools] in turn, and none of them twice. */
    fun pack(pools: List<List<Song>>, minutes: Int): List<Song> {
        val wanted = minutes * 60_000L
        val left = pools.map { ArrayDeque(it) }
        val seen = HashSet<String>()
        val bag = ArrayList<Song>()
        var ms = 0L
        while (ms < wanted && left.any { it.isNotEmpty() }) for (pool in left) {
            if (ms >= wanted) break
            var song = pool.removeFirstOrNull()
            // An hour-long mix would be the whole trip.
            while (song != null && (length(song) > 12 * 60_000 || !Taste.allows(song) || !seen.add(Taste.songKey(song.title, song.artist)))) song = pool.removeFirstOrNull()
            if (song != null) { bag += song; ms += length(song) }
        }
        return bag
    }
}

/** Bytes used on mobile data, by day. */
data class DataDays(val days: Map<String, Long> = emptyMap()) {
    fun plus(day: String, bytes: Long) = DataDays((days + (day to (days[day] ?: 0L) + bytes)).entries.sortedBy { it.key }.takeLast(KEPT).associate { it.key to it.value })
    fun text() = days.entries.joinToString(" ") { "${it.key}=${it.value}" }

    companion object {
        private const val KEPT = 31
        fun of(text: String?) = DataDays(text.orEmpty().split(' ').mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { (day, n) -> n.toLongOrNull()?.let { day to it } } }.toMap())
    }
}

/** Something saved on the phone that hasn't been listened to in a long time. */
data class Stale(val id: String, val title: String, val art: String?, val bytes: Long, /** Null if it never was. */ val last: Long?, /** Its songs' ids, where it is one loose song or several. */ val songs: List<String>, val whole: Boolean) {
    companion object {
        const val SOON = 60L * 24 * 60 * 60 * 1000
        const val LONG = 90L * 24 * 60 * 60 * 1000

        /** One saved file: its song, its size, and when it was saved. */
        data class File(val song: Song, val bytes: Long, val saved: Long)
        data class Release(val id: String, val title: String, val art: String?, val songs: List<String>)

        /** What of [files] can go: whole [releases] first, then songs that belong to none. Biggest first. */
        fun of(files: List<File>, releases: List<Release>, played: Map<String, Long>, now: Long): List<Stale> {
            val byId = files.associateBy { it.song.videoId }
            fun old(at: Long) = now - at >= SOON
            val held = HashSet<String>()
            val whole = releases.mapNotNull { release ->
                held += release.songs
                val here = release.songs.mapNotNull { byId[it] }.ifEmpty { return@mapNotNull null }
                val last = here.mapNotNull { played[it.song.videoId] }.maxOrNull()
                if (!old(last ?: here.maxOf { it.saved }) || !old(here.maxOf { it.saved })) null
                else Stale(release.id, release.title, release.art ?: here.first().song.thumbnailUrl, here.sumOf { it.bytes }, last, here.map { it.song.videoId }, true)
            }
            val loose = files.filter { it.song.videoId !in held }.mapNotNull { file ->
                val last = played[file.song.videoId]
                if (!old(maxOf(last ?: 0L, file.saved))) null else Stale(file.song.videoId, file.song.title, file.song.thumbnailUrl, file.bytes, last, listOf(file.song.videoId), false)
            }
            return (whole + loose).sortedByDescending { it.bytes }
        }
    }
}
