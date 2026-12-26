package com.music.velvet

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.textclassifier.TextClassifier
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import com.music.bitchord.R
import com.music.bitchord.data.Http
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.LinkRequest
import com.music.bitchord.playback.MusicLink
import com.music.velvet.ui.PasteCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.jsoup.Jsoup

/** Links to songs: one of our own that opens in anybody's app, and everybody else's opened here. */
object Links {
    /** A page of the app's own site. What the song is stands after the #, which a browser keeps to itself. */
    private const val PAGE = "https://sumit20079.github.io/VelvetPlay/song/"
    private const val ROUND = "https://sumit20079.github.io/VelvetPlay/round/"
    private const val LABEL = "Velvet Play song"

    fun to(song: Song, fromMs: Long?): String {
        fun String.safe() = Uri.encode(this)
        return "$PAGE#v=${song.videoId.safe()}&n=${song.title.safe()}&a=${song.artist.safe()}" + if (fromMs == null) "" else "&t=${fromMs / 1000}"
    }

    fun send(context: Context, song: Song, fromMs: Long?) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_words, song.title, song.artist, to(song, fromMs)))
        context.startActivity(Intent.createChooser(send, song.title))
    }

    /** Sends the ten songs of a round, and how many of them were known. */
    fun sendRound(context: Context, ids: List<String>, points: Int, name: String) {
        // Ids hold - and _ but never a dot. They stay as they are in a link.
        val url = "$ROUND#s=${ids.joinToString(".")}&p=$points&n=${Uri.encode(name)}"
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, context.getString(R.string.round_words, points, ids.size, url))
        context.startActivity(Intent.createChooser(send, null))
    }

    fun copy(context: Context, song: Song, fromMs: Long?) {
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(LABEL, to(song, fromMs)))
        // From Android 13 the phone says so itself.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
    }

    /** What a link out of [text] asks for, looked up on its own page if it is to a shop this app has no part in. */
    suspend fun read(text: String): LinkRequest? {
        val url = Regex("https?://[^\\s<>\"]+").find(text)?.value ?: return null
        val uri = Uri.parse(url)
        MusicLink.parse(uri)?.let { return it }
        val host = uri.host.orEmpty().removePrefix("www.")
        if (host != "open.spotify.com" && host != "spotify.link" && host != "music.apple.com") return null
        val head = withContext(Dispatchers.IO) {
            runCatching {
                // Asked as a preview would ask: a browser is only sent an empty page to fill in.
                Http.client.newCall(Request.Builder().url(url).header("User-Agent", "facebookexternalhit/1.1").build()).execute().use { Jsoup.parse(it.body?.string().orEmpty()) }
            }.getOrNull()
        } ?: return null
        val words = named(host, head.select("meta[property=og:title]").attr("content"), head.select("meta[property=og:description]").attr("content")) ?: return null
        return LinkRequest.Search(words, play = true)
    }

    /** The song's and the artist's name in what a shop says of its page. Null for a page that isn't a song's. */
    internal fun named(host: String, title: String, about: String): String? = when {
        title.isBlank() -> null
        // "Paper Boats by Arko Dutta on Apple Music"
        host == "music.apple.com" -> if (!about.trimStart().startsWith("Song")) null else title.substringBeforeLast(" on Apple").replace(" by ", " ").trim().ifBlank { null }
        // "Arko Dutta · Tides · Song · 2024"
        "Song" in about.split('·').map { it.trim() } -> "$title ${about.substringBefore('·').trim()}"
        else -> null
    }

    // ---- What was copied ----

    private const val SEEN = "velvet_pasted"

    /**
     * Whether the phone holds a link that hasn't been offered yet. From Android 12
     * this only asks the phone what kind of thing was copied. Reading it is left for
     * when they say yes, and the phone tells them when it happens.
     */
    internal suspend fun waiting(context: Context): Boolean {
        val board = context.getSystemService(ClipboardManager::class.java) ?: return false
        var about = board.primaryClipDescription ?: return false
        if (about.label == LABEL || about.timestamp.toString() == AppSettings.note(SEEN)) return false
        if (!about.hasMimeType("text/*")) return false
        if (Build.VERSION.SDK_INT < 31) return read(board)?.let { text -> SHOPS.any { it in text } } == true
        repeat(4) {
            if (about.classificationStatus == ClipDescription.CLASSIFICATION_COMPLETE) return about.getConfidenceScore(TextClassifier.TYPE_URL) > .5f
            delay(300)
            about = board.primaryClipDescription ?: return false
        }
        return false
    }

    internal fun offered(context: Context) {
        context.getSystemService(ClipboardManager::class.java)?.primaryClipDescription?.let { AppSettings.note(SEEN, it.timestamp.toString()) }
    }

    internal fun read(board: ClipboardManager): String? = runCatching { board.primaryClip?.getItemAt(0)?.text?.toString() }.getOrNull()

    private val SHOPS = listOf("youtube.com/", "youtu.be/", "open.spotify.com/", "spotify.link/", "music.apple.com/", "/VelvetPlay/song", "/VelvetPlay/round")
}

/** Offers to play what was copied, over the dock. */
@Composable
fun PasteHere(show: Boolean, addToQueue: (List<Song>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focused = LocalWindowInfo.current.isWindowFocused
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        delay(500)
        if (Links.waiting(context)) { Links.offered(context); open = true; delay(20_000); open = false }
    }
    fun take(what: suspend (LinkRequest) -> Boolean) {
        open = false
        scope.launch {
            val request = context.getSystemService(ClipboardManager::class.java)?.let(Links::read)?.let { Links.read(it) }
            if (request == null || !what(request)) Toast.makeText(context, R.string.link_unknown, Toast.LENGTH_LONG).show()
        }
    }
    PasteCard(
        open && show,
        onPlay = { take { MusicLink.ask(it); true } },
        onQueue = {
            take { request ->
                val songs = when (request) {
                    is LinkRequest.Track -> listOfNotNull(YtMusicRepository.trackLinks(request.videoId).getOrNull())
                    is LinkRequest.Page -> YtMusicRepository.browseSongs(request.browseId).getOrNull()?.songs.orEmpty()
                    is LinkRequest.Search -> listOfNotNull(YtMusicRepository.search(request.query, SearchFilter.SONGS).getOrNull()?.firstNotNullOfOrNull { (it as? SearchResult.Track)?.song })
                    else -> emptyList()
                }
                if (songs.isNotEmpty()) addToQueue(songs)
                songs.isNotEmpty()
            }
        },
        onNo = { open = false },
    )
}
