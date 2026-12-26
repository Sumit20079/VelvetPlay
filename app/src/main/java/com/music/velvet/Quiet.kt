package com.music.velvet

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.SystemClock
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.AudioRouting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Listening that leaves nothing behind: no history, no Replay, no part in what is suggested next. */
object Private {
    private const val KEY = "velvet_private"
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()

    fun open() { _on.value = AppSettings.note(KEY) == "yes" }
    fun set(on: Boolean) { _on.value = on; AppSettings.note(KEY, if (on) "yes" else null) }
}

/** Asks before anything comes out of the phone's own speaker. */
object SpeakerGuard {
    private const val KEY = "velvet_speaker_guard"
    /** Played out loud once, it goes on being allowed until the music has been off for this long. */
    private const val REST = 20 * 60_000L
    private const val PATIENCE = 10 * 60_000L

    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()
    private val _asking = MutableStateFlow(false)
    val asking: StateFlow<Boolean> = _asking.asStateFlow()
    private var loudUntil = 0L
    private var waitingUntil = 0L

    fun open() { _on.value = AppSettings.note(KEY) == "yes" }
    fun set(on: Boolean) { _on.value = on; AppSettings.note(KEY, if (on) "yes" else null) }

    /** Whether a play just asked for is to wait for an answer. */
    fun holds(context: Context): Boolean {
        if (!_on.value || SystemClock.elapsedRealtime() < loudUntil) return false
        val manager = context.getSystemService(AudioManager::class.java) ?: return false
        val active = AudioRouting.activeOf(manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS), AudioRouting.selectedId.value)
        if (active == null || AudioRouting.kindOf(active.type) != AudioRouting.Kind.PHONE) return false
        _asking.value = true
        // Pressed on a notification or a widget, with no page to ask on.
        if (!ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) Toast.makeText(context, R.string.guard_held, Toast.LENGTH_LONG).show()
        return true
    }

    fun outLoud(play: () -> Unit) { loudUntil = Long.MAX_VALUE; _asking.value = false; play() }
    fun waitForThem() { waitingUntil = SystemClock.elapsedRealtime() + PATIENCE; _asking.value = false }
    fun never() { _asking.value = false }

    /** Told as the music starts and stops. */
    fun sounding(playing: Boolean) {
        if (playing) _asking.value = false
        if (loudUntil != 0L) loudUntil = if (playing) Long.MAX_VALUE else SystemClock.elapsedRealtime() + REST
    }

    /** Something was connected to listen with. True if the music was waiting for it. */
    fun plugged(devices: Array<out AudioDeviceInfo>): Boolean {
        if (devices.none { it.isSink && AudioRouting.kindOf(it.type).let { kind -> kind != null && kind != AudioRouting.Kind.PHONE } }) return false
        loudUntil = 0L
        val waited = SystemClock.elapsedRealtime() < waitingUntil || _asking.value
        waitingUntil = 0L
        _asking.value = false
        return waited
    }
}
