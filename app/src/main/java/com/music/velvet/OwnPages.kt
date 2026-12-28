package com.music.velvet

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.music.velvet.ui.StationPage
import com.music.bitchord.playback.QueueShuffle
import com.music.velvet.widgets.WidgetsPage
import com.music.velvet.ui.MomentsPage
import com.music.velvet.ui.TidyPage
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.data.OfflinePlaylists
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import android.speech.RecognizerIntent
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.AppIcon
import com.music.bitchord.R
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.navigation.AppRoute
import com.music.velvet.ui.AutoSavePage
import com.music.velvet.ui.Cutting
import com.music.velvet.ui.FocusPage
import com.music.velvet.ui.Guess
import com.music.velvet.ui.DarkPage
import com.music.velvet.ui.IconChoice
import com.music.velvet.ui.MatchPage
import com.music.velvet.ui.QuickStart
import com.music.velvet.ui.RingtonePage
import com.music.velvet.ui.StylePage
import com.music.velvet.ui.TastePage
import com.music.velvet.ui.Tone
import com.music.velvet.ui.guessFrom
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/** What these pages ask of the app around them. */
class OwnHost(
    /** What is playing, or was last. */
    val song: Song?,
    val name: String,
    /** Songs in the listener's playlists, to know a taste by before anything is played here. */
    val savedSongs: suspend () -> List<Song>,
    val go: (AppRoute) -> Unit,
    /** Plays the first of what a search finds, and more like it after. */
    val playFound: (query: String) -> Unit,
    val playAll: (List<Song>, title: String) -> Unit,
    /** Plays a song and more like it. */
    val play: (Song) -> Unit,
    val pause: () -> Unit,
    val resume: () -> Unit,
    /** Something was said about what they like: Home is to be built over. */
    val tasted: () -> Unit,
    /** Takes songs out of a playlist of theirs. False if it couldn't. */
    val takeOut: suspend (browseId: String, songs: List<Song>) -> Boolean,
    val isPlaying: Boolean,
    /** Plays a [Station] from the song at a place in it. */
    val begin: (Station, Int) -> Unit,
    /** A song's own menu. */
    val menu: (Song) -> Unit,
    /** Plays a song in the place of the one playing, or by itself. */
    val swap: (Song, inPlace: Boolean) -> Unit,
    val back: () -> Unit,
)

/** The name of a page that stands in the bar at the top. The rest have theirs in large on the page. */
@Composable
fun ownHeading(route: AppRoute.Own): String = when (route) {
    is AppRoute.Guess -> stringResource(R.string.guess)
    is AppRoute.Takes -> com.music.velvet.Guess.short(route.of)
    AppRoute.Wake -> stringResource(R.string.wake)
    AppRoute.WakeSong -> stringResource(R.string.wake_song)
    else -> ""
}

@Composable
fun OwnPage(route: AppRoute.Own, host: OwnHost, contentPadding: PaddingValues) {
    when (route) {
        AppRoute.Style -> StyleHost(host, contentPadding)
        AppRoute.Taste -> TasteHost(host, contentPadding)
        AppRoute.Match -> MatchHost(host, contentPadding)
        AppRoute.Hear -> HearHost(host, contentPadding)
        AppRoute.Dark -> DarkPage(contentPadding)
        AppRoute.Logo -> LogoHost(contentPadding)
        AppRoute.Drive -> DriveSetupHost(contentPadding)
        AppRoute.Trip -> TripHost(host, contentPadding)
        AppRoute.Data -> DataHost(contentPadding)
        AppRoute.Clean -> CleanHost(contentPadding)
        AppRoute.Report -> ReportHost(contentPadding)
        is AppRoute.Takes -> TakesHost(route.of, host, contentPadding)
        AppRoute.Wake -> WakeHost(host, contentPadding)
        AppRoute.WakeSong -> WakeSongHost(host, host.back, contentPadding)
        is AppRoute.Songs -> StationHost(route.from, host, contentPadding)
        is AppRoute.Guess -> GuessHost(route.round, host, contentPadding)
        AppRoute.Sky -> SkyHost(host, contentPadding)
        AppRoute.Connector -> ConnectorHost(contentPadding)
        AppRoute.Focus -> FocusHost(host, contentPadding)
        AppRoute.AutoSave -> AutoSaveHost(contentPadding)
        AppRoute.Widgets -> WidgetsPage(contentPadding)
        AppRoute.Moments -> {
            val all by Moments.all.collectAsStateWithLifecycle()
            MomentsPage(all, contentPadding, onPlay = { host.play(it.song()) }, onForget = Moments::forget)
        }
        is AppRoute.Ringtone -> RingtoneHost(route.song, host, contentPadding)
        is AppRoute.Tidy -> TidyHost(route, host, contentPadding)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleHost(host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val moving by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val onMobile by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    var icon by remember { mutableStateOf(AppIcon.current(context)) }
    StylePage(host.song, contentPadding, moving, AppSettings::setAnimatedCanvas, onMobile, AppSettings::setCanvasOverCellular, { host.go(AppRoute.Dark) }, { host.go(AppRoute.Logo) }) {
        FlowRow(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(14.dp), maxItemsInEachRow = 4) {
            for (choice in AppIcon.entries) {
                val picture = remember(choice) { context.getDrawable(choice.iconRes)!!.toBitmap(192, 192).asImageBitmap() }
                IconChoice(choice.name, icon == choice, Modifier.weight(1f), { icon = choice; AppIcon.apply(context, choice) }) { m -> Image(picture, null, m.fillMaxSize()) }
            }
        }
    }
}

@Composable
private fun rememberGuess(host: OwnHost): Guess? = produceState<Guess?>(null) {
    val heard = ListeningStats.heard(); val saved = host.savedSongs()
    value = withContext(Dispatchers.Default) { Singers.learn(heard.map { it.song } + saved); guessFrom(heard, saved) }
}.value

@Composable
private fun TasteHost(host: OwnHost, contentPadding: PaddingValues) {
    val guess = rememberGuess(host) ?: return
    val context = LocalContext.current
    // Once, on the way out, for all that was changed: Home takes a few seconds to build.
    DisposableEffect(Unit) {
        val before = Taste.said.value
        onDispose { if (Taste.said.value.copy(asked = true) != before.copy(asked = true)) { host.tasted(); Toast.makeText(context.applicationContext, R.string.taste_updating, Toast.LENGTH_SHORT).show() } }
    }
    TastePage(guess, contentPadding, onMatch = { host.go(AppRoute.Match) }, onPick = Taste::askAgain)
}

@Composable
private fun MatchHost(host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val mine by produceState<TasteCode?>(null) {
        val heard = ListeningStats.heard()
        val guess = guessFrom(heard, host.savedSongs())
        if (guess.artists.isNotEmpty()) value = TasteCode(host.name, guess.artists.map { it.first.name }, Smart.top(heard, 20).map { it.title to it.artist }, guess.tongues.filter { it.second > .15f }.map { it.first })
    }
    MatchPage(mine, contentPadding) { code -> share(context, context.getString(R.string.taste_code_message, code)) }
}

@Composable
private fun StationHost(station: Station, host: OwnHost, contentPadding: PaddingValues) {
    var waiting by remember(station) { mutableStateOf(station.songs.isEmpty()) }
    var tries by remember(station) { mutableIntStateOf(0) }
    LaunchedEffect(station, tries) {
        if (station.songs.isNotEmpty()) return@LaunchedEffect
        waiting = true
        station.find().collect { more -> station.songs = (station.songs + more.filter(Taste::allows)).distinctBy { it.videoId } }
        waiting = false
    }
    val songs = station.songs
    StationPage(
        station.title, station.subtitle, station.images.firstOrNull(), songs, waiting, host.song, host.isPlaying, contentPadding,
        onPlay = { QueueShuffle.disableForNextQueue(); host.begin(station, 0) },
        onShuffle = { QueueShuffle.enableForNextQueue(); host.begin(station, songs.indices.random()) },
        onSong = { host.begin(station, it) },
        onSongMenu = host.menu,
        onRetry = { tries++ },
    )
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    send.clipData = ClipData.newPlainText(null, text)
    context.startActivity(Intent.createChooser(send, null))
}

/** The first questions, with artists' pictures looked up as they are needed. */
@Composable
private fun StartHost(onDone: () -> Unit) {
    QuickStart(
        artistsFor = { tongues ->
            produceState<List<Taste.Artist>?>(null, tongues) {
                // Those picked before come first, to be seen and let go of.
                val picked = Taste.asked()
                val names = (picked.map { it.name } + Starters.of(tongues)).distinctBy(Taste::key)
                val found = HashMap<String, Taste.Artist>()
                picked.filter { it.art != null }.forEach { found[it.name] = it }
                // Their names at once, and their faces as they come.
                fun show() { value = names.map { found[it] ?: Taste.Artist(it) } }
                show()
                val slots = Semaphore(5)
                coroutineScope {
                    names.filter { it !in found }.map { name ->
                        async {
                            val hit = slots.withPermit { YtMusicRepository.search(name, SearchFilter.ARTISTS).getOrNull() }
                                ?.filterIsInstance<SearchResult.Browse>()?.firstOrNull { Taste.key(it.item.title) == Taste.key(name) } ?: return@async
                            found[name] = Taste.Artist(name, hit.item.browseId, hit.item.thumbnailUrl)
                            show()
                        }
                    }.awaitAll()
                }
            }.value
        },
        onSkip = Taste::later,
    ) { tongues, artists -> Taste.start(tongues, artists); onDone() }
}

@Composable
private fun FocusHost(host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val end by Focus.end.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var own by rememberSaveable { mutableStateOf(false) }
    val left by produceState<Long?>(end?.let { it - SystemClock.elapsedRealtime() }, end) {
        while (true) { value = end?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0) }; delay(500) }
    }
    val title = stringResource(R.string.focus_channel)
    FocusPage(
        minutes, { minutes = it }, own, { own = it }, left, remember(end) { Focus.today() }, contentPadding,
        onStart = {
            Focus.start(context, minutes)
            if (own && host.song != null) host.resume() else scope.launch {
                val songs = YtMusicRepository.search("lofi instrumental focus study", SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }
                if (songs.isNotEmpty()) host.playAll(Taste.arrange(songs.shuffled()), title)
            }
        },
        onStop = Focus::stop,
    )
}

@Composable
private fun AutoSaveHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val count by AutoSave.count.collectAsStateWithLifecycle()
    val any by AutoSave.anyNetwork.collectAsStateWithLifecycle()
    val collections by Downloads.collections.collectAsStateWithLifecycle()
    val onPhone by Downloads.saved.collectAsStateWithLifecycle()
    AutoSavePage(
        count, { AutoSave.setCount(context, it) }, any, { AutoSave.setAnyNetwork(context, it) },
        saved = collections[AutoSave.COLLECTION]?.videoIds.orEmpty().count { it in onPhone }.coerceAtMost(count), contentPadding,
    ) { AutoSave.now(context); Toast.makeText(context, R.string.download_notification_title, Toast.LENGTH_SHORT).show() }
}

@Composable
private fun RingtoneHost(song: Song, host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(Cutting.SAVING) }
    var start by rememberSaveable { mutableLongStateOf(0L) }
    var seconds by rememberSaveable { mutableIntStateOf(30) }
    var length by remember { mutableLongStateOf(0L) }
    var listening by remember { mutableStateOf(false) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    val file by produceState<android.net.Uri?>(null) {
        value = ToneCutter.fileOf(context, song) ?: run {
            Downloads.enqueue(context, song)
            withTimeoutOrNull(4 * 60_000L) { Downloads.saved.first { song.videoId in it } }
            ToneCutter.fileOf(context, song)
        }
        state = if (value == null) Cutting.FAILED else Cutting.READY
    }
    LaunchedEffect(file) {
        val from = file ?: return@LaunchedEffect
        runCatching { player.reset(); player.setDataSource(context, from); player.prepare(); length = player.duration.toLong() }
        // Songs rarely open with the part people know.
        if (start == 0L && length > 90_000) start = length / 4
    }
    LaunchedEffect(listening, start, seconds) {
        if (!listening) return@LaunchedEffect
        host.pause()
        runCatching { player.seekTo(start.toInt()); player.start() }.onFailure { listening = false }
        delay(seconds * 1000L)
        runCatching { player.pause() }
        listening = false
    }
    fun set(tone: Tone) {
        val from = file ?: return
        if (!ToneCutter.allowed(context)) return ToneCutter.askAllowance(context)
        scope.launch {
            state = Cutting.WORKING
            state = runCatching { ToneCutter.set(context, song, from, start, seconds, tone) }.fold({ Cutting.DONE }, { if (it is kotlinx.coroutines.CancellationException) throw it; Cutting.FAILED })
        }
    }
    RingtonePage(
        song, length, start, { start = it; if (state == Cutting.DONE) state = Cutting.READY }, seconds, { seconds = it; start = start.coerceAtMost((length - it * 1000L).coerceAtLeast(0)) },
        state, listening, contentPadding, onListen = { if (listening) { runCatching { player.pause() }; listening = false } else if (file != null) listening = true }, onSet = ::set,
    )
}

@Composable
private fun TidyHost(route: AppRoute.Tidy, host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var round by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val found by produceState<Untidy?>(null, round) {
        value = null
        val here = OfflinePlaylists.get(route.browseId)?.songs ?: LocalPlaylistStore.getPlaylist(route.browseId)?.songs
        // What is kept on this phone can't be looked up as playing or not without asking for each song.
        val rows = here?.map { it to false } ?: YtMusicRepository.playlistRows(route.browseId).getOrNull()?.map { it.song to it.gone }
        failed = rows == null
        value = rows?.let(Untidy::of)
    }
    TidyPage(route.title, found, failed, contentPadding, checkedGone = !route.browseId.startsWith("local:") && OfflinePlaylists.get(route.browseId) == null) { songs ->
        scope.launch {
            failed = !host.takeOut(route.browseId, songs)
            if (failed) return@launch
            Toast.makeText(context, context.getString(R.string.cleaned_up, songs.size), Toast.LENGTH_SHORT).show()
            round++
        }
    }
}

/** Saying a search instead of typing it, and naming what is playing in the room. */
@Composable
fun SearchTools(onSaid: (String) -> Unit, onHear: () -> Unit) {
    val context = LocalContext.current
    val ear = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onSaid)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        for ((icon, label, act) in listOf(
            Triple(Icons.Rounded.Mic, stringResource(R.string.voice_search)) {
                val ask = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                try { ear.launch(ask) } catch (e: ActivityNotFoundException) { Toast.makeText(context, R.string.voice_search_none, Toast.LENGTH_SHORT).show() }
            },
            Triple(Icons.Rounded.Hearing, stringResource(R.string.whats_this_song), onHear),
        )) {
            IconButton(act, Modifier.size(42.dp)) { Icon(icon, label, Modifier.size(24.dp), Color.White.copy(alpha = .85f)) }
        }
    }
}

/** The first questions, over everything: once, and again when they are asked for. */
@Composable
fun FirstQuestions(onDone: () -> Unit) {
    val said by Taste.said.collectAsStateWithLifecycle()
    AnimatedVisibility(!said.asked, enter = fadeIn(), exit = fadeOut()) {
        BackHandler { Taste.later() }
        StartHost(onDone)
    }
}
