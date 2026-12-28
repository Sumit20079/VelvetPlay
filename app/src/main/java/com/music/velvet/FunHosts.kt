package com.music.velvet

import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.getSystemService
import androidx.core.location.LocationManagerCompat
import android.os.CancellationSignal
import android.location.LocationManager
import android.location.Location
import android.location.Geocoder
import android.content.pm.PackageManager
import android.annotation.SuppressLint
import android.Manifest
import androidx.compose.runtime.toMutableStateList
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import com.music.bitchord.playback.AudioCache
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import com.music.bitchord.R
import com.music.bitchord.data.Http
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.playback.toMediaItem
import com.music.bitchord.ui.replay.cacheForSharing
import com.music.bitchord.ui.replay.sendIntent
import com.music.bitchord.ui.replay.year.BestPartStart
import com.music.bitchord.ui.replay.year.BestParts
import com.music.bitchord.ui.replay.year.YearClipPlayer
import com.music.velvet.ui.Asked
import com.music.velvet.ui.BestPage
import com.music.velvet.ui.BestWait
import com.music.velvet.ui.BlockButton
import com.music.velvet.ui.DriveKey
import com.music.velvet.ui.GuessDone
import com.music.velvet.ui.GuessPage
import com.music.velvet.ui.GuessWait
import com.music.velvet.ui.Month
import com.music.velvet.ui.MonthPage
import com.music.velvet.ui.SkyCard
import com.music.velvet.ui.SkyPage
import com.music.velvet.ui.title
import com.music.velvet.ui.velvetPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

private suspend fun search(words: String) = YtMusicRepository.search(words, SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }

// ---- A month in five cards ----

object MonthStory {
    private const val SEEN = "velvet_month_seen"
    private val _up = MutableStateFlow(false)
    val up: StateFlow<Boolean> = _up.asStateFlow()
    private val _seen = MutableStateFlow<String?>(null)
    val seen: StateFlow<String?> = _seen.asStateFlow()

    fun open() { _seen.value = AppSettings.note(SEEN) }
    fun show() { _up.value = true }
    fun shut() { _up.value = false }
    internal fun saw(month: YearMonth) { _seen.value = month.toString(); AppSettings.note(SEEN, month.toString()) }

    /** The month there is to look back on: in its first days, the one before it. */
    fun current(today: LocalDate = LocalDate.now()): YearMonth = YearMonth.from(today).let { if (today.dayOfMonth <= 7) it.minusMonths(1) else it }

    /** Whether Home should offer it: as a month ends, and just after. */
    fun due(today: LocalDate = LocalDate.now()) = today.dayOfMonth <= 7 || today.dayOfMonth >= YearMonth.from(today).lengthOfMonth() - 6
}

/** The name of the month Home can offer to look back on, or null. */
@Composable
fun rememberMonthDue(): String? {
    val seen by MonthStory.seen.collectAsStateWithLifecycle()
    return produceState<String?>(null, seen) {
        val month = MonthStory.current()
        value = if (!MonthStory.due() || seen == month.toString() || ListeningStats.month(month) == null) null else month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault())
    }.value
}

@Composable
private fun MonthOver() {
    val up by MonthStory.up.collectAsStateWithLifecycle()
    if (!up) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var month by remember { mutableStateOf<Month?>(null) }
    LaunchedEffect(Unit) {
        val wanted = MonthStory.current()
        month = ListeningStats.month(wanted) ?: ListeningStats.month(wanted.minusMonths(1))
        if (month == null) { Toast.makeText(context, R.string.month_few, Toast.LENGTH_LONG).show(); MonthStory.shut() } else MonthStory.saw(wanted)
    }
    BackHandler { MonthStory.shut() }
    month?.let { now ->
        MonthPage(now, onClose = MonthStory::shut) { layer ->
            scope.launch {
                val bitmap = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull() ?: return@launch
                cacheForSharing(context, bitmap, "month.png")?.let { context.startActivity(android.content.Intent.createChooser(sendIntent(it), null)) }
            }
        }
    }
}

// ---- Guess the song ----

@Composable
internal fun GuessHost(sent: Round?, host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var game by remember { mutableIntStateOf(0) }
    val clips = remember(game) { GuessClips(context, scope) }
    DisposableEffect(Unit) { host.pause(); onDispose {} }
    DisposableEffect(clips) { onDispose { clips.release() } }

    var few by remember(game) { mutableStateOf(false) }
    // Only the first game is the one that was sent.
    val against = sent?.takeIf { game == 0 }
    val questions by produceState<List<Question>?>(null, game) {
        value = null
        value = if (against != null) coroutineScope {
            val found = HashMap<String, Song>()
            against.ids.map { id -> launch { YtMusicRepository.trackLinks(id).getOrNull()?.let { synchronized(found) { found[id] = it } } } }.forEach { it.join() }
            Guess.again(against.ids.mapNotNull { found[it] }).takeIf { it.size >= 4 }
        } else Guess.questions(Smart.top(ListeningStats.heard(), 200) + Driving.songs(context, DriveKey.LIKED).take(200) + host.savedSongs().take(200))
        few = value == null
    }
    var at by remember(game) { mutableIntStateOf(0) }
    /** The songs in the order they are asked: one that is slow to arrive lets those that are ready go first. */
    val all = remember(questions) { questions.orEmpty().toMutableStateList() }
    val right = remember(game) { mutableStateListOf<Song>() }
    val wrong = remember(game) { mutableStateListOf<Song>() }
    var asked by remember(game, at) { mutableStateOf<Asked>(Asked.Loading) }
    var play by remember { mutableStateOf<Job?>(null) }

    if (questions == null) return GuessWait(few, contentPadding, against != null)
    if (at >= all.size) {
        val best = remember(game) { val before = AppSettings.note(BEST)?.toIntOrNull() ?: 0; (right.size > before).also { if (it) AppSettings.note(BEST, "${right.size}") } }
        val send: (() -> Unit)? = if (all.all { com.music.velvet.Guess.sendable(it.song) }) ({ Links.sendRound(context, all.map { it.song.videoId }, right.size, host.name.ifBlank { context.getString(R.string.app_name) }) }) else null
        GuessDone(right.size, all.size, best, wrong, against, contentPadding, host.play, send) { game++ }
        return
    }
    val question = all[at]
    LaunchedEffect(all, at) { clips.keep(all.drop(at).map { it.song }) }
    fun hear() {
        play?.cancel()
        play = scope.launch {
            var waited = 0
            while (!clips.ready(all[at].song)) {
                // Whichever is ready goes first, after a moment for the one whose turn it is.
                val other = if (waited >= 1_500 || clips.lost(all[at].song)) (at + 1 until all.size).firstOrNull { clips.ready(all[it].song) } else null
                if (other != null) { val late = all[at]; all[at] = all[other]; all[other] = late; continue }
                if (waited >= 15_000 || all.drop(at).all { clips.lost(it.song) }) { asked = Asked.Lost; return@launch }
                delay(50); waited += 50
            }
            clips.play(all[at].song)
            if (asked !is Asked.Answered) asked = Asked.Playing
            delay(3_300)
            clips.hush()
            if (asked == Asked.Playing) asked = Asked.Waiting
        }
    }
    LaunchedEffect(game, at) { hear() }
    GuessPage(
        question, at + 1, all.size, right.size * 10, asked, contentPadding,
        onAnswer = { answer ->
            if (asked !is Asked.Answered) { asked = Asked.Answered(answer); if (answer == question.song) right += answer else wrong += question.song }
        },
        onAgain = { hear() },
        sent = against != null,
        onNext = { play?.cancel(); clips.hush(); at++ },
    )
}

private const val BEST = "velvet_guess_best"

/**
 * The openings of the songs still to be asked, each held ready on a player of
 * its own, so that going to the next one or hearing one again never waits.
 */
private class GuessClips(private val context: Context, private val scope: CoroutineScope) {
    private val starts = HashMap<String, Deferred<Long>>()
    private val decks = HashMap<String, ExoPlayer>()
    private val making = HashMap<String, Job>()
    private val failed = HashSet<String>()
    private val slots = Semaphore(3)
    private var fade: Job? = null
    private var on: ExoPlayer? = null

    /** Where in it a song is best known by, all of them looked up at once and early. */
    private fun startOf(song: Song) = starts.getOrPut(song.videoId) {
        scope.async { slots.withPermit { withTimeoutOrNull(5_000) { BestParts.startFor(context, song).startMs } ?: 40_000L } }
    }

    /** Gets the first few of [songs] ready, and lets go of any song that isn't among them. */
    fun keep(songs: List<Song>) {
        val ids = songs.mapTo(HashSet()) { it.videoId }
        for (id in decks.keys - ids) decks.remove(id)?.let { old -> if (old === on) { scope.launch { delay(FADE); old.release() } } else old.release() }
        songs.forEach(::startOf)
        for (song in songs.take(AHEAD)) if (song.videoId !in decks && song.videoId !in failed && making[song.videoId]?.isActive != true) {
            making[song.videoId] = scope.launch { make(song, startOf(song).await()) }
        }
    }

    private fun make(song: Song, startMs: Long) {
        val source: MediaSource = when {
            song.videoId.startsWith("content://") || song.videoId.startsWith("file://") -> DefaultMediaSourceFactory(context).createMediaSource(MediaItem.fromUri(song.videoId))
            BestParts.isYouTubeId(song.videoId) -> AudioCache.opusShareSource(song.videoId)?.let { (factory, uri) -> DefaultMediaSourceFactory(factory).createMediaSource(MediaItem.fromUri(uri)) }
            else -> null
        } ?: run { failed += song.videoId; return }
        val few = DefaultLoadControl.Builder().setBufferDurationsMs(5_000, 6_000, 250, 250).setBackBuffer(8_000, true).build()
        decks[song.videoId] = ExoPlayer.Builder(context).setLoadControl(few).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
            volume = 0f
            setMediaSource(source, startMs)
            prepare()
        }
        from[song.videoId] = startMs
    }
    private val from = HashMap<String, Long>()

    fun ready(song: Song) = decks[song.videoId]?.playbackState == Player.STATE_READY
    fun lost(song: Song) = song.videoId in failed || decks[song.videoId]?.playerError != null

    fun play(song: Song) {
        val deck = decks[song.videoId] ?: return
        fade?.cancel()
        on?.takeIf { it !== deck }?.pause()
        on = deck
        val start = from[song.videoId] ?: 0L
        if (kotlin.math.abs(deck.currentPosition - start) > 100) deck.seekTo(start)
        deck.volume = 0f
        deck.play()
        fade = scope.launch { for (step in 1..10) { deck.volume = step / 10f; delay(25) } }
    }

    /** Fades what is heard out, and puts it back at its beginning to be heard again. */
    fun hush() {
        val deck = on ?: return
        fade?.cancel()
        fade = scope.launch {
            for (step in 9 downTo 0) { deck.volume = step / 10f; delay(FADE / 10) }
            deck.pause()
            decks.entries.firstOrNull { it.value === deck }?.let { deck.seekTo(from[it.key] ?: 0L) }
        }
    }

    fun release() { making.values.forEach { it.cancel() }; fade?.cancel(); decks.values.forEach { it.release() }; decks.clear() }

    private companion object { const val AHEAD = 5; const val FADE = 250L }
}

// ---- Best parts mix ----

/** Songs of which only the best part is wanted. The player moves on by it for as long as it holds any. */
object BestMix {
    class Part(val range: LongRange, val heat: List<Float>, val lengthMs: Long)
    const val SONGS = 20

    private val _parts = MutableStateFlow<Map<String, Part>>(emptyMap())
    val parts: StateFlow<Map<String, Part>> = _parts.asStateFlow()
    private val _whole = MutableStateFlow<String?>(null)
    /** The one song that is let play to its end. */
    val whole: StateFlow<String?> = _whole.asStateFlow()
    private val _up = MutableStateFlow(false)
    val up: StateFlow<Boolean> = _up.asStateFlow()

    fun show() { _up.value = true }
    fun shut() { _up.value = false }
    fun stop() { _parts.value = emptyMap(); _whole.value = null }
    internal fun set(parts: Map<String, Part>) { _parts.value = parts; _whole.value = null }
    internal fun add(id: String, part: Part) { _parts.value += id to part }
    fun letPlay(id: String) { _whole.value = id }

    fun partOf(id: String?): LongRange? = if (id == _whole.value) null else _parts.value[id]?.range
    fun startOf(id: String?): Long? = partOf(id)?.first
    /** Anything else being played ends it. */
    fun began(id: String?) {
        if (_parts.value.isEmpty()) return
        if (id !in _parts.value) stop() else if (id != _whole.value) _whole.value = null
    }

    /** Finds the best part of [song], or null where nobody has said which it is. */
    internal suspend fun find(context: Context, song: Song): Part? {
        val start = withTimeoutOrNull(15_000) { BestParts.startFor(context, song) }?.takeIf { it.source != BestPartStart.Source.FALLBACK } ?: return null
        val heat = BestParts.heat(song.videoId)
        val length = song.durationMillis().takeIf { it > 0 } ?: heat?.durationMs ?: 0L
        return Part(Best.part(start.startMs, heat?.intensity.orEmpty(), heat?.segmentMs ?: 0L, length), heat?.intensity.orEmpty(), length)
    }
}

/** What the pages that stand over everything ask of the player under them. */
class OverHost(val player: PlayerState, val controller: MediaController?, val playAll: (List<Song>, String) -> Unit, val toggle: () -> Unit, val lines: List<com.music.bitchord.data.lyrics.LyricLine> = emptyList(), /** Back to the full player. */ val open: () -> Unit = {})

@Composable
private fun BestOver(host: OverHost) {
    val up by BestMix.up.collectAsStateWithLifecycle()
    AnimatedVisibility(up, enter = fadeIn(), exit = fadeOut()) {
        val context = LocalContext.current
        val parts by BestMix.parts.collectAsStateWithLifecycle()
        val whole by BestMix.whole.collectAsStateWithLifecycle()
        var found by remember { mutableIntStateOf(0) }
        var none by remember { mutableStateOf(false) }
        BackHandler { BestMix.shut() }
        val title = stringResource(R.string.best_mix)
        LaunchedEffect(Unit) {
            if (BestMix.parts.value.isNotEmpty()) return@LaunchedEffect
            val songs = (Smart.top(ListeningStats.heard(), 80) + Driving.songs(context, DriveKey.LIKED).take(80)).filter { BestParts.isYouTubeId(it.videoId) && Taste.allows(it) }.distinctBy { it.videoId }.shuffled().take(60)
            val ready = ArrayList<Pair<Song, BestMix.Part>>()
            val lock = Mutex()
            val slots = Semaphore(5)
            coroutineScope {
                for (song in songs) launch {
                    slots.withPermit {
                        if (ready.size >= BestMix.SONGS) return@withPermit
                        val part = BestMix.find(context, song) ?: return@withPermit
                        lock.withLock {
                            if (ready.size >= BestMix.SONGS) return@withLock
                            ready += song to part
                            found = ready.size
                            when {
                                ready.size == START -> withContext(Dispatchers.Main) { BestMix.set(ready.associate { it.first.videoId to it.second }); host.playAll(ready.map { it.first }, title) }
                                // After those already in the mix, and before whatever comes when it is over.
                                ready.size > START && song.videoId !in BestMix.parts.value && BestMix.parts.value.isNotEmpty() -> withContext(Dispatchers.Main) {
                                    BestMix.add(song.videoId, part)
                                    host.controller?.let { it.addMediaItem((ready.size - 1).coerceAtMost(it.mediaItemCount), song.copy(playbackSource = title, playbackSourceType = PlaybackSourceType.QUEUE).toMediaItem()) }
                                }
                            }
                        }
                    }
                }
            }
            if (ready.size in 2 until START) { BestMix.set(ready.associate { it.first.videoId to it.second }); host.playAll(ready.map { it.first }, title) } else if (ready.size < 2) none = true
        }
        val song = host.player.song
        val part = parts[song?.videoId]
        Box(Modifier.fillMaxSize().velvetPage().pointerInput(Unit) { detectTapGestures {} }) {
            if (song == null || part == null) {
                BestWait(found, none, PaddingValues(top = 96.dp))
                BlockButton(Icons.Rounded.Close, stringResource(R.string.close), { BestMix.shut() }, Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(14.dp).size(50.dp), iconSize = 26.dp, shape = RoundedCornerShape(20.dp))
            } else {
                val queue = host.player.queue
                val number = parts.keys.indexOf(song.videoId) + 1
                BestPage(
                    song, number, parts.size, host.player.isPlaying, { host.player.position.positionMs }, host.player.durationMs.takeIf { it > 0 } ?: part.lengthMs,
                    part.range.takeIf { whole != song.videoId }, part.heat, queue.getOrNull(host.player.queueIndex + 1)?.takeIf { it.videoId in parts },
                    onClose = BestMix::shut, onPlayPause = host.toggle, onPrevious = { host.controller?.seekToPreviousMediaItem() }, onNext = { host.controller?.seekToNextMediaItem() },
                    onWhole = { BestMix.letPlay(song.videoId); host.controller?.seekTo(0) },
                )
            }
        }
    }
}

/** With so many found, the mix begins. The rest join it as they come. */
private const val START = 5

/** Everything of ours that covers the whole app. */
@Composable
fun FunOver(host: OverHost) {
    BestOver(host)
    LoopOver(host)
    MonthOver()
}

// ---- Rain songs ----

/**
 * The weather in a city, and songs to go with it. The city is the one they
 * typed, or, if they would rather, the one the phone is in: read roughly, cut to
 * about ten kilometres before it is sent for the weather, and kept nowhere else.
 */
object Weather {
    private const val ON = "velvet_sky"
    private const val CITY = "velvet_sky_city"
    private const val WANTED = "velvet_sky_for"
    private const val HERE = "velvet_sky_here"
    private const val STALE = 25 * 60_000L

    data class City(val name: String, val lat: Double, val lon: Double)

    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()
    private val _city = MutableStateFlow<City?>(null)
    val city: StateFlow<City?> = _city.asStateFlow()
    private val _wanted = MutableStateFlow(Sky.entries.toSet())
    val wanted: StateFlow<Set<Sky>> = _wanted.asStateFlow()
    private val _card = MutableStateFlow<SkyCard?>(null)
    val card: StateFlow<SkyCard?> = _card.asStateFlow()
    private val _here = MutableStateFlow(false)
    /** Whether the city follows the phone. */
    val here: StateFlow<Boolean> = _here.asStateFlow()
    private var asked = 0L
    private var said: Pair<Int, Double>? = null

    fun open() {
        _on.value = AppSettings.note(ON) == "yes"
        _here.value = AppSettings.note(HERE) == "yes"
        _city.value = AppSettings.note(CITY)?.split('\n')?.takeIf { it.size == 3 }?.let { (n, a, b) -> City(n, a.toDoubleOrNull() ?: return@let null, b.toDoubleOrNull() ?: return@let null) }
        AppSettings.note(WANTED)?.let { kept -> _wanted.value = Sky.entries.filterTo(HashSet()) { it.name in kept.split(',') } }
    }

    fun set(on: Boolean) { _on.value = on; AppSettings.note(ON, if (on) "yes" else null); if (!on) _card.value = null }
    fun want(skies: Set<Sky>) { _wanted.value = skies + Sky.RAIN; AppSettings.note(WANTED, _wanted.value.joinToString(",") { it.name }) }

    private suspend fun ask(url: Uri): JSONObject? = withContext(Dispatchers.IO) {
        runCatching { Http.client.newCall(Request.Builder().url(url.toString()).build()).execute().use { if (it.isSuccessful) JSONObject(it.body!!.string()) else null } }.getOrNull()
    }

    /** Looks [name] up. False if there is no such place, or no internet. */
    suspend fun move(name: String): Boolean {
        val found = ask(Uri.parse("https://geocoding-api.open-meteo.com/v1/search").buildUpon().appendQueryParameter("name", name).appendQueryParameter("count", "1").build())?.optJSONArray("results")?.optJSONObject(0) ?: return false
        follow(false)
        settle(City(found.getString("name"), found.getDouble("latitude"), found.getDouble("longitude")))
        return true
    }

    private fun settle(city: City) {
        AppSettings.note(CITY, "${city.name}\n${city.lat}\n${city.lon}")
        if (city == _city.value) return
        said = null; asked = 0
        _city.value = city
    }

    private fun follow(on: Boolean) { _here.value = on; AppSettings.note(HERE, if (on) "yes" else null) }

    fun mayLocate(context: Context) = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Takes the city the phone is in, from now on. False if the phone can't say. */
    suspend fun locate(context: Context): Boolean {
        val at = whereabouts(context) ?: return false
        // A tenth of a degree: enough for the weather, and no use for finding anybody.
        val lat = Math.round(at.latitude * 10) / 10.0; val lon = Math.round(at.longitude * 10) / 10.0
        val name = withContext(Dispatchers.IO) { runCatching { @Suppress("DEPRECATION") Geocoder(context).getFromLocation(at.latitude, at.longitude, 1)?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea } }.getOrNull() }
        settle(City(name ?: _city.value?.takeIf { it.lat == lat && it.lon == lon }?.name ?: context.getString(R.string.sky_your_area), lat, lon))
        follow(true)
        return true
    }

    @SuppressLint("MissingPermission")
    private suspend fun whereabouts(context: Context): Location? {
        if (!mayLocate(context)) return null
        val phone = context.getSystemService<LocationManager>() ?: return null
        val ways = runCatching { phone.getProviders(true) }.getOrDefault(emptyList())
        // One it already knows will do: a city doesn't move, and a new fix costs battery.
        ways.mapNotNull { runCatching { phone.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }?.takeIf { System.currentTimeMillis() - it.time < 6 * 3_600_000L }?.let { return it }
        val way = ways.firstOrNull { it == "fused" } ?: ways.firstOrNull { it == LocationManager.NETWORK_PROVIDER } ?: return null
        return withTimeoutOrNull(12_000) { suspendCancellableCoroutine { wait ->
            val stop = CancellationSignal(); wait.invokeOnCancellation { stop.cancel() }
            runCatching { LocationManagerCompat.getCurrentLocation(phone, way, stop, context.mainExecutor) { if (wait.isActive) wait.resume(it) } }.onFailure { if (wait.isActive) wait.resume(null) }
        } }
    }

    /** Has another look at the sky, if it has been a while. */
    suspend fun look(context: Context) {
        if (_on.value && _here.value && System.currentTimeMillis() - asked > STALE) locate(context)
        val city = _city.value
        if (!_on.value || city == null) { _card.value = null; return }
        if (said == null || System.currentTimeMillis() - asked > STALE) {
            val now = ask(Uri.parse("https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&current=temperature_2m,weather_code"))?.optJSONObject("current")
            if (now != null) { said = now.optInt("weather_code") to now.optDouble("temperature_2m"); asked = System.currentTimeMillis() }
        }
        val sky = Sky.of(said?.first, said?.second, LocalTime.now().hour, _wanted.value)
        if (sky == null) { _card.value = null; return }
        // The same songs for as long as it rains.
        if (_card.value?.sky == sky && _card.value?.city == city.name && _card.value?.songs?.isNotEmpty() == true) return
        _card.value = SkyCard(sky, city.name, songs(sky)).takeIf { it.songs.isNotEmpty() }
    }

    private suspend fun songs(sky: Sky): List<Song> {
        val heard = ListeningStats.heard()
        val own = heard.map { it.song }.filter { sky.fits(it) && Taste.allows(it) }.take(12) + if (sky == Sky.NIGHT) Smart.LATE.of(heard).take(10) else emptyList()
        val tongue = Taste.said.value.tongues.entries.firstOrNull { it.value > 0 && it.key != Tongue.ENGLISH }?.key
        val words = when (sky) { Sky.RAIN -> "rainy day songs"; Sky.STORM -> "stormy night songs"; Sky.HOT -> "summer songs"; Sky.NIGHT -> "late night chill songs" }
        val theirs = tongue?.let { search("${it.label} " + when (sky) { Sky.RAIN -> "rain songs"; Sky.STORM -> "monsoon songs"; Sky.HOT -> "summer songs"; Sky.NIGHT -> "night songs" }) }.orEmpty()
        return (own.shuffled() + Taste.arrange((theirs + search(words)).shuffled())).distinctBy { Taste.songKey(it.title, it.artist) }.take(40)
    }
}

/** Keeps an eye on the sky while the app is open. Costs nothing while it is off. */
@Composable
fun SkyWatch() {
    val on by Weather.on.collectAsStateWithLifecycle()
    val city by Weather.city.collectAsStateWithLifecycle()
    val wanted by Weather.wanted.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(on, city, wanted) { do { Weather.look(context); delay(10 * 60_000L) } while (on) }
}

@Composable
internal fun SkyHost(host: OwnHost, contentPadding: PaddingValues) {
    val scope = rememberCoroutineScope()
    val on by Weather.on.collectAsStateWithLifecycle()
    val city by Weather.city.collectAsStateWithLifecycle()
    val wanted by Weather.wanted.collectAsStateWithLifecycle()
    val card by Weather.card.collectAsStateWithLifecycle()
    var lost by remember { mutableStateOf(false) }
    var finding by remember { mutableStateOf(false) }
    val now = card
    val name = now?.let { it.title() }
    val context = LocalContext.current
    val here by Weather.here.collectAsStateWithLifecycle()
    var unknown by remember { mutableStateOf(false) }
    fun locate() { scope.launch { finding = true; lost = false; unknown = !Weather.locate(context); finding = false } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { given -> if (given) locate() else unknown = true }
    SkyPage(
        on, Weather::set, city?.name, lost, finding, here, unknown, { if (Weather.mayLocate(context)) locate() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }, { typed -> scope.launch { finding = true; unknown = false; lost = !Weather.move(typed); finding = false } }, wanted, Weather::want, card, contentPadding,
    ) { host.playAll(it.songs, name.orEmpty()) }
}
