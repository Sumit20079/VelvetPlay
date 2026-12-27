package com.music.velvet

import androidx.annotation.StringRes
import com.music.bitchord.R
import com.music.bitchord.data.model.ShelfItem
import com.music.velvet.ui.SKY
import com.music.velvet.ui.SkyCard
import kotlinx.coroutines.flow.flowOf
import com.music.bitchord.data.TopPicks
import com.music.bitchord.data.model.TopPickKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import android.content.Context
import android.util.AtomicFile
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

/** What a song does that is really a music video. */
enum class VideoStart(@param:StringRes val title: Int, @param:StringRes val detail: Int) {
    /** Its sound starts at once under the cover, and the audio version is found for next time. */
    AT_ONCE(R.string.start_at_once, R.string.start_at_once_detail),

    /** Silent until the audio version is found, or for [com.music.bitchord.playback.MusicOnlyPlayback.ANSWER_TIMEOUT_MS]. */
    CLEAN(R.string.start_clean, R.string.start_clean_detail),

    /** Shown as the video it is. */
    VIDEO(R.string.start_video, R.string.start_video_detail);

    companion object {
        private const val KEY = "velvet_video_start"
        private val clean = MutableStateFlow(false)
        val waits: Boolean get() = clean.value
        fun open() { clean.value = AppSettings.note(KEY) == CLEAN.name }
        fun now(audioFirst: Boolean): VideoStart = if (!audioFirst) VIDEO else if (waits) CLEAN else AT_ONCE
        fun choose(start: VideoStart) {
            clean.value = start == CLEAN
            AppSettings.note(KEY, start.name)
            AppSettings.setPreferMusicOnly(start != VIDEO)
        }
    }
}

/** The audio version of every music video met so far, so that each is only ever looked for once. */
object AudioVersions {
    private const val KEPT = 500
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val known = LinkedHashMap<String, Song>()
    private var file: AtomicFile? = null

    fun open(context: Context) {
        if (file != null) return
        val at = AtomicFile(File(context.filesDir, "velvet_audio_versions.json")).also { file = it }
        scope.launch {
            val saved = runCatching { json.decodeFromString<Map<String, Packed>>(at.readFully().decodeToString()) }.getOrNull().orEmpty().mapValues { it.value.song() }
            synchronized(known) { saved.forEach { (id, song) -> known.putIfAbsent(id, song) } }
            saved.forEach { (id, song) -> if (YtMusicRepository.cachedAudioVersion(id) == null) YtMusicRepository.rememberAudioVersion(id, song) }
        }
    }

    /** [audio] is what the video [id] is to be heard as. */
    fun note(id: String, audio: Song) {
        synchronized(known) {
            if (known[id]?.videoId == audio.videoId) return
            known.remove(id)
            known[id] = audio
            while (known.size > KEPT) known.remove(known.keys.first())
        }
        scope.launch {
            delay(2_000)
            val at = file ?: return@launch
            synchronized(at) {
                val text = synchronized(known) { json.encodeToString(known.mapValues { Packed.of(it.value) }) }
                val out = at.startWrite()
                runCatching { out.write(text.encodeToByteArray()) }.onSuccess { at.finishWrite(out) }.onFailure { at.failWrite(out) }
            }
        }
    }
}

/**
 * Something with a cover and a play button whose songs have to be fetched
 * first: a station, a mood, a new album, an artist.
 */
class Station(
    /** What its songs are marked as coming from. */
    val source: String,
    val title: String,
    val subtitle: String,
    val images: List<String>,
    /** Set for a mix of songs, and not for something that is a list of its own. */
    val radio: Boolean = true,
    /** Its songs, in the order they turn up. */
    val find: () -> Flow<List<Song>>,
) {
    /** What has been found, kept so that its page and its play button have the same songs. */
    var songs by mutableStateOf<List<Song>>(emptyList())

    companion object {
        /** The [source] of what was asked to play and has nothing playing yet. */
        val starting = MutableStateFlow<String?>(null)

        /** How long YouTube gets before songs of the listener's own play instead. */
        const val PATIENCE_MS = 6_000L

        fun of(pick: TopPick, title: String, subtitle: String) = Station(pick.source, title, subtitle, pick.images, pick.kind != TopPickKind.LATEST_RELEASE) {
            if (pick.kind == TopPickKind.LATEST_RELEASE) browse(pick.browseId!!, title) else TopPicks.arriving(pick).map { songs -> songs.filter(Taste::welcomes) }.filter { it.isNotEmpty() }
        }

        fun of(item: ShelfItem) = Station(item.browseId!!, item.title, item.subtitle, listOfNotNull(item.thumbnailUrl), false) { browse(item.browseId!!, item.title) }

        fun of(card: SkyCard, title: String) = Station(SKY, title, card.city, card.songs.mapNotNull { it.thumbnailUrl }.take(1)) { flowOf(card.songs) }

        /** An album's or a playlist's songs, or an artist's most played. */
        private fun browse(id: String, title: String): Flow<List<Song>> = flow {
            Smart.ofId(id)?.let { return@flow emit(it.of(ListeningStats.heard())) }
            val songs = if (id.startsWith("UC")) YtMusicRepository.artistPage(id).getOrNull()?.songs?.takeIf { it.isNotEmpty() } else null
            val listed = songs ?: YtMusicRepository.browseSongs(id).getOrNull()?.songs.orEmpty()
            // An album's own rows don't say what they are from.
            emit(if (id.startsWith("MPRE")) listed.map { it.copy(albumId = it.albumId ?: id, albumName = it.albumName ?: title) } else listed)
        }

        /** Songs of the listener's own, for when YouTube has nothing or is too slow about it. */
        suspend fun own(saved: suspend () -> List<Song>): List<Song> =
            ListeningStats.heard().sortedByDescending { it.plays }.take(60).map { it.song }.ifEmpty { saved() }.filter(Taste::allows).shuffled().take(40)
    }
}
