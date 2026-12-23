package com.music.velvet

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.pow

/** Slowed, sped up, in a bigger room: what is done to a song on its way out. For the song playing, or for all of them. */
object Sound {
    /** [pitch] is in semitones, and [room] how much of the echo is let in, from 0 to 1. */
    data class How(val speed: Float = 1f, val pitch: Float = 0f, val room: Float = 0f) {
        val plain get() = speed == 1f && pitch == 0f && room == 0f

        /** The pitch as a player takes it. When it is what the speed alone would make it, exactly that: the song is then only turned slower, not taken apart. */
        val factor: Float get() = 2f.pow(pitch / 12f).let { if (abs(it - speed) < .013f) speed else it }
    }

    enum class Preset(val how: How) {
        PLAIN(How()), SLOWED(How(.87f, -2.5f)), SLOWED_ROOM(How(.87f, -2.5f, .4f)), FAST(How(1.2f, 3f))
    }

    val SPEEDS = .5f..1.5f
    val PITCHES = -6f..6f

    private var save: (String?) -> Unit = {}
    private val _how = MutableStateFlow(How())
    val how: StateFlow<How> = _how.asStateFlow()
    private val _always = MutableStateFlow(false)
    /** Whether it is left on for every song. */
    val always: StateFlow<Boolean> = _always.asStateFlow()
    private var song: String? = null

    fun open(text: String?, save: (String?) -> Unit) {
        this.save = save
        val kept = text?.split(";")?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 3 }
        _always.value = kept != null
        _how.value = if (kept == null) How() else How(kept[0].coerceIn(SPEEDS), kept[1].coerceIn(PITCHES), kept[2].coerceIn(0f, 1f))
    }

    fun set(how: How) { _how.value = how; store() }
    fun always(on: Boolean) { _always.value = on; store() }
    private fun store() = save(_how.value.let { if (_always.value) "${it.speed};${it.pitch};${it.room}" else null })

    /** Whether what plays now is changed and what comes next must not be. */
    val onlyThis: Boolean get() = !_always.value && !_how.value.plain

    /** [id] has begun to play. */
    fun begins(id: String?) {
        if (id != null && id != song && onlyThis) _how.value = How()
        song = id ?: song
    }
}
