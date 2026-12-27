package com.music.velvet

import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Home's own rows: half what the listener loves already, half what they haven't met. */
object HomeRows {
    private const val MOST = 15
    /** Fewer than this is no row. */
    private const val LEAST = 4

    /** Songs near one artist's: [because] is their name. */
    class Near(val because: String, val songs: List<Song>)

    /** What they already love, from [heard], or from their playlists while too little has been played here. [hour] is the clock's. */
    fun loved(heard: List<Heard>, saved: List<Song>, title: String, hour: Int, now: Long = System.currentTimeMillis()): List<HomeShelf> {
        val used = HashSet<String>()
        fun row(title: String, songs: List<Song>, more: String? = null): HomeShelf? {
            val fresh = songs.filter { Taste.welcomes(it) && Taste.songKey(it.title, it.artist) !in used }.take(MOST)
            if (fresh.size < LEAST) return null
            fresh.mapTo(used) { Taste.songKey(it.title, it.artist) }
            return HomeShelf(title, fresh.map(::card), moreBrowseId = more)
        }
        val top = Smart.top(heard, 40, now).ifEmpty { saved }
        val late = if (hour >= 22 || hour < 4) row(Smart.LATE.label, Smart.LATE.of(heard, now), Smart.LATE.id) else null
        val repeat = row(Smart.REPEAT.label, Smart.REPEAT.of(heard, now), Smart.REPEAT.id)
        // Before the row above it on the page, which would take every one of its songs.
        val forgotten = row(Smart.FORGOTTEN.label, Smart.FORGOTTEN.of(heard, now).shuffled(), Smart.FORGOTTEN.id)
        val love = row(title, if (top.size < LEAST) saved.shuffled() else top)
        return listOfNotNull(late, repeat, love, forgotten).take(3)
    }

    fun card(song: Song) = ShelfItem(song.title, song.artist, song.thumbnailUrl, song.videoId, null, song.isVideo)

    /**
     * New songs near two of the artists in [seeds], each with a song of theirs
     * to start from. Nothing in [known] is offered, whatever its upload.
     */
    suspend fun near(seeds: List<Pair<String, Song>>, known: List<Song>, radio: suspend (String) -> List<Song>?): List<Near> {
        val seen = known.mapTo(HashSet()) { Taste.songKey(it.title, it.artist) }
        val stations = coroutineScope { seeds.map { (name, song) -> async { name to radio(song.videoId).orEmpty() } }.awaitAll() }
        return stations.mapNotNull { (name, songs) ->
            val fresh = Taste.mix(songs.filter { !it.isVideo && !it.isPodcast }).filter { seen.add(Taste.songKey(it.title, it.artist)) }.take(MOST)
            Near(name, fresh).takeIf { fresh.size >= LEAST }
        }
    }

    /** [loved] and [fresh] by turns under what was played last, and nothing anywhere that is never wanted. */
    fun join(feed: List<HomeShelf>, loved: List<HomeShelf>, fresh: List<HomeShelf>, recents: String): List<HomeShelf> {
        val own = (0 until maxOf(loved.size, fresh.size)).flatMap { listOfNotNull(loved.getOrNull(it), fresh.getOrNull(it)) }
        val at = if (feed.firstOrNull()?.title == recents) 1 else 0
        return wanted(feed.take(at) + own + feed.drop(at))
    }

    fun wanted(shelves: List<HomeShelf>): List<HomeShelf> =
        shelves.map { shelf -> if (shelf.items.all(Taste::allows)) shelf else shelf.copy(items = shelf.items.filter(Taste::allows)) }.filter { it.items.isNotEmpty() }
}
