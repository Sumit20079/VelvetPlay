package com.music.velvet.widgets

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.bitchord.R
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.toMediaItem
import com.music.velvet.Focus
import com.music.velvet.Moments
import com.music.velvet.Smart
import com.music.velvet.Taste
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Plays what a widget was pressed for, with the app still shut. */
class WidgetTaps : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val what = intent.action ?: return
        val which = intent.data?.pathSegments.orEmpty()
        val pending = goAsync()
        Widgets.scope.launch {
            try {
                // A broadcast has ten seconds. Finding the songs is given most of them.
                val (songs, at, from) = withTimeoutOrNull(6_500) { find(app, what, which) } ?: Triple(emptyList(), 0, "")
                if (songs.isEmpty()) withContext(Dispatchers.Main) { Toast.makeText(app, R.string.widget_found_nothing, Toast.LENGTH_SHORT).show() } else play(app, songs, at, from)
            } finally { runCatching { pending.finish() } }
        }
    }

    /** The songs, which of them to begin with, and what they are out of. */
    private suspend fun find(context: Context, what: String, which: List<String>): Triple<List<Song>, Int, String> = when (what) {
        SHELF -> Shelves.of(context, which.first().toInt()).let { Triple(it.songs, which.last().toInt().coerceIn(0, (it.songs.size - 1).coerceAtLeast(0)), it.title) }
        TODAY -> Triple(listOfNotNull(SongOfTheDay.get(context)), 0, context.getString(R.string.widget_today_label))
        MOMENT -> Triple(Moments.all.value.filter { it.time.toString() == which.firstOrNull() }.map { it.song() }, 0, context.getString(R.string.moments_place))
        LOVED -> {
            val heard = ListeningStats.heard()
            val loved = Smart.top(heard, 60).shuffled()
            Triple(loved.ifEmpty { search("top hits") }, 0, context.getString(R.string.widget_loved))
        }
        NIGHT -> {
            // Too few of their own to last an evening: some by others after them.
            val own = Smart.LATE.of(ListeningStats.heard()).shuffled()
            Triple(if (own.size >= 12) own else own + Taste.arrange(search("late night chill")).filter { song -> own.none { it.videoId == song.videoId } }, 0, context.getString(R.string.widget_night))
        }
        FOCUS -> {
            val songs = Taste.arrange(search("lofi instrumental focus study").shuffled())
            withContext(Dispatchers.Main) { Focus.start(context, 25) }
            Triple(songs, 0, context.getString(R.string.focus_channel))
        }
        else -> Triple(emptyList(), 0, "")
    }

    private suspend fun search(words: String) = YtMusicRepository.search(words, SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }

    private suspend fun play(context: Context, songs: List<Song>, at: Int, from: String) = withContext(Dispatchers.Main) {
        // Bound, not started: a service can't be started from the background, but one can always be bound. See MediaWidgetActions.
        val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
        try {
            withTimeoutOrNull(3_000) { future.await() }?.apply {
                setMediaItems(songs.map { it.copy(playbackSource = from, playbackSourceType = PlaybackSourceType.QUEUE).toMediaItem() }, at, 0L)
                prepare()
                play()
                // Held until the service can hold itself up.
                delay(1_800)
            }
        } finally { MediaController.releaseFuture(future) }
    }

    companion object {
        internal const val SHELF = "velvet.widget.SHELF"
        internal const val PICK = "velvet.widget.PICK"
        internal const val TODAY = "velvet.widget.TODAY"
        internal const val MOMENT = "velvet.widget.MOMENT"
        internal const val LOVED = "velvet.widget.LOVED"
        internal const val NIGHT = "velvet.widget.NIGHT"
        internal const val FOCUS = "velvet.widget.FOCUS"

        internal fun to(context: Context, tap: Tap.Do): PendingIntent {
            // Two intents are the same one unless something other than their extras differs.
            val which = Uri.parse("velvet://tap/${tap.which}")
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return if (tap.what == PICK) PendingIntent.getActivity(context, 0, ShelfPicker.intent(context, tap.which.toInt()).setData(which), flags)
            else PendingIntent.getBroadcast(context, 0, Intent(context, WidgetTaps::class.java).setAction(tap.what).setData(which), flags)
        }
    }
}
