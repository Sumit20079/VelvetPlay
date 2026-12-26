package com.music.velvet

import com.music.bitchord.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Notices a song whose beginning is always jumped over, and offers to leave it
 * out. Nothing is ever skipped that wasn't agreed to.
 */
object Intros {
    /** So many plays in a row, all to about the same place. */
    private const val TIMES = 3
    private const val CLOSE = 7
    private const val MOST = 400

    @Serializable
    data class Kept(val tries: Map<String, List<Int>> = emptyMap(), val starts: Map<String, Int> = emptyMap(), val refused: Set<String> = emptySet())

    /** Asked about [id]: leave out its first [seconds]? */
    data class Offer(val id: String, val seconds: Int)

    private val json = Json { ignoreUnknownKeys = true }
    private var save: (String) -> Unit = {}
    private val _kept = MutableStateFlow(Kept())
    val kept: StateFlow<Kept> = _kept.asStateFlow()
    private val _offer = MutableStateFlow<Offer?>(null)
    val offer: StateFlow<Offer?> = _offer.asStateFlow()

    /** The song playing, and where it was jumped to near its start in this play of it. */
    private var playing: String? = null
    private var jump: Int? = null
    private var counted = false

    fun open(text: String?, save: (String) -> Unit) {
        this.save = save
        _kept.value = text?.let { runCatching { json.decodeFromString(Kept.serializer(), it) }.getOrNull() } ?: Kept()
    }

    private fun change(edit: (Kept) -> Kept) { _kept.value = edit(_kept.value); save(json.encodeToString(_kept.value)) }

    /** How far in [id] starts, in milliseconds. 0 for one that starts at its beginning. */
    fun startOf(id: String?): Long = (_kept.value.starts[id] ?: 0) * 1000L

    fun began(id: String?) {
        settled()
        playing = id; jump = null; counted = false
        if (_offer.value?.id != id) _offer.value = null
    }

    /** Somebody moved along in [id]. */
    fun jumped(id: String?, fromMs: Long, toMs: Long) {
        if (id == null || id != playing || counted || id in _kept.value.refused || id in _kept.value.starts) return
        val to = (toMs / 1000).toInt()
        // The first jump leaves from the beginning; any after it only put that one right.
        if (jump != null || fromMs < 15_000) jump = to.takeIf { it in 8..150 && (jump != null || toMs - fromMs >= 6_000) }
    }

    /** The jump has been left where it is for a while: it is what was meant. */
    fun settled() {
        val id = playing ?: return
        val to = jump ?: return
        jump = null; counted = true
        val tries = (_kept.value.tries[id].orEmpty() + to).takeLast(TIMES)
        val agreed = tries.size == TIMES && tries.max() - tries.min() <= CLOSE
        change { kept -> kept.copy(tries = (kept.tries - id + (id to tries)).entries.toList().takeLast(MOST).associate { it.key to it.value }) }
        if (agreed) _offer.value = Offer(id, tries.sorted()[TIMES / 2])
    }

    fun accept(offer: Offer) { change { it.copy(tries = it.tries - offer.id, starts = it.starts + (offer.id to offer.seconds)) }; _offer.value = null }
    fun refuse(offer: Offer) { change { it.copy(tries = it.tries - offer.id, refused = it.refused + offer.id) }; _offer.value = null }
    /** Plays [song] from its beginning again. */
    fun forget(song: Song) = change { it.copy(starts = it.starts - song.videoId) }
}
