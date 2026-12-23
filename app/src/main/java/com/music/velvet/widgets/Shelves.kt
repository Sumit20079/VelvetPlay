package com.music.velvet.widgets

import android.content.Context
import com.music.bitchord.R
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.PlaylistTaste
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.data.stats.ListeningStats
import com.music.velvet.Smart
import com.music.velvet.Taste
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** The playlist each "Your playlists" widget holds, and its songs as they last were. */
internal object Shelves {
    @Serializable
    data class Held(val browseId: String, val title: String, val songs: List<PlaylistTaste.Track> = emptyList(), val readAt: Long = 0)
    class Ready(val browseId: String, val title: String, val songs: List<Song>)

    private const val FRESH_MS = 6 * 60 * 60_000L
    private const val MOST = 60
    private val json = Json { ignoreUnknownKeys = true }
    private fun key(widget: Int) = "velvet_shelf_$widget"

    fun held(widget: Int): Held? = AppSettings.note(key(widget))?.let { runCatching { json.decodeFromString(Held.serializer(), it) }.getOrNull() }
    fun hold(widget: Int, browseId: String, title: String) = write(widget, Held(browseId, title))
    fun forget(widget: Int) = AppSettings.note(key(widget), null)
    private fun write(widget: Int, held: Held) = AppSettings.note(key(widget), json.encodeToString(Held.serializer(), held))

    /** Until one is picked it holds what is on repeat, or before there is any, what was liked on this phone. */
    suspend fun of(context: Context, widget: Int): Ready {
        val held = held(widget) ?: Held(Smart.REPEAT.id, Smart.REPEAT.label)
        // Those on the phone cost nothing to read, and may have changed a moment ago.
        val now = if (isHere(held.browseId) || held.songs.isEmpty() || System.currentTimeMillis() - held.readAt > FRESH_MS) withTimeoutOrNull(6_000) { read(held.browseId) } else null
        if (now.isNullOrEmpty()) return Ready(held.browseId, held.title, held.songs.map { it.toSong() })
        if (!isHere(held.browseId)) write(widget, held.copy(songs = now.map { PlaylistTaste.Track(it.videoId, it.title, it.artist, it.artistId, it.thumbnailUrl) }, readAt = System.currentTimeMillis()))
        return Ready(held.browseId, held.title, now)
    }

    private fun isHere(browseId: String) = browseId.startsWith("local:") || Smart.ofId(browseId) != null

    private suspend fun read(browseId: String): List<Song>? = withContext(Dispatchers.IO) {
        try {
            Smart.ofId(browseId)?.let { smart -> ListeningStats.heard().let { heard -> smart.of(heard).ifEmpty { Smart.top(heard, MOST) } } }
                ?: OfflinePlaylists.get(browseId)?.songs
                ?: LocalPlaylistStore.getPlaylist(browseId)?.songs
                ?: YtMusicRepository.browseSongs(browseId).getOrNull()?.songs
        } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }?.take(MOST)

    /** All there is to pick from: name to id. */
    suspend fun choices(context: Context): List<Pair<String, String>> =
        Smart.entries.map { it.label to it.id } +
            OfflinePlaylists.playlists.value.filter { it.songs.isNotEmpty() }.map { it.title to it.browseId } +
            LocalPlaylistStore.playlists.value.map { it.title to it.browseId } +
            (withTimeoutOrNull(6_000) { YtMusicRepository.libraryPlaylists().getOrNull() }.orEmpty().mapNotNull { item -> item.browseId?.let { item.title to it } })
}

/** One song a day, new to this phone and near to what is played on it. The same one until midnight. */
internal object SongOfTheDay {
    private const val KEPT = "velvet_today"
    private val json = Json { ignoreUnknownKeys = true }
    @Serializable private data class Kept(val day: String, val song: PlaylistTaste.Track, val given: List<String> = emptyList())

    private fun kept() = AppSettings.note(KEPT)?.let { runCatching { json.decodeFromString(Kept.serializer(), it) }.getOrNull() }

    suspend fun get(context: Context, today: String = LocalDate.now().toString()): Song? {
        val before = kept()
        if (before?.day == today) return before.song.toSong()
        val heard = ListeningStats.heard()
        val known = heard.mapTo(HashSet()) { Taste.songKey(it.song.title, it.song.artist) }
        val given = before?.given.orEmpty()
        fun first(songs: List<Song>) = Taste.arrange(songs).firstOrNull { it.videoId !in given && Taste.songKey(it.title, it.artist) !in known }
        // Home has a row of just these. When all of it has been given or heard, more like something played a lot.
        val row = withContext(Dispatchers.IO) { runCatching { File(context.filesDir, "playlist_taste_v1.json").readText() }.getOrNull() }?.let(PlaylistTaste::decode)?.newToYou.orEmpty().map { it.toSong() }
        val next = first(row) ?: Smart.top(heard, 12).filter { it.localUri == null && it.videoId.length == 11 }.shuffled().take(2)
            .firstNotNullOfOrNull { seed -> withTimeoutOrNull(5_000) { YtMusicRepository.radio(seed.videoId).getOrNull() }?.let(::first) }
        if (next == null) return before?.song?.toSong()
        AppSettings.note(KEPT, json.encodeToString(Kept.serializer(), Kept(today, PlaylistTaste.Track(next.videoId, next.title, next.artist, next.artistId, next.thumbnailUrl), (listOf(next.videoId) + given).take(60))))
        return next
    }
}
