package com.music.velvet

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.bitchord.BuildConfig
import com.music.bitchord.R
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.download.Downloads
import com.music.velvet.ui.Bag
import com.music.velvet.ui.CleanPage
import com.music.velvet.ui.DataPage
import com.music.velvet.ui.DriveKey
import com.music.velvet.ui.LIGHTER_AT
import com.music.velvet.ui.ReportPage
import com.music.velvet.ui.TripPage
import com.music.velvet.ui.sizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Counts what the app takes off the phone's data plan, and eases off near the day's limit. */
object DataMeter {
    private const val DAYS = "velvet_data"
    private const val LIMIT = "velvet_data_limit"
    private const val LIGHTER = "velvet_data_lighter"

    private val _days = MutableStateFlow(DataDays())
    val days: StateFlow<DataDays> = _days.asStateFlow()
    private val _limit = MutableStateFlow(300)
    /** Megabytes a day. 0 for none. */
    val limit: StateFlow<Int> = _limit.asStateFlow()
    private val _lighter = MutableStateFlow(false)
    val lighter: StateFlow<Boolean> = _lighter.asStateFlow()

    private var seen = -1L
    private var mobile = false
    private var written = 0L

    fun open() {
        _days.value = DataDays.of(AppSettings.note(DAYS))
        _limit.value = AppSettings.note(LIMIT)?.toIntOrNull() ?: 300
        _lighter.value = AppSettings.note(LIGHTER) == "yes"
    }

    fun setLimit(mb: Int) { _limit.value = mb; AppSettings.note(LIMIT, mb.toString()) }
    fun setLighter(on: Boolean) { _lighter.value = on; AppSettings.note(LIGHTER, if (on) "yes" else null) }

    private fun onMobile(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }.getOrNull() == true

    /** Told now and then, and whenever the phone changes from one network to another: what came in since was over the last. */
    @Synchronized
    fun sample(context: Context, write: Boolean = false) {
        val uid = Process.myUid()
        val total = TrafficStats.getUidRxBytes(uid) + TrafficStats.getUidTxBytes(uid)
        if (total < 0) return
        // The phone's own count starts again when it is restarted.
        if (seen in 0 until total && mobile) _days.value = _days.value.plus(LocalDate.now().toString(), total - seen)
        seen = total
        mobile = onMobile(context)
        val now = SystemClock.elapsedRealtime()
        if (write || now - written > 60_000) { written = now; _days.value.text().let { if (it != AppSettings.note(DAYS).orEmpty()) AppSettings.note(DAYS, it) } }
    }

    fun today(): Long = _days.value.days[LocalDate.now().toString()] ?: 0L

    /** Whether the day's limit is close enough for the sound to be lighter. */
    fun eases(): Boolean = _lighter.value && _limit.value > 0 && mobile && today() >= _limit.value * 1_000_000L * LIGHTER_AT
}

@Composable
internal fun DataHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val days by DataMeter.days.collectAsStateWithLifecycle()
    val limit by DataMeter.limit.collectAsStateWithLifecycle()
    val lighter by DataMeter.lighter.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { while (true) { DataMeter.sample(context); delay(3_000) } }
    val today = LocalDate.now()
    DataPage((6L downTo 0L).map { today.minusDays(it) }.map { it to (days.days[it.toString()] ?: 0L) }, limit, DataMeter::setLimit, lighter, DataMeter::setLighter, DataMeter.eases(), contentPadding)
}

/** Songs put on the phone for a journey. */
object TripBag {
    const val COLLECTION = "velvet:trip"
    private const val SONGS = "velvet_trip"
    private const val WIFI = "velvet_trip_wifi"
    private const val WORK = "velvet-trip"
    private const val CLEAR = "velvet-trip-clear"

    private val json = Json { ignoreUnknownKeys = true }
    private val _songs = MutableStateFlow<List<Packed>>(emptyList())
    val songs: StateFlow<List<Packed>> = _songs.asStateFlow()
    val waitsForWifi: Boolean get() = AppSettings.note(WIFI) != "no"

    fun open() { _songs.value = AppSettings.note(SONGS)?.let { runCatching { json.decodeFromString(ListSerializer(Packed.serializer()), it) }.getOrNull() }.orEmpty() }
    private fun set(songs: List<Packed>) { _songs.value = songs; AppSettings.note(SONGS, if (songs.isEmpty()) null else json.encodeToString(ListSerializer(Packed.serializer()), songs)) }

    /** Where the songs of each kind come from. */
    suspend fun pools(context: Context, kinds: Set<Packing>, tongue: Tongue): List<List<Song>> = coroutineScope {
        Packing.entries.filter { it in kinds }.map { kind ->
            async(Dispatchers.IO) {
                runCatching {
                    when (kind) {
                        Packing.LIKED -> Driving.songs(context, DriveKey.LIKED)
                        Packing.NEW -> Driving.songs(context, DriveKey.NEW)
                        Packing.CALM -> own { Mood.CALM in Mood.of(it.title, it.albumName) } + search("calm acoustic songs") + search("chill relaxing songs")
                        Packing.LOUD -> own { song -> Mood.of(song.title, song.albumName).any { it == Mood.PARTY || it == Mood.WORKOUT } } + search("high energy workout songs") + search("party hits")
                        Packing.TONGUE -> own { Tongue.of(it.title, it.artist) == tongue } + search("${tongue.label} hit songs") + search("best ${tongue.label} songs")
                    }
                }.getOrDefault(emptyList())
            }
        }.awaitAll()
    }

    private suspend fun own(fits: (Song) -> Boolean) = Smart.top(ListeningStats.heard(), 400).filter(fits)
    private suspend fun search(words: String) = YtMusicRepository.search(words, SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }

    /** What fetching [songs] would take: those here already cost nothing. */
    fun size(songs: List<Song>, saved: Set<String>): Long {
        val perMinute = when (AppSettings.downloadQuality.value) { DownloadQuality.STANDARD -> 960_000L; else -> 1_250_000L }
        return songs.filter { it.videoId !in saved && it.localUri == null }.sumOf(Trip::length) * perMinute / 60_000
    }

    suspend fun pack(context: Context, songs: List<Song>, wifi: Boolean, clear: Boolean) {
        drop(context, keep = songs.mapTo(HashSet()) { it.videoId })
        set(songs.map(Packed::of))
        AppSettings.note(WIFI, if (wifi) null else "no")
        // The rule for every download would still hold these back on mobile data.
        if (!wifi) AppSettings.setWifiOnlyDownloads(false)
        Downloads.rememberCollection(DownloadTarget(COLLECTION, context.getString(R.string.trip_pack), "", songs.first().thumbnailUrl, playlist = true), songs)
        val work = WorkManager.getInstance(context)
        work.enqueueUniqueWork(
            WORK, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<TripWorker>().setConstraints(Constraints.Builder().setRequiredNetworkType(if (wifi) NetworkType.UNMETERED else NetworkType.CONNECTED).setRequiresStorageNotLow(true).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS).build(),
        )
        if (clear) work.enqueueUniqueWork(CLEAR, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<TripClear>().setInitialDelay(2, TimeUnit.DAYS).build()) else work.cancelUniqueWork(CLEAR)
    }

    /** Takes the pack off the phone, but for the songs in [keep] and those some other saved list holds. */
    suspend fun drop(context: Context, keep: Set<String> = emptySet()) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        Downloads.tracksOnlyIn(COLLECTION, Downloads.collections.value, Downloads.saved.value).filter { it !in keep }.forEach { Downloads.delete(context, it) }
        Downloads.forgetCollection(COLLECTION)
        set(emptyList())
    }

    /** False when some of it is still to come. */
    internal suspend fun fetch(context: Context): Boolean {
        val left = _songs.value.filter { it.id !in Downloads.saved.value }
        if (left.isEmpty()) return true
        return Downloads.downloadNow(context, left.map { it.song() }, context.getString(R.string.trip_pack)).containsAll(left.map { it.id })
    }
}

class TripWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = if (TripBag.fetch(applicationContext) || runAttemptCount >= 8) Result.success() else Result.retry()
}

class TripClear(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result { TripBag.drop(applicationContext); return Result.success() }
}

@Composable
internal fun TripHost(host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var minutes by rememberSaveable { mutableIntStateOf(200) }
    var kinds by remember { mutableStateOf(setOf(Packing.LIKED, Packing.NEW)) }
    var wifi by rememberSaveable { mutableStateOf(TripBag.waitsForWifi) }
    var clear by rememberSaveable { mutableStateOf(false) }
    val said by Taste.said.collectAsStateWithLifecycle()
    // The language they listen in, if it is any but English. Otherwise the first one here.
    val tongue = remember(said) { said.tongues.entries.firstOrNull { it.value > 0 && it.key != Tongue.ENGLISH }?.key ?: Tongue.BENGALI }
    val packed by TripBag.songs.collectAsStateWithLifecycle()
    val saved by Downloads.saved.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()

    val pools by produceState<List<List<Song>>?>(null, kinds, tongue) { value = null; value = TripBag.pools(context, kinds, tongue) }
    val songs = remember(pools, minutes) { pools?.let { Trip.pack(it, minutes) } }
    TripPage(
        minutes, { minutes = it }, kinds, { kinds = it }, tongue, wifi, { wifi = it }, clear, { clear = it },
        songs, remember(songs, saved) { TripBag.size(songs.orEmpty(), saved.keys) },
        packed.takeIf { it.isNotEmpty() }?.let { bag -> Bag(bag.count { it.id in saved }, bag.size, TripBag.waitsForWifi && metered != false) }, contentPadding,
        onPack = { songs?.let { chosen -> scope.launch { TripBag.pack(context.applicationContext, chosen, wifi, clear); Toast.makeText(context, if (wifi && metered != false) R.string.trip_waits else R.string.trip_started, Toast.LENGTH_LONG).show() } } },
        onPlay = { scope.launch { host.playAll(packed.filter { it.id in saved }.map { it.song().copy(localUri = saved[it.id]) }, context.getString(R.string.trip_pack)) } },
        onDrop = { scope.launch { TripBag.drop(context.applicationContext) } },
    )
}

/** Finds saved files nobody has played in months. */
private object Cleaner {
    /** Kept in order by themselves: what they let go is decided elsewhere. */
    private val OWN = setOf(AutoSave.COLLECTION, TripBag.COLLECTION)

    suspend fun look(context: Context): List<Stale> = withContext(Dispatchers.IO) {
        val files = Downloads.getDownloadedSongs(context).map { Stale.Companion.File(it, size(context, it.localUri), (it.localDateAddedSeconds ?: 0L) * 1000) }
        val held = OWN.flatMapTo(HashSet()) { Downloads.collections.value[it]?.videoIds.orEmpty() }
        val releases = Downloads.collections.value.values.filter { it.id !in OWN }.map { Stale.Companion.Release(it.id, it.title, it.thumbnailUrl, it.videoIds) }
        val played = ListeningStats.heard().associate { it.song.videoId to it.last }
        Stale.of(files.filter { it.song.videoId !in held }, releases, played, System.currentTimeMillis()).filter { it.bytes > 0 }
    }

    private fun size(context: Context, uri: String?): Long = runCatching {
        val at = uri!!.toUri()
        if (at.scheme == "file") File(at.path!!).length() else context.contentResolver.openAssetFileDescriptor(at, "r")!!.use { it.length }
    }.getOrDefault(0L).coerceAtLeast(0L)

    suspend fun free(context: Context, gone: List<Stale>) {
        for (one in gone) if (one.whole) Downloads.deleteCollection(context, one.id) else one.songs.forEach { Downloads.delete(context, it) }
    }
}

@Composable
internal fun CleanHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var round by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    val found by produceState<List<Stale>?>(null, round) {
        val all = Cleaner.look(context)
        // Ticked for them only where it has really been a while.
        val now = System.currentTimeMillis()
        picked = all.filter { it.last == null || now - it.last!! >= Stale.LONG }.mapTo(HashSet()) { it.id }
        value = all
    }
    CleanPage(found, picked, { picked = it }, contentPadding) {
        val gone = found.orEmpty().filter { it.id in picked }
        scope.launch {
            Cleaner.free(context.applicationContext, gone)
            Toast.makeText(context, context.getString(R.string.cleaned_size, sizeText(gone.sumOf { it.bytes })), Toast.LENGTH_SHORT).show()
            round++
        }
    }
}

@Composable
internal fun ReportHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) { picture = runCatching { context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 }) } }.getOrNull() }
    }
    val app = "Velvet Play ${BuildConfig.VERSION_NAME}"
    val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    val phone = if (Build.MODEL.startsWith(maker, true)) Build.MODEL else "$maker ${Build.MODEL}"
    val waits = remember { StreamResolver.lately.joinToString("\n") }
    val whole = "${text.trim()}\n\n$app\n$phone\nAndroid ${Build.VERSION.RELEASE}" + if (waits.isEmpty()) "" else "\nSongs found in:\n$waits"
    ReportPage(
        text, { text = it.take(3000) }, remember(picture) { picture?.asImageBitmap() }, { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, { picture = null },
        app, phone, Build.VERSION.RELEASE, waits, contentPadding,
        onPost = {
            val title = text.trim().lineSequence().first().let { if (it.length > 70) it.take(67).trimEnd() + "…" else it }
            val to = Uri.parse("https://github.com/Sumit20079/VelvetPlay/issues/new").buildUpon().appendQueryParameter("title", title).appendQueryParameter("body", whole).build()
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, to)) }
            // A web address can carry words, but no picture.
            if (picture != null) Toast.makeText(context, R.string.report_picture, Toast.LENGTH_LONG).show()
        },
        onCopy = {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(app, whole))
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.report_copied, Toast.LENGTH_SHORT).show()
        },
    )
}
