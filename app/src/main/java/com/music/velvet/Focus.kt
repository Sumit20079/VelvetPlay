package com.music.velvet

import com.music.velvet.widgets.Widgets
import com.music.velvet.widgets.News
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.SleepTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Music for a set time. The sleep timer does the stopping, fading out as it
 * goes; this counts the minutes and says so when they are up.
 */
object Focus {
    private const val DONE = "velvet_focus_done"
    private const val CHANNEL = "focus"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watch: Job? = null

    /** When it ends, on [SystemClock.elapsedRealtime]'s clock. Null while nothing is running. */
    private val _end = MutableStateFlow<Long?>(null)
    val end: StateFlow<Long?> = _end.asStateFlow()
    /** How long the running one was set for. */
    var minutes = 25
        private set

    fun start(context: Context, minutes: Int) {
        val app = context.applicationContext
        SleepTimer.start(minutes)
        val end = SleepTimer.deadline.value ?: return
        this.minutes = minutes
        _end.value = end
        var drawn = SystemClock.elapsedRealtime()
        watch?.cancel()
        watch = scope.launch {
            while (SystemClock.elapsedRealtime() < end) {
                delay(minOf(1_000L, (end - SystemClock.elapsedRealtime()).coerceAtLeast(1L)))
                // The sleep timer was called off or set to something else from the player's menu.
                val now = SleepTimer.deadline.value
                if (SystemClock.elapsedRealtime() - drawn >= 60_000) { drawn = SystemClock.elapsedRealtime(); Widgets.refresh(app, News.FOCUS) }
                if (now != end && SystemClock.elapsedRealtime() < end - 1_500) { _end.value = null; return@launch }
            }
            _end.value = null
            add(minutes)
            tell(app, minutes)
        }
    }

    fun stop() {
        watch?.cancel()
        if (SleepTimer.deadline.value == _end.value) SleepTimer.cancel()
        _end.value = null
    }

    /** Minutes finished today. */
    fun today(): Int = AppSettings.note(DONE)?.split(' ')?.takeIf { it.size == 2 && it[0] == LocalDate.now().toString() }?.get(1)?.toIntOrNull() ?: 0

    private fun add(minutes: Int) = AppSettings.note(DONE, "${LocalDate.now()} ${today() + minutes}")

    private fun tell(context: Context, minutes: Int) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.focus_channel), NotificationManager.IMPORTANCE_HIGH))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        runCatching {
            manager.notify(
                CHANNEL.hashCode(),
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification_logo).setContentTitle(context.getString(R.string.focus_over))
                    .setContentText(context.getString(R.string.focus_over_detail, minutes)).setContentIntent(open).setAutoCancel(true).build(),
            )
        }
    }
}
