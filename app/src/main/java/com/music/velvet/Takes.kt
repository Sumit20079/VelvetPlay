package com.music.velvet

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.velvet.ui.LoopPage
import com.music.velvet.ui.TakesPage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Songs that are always to be heard as some other recording of them. */
object AlwaysTake {
    private const val KEY = "velvet_always_take"
    private val json = Json { ignoreUnknownKeys = true }
    private val _chosen = MutableStateFlow<Map<String, Packed>>(emptyMap())
    val chosen: StateFlow<Map<String, Packed>> = _chosen.asStateFlow()
    /** Asked for by name a moment ago, and so played as it is. */
    private var byHand: String? = null

    fun open() { _chosen.value = AppSettings.note(KEY)?.let { runCatching { json.decodeFromString<Map<String, Packed>>(it) }.getOrNull() }.orEmpty() }
    private fun key(song: Song) = Taste.songKey(song.title, song.artist)

    /** [take] is what [song] is to be heard as, or itself again. */
    fun choose(song: Song, take: Song?) {
        _chosen.update { if (take == null || take.videoId == song.videoId) it - key(song) else it + (key(song) to Packed.of(take)) }
        AppSettings.note(KEY, if (_chosen.value.isEmpty()) null else json.encodeToString(_chosen.value))
    }

    /** What is to play in [song]'s place, or null for itself. */
    fun instead(song: Song): Song? = if (_chosen.value.isEmpty() || song.videoId == byHand || song.localUri != null) null else _chosen.value[key(song)]?.takeIf { it.id != song.videoId }?.song()
    fun byHand(id: String) { byHand = id }
    fun began(id: String?) { if (id != null && id != byHand) byHand = null }
}

@Composable
internal fun TakesHost(song: Song, host: OwnHost, contentPadding: PaddingValues) {
    var waiting by remember(song.videoId) { mutableStateOf(true) }
    val takes by produceState<List<Take>?>(null, song.videoId) {
        val found = ArrayList<Song>()
        value = Take.of(song, found)
        val asked = Take.questions(song)
        // Songs first. Concerts are mostly only there as videos.
        val jobs = asked.map { it to SearchFilter.SONGS } + (asked[1] to SearchFilter.VIDEOS) + (asked[4] to SearchFilter.VIDEOS)
        jobs.mapIndexed { i, (words, where) ->
            launch {
                val hits = YtMusicRepository.search(words, where).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }
                found += hits
                // In the same order however they come in.
                value = Take.of(song, found.sortedBy { it.isVideo })
            }
        }.forEach { it.join() }
        waiting = false
    }
    val chosen by AlwaysTake.chosen.collectAsStateWithLifecycle()
    val always = chosen[Taste.songKey(song.title, song.artist)]?.id ?: song.videoId
    TakesPage(
        takes, waiting, host.song, host.isPlaying, Guess.short(song), host.song?.videoId == always, { on -> AlwaysTake.choose(song, host.song.takeIf { on }) }, contentPadding,
    ) { take -> AlwaysTake.byHand(take.song.videoId); host.swap(take.song, takes.orEmpty().any { it.song.videoId == host.song?.videoId }) }
}

/** The part of the song playing that is gone over. The player itself turns back at its end, with the screen on or off. */
object LoopPart {
    private val _part = MutableStateFlow<Loop?>(null)
    val part: StateFlow<Loop?> = _part.asStateFlow()
    /** How the sound was before it was slowed for this. */
    private var before: Sound.How? = null

    fun show(context: Context, song: Song?, at: Long, length: Long, lines: List<LyricLine>) {
        if (song == null) return Toast.makeText(context, R.string.loop_need, Toast.LENGTH_SHORT).show()
        before = Sound.how.value
        _part.value = Loop.around(song.videoId, at, length, lines.map { it.timeMs }.filter { it > 0 })
    }

    fun shut() {
        if (_part.value == null) return
        _part.value = null
        before?.let(Sound::set); before = null
    }

    fun edit(change: (Loop) -> Loop) = _part.update { it?.let(change) }
    fun again() = edit { it.copy(times = it.times + 1) }
}

@Composable
internal fun LoopOver(host: OverHost) {
    val part by LoopPart.part.collectAsStateWithLifecycle()
    // Kept for as long as it takes to fade.
    var last by remember { mutableStateOf<Loop?>(null) }
    if (part != null) last = part
    AnimatedVisibility(part != null, enter = fadeIn(), exit = fadeOut()) {
        val loop = last ?: return@AnimatedVisibility
        val song = host.player.song ?: return@AnimatedVisibility
        val heat by produceState(emptyList<Float>(), song.videoId) { value = com.music.bitchord.ui.replay.year.BestParts.heat(song.videoId)?.intensity.orEmpty() }
        val how by Sound.how.collectAsStateWithLifecycle()
        // It was opened from the player, which is a window of its own and had to make way.
        val close = { LoopPart.shut(); host.open() }
        BackHandler(onBack = close)
        val length = host.player.durationMs
        val words = remember(host.lines, loop.startMs, loop.endMs) { host.lines.filter { it.timeMs > 0 && it.timeMs >= loop.startMs - 400 && it.timeMs < loop.endMs - 300 && it.text.isNotBlank() }.map { it.text } }
        Box(Modifier.pointerInput(Unit) { detectTapGestures {} }) {
            LoopPage(
                song, loop, host.player.isPlaying, { host.player.position.positionMs }, length, heat, words, how.speed,
                onSpeed = { Sound.set(Sound.How(speed = it)) },
                onStart = { at -> LoopPart.edit { it.start(at) } }, onEnd = { at -> LoopPart.edit { it.end(at, length) } },
                onClose = close, onPlayPause = host.toggle,
                onAgain = { host.controller?.seekTo(LoopPart.part.value?.startMs ?: 0L); host.controller?.play() },
                onHere = { val at = host.player.position.positionMs; LoopPart.edit { old -> old.copy(startMs = at, endMs = (at + (old.endMs - old.startMs)).let { if (length > 0) it.coerceAtMost(length) else it }).let { if (it.endMs - it.startMs < Loop.SHORTEST) old else it.copy(times = 0) } } },
            )
        }
    }
}
