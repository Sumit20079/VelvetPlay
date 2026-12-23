package com.music.velvet

import com.music.bitchord.data.model.KeyedMix
import com.music.velvet.ui.Radio
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import com.music.velvet.ui.SettingRow
import com.music.velvet.ui.SettingBlock
import com.music.velvet.ui.PageName
import com.music.velvet.ui.TidyPage
import com.music.velvet.ui.AutoSavePage
import com.music.velvet.ui.Cutting
import com.music.velvet.ui.RingtonePage
import com.music.velvet.ui.FocusPage
import com.music.velvet.ui.Hearing
import com.music.velvet.ui.HearPage
import com.music.velvet.ui.Guess
import com.music.velvet.ui.MatchPage
import com.music.velvet.ui.QuickStart
import com.music.velvet.ui.TastePage
import com.music.velvet.ui.StylePage
import com.music.velvet.ui.Words
import com.music.velvet.ui.Look
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import com.music.bitchord.ui.components.SongRow
import com.music.velvet.ui.MenuGap
import com.music.velvet.ui.MenuRow
import com.music.velvet.ui.MenuBlock
import com.music.velvet.ui.MenuBlocks
import com.music.velvet.ui.MenuHeading
import com.music.velvet.ui.MenuDrawer
import com.music.velvet.ui.Story
import com.music.velvet.ui.PageShelf
import com.music.velvet.ui.TopSongs
import com.music.velvet.ui.Spotlight
import com.music.velvet.ui.ToggleBlock
import com.music.velvet.ui.PlayBlocks
import com.music.velvet.ui.PageTop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.HomeChip
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.UiState
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.AppUi
import com.music.bitchord.ui.AppUiHost
import com.music.bitchord.ui.screens.LibraryLink
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.ui.player.PlayerHost
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.velvet.ui.Dock
import com.music.velvet.ui.DockTab
import com.music.velvet.ui.Home
import com.music.velvet.ui.Library
import com.music.velvet.ui.LocalTint
import com.music.velvet.ui.Pane
import com.music.velvet.ui.Player
import com.music.velvet.ui.SearchHeading
import com.music.velvet.ui.face
import com.music.velvet.ui.browse
import com.music.velvet.ui.Choices
import com.music.velvet.ui.colorScheme
import com.music.velvet.ui.rememberTint
import com.music.velvet.ui.velvetPage
import com.music.velvet.ui.velvetType
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import javax.swing.SwingUtilities
import kotlin.test.Test

/**
 * Draws the app's own screens to PNGs, to be looked at without a phone. Only
 * when asked, with -Dshots=<folder>: elsewhere there may be nothing to draw with.
 */
class ShotTest {
    private val out = System.getProperty("shots")

    @Test fun playerCover() = shot("player") { PlayerShot(Pane.COVER) }
    @Test fun playerBengali() = shot("player-bn", frames = 30) { PlayerShot(Pane.COVER, 1) }
    @Test fun playerMono() = shot("player-mono", frames = 30) { PlayerShot(Pane.COVER, 6) }
    @Test fun playerLyrics() = shot("player-lyrics") { PlayerShot(Pane.LYRICS) }
    @Test fun playerQueue() = shot("player-queue") { PlayerShot(Pane.QUEUE) }

    @Test fun looks() = Look.entries.forEach { look -> shot("look-${look.name.lowercase()}", frames = 30) { PlayerShot(null, look.ordinal % 5, look) } }
    @Test fun looksOpen() = listOf(Look.VINYL, Look.MINIMAL, Look.QUIET, Look.PRINT).forEach { look -> shot("open-${look.name.lowercase()}", frames = 30) { PlayerShot(Pane.QUEUE, 2, look) } }
    @Test fun looksSideways() = listOf(Look.VELVET, Look.VINYL, Look.CASSETTE, Look.LYRICS).forEach { look ->
        shot("wide-${look.name.lowercase()}", w = 915, h = 412, frames = 30) { PlayerShot(null, 1, look, wide = true) }
    }

    // The layouts the upright player hands over to: they share its type and colours, not its code.
    @Test fun videoUpright() = shot("video") { OldPlayerShot(SONGS[4].copy(isVideo = true), 412, 915) }
    @Test fun sideways() = shot("sideways", w = 915, h = 412) { OldPlayerShot(SONGS[0], 915, 412) }
    @Test fun videoSideways() = shot("video-sideways", w = 915, h = 412) { OldPlayerShot(SONGS[4].copy(isVideo = true), 915, 412) }

    @Test fun home() = shot("home") { HomeShot() }
    @Test fun homeLong() = shot("home-long", h = 2300) { HomeShot() }

    @Test fun album() = shot("album") { PageShot(artist = false) }
    @Test fun artist() = shot("artist", h = 1700) { PageShot(artist = true) }
    @Test fun menu() = shot("menu") { MenuShot() }

    @Test fun style() = shot("style", h = 1830) { Themed(SONGS[1]) { Box(Modifier.fillMaxSize().velvetPage()) { StylePage(SONGS[1], PaddingValues(top = 80.dp), true, {}, false, {}) } } }
    @Test fun taste() = shot("taste", h = 1830) {
        Themed(SONGS[4]) {
            Taste.open(null) {}
            Taste.vote(Taste.Artist("Riverline"), Taste.MORE); Taste.vote(Tongue.ENGLISH, Taste.LESS); Taste.neverAgain(SONGS[6])
            Box(Modifier.fillMaxSize().velvetPage()) {
                TastePage(
                    Guess(
                        SONGS.distinctBy { it.artist }.mapIndexed { i, it -> Taste.Artist(it.artist, art = it.thumbnailUrl) to 1f / (1 + i * .5f) },
                        listOf(Tongue.BENGALI to 1f, Tongue.HINDI to .7f, Tongue.ENGLISH to .3f), listOf(Mood.CALM to 1f, Mood.LOVE to .5f),
                    ), PaddingValues(top = 80.dp), {}, {},
                )
            }
        }
    }
    @Test fun start() = shot("start") { Themed(SONGS[3]) { QuickStart({ emptyList() }) { _, _ -> } } }
    @Test fun match() = shot("match", h = 1200) {
        Themed(SONGS[7]) { Box(Modifier.fillMaxSize().velvetPage()) { MatchPage(TasteCode("Sumit", listOf("Riverline", "Mitali Sen"), listOf("Tin Roof" to "Riverline"), listOf(Tongue.BENGALI)), PaddingValues(top = 80.dp)) {} } }
    }

    private fun page(name: String, song: Int, h: Int = 915, content: @Composable (PaddingValues) -> Unit) =
        shot(name, h = h, frames = 30) { Themed(SONGS[song]) { Box(Modifier.fillMaxSize().velvetPage()) { content(PaddingValues(top = 80.dp, bottom = 20.dp)) } } }
    @Test fun hear() { page("hear", 2) { HearPage(Hearing.Listening, it, {}, {}) {} }; page("hear-found", 4) { HearPage(Hearing.Found(SONGS[4].title, SONGS[4].artist, SONGS[4].thumbnailUrl), it, {}, {}) {} } }
    @Test fun focus() { page("focus", 3) { FocusPage(45, {}, false, {}, null, 50, it, {}, {}) }; page("focus-on", 5) { FocusPage(45, {}, false, {}, 1_694_000, 50, it, {}, {}) } }
    @Test fun ringtone() = page("ringtone", 7) { RingtonePage(SONGS[7], 222_000, 62_000, {}, 30, {}, Cutting.READY, false, it, {}, {}) }
    @Test fun autoSave() = page("autosave", 0) { AutoSavePage(50, {}, false, {}, 38, it) {} }

    @Test fun tidy() {
        page("tidy", 6) { TidyPage("Gym, sort of", Untidy(listOf(SONGS[0], SONGS[2].copy(title = "Tide Tables (Lyrics)")), listOf(SONGS[5])), false, it) {} }
        page("tidy-fine", 1) { TidyPage("Late bus", Untidy(emptyList(), emptyList()), false, it) {} }
    }
    @Test fun settings() = page("settings", 0, 1500) { pad ->
        Column(Modifier.padding(pad)) {
            PageName("Settings")
            SettingBlock { SettingRow("Account & integrations", Icons.Rounded.Search, "sumit@example.com") {}; SettingRow("Style", Icons.Rounded.Favorite, "Letters, colours, player, app icon") {}; SettingRow("Your taste", Icons.Rounded.Favorite, "What you get more of, less of, and never again") {} }
            SettingBlock("Sound") { SettingRow("On Wi-Fi", Icons.Rounded.Search, value = "High", badge = "In use") {}; SettingRow("On mobile data", Icons.Rounded.Search, value = "Normal") {}; SettingRow("Equalizer", Icons.Rounded.Search) {}; SettingRow("Mix songs into each other", Icons.Rounded.Search, "No gap between songs, like a DJ", checked = true, onCheck = {}) }
            SettingBlock("Offline") { SettingRow("Save my top songs", Icons.Rounded.Download, value = "50") {}; SettingRow("Download quality", Icons.Rounded.Download, value = "High") {} }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun radio() = shot("radio", h = 1300) {
        val names = listOf("My Supermix", "Discover Mix", "New Release Mix", "Replay Mix", "Modern Bengali Bands", "Late Lo-fi", "Feel Good Supermix", "Feel Good Mix 1", "Feel Good Mix 2", "Sleep Mix 1")
        Themed(SONGS[3]) {
            Box(Modifier.fillMaxSize().velvetPage()) {
                Radio("Radio", UiState.Success(names.mapIndexed { i, n -> KeyedMix(item(i).copy(title = n, videoId = null, browseId = n), n) }), true, rememberLazyListState(), {}, {}, {}, {}, false, {}, rememberPullToRefreshState(), PaddingValues(top = 80.dp, bottom = 40.dp))
            }
        }
    }

    @Test fun library() = shot("library") { LibraryShot() }
    @Test fun notes() {
        val now = 1_773_510_600_000L
        com.music.velvet.Moments.open(null) {}
        com.music.velvet.Moments.keep(SONGS[4], "Rain on the tin roof, tea gone cold.", now - 90 * 86_400_000L)
        com.music.velvet.Moments.keep(SONGS[2], "First day of college. Sat at the back.", now - 40 * 86_400_000L)
        com.music.velvet.Moments.keep(SONGS[3], "Everyone asleep on the train except us.", now - 9 * 86_400_000L)
        com.music.velvet.Moments.keep(SONGS[1], "Last night bus home after the exam. Nobody talked. Best song ever.", now)
        shot("moments") { Themed(SONGS[2]) { Box(Modifier.fillMaxSize().velvetPage()) { com.music.velvet.ui.MomentsPage(com.music.velvet.Moments.all.value, PaddingValues(top = 60.dp), {}, {}) } } }
        shot("note-back", frames = 60) { PlayerShot(null, 1) }
        shot("note-new") { Themed(SONGS[1]) { Box(Modifier.fillMaxSize().velvetPage()) { com.music.velvet.ui.KeepMoment(SONGS[1]) {} } } }
        shot("sound") { Themed(SONGS[3]) { Box(Modifier.fillMaxSize().velvetPage()) { com.music.velvet.ui.SoundDrawer(true) {} } } }
        com.music.velvet.Moments.open(null) {}
    }
    @Test fun search() = shot("search") { SearchShot("") }
    @Test fun searchFound() = shot("search-found") { SearchShot("river") }

    private fun shot(name: String, w: Int = 412, h: Int = 915, frames: Int = 40, content: @Composable () -> Unit) {
        val folder = out ?: return
        installFakes()
        var fault: Throwable? = null
        val onFault = CoroutineExceptionHandler { _, e -> fault = e }
        // On one thread, as on a phone, so an effect can't resume in the middle of a layout.
        fun <T> onMain(work: () -> T): T {
            var result: Result<T>? = null
            SwingUtilities.invokeAndWait { result = runCatching(work) }
            return result!!.getOrThrow()
        }
        val scene = onMain {
            ImageComposeScene(w * 2, h * 2, Density(2f), coroutineContext = Dispatchers.Main + onFault) {
                CompositionLocalProvider(LocalLifecycleOwner provides Resumed) { content() }
            }
        }
        try {
            // Covers load off the thread and everything here animates in, so time has to pass for real.
            repeat(frames) { frame ->
                onMain { Snapshot.sendApplyNotifications(); scene.render(frame * 50_000_000L) }
                Thread.sleep(35)
            }
            val png = onMain { scene.render(frames * 50_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes }
            File(folder).mkdirs()
            File(folder, "$name.png").writeBytes(png)
        } finally {
            onMain { scene.close() }
        }
        // An effect that throws only stops the screen where it is, which would pass as a picture.
        fault?.let { throw it }
    }
}

private object Resumed : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}

internal fun cover(name: String) = "file:///tmp/covers/$name.png"
private fun song(id: String, title: String, artist: String, art: String) =
    Song(videoId = id, title = title, artist = artist, thumbnailUrl = cover(art), durationText = "3:42")

internal val SONGS = listOf(
    song("a", "Long Way South", "Riverline", "sun"),
    song("b", "বৃষ্টির চিঠি আর চাঁদের আলো", "Mitali Sen", "rain"),
    song("c", "Paper Boats", "Arko Dutta, Mitali Sen", "boat"),
    song("d", "Glass Weather", "Isolde Marr", "peaks"),
    song("e", "Night Bus 45", "Small Hours", "neon"),
    song("f", "Kettle Song", "Small Hours", "bloom"),
    song("g", "Half a Moon", "Mitali Sen", "mono"),
    song("h", "Tin Roof", "Riverline", "bird"),
)

@Composable
internal fun Themed(song: Song?, content: @Composable () -> Unit) {
    val tint = rememberTint(song?.thumbnailUrl)
    CompositionLocalProvider(LocalTint provides tint) {
        MaterialTheme(tint.colorScheme(), typography = velvetType(face()), content = content)
    }
}

@Composable
private fun PlayerShot(pane: Pane?, at: Int = 0, look: Look = Look.VELVET, wide: Boolean = false) = Themed(SONGS[at]) {
    val position = PlaybackPosition().also { it.report(71_000, isPlaying = false) }
    Player(
        song = SONGS[at], queue = SONGS, queueIndex = at, isPlaying = true, isLoading = false,
        position = position, durationMs = 222_000, hasPrevious = true, hasNext = true, canLike = true,
        likeStatus = LikeStatus.LIKE,
        lyrics = listOf("Packed the car before the sun", "Left the radio on low", "Every town was someone's home", "And I just let them go", "It's a long way south from here", "But the wind is on our side")
            .mapIndexed { i, s -> LyricLine(timeMs = i * 14_000L + 20_000, text = s) },
        lyricsUnavailable = false, onPlayPause = {}, onNext = {}, onPrevious = {}, previousRestarts = { false },
        onBlockedControl = {}, onSeekFraction = {}, onToggleLike = {}, onOpenMenu = {}, onOpenArtist = { _, _ -> },
        onParty = {}, onOutput = {},
        lyricsPane = { m ->
            Words(
                SONGS[at], true, position,
                listOf("Packed the car before the sun", "Left the radio on low", "Every town was someone's home", "And I just let them go", "It's a long way south from here", "But the wind is on our side")
                    .mapIndexed { i, s -> LyricLine(timeMs = i * 14_000L + 20_000, text = s) },
                null, false, {}, {}, {}, m,
            )
        },
        queuePane = { m -> com.music.bitchord.ui.player.InlineQueue(SONGS, at, true, false, androidx.compose.runtime.remember { dev.chrisbanes.haze.HazeState() }, {}, {}, { _, _ -> }, {}, modifier = m) },
        overlays = {}, start = pane, look = look, sideways = wide,
    )
}

private fun item(i: Int) = SONGS[i % SONGS.size].let { ShelfItem(it.title, it.artist, it.thumbnailUrl, it.videoId, null) }
private fun row(title: String, vararg at: Int, layout: ShelfLayout = ShelfLayout.CARDS, subtitle: String = "") =
    HomeShelf(title, at.map(::item), subtitle, layout = layout)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeShot() = Themed(SONGS[1]) {
    Box(Modifier.fillMaxSize().velvetPage()) {
        Home(
            state = UiState.Success(
                listOf(
                    row("Recents", 1, 0, 2, 5, 7, 6, 3, 4, layout = ShelfLayout.LIST),
                    row("On repeat", 1, 4, 0, 6).copy(moreBrowseId = Smart.REPEAT.id),
                    row("New to you", 3, 4, 5, 6, 7, 2, subtitle = "Close to your taste, never played"),
                    row("Forgotten favourites", 5, 2, 7, 3).copy(moreBrowseId = Smart.FORGOTTEN.id),
                    row("Because you play Riverline", 6, 0, 4, 2),
                    row("Quick picks", 4, 2, 0, 6, 5, 3, layout = ShelfLayout.LIST),
                    row("Mixed for you", 7, 3, 1, 2),
                    row("Albums for you", 2, 4, 6, 0),
                ),
            ),
            listState = rememberLazyListState(), onItemClick = { _, _ -> }, onItemLongPress = {}, onRetry = {}, refreshing = false, onRefresh = {},
            pullState = rememberPullToRefreshState(), contentPadding = PaddingValues(top = 80.dp, bottom = 170.dp), signedIn = true, onSignIn = {},
            onLoadMore = {}, loadingMore = false, currentSong = SONGS[1], isPlaying = true,
            topPicks = listOf(
                TopPick(TopPickKind.FEATURED_ARTIST, "Paper Boats and other tides", "Arko Dutta, Mitali Sen, Riverline", "Arko Dutta", images = listOf(cover("boat"), cover("rain"), cover("bird"))),
                TopPick(TopPickKind.PERSONAL_STATION),
            ),
            listenerName = "Sumit", onTopPickClick = { _, _ -> }, onTopPickLongPress = {}, onMoodClick = { _, _ -> }, onMoodsShowAll = {},
            newToYou = "New to you", radioLabel = "Radio", onRadio = {}, chips = listOf("Energize", "Workout", "Relax").map { HomeChip(it, it) }, onChipSelect = {},
        )
        ShotDock(0)
    }
}

/** The parts an album and an artist page are built from, in the order the pages put them. */
@Composable
private fun PageShot(artist: Boolean) = Themed(SONGS[if (artist) 3 else 0]) {
    Column(Modifier.fillMaxSize().velvetPage()) {
        PageTop(
            title = if (artist) "Isolde Marr" else "Long Way South", credit = if (artist) "" else "Riverline",
            meta = if (artist) "1.2M monthly listeners  ·  340K subscribers" else "Album · 2024 · 8 Tracks · 31 min",
            picture = cover(if (artist) "peaks" else "sun"), pictureHeight = if (artist) 460.dp else 400.dp, icon = Icons.Rounded.Search,
        ) {
            PlayBlocks({}, {})
            ToggleBlock(artist, Icons.Rounded.Favorite, Icons.Rounded.FavoriteBorder, "Follow") {}
        }
        if (artist) {
            Spotlight("Latest", item(4), {}, {}, true, "Save") {}
            TopSongs("Top songs", SONGS, { it == SONGS[1] }, true, {}, {})
            PageShelf(row("Albums", 1, 2, 5, 6), 3, {}, {}) {}
        } else {
            Story("About", "Recorded over nine nights in a house with no heating, on a tape machine that ran a little slow. The band left the fault in, and so everything here sits a quarter tone under where you expect it.", emptyList(), Modifier.padding(bottom = 14.dp))
            SONGS.forEachIndexed { i, song -> SongRow(song, {}, trackNumber = i + 1, isCurrent = i == 1, isPlaying = i == 1, searchPlayingStyle = true, onLongPress = {}) }
        }
    }
}

@Composable
private fun MenuShot() = Themed(SONGS[4]) {
    Box(Modifier.fillMaxSize().velvetPage()) {
        MenuDrawer(SONGS[4], {}, { MenuHeading(it.title, it.artist, it.thumbnailUrl) }) {
            MenuBlocks {
                MenuBlock(Icons.Rounded.Favorite, "Like", on = true) {}
                MenuBlock(Icons.Rounded.Block, "Never again") {}
                MenuBlock(Icons.Rounded.Share, "Share") {}
            }
            listOf("Play next" to Icons.Rounded.Search, "Add to queue" to Icons.Rounded.Search, "Add to playlist" to Icons.Rounded.LibraryMusic).forEach { (a, b) -> MenuRow(a, b, {}) }
            MenuGap()
            MenuRow("Download", Icons.Rounded.Download, {}, value = "42%")
            MenuRow("Go to artist", Icons.Rounded.Search, {}, description = "Small Hours")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryShot() = Themed(SONGS[0]) {
    fun link(name: String, icon: androidx.compose.ui.graphics.vector.ImageVector) = LibraryLink(ShelfItem(name, "", null, null, name), icon)
    fun saved(i: Int, name: String) = item(i).copy(title = name, videoId = null, browseId = name)
    Box(Modifier.fillMaxSize().velvetPage()) {
        Library(
            signedIn = true,
            state = UiState.Success(
                LibraryPage(
                    emptyList(), emptyList(),
                    listOf(
                        HomeShelf("Playlists", listOf(saved(0, "Rain on the 4th floor"), saved(2, "Late bus"), saved(4, "Gym, sort of"))),
                        HomeShelf("Albums", listOf(saved(3, "Tide Tables"))),
                        HomeShelf("Artists", listOf(saved(7, "Riverline"))),
                    ),
                ),
            ),
            listState = rememberLazyListState(), onItemClick = {}, onItemLongPress = {}, onNewPlaylist = {}, onImportPlaylist = {}, onSignIn = {},
            onRetry = {}, refreshing = false, onRefresh = {}, pullState = rememberPullToRefreshState(),
            contentPadding = PaddingValues(top = 110.dp, bottom = 170.dp),
            links = listOf(link("Downloads", Icons.Rounded.Download), link("On this phone", Icons.Rounded.PhoneAndroid), link("Replay", Icons.Rounded.Leaderboard), link("History", Icons.Rounded.History)),
            onLinkClick = {}, deviceItems = emptyList(), ownItems = Smart.entries.map { ShelfItem(it.label, it.detail, null, null, it.id) },
        )
        ShotDock(3)
    }
}

@Composable
private fun SearchShot(query: String) = Themed(SONGS[2]) {
    Box(Modifier.fillMaxSize().velvetPage()) {
        SearchScreen(
            query = query, onQueryChange = {}, filter = SearchFilter.ALL, currentSong = null, isPlaying = false, onFilterChange = {},
            results = if (query.isEmpty()) null else UiState.Success(listOf(SearchResult.TopTrack(SONGS[0])) + SONGS.drop(1).map { SearchResult.Track(it) }),
            loadingMore = false, onLoadMore = {}, listState = rememberLazyListState(), scrollResetTrigger = 0, focusRequested = false, onFocusHandled = {},
            onSongClick = { _, _ -> }, onSongLongPress = {}, onSongSwipe = {}, onTopResultPlay = {}, onTopResultPlaylist = {}, onBrowseClick = {},
            history = listOf(SearchHistoryEntity("a", "Riverline", "Artist", cover("sun"), EntityType.ARTIST)), suggestions = emptyList(), typeaheadResults = emptyList(),
            onSubmit = {}, onSuggestionClick = {}, onHistoryClick = {}, onHistoryRemove = {}, onHistoryClear = {},
            contentPadding = PaddingValues(bottom = 170.dp), topPadding = 48.dp,
            sourceSwitcher = { Choices(listOf("YouTube", "Library"), 0) {} },
            heading = { SearchHeading() },
            fieldActions = { Icon(Icons.Rounded.Mic, null, Modifier.size(42.dp).padding(9.dp), Color.White); Icon(Icons.Rounded.Hearing, null, Modifier.size(42.dp).padding(9.dp), Color.White) },
            browse = {
                browse(
                    UiState.Success(listOf(MoodGenreSection("Moods", listOf("Energize", "Feel good", "Workout", "Party", "Sad", "Sleep").mapIndexed { i, it -> MoodGenre(it, it, null, SONGS[i].thumbnailUrl) }))),
                    2,
                ) {}
            },
        )
        ShotDock(4)
    }
}

@Composable
private fun BoxScope.ShotDock(selected: Int) = Dock(
    tabs = listOf(DockTab(0, "Home", Icons.Rounded.Home), DockTab(3, "Library", Icons.Rounded.LibraryMusic), DockTab(4, "Search", Icons.Rounded.Search)),
    selected = selected, onSelect = {}, onReselect = {}, song = SONGS[1], isPlaying = true, isLoading = false, progress = { .32f },
    onPlayPause = {}, onExpand = {}, modifier = Modifier.align(Alignment.BottomCenter),
)

@Composable
private fun OldPlayerShot(song: Song, w: Int, h: Int) = Themed(song) {
    com.music.bitchord.ui.player.NowPlayingScreen(
        song = song, isPlaying = true, isLoading = false, position = PlaybackPosition().also { it.report(71_000, isPlaying = false) },
        durationMs = 222_000, audioVersionSwitching = false, qualityUpgraded = false, queue = SONGS, queueIndex = 0,
        hasPrevious = true, hasNext = true, repeatMode = 0, shuffleEnabled = false, autoplayEnabled = true, signedIn = true,
        accountName = "Sumit", likeStatus = LikeStatus.LIKE, onToggleLike = {}, onPlayPause = {}, onNext = {}, onPrevious = {},
        previousRestarts = { false }, currentPlaybackSong = { song }, onBlockedControl = {}, onSeek = {}, onSeekFraction = {},
        onToggleShuffle = {}, onCycleRepeat = {}, onToggleAutoplay = {}, onJumpTo = {}, onRemoveFromQueue = {}, onMoveInQueue = { _, _ -> },
        onClearQueue = {}, onOpenMenu = {}, onOpenAlbum = {}, onOpenArtist = { _, _ -> }, onOpenPlaybackSource = {}, onListenTogether = {},
        lyrics = null, lyricsSource = null, lyricsProviderStates = emptyMap(), onSelectLyricsProvider = {}, lyricsUnavailable = true,
        lyricsOffsetOpen = false, onDismissLyricsOffset = {}, windowWidth = w.dp, windowHeight = h.dp,
    )
}

/** Answers every setting with a plain default, and does nothing when told to do something. */
private fun installFakes() {
    fun default(type: java.lang.reflect.Type): Any? = when (type) {
        java.lang.Boolean::class.java, java.lang.Boolean.TYPE -> false
        java.lang.Integer::class.java, Integer.TYPE -> 0
        java.lang.Float::class.java, java.lang.Float.TYPE -> 0f
        String::class.java -> ""
        else -> {
            val raw = (type as? java.lang.reflect.ParameterizedType)?.rawType as? Class<*> ?: type as? Class<*>
            when {
                raw == null -> null
                List::class.java.isAssignableFrom(raw) -> emptyList<Any>()
                raw.isEnum -> raw.enumConstants.first()
                else -> runCatching { raw.getDeclaredConstructor().newInstance() }.getOrNull()
            }
        }
    }
    fun flow(method: java.lang.reflect.Method): Any {
        var arg = (method.genericReturnType as java.lang.reflect.ParameterizedType).actualTypeArguments[0]
        if (arg is java.lang.reflect.WildcardType) arg = arg.upperBounds[0]
        val on = method.name in setOf("getSyncedLyrics", "getSwipeToPlayNext", "getLyricsBlur")
        return MutableStateFlow(if (on) true else default(arg))
    }
    fun fake(type: Class<*>, more: (java.lang.reflect.Method, Array<Any?>?) -> Any? = { _, _ -> null }): Any {
        val kept = HashMap<String, Any?>()
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type), InvocationHandler { proxy, method, args ->
            more(method, args)?.let { return@InvocationHandler it }
            if (method.isDefault) return@InvocationHandler InvocationHandler.invokeDefault(proxy, method, *(args ?: emptyArray()))
            if (method.returnType.name.endsWith("StateFlow")) return@InvocationHandler kept.getOrPut(method.name) { flow(method) }
            when (method.returnType) {
                Set::class.java -> emptySet<String>()
                List::class.java -> emptyList<Any>()
                Void.TYPE -> null
                else -> default(method.returnType) ?: method.returnType.takeIf { it.isInterface && it.simpleName == "SystemVolume" }?.let { fake(it) }
            }
        })
    }
    val settings = fake(com.music.bitchord.ui.player.PlayerSettingsSource::class.java)
    PlayerPlatform.install(
        fake(PlayerHost::class.java) { method, args ->
            when (method.name) {
                "getSettings" -> settings
                "getMusicVideoSupported" -> true
                "rememberRemoteArtworkUrl" -> (args?.firstOrNull() as? Song)?.thumbnailUrl
                "rememberOutputPicker" -> args!![0]
                else -> null
            }
        } as PlayerHost,
    )
    AppUi.install(fake(AppUiHost::class.java) as AppUiHost)
}
