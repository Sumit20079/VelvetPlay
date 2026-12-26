package com.music.velvet

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.velvet.ui.Car
import com.music.velvet.ui.DriveKey
import com.music.velvet.ui.DrivePage
import com.music.velvet.ui.DriveSetup
import com.music.velvet.ui.Dressed
import com.music.velvet.ui.Sung
import com.music.velvet.widgets.Doorway
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/** The player for a car: huge, spoken, and up by itself when the phone joins the car. */
object Driving {
    data class Set(
        val auto: Boolean = false,
        val car: Car? = null,
        val sayName: Boolean = true,
        val swipes: Boolean = true,
        val screenOn: Boolean = true,
        val keys: List<DriveKey> = listOf(DriveKey.SAY, DriveKey.LIKED, DriveKey.SAVED),
    )

    private const val CHANNEL = "driving"
    private const val AUTO = "velvet_drive_auto"
    private const val CAR = "velvet_drive_car"
    private const val NAME = "velvet_drive_name"
    private const val SWIPES = "velvet_drive_swipes"
    private const val SCREEN = "velvet_drive_screen"
    private const val KEYS = "velvet_drive_keys"

    private val _set = MutableStateFlow(Set())
    val set: StateFlow<Set> = _set.asStateFlow()
    private val _up = MutableStateFlow(false)
    val up: StateFlow<Boolean> = _up.asStateFlow()

    fun open() {
        val car = AppSettings.note(CAR)?.split('\n')?.takeIf { it.size == 2 }?.let { (address, name) -> Car(address, name) }
        val keys = AppSettings.note(KEYS)?.split(',')?.mapNotNull { name -> DriveKey.entries.firstOrNull { it.name == name } }?.takeIf { it.size == 3 }
        _set.value = Set(AppSettings.note(AUTO) == "yes", car, AppSettings.note(NAME) != "no", AppSettings.note(SWIPES) != "no", AppSettings.note(SCREEN) != "no", keys ?: Set().keys)
    }

    fun change(edit: (Set) -> Set) {
        val now = edit(_set.value)
        _set.value = now
        AppSettings.note(AUTO, if (now.auto) "yes" else null)
        AppSettings.note(CAR, now.car?.let { "${it.address}\n${it.name}" })
        AppSettings.note(NAME, if (now.sayName) null else "no")
        AppSettings.note(SWIPES, if (now.swipes) null else "no")
        AppSettings.note(SCREEN, if (now.screenOn) null else "no")
        AppSettings.note(KEYS, now.keys.joinToString(",") { it.name })
    }

    fun start() { _up.value = true }
    fun leave() { _up.value = false }

    fun seesBluetooth(context: Context) = Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** What the phone is paired with, cars and other things to hear with before the rest. */
    @SuppressLint("MissingPermission")
    fun cars(context: Context): List<Car> {
        if (!seesBluetooth(context)) return emptyList()
        val paired = runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices }.getOrNull().orEmpty()
        return paired.sortedBy { it.bluetoothClass?.majorDeviceClass != BluetoothClass.Device.Major.AUDIO_VIDEO }.map { Car(it.address, it.name ?: it.address) }
    }

    /** The phone has joined something. Declared in the manifest, so it is told with the app shut. */
    class Joined : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
            @Suppress("DEPRECATION") val device: BluetoothDevice = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) ?: return
            val now = _set.value
            if (!now.auto || device.address != now.car?.address) return
            // Allowed over other apps, it may come up over them. Otherwise it can only ask to be tapped.
            if (Settings.canDrawOverlays(context)) runCatching { context.startActivity(Doorway.intent(context, Doorway.DRIVE)) }.onFailure { tell(context) } else tell(context)
        }
    }

    private fun tell(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.driving), NotificationManager.IMPORTANCE_HIGH))
        runCatching {
            manager.notify(
                CHANNEL.hashCode(),
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification_logo).setContentTitle(context.getString(R.string.driving))
                    .setContentText(context.getString(R.string.driving_tap)).setContentIntent(Doorway.to(context, Doorway.DRIVE)).setAutoCancel(true).setTimeoutAfter(5 * 60_000L).build(),
            )
        }
    }

    /** What [key] plays. */
    internal suspend fun songs(context: Context, key: DriveKey): List<Song> = when (key) {
        DriveKey.LIKED -> YtMusicRepository.browseSongs(YtMusicRepository.LIKED_MUSIC).getOrNull()?.songs.orEmpty()
            .ifEmpty { OfflinePlaylists.playlists.value.firstOrNull { it.isLiked }?.songs.orEmpty() }
            .ifEmpty { Smart.top(ListeningStats.heard(), 60) }.shuffled()
        DriveKey.SAVED -> Downloads.getDownloadedSongs(context).shuffled()
        DriveKey.REPEAT -> Smart.REPEAT.of(ListeningStats.heard()).ifEmpty { Smart.top(ListeningStats.heard(), 40) }.shuffled()
        DriveKey.NEW -> {
            val heard = ListeningStats.heard()
            val known = heard.mapTo(HashSet()) { it.song.videoId }
            Smart.top(heard, 30).filter { Taste.leads(it.artist) }.take(3).flatMap { YtMusicRepository.radio(it.videoId).getOrNull().orEmpty() }.filter { it.videoId !in known }.let { Taste.arrange(it) }
        }
        DriveKey.CALM -> Taste.arrange(YtMusicRepository.search("calm acoustic songs", SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }.shuffled())
        else -> emptyList()
    }
}

/** Says a song's name over the music, which goes quiet for it. */
private class Herald(context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val voice = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(voice).build()
    private var ready = false
    private var waiting: String? = null
    private val speech: TextToSpeech = TextToSpeech(context) { status -> ready = status == TextToSpeech.SUCCESS; if (ready) begin() }

    private fun begin() {
        speech.setAudioAttributes(voice)
        speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { manager.abandonAudioFocusRequest(focus) }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { manager.abandonAudioFocusRequest(focus) }
        })
        waiting?.let(::say)
    }

    fun say(words: String) {
        if (!ready) { waiting = words; return }
        waiting = null
        // A name in Bengali letters is only noise in an English voice.
        speech.language = Tongue.of(words).takeIf { t -> words.any { it.code > 0x24F } && t != Tongue.ENGLISH }?.let { Locale.forLanguageTag(it.tag) }?.takeIf { speech.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE } ?: Locale.getDefault()
        manager.requestAudioFocus(focus)
        speech.speak(words, TextToSpeech.QUEUE_FLUSH, null, "song")
    }

    fun end() { runCatching { manager.abandonAudioFocusRequest(focus); speech.stop(); speech.shutdown() } }
}

/** What driving mode asks of the app under it. */
class DriveHost(
    val song: Song?,
    val playing: Boolean,
    val progress: () -> Float,
    val liked: Boolean,
    val onPlayPause: () -> Unit,
    val pause: () -> Unit,
    val resume: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onLike: () -> Unit,
    val playAll: (List<Song>, title: String) -> Unit,
    val playFound: (query: String) -> Unit,
)

/** Driving mode over everything, for as long as it is on. */
@Composable
fun DriveOver(host: DriveHost) {
    val up by Driving.up.collectAsStateWithLifecycle()
    if (!up) return
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val set by Driving.set.collectAsStateWithLifecycle()
    var hearing by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    BackHandler { Driving.leave() }
    DisposableEffect(set.screenOn) { val was = view.keepScreenOn; view.keepScreenOn = set.screenOn; onDispose { view.keepScreenOn = was } }
    val clock by produceState("") {
        val form = android.text.format.DateFormat.getTimeFormat(context)
        while (true) { value = form.format(java.util.Date()).substringBefore(' '); delay(5_000) }
    }

    val song = host.song
    if (set.sayName) {
        val herald = remember { Herald(context) }
        DisposableEffect(Unit) { onDispose { herald.end() } }
        var told by remember { mutableStateOf(song?.videoId) }
        LaunchedEffect(song?.videoId, host.playing) {
            if (song == null || !host.playing || song.videoId == told) return@LaunchedEffect
            told = song.videoId
            delay(600)
            herald.say(song.title.substringBefore(" (").substringBefore(" [") + ". " + song.artist.substringBefore(","))
        }
    }

    fun nothing() = Toast.makeText(context, R.string.widget_found_nothing, Toast.LENGTH_SHORT).show()
    fun listen() {
        val was = host.playing
        host.pause()
        hearing = ""
        job = scope.launch {
            var said: String? = null
            delay(200)
            Singing.listen(context, Singing.tongue).collect { if (it is Sung.Listening) hearing = it.words else if (it is Sung.Heard) said = it.words }
            hearing = null
            said?.let(host.playFound) ?: run { nothing(); if (was) host.resume() }
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) listen() }
    Dressed(PlayerPlatform.host.rememberRemoteArtworkUrl(song)) {
        DrivePage(
            song?.title, song?.artist.orEmpty(), PlayerPlatform.host.rememberRemoteArtworkUrl(song), host.playing, host.progress, clock, set.keys, host.liked, hearing, set.swipes,
            onLeave = { job?.cancel(); Driving.leave() }, host.onPlayPause, host.onNext, host.onPrevious,
            onKey = { key ->
                when {
                    key == DriveKey.SAY && hearing != null -> { job?.cancel(); hearing = null; host.resume() }
                    key == DriveKey.SAY -> if (Ear.allowed(context)) listen() else ask.launch(Manifest.permission.RECORD_AUDIO)
                    key == DriveKey.LIKE -> host.onLike()
                    else -> {
                        job?.cancel()
                        job = scope.launch { Driving.songs(context, key).let { if (it.isEmpty()) nothing() else host.playAll(it, context.getString(R.string.driving)) } }
                    }
                }
            },
        )
    }
}

@Composable
internal fun DriveSetupHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val set by Driving.set.collectAsStateWithLifecycle()
    var cars by remember { mutableStateOf<List<Car>?>(null) }
    var over by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { over = Settings.canDrawOverlays(context) }
    val askNews = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) cars = Driving.cars(context) }
    fun choose() = if (Driving.seesBluetooth(context)) cars = Driving.cars(context) else if (Build.VERSION.SDK_INT >= 31) ask.launch(Manifest.permission.BLUETOOTH_CONNECT) else Unit
    DriveSetup(
        set.auto, { on -> Driving.change { it.copy(auto = on) }; if (on) { if (set.car == null) choose(); if (Build.VERSION.SDK_INT >= 33) askNews.launch(Manifest.permission.POST_NOTIFICATIONS) } },
        set.car, cars, ::choose, { car -> Driving.change { it.copy(car = car) }; cars = null },
        onAllow = { Floating.askAllowance(context) }.takeUnless { over },
        set.sayName, { on -> Driving.change { it.copy(sayName = on) } }, set.swipes, { on -> Driving.change { it.copy(swipes = on) } }, set.screenOn, { on -> Driving.change { it.copy(screenOn = on) } },
        set.keys, { keys -> Driving.change { it.copy(keys = keys) } }, contentPadding, Driving::start,
    )
}
