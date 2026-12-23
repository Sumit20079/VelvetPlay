package com.music.velvet

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.playback.CarArtwork
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Says so when someone the listener plays puts out something new. Looked for
 * once a day, and only for the artists played most and those asked for more of.
 */
object NewSongs {
    private const val DAILY = "velvet_new_songs"
    private const val ON = "velvet_new_songs_on"
    private const val KNOWN = "velvet_new_songs_known"
    private const val CHANNEL = "velvet_new_songs"
    /** One request each, once a day. */
    private const val ARTISTS = 20
    /** More than this at once is a wall of notifications and not news. */
    private const val AT_ONCE = 3

    private val _on = MutableStateFlow(true)
    val on: StateFlow<Boolean> = _on.asStateFlow()

    fun open() { _on.value = AppSettings.note(ON) != "false" }

    fun set(context: Context, on: Boolean) {
        _on.value = on
        AppSettings.note(ON, on.toString())
        if (on) resume(context) else WorkManager.getInstance(context).cancelUniqueWork(DAILY)
    }

    fun resume(context: Context) {
        if (!_on.value) return
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<NewSongsWorker>(24, TimeUnit.HOURS, 6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()).build(),
        )
    }

    /** Whose pages to look at, by their id: the wished for first, then the most played. */
    internal fun watched(heard: List<Heard>, said: Taste.Said, most: Int = ARTISTS): Map<String, String> {
        fun wanted(name: String) = Taste.key(name).let { key -> said.artists[key]?.vote != Taste.LESS && said.neverArtists.none { Taste.key(it.name) == key } }
        val asked = said.artists.values.filter { it.vote == Taste.MORE }.mapNotNull { a -> a.id?.let { it to a.name } }
        val played = heard.filter { it.song.artistId != null }.groupBy { it.song.artistId!! }
            .map { (id, songs) -> Triple(id, songs.first().song.artist.split(",", "&").first().trim(), songs.sumOf { it.plays }) }
            .filter { it.third >= 3 }.sortedByDescending { it.third }.map { it.first to it.second }
        return (asked + played).filter { wanted(it.second) }.distinctBy { it.first }.take(most).toMap()
    }

    /**
     * What on an artist's page was not there at the last look. Nothing the first
     * time, when all of it is new here and none of it in the world. Only this
     * year's (and last year's in January): an old album put up again is no news.
     */
    internal fun fresh(shelves: List<HomeShelf>, known: Set<String>?, today: LocalDate = LocalDate.now()): Pair<List<ShelfItem>, Set<String>> {
        val releases = shelves.flatMap { it.items }.filter { it.browseId?.startsWith("MPREb") == true }.distinctBy { it.browseId }
        val now = releases.mapTo(LinkedHashSet()) { it.browseId!! }
        if (known == null) return emptyList<ShelfItem>() to now
        val years = setOfNotNull(today.year, (today.year - 1).takeIf { today.monthValue == 1 }).map { it.toString() }
        // A page that says no year at all is given the benefit of the doubt.
        return releases.filter { it.browseId !in known && (YEAR.findAll(it.subtitle).toList().let { y -> y.isEmpty() || y.any { m -> m.value in years } }) } to known + now
    }

    private val YEAR = Regex("\\b(?:19|20)\\d\\d\\b")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun look(context: Context) {
        val watched = watched(ListeningStats.heard(), Taste.said.value)
        val before: Map<String, Set<String>> = AppSettings.note(KNOWN)?.let { runCatching { json.decodeFromString<Map<String, Set<String>>>(it) }.getOrNull() }.orEmpty()
        val after = HashMap<String, Set<String>>()
        val news = ArrayList<Pair<String, ShelfItem>>()
        for ((id, name) in watched) {
            val page = YtMusicRepository.artistLanding(id).getOrNull()
            // Not reached today is not the same as having nothing out.
            if (page == null) { before[id]?.let { after[id] = it }; continue }
            val (fresh, known) = fresh(page.sections, before[id])
            after[id] = known
            fresh.firstOrNull()?.let { news += (page.name ?: name) to it }
        }
        AppSettings.note(KNOWN, json.encodeToString(after))
        // Two artists on one single is one piece of news.
        news.distinctBy { it.second.browseId }.take(AT_ONCE).forEach { (name, item) -> tell(context, name, item) }
    }

    private suspend fun tell(context: Context, name: String, item: ShelfItem) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.new_songs), NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/browse/${item.browseId}"), context, MainActivity::class.java)
        val cover = item.thumbnailUrl?.let { runCatching { CarArtwork.coverBytes(context, it, 256) }.getOrNull() }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        runCatching {
            manager.notify(
                item.browseId.hashCode(),
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification_logo).setLargeIcon(cover)
                    .setContentTitle(context.getString(R.string.new_from, name)).setContentText(context.getString(R.string.new_song_out, item.title))
                    .setContentIntent(PendingIntent.getActivity(context, item.browseId.hashCode(), open, PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build(),
            )
        }
    }
}

class NewSongsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (NewSongs.on.value) NewSongs.look(applicationContext)
        return Result.success()
    }
}
