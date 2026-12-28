package com.music.velvet

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.bitchord.R
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.download.Downloads
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.toMediaItem
import com.music.bitchord.ui.theme.BitChordTheme
import com.music.velvet.ui.WakePage
import com.music.velvet.ui.WakeRing
import com.music.velvet.ui.WakeSongs
import com.music.velvet.widgets.Doorway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** An alarm that is a song. It rings with the phone's own alarm volume, and from a file of its own, so that it needs neither internet nor the app to be open. */
object Waking {
    private const val KEY = "velvet_wake"
    private const val SAVED = "velvet_wake_saved"
    private const val LATELY = "velvet_wake_lately"
    private const val NAME = "velvet_wake_name"
    private const val WORK = "velvet-wake"
    private val json = Json { ignoreUnknownKeys = true }

    private val _set = MutableStateFlow(Wake())
    val set: StateFlow<Wake> = _set.asStateFlow()
    private val _saved = MutableStateFlow<String?>(null)
    /** The song whose file is here, ready to ring. */
    val saved: StateFlow<String?> = _saved.asStateFlow()

    /** What is ringing now. */
    class Ringing(val song: Packed?, val since: Long = SystemClock.elapsedRealtime())
    internal val now = MutableStateFlow<Ringing?>(null)
    val ringing: StateFlow<Ringing?> = now.asStateFlow()

    fun open() {
        _set.value = AppSettings.note(KEY)?.let { runCatching { json.decodeFromString<Wake>(it) }.getOrNull() } ?: Wake()
        _saved.value = AppSettings.note(SAVED)
    }

    /** With the app opened: a phone that closed it by force has thrown its alarm away, and a song may still be waiting to be copied. */
    fun tend(context: Context) {
        val wake = _set.value
        if (!wake.on) return
        schedule(context)
        if (wake.song != null && wake.song?.id != _saved.value) save(context)
    }

    internal fun file(context: Context) = File(context.filesDir, "velvet_wake_song")
    val name: String get() = AppSettings.note(NAME).orEmpty()
    fun called(name: String) { if (name.isNotBlank() && name != this.name) AppSettings.note(NAME, name) }

    fun change(context: Context, edit: (Wake) -> Wake) {
        val before = _set.value
        val after = edit(before)
        if (after == before) return
        _set.value = after
        AppSettings.note(KEY, json.encodeToString(after))
        schedule(context)
        if (after.on && after.song != null && after.song?.id != _saved.value) save(context)
    }

    /** Puts the next ring with the phone, or takes it away. Asked again after anything that makes a phone forget. */
    fun schedule(context: Context) {
        val alarms = context.getSystemService<AlarmManager>() ?: return
        val ring = ring(context, 0)
        if (!_set.value.on) { alarms.cancel(ring); return }
        at(alarms, context, _set.value.next(ZonedDateTime.now()).toInstant().toEpochMilli(), ring)
    }

    private fun ring(context: Context, which: Int) = PendingIntent.getBroadcast(context, which, Intent(context, Rings::class.java).setAction(RING), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    @SuppressLint("MissingPermission")
    private fun at(alarms: AlarmManager, context: Context, time: Long, ring: PendingIntent) {
        // Shown by the phone as an alarm, and kept to the minute even while it sleeps.
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) alarms.setAlarmClock(AlarmManager.AlarmClockInfo(time, Doorway.to(context, Doorway.WAKE)), ring)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, ring)
    }

    internal fun snooze(context: Context) {
        val alarms = context.getSystemService<AlarmManager>() ?: return
        val time = System.currentTimeMillis() + _set.value.snooze * 60_000L
        at(alarms, context, time, ring(context, 1))
        sleeping(context, time)
    }

    internal fun sleepOn(context: Context) { context.getSystemService<AlarmManager>()?.cancel(ring(context, 1)); context.getSystemService<NotificationManager>()?.cancel(ASLEEP) }

    /** It has rung: what comes after. */
    internal fun rang(context: Context) {
        val wake = _set.value
        if (wake.days.isEmpty()) change(context) { it.copy(on = false) } else schedule(context)
    }

    /** Another song for next time, once this one has been heard. */
    internal suspend fun renew(context: Context) {
        val wake = _set.value
        if (!wake.on || !wake.fresh) return
        val lately = AppSettings.note(LATELY).orEmpty().split(' ')
        val next = Wake.pick(loved().map(Packed::of), lately) ?: return
        AppSettings.note(LATELY, (listOf(next.id) + lately).take(12).joinToString(" "))
        change(context) { it.copy(song = next) }
    }

    internal suspend fun loved(): List<Song> = Smart.top(ListeningStats.heard(), 60).filter(Taste::allows)

    private fun save(context: Context) {
        // What is on the phone already needs no internet to be copied.
        CoroutineScope(Dispatchers.IO).launch {
            if (copy(context)) WorkManager.getInstance(context).cancelUniqueWork(WORK)
        }
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<WakeSaver>().setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS).build(),
        )
    }

    /** Has the alarm's own copy of the song, fetching it first if it isn't on the phone. False to try again. */
    internal suspend fun fetch(context: Context): Boolean {
        val song = _set.value.song?.song() ?: return true
        if (copy(context)) return true
        Downloads.enqueue(context, song)
        withTimeoutOrNull(5 * 60_000L) { Downloads.saved.first { song.videoId in it } }
        if (!copy(context)) return false
        // It was only fetched for this, and this has its own.
        Downloads.delete(context, song.videoId)
        return true
    }

    /** Copies the song to a file of the alarm's own, if it is on the phone. */
    private suspend fun copy(context: Context): Boolean = copying.withLock {
        val packed = _set.value.song ?: return true
        if (packed.id == _saved.value && file(context).length() > 0) return true
        val from = ToneCutter.fileOf(context, packed.song()) ?: return false
        val done = withContext(Dispatchers.IO) {
            val part = File(context.filesDir, "velvet_wake_part")
            runCatching {
                context.contentResolver.openInputStream(from)!!.use { input -> part.outputStream().use(input::copyTo) }
                check(part.length() > 0 && part.renameTo(file(context)))
            }.onFailure { part.delete() }.isSuccess
        }
        if (!done) return false
        _saved.value = packed.id
        AppSettings.note(SAVED, packed.id)
        return true
    }
    private val copying = Mutex()

    // ---- What the phone has to allow ----

    fun canTell(context: Context) = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    fun canShow(context: Context) = Build.VERSION.SDK_INT < 34 || context.getSystemService<NotificationManager>()?.canUseFullScreenIntent() != false || Settings.canDrawOverlays(context)
    fun askToShow(context: Context) {
        if (Build.VERSION.SDK_INT >= 34) runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, "package:${context.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // ---- What it says ----

    internal const val RING = "velvet.wake.RING"
    internal const val SNOOZE = "velvet.wake.SNOOZE"
    internal const val STOP = "velvet.wake.STOP"
    internal const val WAKE_UP = "velvet.wake.UP"
    internal const val RINGS = 7301
    private const val ASLEEP = 7302
    private const val CHANNEL = "velvet_wake"

    private fun tap(context: Context, what: String) = PendingIntent.getBroadcast(context, what.hashCode(), Intent(context, Rings::class.java).setAction(what), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    internal fun notice(context: Context, song: Packed?): Notification {
        val manager = context.getSystemService<NotificationManager>()
        // Silent of itself: the song is what is heard.
        manager?.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.wake), NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(false); setBypassDnd(true); lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
        val screen = PendingIntent.getActivity(context, 0, Intent(context, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification_logo)
            .setContentTitle(context.getString(R.string.wake)).setContentText(song?.let { "${it.title} · ${it.artist}" })
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true).setFullScreenIntent(screen, true).setContentIntent(screen)
            .addAction(0, context.getString(R.string.wake_more, _set.value.snooze), tap(context, SNOOZE)).addAction(0, context.getString(R.string.wake_stop), tap(context, STOP)).build()
    }

    private fun sleeping(context: Context, until: Long) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        manager.createNotificationChannel(NotificationChannel("velvet_wake_later", context.getString(R.string.wake_later), NotificationManager.IMPORTANCE_LOW))
        runCatching {
            manager.notify(
                ASLEEP,
                NotificationCompat.Builder(context, "velvet_wake_later").setSmallIcon(R.drawable.ic_notification_logo).setOngoing(true)
                    .setContentTitle(context.getString(R.string.wake_again, DateFormat.getTimeFormat(context).format(until))).addAction(0, context.getString(R.string.wake_up_now), tap(context, WAKE_UP)).build(),
            )
        }
    }
}

/** The phone's own word that it is time, and that it has forgotten: restarted, moved to another time, or the app is new. */
class Rings : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Waking.RING -> {
                Waking.sleepOn(context)
                Waking.rang(context)
                runCatching { ContextCompat.startForegroundService(context, Intent(context, WakeService::class.java)) }
            }
            Waking.SNOOZE -> WakeService.end(context, snooze = true)
            Waking.STOP -> WakeService.end(context, snooze = false)
            Waking.WAKE_UP -> Waking.sleepOn(context)
            else -> Waking.schedule(context)
        }
    }
}

class WakeSaver(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = if (Waking.fetch(applicationContext)) Result.success() else Result.retry()
}

/** The ringing itself. */
class WakeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var awake: PowerManager.WakeLock? = null
    private var focus: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("WakelockTimeout")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        live = this
        val wake = Waking.set.value
        val saved = Waking.file(this).takeIf { it.length() > 0 && Waking.saved.value != null }
        val song = wake.song?.takeIf { it.id == Waking.saved.value }
        ServiceCompat.startForeground(this, Waking.RINGS, Waking.notice(this, song), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        if (player != null) return START_NOT_STICKY
        awake = getSystemService<PowerManager>()?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "velvet:wake")?.apply { acquire(LONGEST_MS + 60_000) }
        Waking.now.value = Waking.Ringing(song)
        // Allowed over other apps, it comes up at once even while the phone is in use.
        if (Settings.canDrawOverlays(this)) runCatching { startActivity(Intent(this, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

        val sound = getSystemService<AudioManager>()
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build()).build()
            .also { sound?.requestAudioFocus(it) }
        // Nobody on a call wants a song at full voice in their ear.
        val most = if (sound?.mode == AudioManager.MODE_IN_CALL || sound?.mode == AudioManager.MODE_IN_COMMUNICATION) .15f else 1f
        val made = ExoPlayer.Builder(this).build().also { player = it }
        made.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_ALARM).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
        made.setWakeMode(C.WAKE_MODE_LOCAL)
        made.repeatMode = Player.REPEAT_MODE_ONE
        made.volume = Wake.loud(0, wake.quiet) * most
        made.addListener(object : Player.Listener {
            var fell = false
            // Whatever is wrong with the song, something has to ring.
            override fun onPlayerError(error: PlaybackException) { if (!fell) { fell = true; made.setMediaItem(tone()); made.prepare(); made.play() } }
        })
        made.setMediaItem(if (saved != null) MediaItem.fromUri(Uri.fromFile(saved)) else tone())
        made.prepare(); made.play()
        scope.launch {
            val from = SystemClock.elapsedRealtime()
            while (true) {
                val at = SystemClock.elapsedRealtime() - from
                made.volume = Wake.loud(at, wake.quiet) * most
                if (at > LONGEST_MS) { finish(snooze = false); break }
                delay(if (at < Wake.RISE_MS) 200 else 5_000)
            }
        }
        return START_NOT_STICKY
    }

    private fun tone(): MediaItem = MediaItem.fromUri(RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: Uri.EMPTY)

    private fun finish(snooze: Boolean) {
        if (snooze) Waking.snooze(this) else CoroutineScope(Dispatchers.IO).launch { Waking.renew(applicationContext) }
        Waking.now.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** The same song, from here on by the app's own player. */
    private fun carryOn() {
        val song = Waking.now.value?.song?.song(); val at = player?.currentPosition ?: 0L
        if (song == null) return finish(false)
        scope.launch {
            val future = MediaController.Builder(this@WakeService, SessionToken(this@WakeService, ComponentName(this@WakeService, PlaybackService::class.java))).buildAsync()
            try {
                withTimeoutOrNull(4_000) { future.await() }?.apply {
                    setMediaItem(song.copy(playbackSource = getString(R.string.wake), playbackSourceType = PlaybackSourceType.QUEUE).toMediaItem(), at)
                    prepare(); play()
                    // Until it is heard, this one goes on.
                    withTimeoutOrNull(6_000) { while (!isPlaying) delay(50) }
                }
            } finally { MediaController.releaseFuture(future); finish(false) }
        }
    }

    override fun onDestroy() {
        live = null
        scope.cancel()
        player?.release(); player = null
        focus?.let { getSystemService<AudioManager>()?.abandonAudioFocusRequest(it) }
        awake?.takeIf { it.isHeld }?.release()
        Waking.now.value = null
        super.onDestroy()
    }

    companion object {
        /** Nobody is there. */
        private const val LONGEST_MS = 20 * 60_000L
        private var live: WakeService? = null
        fun end(context: Context, snooze: Boolean) { live?.finish(snooze) ?: Waking.now.let { it.value = null; if (snooze) Waking.snooze(context) } }
        fun carryOn() { live?.carryOn() }
    }
}

/** Stands over the lock screen while it rings. */
class WakeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            val ringing by Waking.ringing.collectAsStateWithLifecycle()
            val wake by Waking.set.collectAsStateWithLifecycle()
            var song by remember { mutableStateOf(ringing?.song) }
            LaunchedEffect(ringing) { if (ringing == null) finish() else song = ringing?.song }
            // Back is pressed half asleep. It is neither of the answers.
            BackHandler {}
            val clock by produceState(LocalTime.now()) { while (true) { value = LocalTime.now(); delay(1_000) } }
            BitChordTheme {
                WakeRing(
                    Waking.name.substringBefore(' '), clock, DateFormat.is24HourFormat(this), java.time.LocalDate.now(), song, wake.snooze,
                    onSnooze = { WakeService.end(this, snooze = true) }, onStop = { WakeService.end(this, snooze = false) },
                    onKeep = { WakeService.carryOn() }.takeIf { song != null },
                )
            }
        }
    }
}

@Composable
internal fun WakeHost(host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val wake by Waking.set.collectAsStateWithLifecycle()
    val saved by Waking.saved.collectAsStateWithLifecycle()
    LaunchedEffect(host.name) { Waking.called(host.name) }
    var look by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { look++ }
    val shows = remember(look) { Waking.canShow(context) }
    val silent = remember(look) { context.getSystemService<AudioManager>()?.getStreamVolume(AudioManager.STREAM_ALARM) == 0 }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { look++ }
    val now by produceState(ZonedDateTime.now(), wake) { while (true) { value = ZonedDateTime.now(); delay(10_000) } }
    // A song to begin with: the one they play most.
    LaunchedEffect(Unit) { if (wake.song == null) Waking.loved().firstOrNull()?.let { top -> Waking.change(context) { if (it.song == null) it.copy(song = Packed.of(top)) else it } } }
    fun on(on: Boolean) {
        Waking.change(context) { it.copy(on = on) }
        if (on && Build.VERSION.SDK_INT >= 33 && !Waking.canTell(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val awake = rememberAwakeAsk("alarm")
    WakePage(
        wake, now, DateFormat.is24HourFormat(context), wake.song?.id == saved && saved != null, silent, wake.on && !shows, wake.on && awake != null, contentPadding,
        onOn = ::on,
        onTime = {
            TimePickerDialog(context, android.R.style.Theme_DeviceDefault_Dialog_Alert, { _, hour, minute -> Waking.change(context) { it.copy(hour = hour, minute = minute) }; if (!wake.on) on(true) }, wake.hour, wake.minute, DateFormat.is24HourFormat(context)).show()
        },
        onDay = { day -> Waking.change(context) { it.flip(day) } },
        onSong = { host.go(com.music.bitchord.ui.navigation.AppRoute.WakeSong) },
        onFresh = { fresh -> Waking.change(context) { it.copy(fresh = fresh) } },
        onQuiet = { quiet -> Waking.change(context) { it.copy(quiet = quiet) } },
        onSnooze = { Waking.change(context) { it.copy(snooze = Wake.SNOOZES[(Wake.SNOOZES.indexOf(it.snooze) + 1) % Wake.SNOOZES.size]) } },
        onAllow = { Waking.askToShow(context) },
        onAwake = { awake?.allow?.invoke() },
        onNotAwake = { awake?.refuse?.invoke() },
    )
}

/** What to be woken by: songs they love, or any other by name. */
@Composable
internal fun WakeSongHost(host: OwnHost, onDone: () -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    var words by remember { mutableStateOf("") }
    val loved by produceState<List<Song>?>(null) { value = (listOfNotNull(host.song) + Waking.loved()).distinctBy { it.videoId }.ifEmpty { host.savedSongs().take(60) } }
    val found by produceState<List<Song>?>(null, words) {
        value = null
        if (words.isBlank()) return@produceState
        delay(350)
        value = YtMusicRepository.search(words, SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }
    }
    val wake by Waking.set.collectAsStateWithLifecycle()
    WakeSongs(words, { words = it }, if (words.isBlank()) loved else found, wake.song?.id, contentPadding) { song ->
        Waking.change(context) { it.copy(song = Packed.of(song), fresh = false) }
        onDone()
    }
}
