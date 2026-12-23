package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** A few words kept with a song while it played, for when it plays again. [time] is when, and what it is known by. */
@Serializable
data class Moment(val time: Long, val text: String, val id: String, val title: String, val artist: String, val art: String? = null) {
    fun song() = Song(id, title, artist, art, null)
}

/** The notes the listener has left with their songs. They stay on this phone. */
object Moments {
    const val LONGEST = 160
    /** Until then it is still the same evening, and the note would only be handed straight back. */
    private const val REST = 30 * 60_000L

    private val json = Json { ignoreUnknownKeys = true }
    private var save: (String) -> Unit = {}
    private val _all = MutableStateFlow<List<Moment>>(emptyList())
    /** Newest first. */
    val all: StateFlow<List<Moment>> = _all.asStateFlow()

    fun open(text: String?, save: (String) -> Unit) {
        this.save = save
        _all.value = text?.let { runCatching { json.decodeFromString(ListSerializer(Moment.serializer()), it) }.getOrNull() }.orEmpty()
    }

    private fun set(all: List<Moment>) { _all.value = all; save(json.encodeToString(ListSerializer(Moment.serializer()), all)) }

    fun keep(song: Song, text: String, now: Long = System.currentTimeMillis()) {
        val words = text.trim().take(LONGEST)
        if (words.isNotEmpty()) set(listOf(Moment(now, words, song.videoId, song.title, song.artist, song.thumbnailUrl)) + _all.value)
    }

    fun forget(moment: Moment) = set(_all.value - moment)

    /** The note to bring back now that [song] plays again: another upload of a song is still that song. With several, a different one from day to day. */
    fun due(song: Song, now: Long = System.currentTimeMillis()): Moment? {
        val key = Taste.songKey(song.title, song.artist)
        val left = _all.value.filter { (it.id == song.videoId || Taste.songKey(it.title, it.artist) == key) && now - it.time > REST }
        return if (left.isEmpty()) null else left[((now / 86_400_000L) % left.size).toInt()]
    }
}
