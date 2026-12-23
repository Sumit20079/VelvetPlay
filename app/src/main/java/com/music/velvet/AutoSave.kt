package com.music.velvet

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.download.Downloads
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

/**
 * The songs played most, kept on the phone without being asked for one by one.
 * Once a day the list is worked out again: what has come onto it is saved, and
 * what has dropped off it goes, unless it was saved for another reason too.
 */
object AutoSave {
    /** The saved playlist they are filed under, which is how they are told from what was saved by hand. */
    const val COLLECTION = "velvet:top"
    private const val DAILY = "velvet_auto_save"
    private const val NOW = "velvet_auto_save_now"
    private const val COUNT = "velvet_auto_save_count"
    private const val ANY_NETWORK = "velvet_auto_save_any_network"

    private val _count = MutableStateFlow(0)
    /** How many to keep. 0 is off. */
    val count: StateFlow<Int> = _count.asStateFlow()
    private val _anyNetwork = MutableStateFlow(false)
    val anyNetwork: StateFlow<Boolean> = _anyNetwork.asStateFlow()

    fun open() {
        _count.value = AppSettings.note(COUNT)?.toIntOrNull() ?: 0
        _anyNetwork.value = AppSettings.note(ANY_NETWORK) == "true"
    }

    fun setCount(context: Context, count: Int) {
        _count.value = count
        AppSettings.note(COUNT, count.toString())
        reschedule(context)
    }

    fun setAnyNetwork(context: Context, any: Boolean) {
        _anyNetwork.value = any
        AppSettings.note(ANY_NETWORK, any.toString())
        // The rule for every download would still hold these back on mobile data.
        if (any) AppSettings.setWifiOnlyDownloads(false)
        reschedule(context)
    }

    /** Puts the daily look back if it is missing: after a backup is brought in, say. */
    fun resume(context: Context) = schedule(context, ExistingPeriodicWorkPolicy.KEEP)

    private fun limits() = Constraints.Builder()
        .setRequiredNetworkType(if (_anyNetwork.value) NetworkType.CONNECTED else NetworkType.UNMETERED)
        .setRequiresStorageNotLow(true).setRequiresBatteryNotLow(true).build()

    private fun reschedule(context: Context) {
        val work = WorkManager.getInstance(context)
        if (_count.value == 0) {
            work.cancelUniqueWork(DAILY)
            work.cancelUniqueWork(NOW)
            return
        }
        schedule(context, ExistingPeriodicWorkPolicy.UPDATE)
        now(context)
    }

    private fun schedule(context: Context, kept: ExistingPeriodicWorkPolicy) {
        if (_count.value == 0) return
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY, kept, PeriodicWorkRequestBuilder<AutoSaveWorker>(24, TimeUnit.HOURS, 6, TimeUnit.HOURS).setConstraints(limits()).build(),
        )
    }

    fun now(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOW, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<AutoSaveWorker>().setConstraints(limits()).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES).build(),
        )
    }

    /** What to fetch and what to let go, given what is wanted now, what this put here before, and what is on the phone. */
    internal fun plan(wanted: List<String>, before: List<String>, saved: Set<String>): Pair<List<String>, List<String>> {
        val keep = wanted.toHashSet()
        return wanted.filter { it !in saved } to before.filter { it !in keep }
    }

    /** False when some of it is still to come. */
    suspend fun run(context: Context): Boolean {
        val songs = Smart.top(ListeningStats.heard(), _count.value).filter { it.localUri == null }
        if (songs.isEmpty()) return true
        val byId = songs.associateBy { it.videoId }
        val before = Downloads.collections.value[COLLECTION]?.videoIds.orEmpty()
        val (fetch, drop) = plan(songs.map { it.videoId }, before, Downloads.saved.value.keys)
        // Only what no other saved album or playlist holds. Read before the record is written over.
        val loose = Downloads.tracksOnlyIn(COLLECTION, Downloads.collections.value, Downloads.saved.value).toHashSet()
        drop.filter { it in loose }.forEach { Downloads.delete(context, it) }
        val title = context.getString(R.string.auto_save_title)
        // On its own list or it would be merged with the old one, and nothing would ever drop off.
        fun file(ids: Collection<String>) {
            Downloads.forgetCollection(COLLECTION)
            Downloads.rememberCollection(DownloadTarget(COLLECTION, title, "", songs.first().thumbnailUrl, playlist = true), songs.filter { it.videoId in ids })
        }
        val have = songs.mapTo(LinkedHashSet()) { it.videoId } - fetch.toSet()
        if (have.isNotEmpty()) file(have)
        val handled = Downloads.downloadNow(context, fetch.mapNotNull { byId[it] }, title)
        file(have + handled)
        return handled.containsAll(fetch)
    }
}

class AutoSaveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when {
        AutoSave.count.value == 0 -> Result.success()
        AutoSave.run(applicationContext) || runAttemptCount >= 3 -> Result.success()
        else -> Result.retry()
    }
}
