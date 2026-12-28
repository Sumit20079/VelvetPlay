package com.music.velvet

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.bitchord.data.Http
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.listentogether.JamInviteLink
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.QueueCoordinator
import com.music.bitchord.playback.QueueCoordinator.asQueueEntry
import com.music.bitchord.playback.toMediaItem
import com.music.bitchord.playback.toSong
import com.music.bitchord.widget.MediaWidgetSnapshot
import com.music.velvet.ui.ConnectorPage
import com.music.velvet.ui.Reach
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Lets the listener's assistant play music here. The server only passes notes
 * between the two (see backend/connector.go): this phone holds a socket open to
 * it, and what is asked down it is done by [Asked].
 *
 * The phone makes its own key. The link is made of a hash of it, so handing the
 * link over lets somebody ask, and never lets them pass for this phone.
 */
object Connector {
    // Not in the app's settings, which a backup carries: on a second phone the two would push each other off.
    private const val PREFS = "velvet_connector"
    private const val KEY = "key"
    private const val ON = "on"
    /** How long it is still reached after the app is left with nothing playing. */
    private const val LINGER_MS = 10 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()
    private val _reach = MutableStateFlow(Reach.OFF)
    val reach: StateFlow<Reach> = _reach.asStateFlow()
    private val key = MutableStateFlow("")
    private val awake = MutableStateFlow(false)

    private val http by lazy { Http.transportClient.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(45, TimeUnit.SECONDS).build() }

    fun open(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        key.value = prefs.getString(KEY, null).orEmpty()
        _on.value = prefs.getBoolean(ON, false) && key.value.isNotEmpty()
        scope.launch {
            combine(_on, key, awake) { on, key, awake -> key.takeIf { on && awake } }.distinctUntilChanged().collectLatest { key ->
                if (key == null) _reach.value = Reach.OFF else hold(app, key)
            }
        }
        // Only while it is on: looks now and then whether the app is still in use.
        scope.launch {
            _on.collectLatest { on ->
                var used = 0L
                while (on) {
                    val now = System.currentTimeMillis()
                    val here = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    if (here || MediaWidgetSnapshot.load(app).isPlaying) used = now
                    awake.value = now - used < LINGER_MS
                    // At once when the app is opened or left, and now and then for music that was stopped.
                    withTimeoutOrNull(30_000) { ProcessLifecycleOwner.get().lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) != here } }
                }
            }
        }
    }

    fun turn(context: Context, on: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (on && key.value.isEmpty()) key.value = newKey()
        prefs.edit { putBoolean(ON, on); putString(KEY, key.value) }
        _on.value = on
    }

    /** The old link leads nowhere from here on. */
    fun renew(context: Context) {
        key.value = newKey()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, key.value) }
    }

    fun link(): String = linkOf(key.value)

    internal fun linkOf(key: String) = "${JamInviteLink.ORIGIN}/c/${addressOf(key)}/mcp"

    /** The same sum as addressOf in backend/connector.go. */
    internal fun addressOf(key: String): String =
        MessageDigest.getInstance("SHA-256").digest("velvetplay connector $key".toByteArray()).take(16).hex()

    private fun newKey() = ByteArray(32).also(SecureRandom()::nextBytes).asList().hex()
    private fun List<Byte>.hex() = joinToString("") { "%02x".format(it) }

    /** Keeps the socket up for as long as it is wanted, further apart each time it fails. */
    private suspend fun hold(context: Context, key: String) {
        var wait = 2_000L
        while (true) {
            _reach.value = Reach.CONNECTING
            val began = System.currentTimeMillis()
            socket(context, key)
            _reach.value = Reach.CONNECTING
            if (System.currentTimeMillis() - began > 60_000) wait = 2_000L
            // Spread out, or every phone the server lost at once would be back at once.
            delay(wait / 2 + Random.nextLong(wait))
            wait = (wait * 2).coerceAtMost(60_000L)
        }
    }

    private suspend fun socket(context: Context, key: String) = coroutineScope {
        val over = CompletableDeferred<Unit>()
        val request = Request.Builder().url(JamInviteLink.ORIGIN.replaceFirst("http", "ws") + "/ws/phone").header("Authorization", "Bearer $key").build()
        val held = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { _reach.value = Reach.READY }
            override fun onMessage(webSocket: WebSocket, text: String) { launch { answer(context, text)?.let(webSocket::send) } }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); over.complete(Unit) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { over.complete(Unit) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { over.complete(Unit) }
        })
        try { over.await() } finally { held.cancel() }
    }

    private suspend fun answer(context: Context, text: String): String? {
        val question = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val id = question["id"]?.jsonPrimitive?.longOrNull ?: return null
        val (field, said) = try {
            "text" to Asked.answer(context, question["tool"]?.jsonPrimitive?.contentOrNull.orEmpty(), question["args"] as? JsonObject ?: JsonObject(emptyMap()))
        } catch (stopped: CancellationException) {
            throw stopped
        } catch (refused: Refused) {
            "error" to refused.message.orEmpty()
        } catch (_: Exception) {
            "error" to "That didn't work on the phone. Its internet may be down."
        }
        return buildJsonObject { put("id", id); put(field, said) }.toString()
    }
}

/** Something asked for that can't be done, in words for the one who asked. */
internal class Refused(message: String) : Exception(message)

/** Does what is asked through [Connector]. The tools are described to the assistant in backend/connector.go. */
internal object Asked {
    private const val MOST_SONGS = 200
    private const val MOST_LISTED = 60
    private val SONG_ID = Regex("[A-Za-z0-9_-]{11}")

    /** Songs it has been told of, so that they come back whole by their ids. */
    private val told = object : LinkedHashMap<String, Song>(64, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Song>) = size > 1_000
    }

    suspend fun answer(context: Context, tool: String, args: JsonObject): String = when (tool) {
        "search" -> search(args.words("query"), args["kind"]?.jsonPrimitive?.contentOrNull ?: "songs", args["limit"]?.jsonPrimitive?.intOrNull ?: 8)
        "songs_in" -> listed(within(args.words("id")) ?: throw Refused("Nothing on the phone or on YouTube Music has that id. Search again for a fresh one."))
        "library" -> library(args.words("what"))
        "now_playing" -> player(context) { now(it) }
        "play" -> play(context, args.ids(), args["shuffle"]?.jsonPrimitive?.booleanOrNull == true)
        "add_to_queue" -> queue(context, args.ids(), args["next"]?.jsonPrimitive?.booleanOrNull == true)
        "control" -> control(context, args.words("action"))
        "make_playlist" -> {
            val name = args.words("name").take(100)
            // Files on the phone are kept in lists of their own, which hold on to where they are.
            val (files, online) = songs(args.ids()).distinctBy { it.videoId }.partition { it.localUri != null }
            if (online.isEmpty()) OfflinePlaylists.create(name, files) else LocalPlaylistStore.savePlaylist(name, online)
            val left = if (online.isEmpty() || files.isEmpty()) "" else " ${files.size} left out: files on the phone and songs from YouTube Music can't share a playlist."
            "Made the playlist \"$name\" with ${online.ifEmpty { files }.size} songs. It's in the app's Library.$left"
        }
        else -> throw Refused("This version of Velvet Play can't do that. An update may.")
    }

    internal fun JsonObject.words(name: String): String =
        this[name]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: throw Refused("\"$name\" is missing.")

    internal fun JsonObject.ids(): List<String> =
        (this["ids"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }?.take(100)?.takeIf { it.isNotEmpty() } ?: throw Refused("\"ids\" is missing.")

    private suspend fun search(words: String, kind: String, limit: Int): String {
        val filter = when (kind) {
            "songs" -> SearchFilter.SONGS
            "videos" -> SearchFilter.VIDEOS
            "albums" -> SearchFilter.ALBUMS
            "artists" -> SearchFilter.ARTISTS
            "playlists" -> SearchFilter.PLAYLISTS
            else -> throw Refused("\"kind\" can be songs, videos, albums, artists or playlists.")
        }
        val found = YtMusicRepository.search(words.take(200), filter).getOrThrow().take(limit.coerceIn(1, 20))
        if (found.isEmpty()) return "Nothing was found for that."
        return buildJsonArray {
            found.forEach { one ->
                when (one) {
                    is SearchResult.Track -> add(tell(one.song))
                    is SearchResult.TopTrack -> add(tell(one.song))
                    is SearchResult.Browse -> add(buildJsonObject { put("id", one.item.browseId); put("name", one.item.title); put("about", one.item.subtitle) })
                }
            }
        }.toString()
    }

    private suspend fun library(what: String): String = when (what) {
        "playlists" -> buildJsonArray {
            Smart.entries.forEach { add(buildJsonObject { put("id", it.id); put("name", it.label); put("about", it.detail) }) }
            LocalPlaylistStore.playlists.value.forEach { add(buildJsonObject { put("id", it.browseId); put("name", it.title); put("songs", it.songs.size) }) }
            OfflinePlaylists.playlists.value.filter { it.songs.isNotEmpty() }.forEach { add(buildJsonObject { put("id", it.browseId); put("name", it.title); put("songs", it.songs.size) }) }
            // Signed out there are none, and out of reach the phone's own are still worth telling.
            withTimeoutOrNull(12_000) { YtMusicRepository.libraryPlaylists().getOrNull() }.orEmpty().forEach { item -> item.browseId?.let { add(buildJsonObject { put("id", it); put("name", item.title); put("about", item.subtitle) }) } }
        }.toString()
        "liked" -> listed(YtMusicRepository.browseSongs(YtMusicRepository.LIKED_MUSIC).getOrElse { throw Refused("Liked songs come from their YouTube Music account, and the app isn't signed in or couldn't reach it.") }.songs)
        "most_played" -> listed(Smart.top(ListeningStats.heard(), 40))
        "recent" -> listed(ListeningStats.heard().sortedByDescending { it.last }.take(40).map { it.song })
        else -> throw Refused("\"what\" can be playlists, liked, most_played or recent.")
    }

    /** The songs of whatever has this id, or null if it is no list of songs. */
    private suspend fun within(id: String): List<Song>? {
        Smart.ofId(id)?.let { return it.of(ListeningStats.heard()) }
        LocalPlaylistStore.getPlaylist(id)?.let { return it.songs }
        OfflinePlaylists.get(id)?.let { return it.songs }
        if (looksLikeSong(id)) return null
        val got = if (id.startsWith("UC") || id.startsWith("MPLA")) YtMusicRepository.artistPage(id).map { it.songs } else YtMusicRepository.browseSongs(id).map { it.songs }
        return got.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    internal fun looksLikeSong(id: String) = SONG_ID.matches(id)

    /** Whole songs for [ids], in order. A list's id stands for all that is in it. */
    private suspend fun songs(ids: List<String>): List<Song> {
        val found = coroutineScope {
            ids.map { id ->
                async {
                    synchronized(told) { told[id] }?.let { return@async listOf(it) }
                    // Told of before the app was last closed: asked for again.
                    if (looksLikeSong(id)) YtMusicRepository.trackLinks(id).getOrNull()?.let(::listOf) else within(id)
                }
            }.awaitAll()
        }
        val songs = found.filterNotNull().flatten().take(MOST_SONGS)
        if (songs.isEmpty()) throw Refused("None of those ids can be played. Search again for fresh ones.")
        return songs
    }

    private suspend fun play(context: Context, ids: List<String>, shuffle: Boolean): String {
        alone()
        val songs = songs(ids).let { if (shuffle) it.shuffled() else it }
        return player(context) { player ->
            player.setMediaItems(songs.map { it.copy(playbackSource = null, playbackSourceType = PlaybackSourceType.QUEUE).toMediaItem() }, 0, 0L)
            player.prepare()
            player.play()
            // Held until the service can hold itself up. See WidgetTaps.
            delay(1_800)
            "Playing ${name(songs.first())}" + if (songs.size > 1) ", with ${songs.size - 1} more after it." else ". More like it will follow."
        }
    }

    private suspend fun queue(context: Context, ids: List<String>, next: Boolean): String {
        alone()
        val songs = songs(ids)
        return player(context) { player ->
            if (player.mediaItemCount == 0) throw Refused("Nothing is on, so there's no queue to add to. Use play instead.")
            val line = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).toSong() }
            val at = QueueCoordinator.findUserQueueInsertionIndex(line, player.currentMediaItemIndex, next)
            player.addMediaItems(at, songs.map { it.asQueueEntry(QueueTier.USER_QUEUE).toMediaItem() })
            "Added ${if (songs.size == 1) name(songs.first()) else "${songs.size} songs"} ${if (next) "to play next" else "to the queue"}."
        }
    }

    private suspend fun control(context: Context, action: String): String {
        alone()
        return player(context) { player ->
            if (player.mediaItemCount == 0) throw Refused("Nothing is on. Use play to start something.")
            when (action) {
                "pause" -> player.pause()
                "resume" -> { if (player.playbackState == Player.STATE_IDLE) player.prepare(); player.play(); delay(1_200) }
                "next" -> if (player.hasNextMediaItem()) player.seekToNextMediaItem() else throw Refused("This is the last song in the queue.")
                "previous" -> player.seekToPreviousMediaItem()
                else -> throw Refused("\"action\" can be pause, resume, next or previous.")
            }
            delay(400)
            now(player)
        }
    }

    /** What is played in a party is the party's, and not for an assistant to change under everyone. */
    private fun alone() {
        if (ListenTogether.state.value.inParty) throw Refused("The phone is in a Listen Together party, where everyone shares what plays. The person has to leave it first, or change the music in the app.")
    }

    private fun now(player: Player): String {
        val song = player.currentMediaItem?.toSong() ?: return "Nothing is on."
        return buildJsonObject {
            put("song", tell(song))
            put("state", if (player.isPlaying) "playing" else if (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING) "loading" else "paused")
            put("at_seconds", player.currentPosition / 1_000)
            if (player.duration > 0) put("of_seconds", player.duration / 1_000)
            put("up_next", buildJsonArray { ((player.currentMediaItemIndex + 1) until player.mediaItemCount).take(10).forEach { add(tell(player.getMediaItemAt(it).toSong())) } })
        }.toString()
    }

    private suspend fun <T> player(context: Context, act: suspend (MediaController) -> T): T = withContext(Dispatchers.Main) {
        // Bound, not started: see WidgetTaps.
        val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java))).buildAsync()
        try { act(withTimeoutOrNull(12_000) { future.await() } ?: throw Refused("The player on the phone didn't open. Ask the person to open Velvet Play.")) } finally { MediaController.releaseFuture(future) }
    }

    private fun listed(songs: List<Song>): String =
        if (songs.isEmpty()) "There's nothing in it yet." else buildJsonArray { songs.take(MOST_LISTED).forEach { add(tell(it)) } }.toString()

    private fun tell(song: Song): JsonObject {
        if (song.videoId.isNotEmpty()) synchronized(told) { told[song.videoId] = song }
        return buildJsonObject {
            put("id", song.videoId)
            put("title", song.title)
            put("artist", song.artist)
            song.albumName?.let { put("album", it) }
            song.durationText?.let { put("length", it) }
        }
    }

    private fun name(song: Song) = if (song.artist.isBlank()) "\"${song.title}\"" else "\"${song.title}\" by ${song.artist}"
}

@Composable
internal fun ConnectorHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val on by Connector.on.collectAsStateWithLifecycle()
    val reach by Connector.reach.collectAsStateWithLifecycle()
    ConnectorPage(on, reach, contentPadding, { Connector.turn(context, it) }, onCopy = {
        val clip = ClipData.newPlainText("Velvet Play", Connector.link())
        // Whoever has it can use it, so the phone is asked not to show it as it is copied.
        if (Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
    }, onNew = { Connector.renew(context) })
}
