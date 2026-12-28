package com.music.bitchord.ui.player

import com.music.velvet.ui.Look
import com.music.velvet.ui.Style
import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.aspectRatio
import com.music.velvet.ui.Words
import com.music.velvet.ui.Transport
import com.music.velvet.ui.Seek
import com.music.velvet.ui.Player
import com.music.velvet.ui.Dressed
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.theme.rememberScreenOrientation
import com.music.bitchord.ui.LyricsProviderState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.QueueEntryIdentity
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.usesDeviceLikes
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

private enum class Drawer { OUTPUT, PIPELINE, CAST, PARTY, QUALITY, LYRICS }

/**
 * The player as the app hands it over: what is playing and what every button
 * does. How it looks is [Player]'s; this keeps the drawers that rise over it and
 * a music video's full screen.
 */
@Composable
fun NowPlayingScreen(
    song: Song,
    /** Who selected this track in the active Listen Together session. */
    playedBy: String? = null,
    isPlaying: Boolean,
    isLoading: Boolean,
    /**
     * The playhead, read only where it is drawn — never here. Passed as the
     * object rather than its value because a value read at this level is a
     * read in this function's own scope, and it ticks twice a second: the whole
     * player recomposed with it. See [PlaybackPosition].
     */
    position: PlaybackPosition,
    durationMs: Long,
    /** A version switch (video vs audio-only), triggered from the player's
     * menu, is fetching and measuring the target cut. */
    audioVersionSwitching: Boolean,
    /** The player has just swapped this item to a higher-quality source. */
    qualityUpgraded: Boolean,
    queue: List<Song>,
    queueIndex: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    repeatMode: Int,
    queueRepeatMode: Int = repeatMode,
    queuePresentationPending: Boolean = false,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    signedIn: Boolean,
    accountName: String?,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    /** The live transport decision, including the receiver's position when casting. */
    previousRestarts: () -> Boolean,
    /** Read at dispatch so automatic advance cannot turn one swipe into two skips. */
    currentPlaybackSong: () -> Song?,
    /**
     * A control the host has taken away was reached for anyway.
     *
     * The buttons are gone while a party is locked, but a swipe has no button
     * to remove — so the gesture answers instead of silently doing nothing.
     */
    onBlockedControl: () -> Unit,
    onSeek: (Long) -> Unit,
    /**
     * Seek to a fraction of the track, for the scrubber.
     *
     * Separate from [onSeek] because the scrubber is the one caller that knows
     * *where along the bar* it wants to go rather than a time. Converting that
     * here would use this screen's cached duration, which lags a track change by
     * however long the session takes to report the new one — long enough to drop
     * the handle on a bar still scaled to the previous song and seek to the
     * wrong fraction of the current one. The conversion belongs wherever the
     * freshest duration is.
     */
    onSeekFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    /**
     * A queue row started or stopped being dragged.
     *
     * Lets the caller tell a jam's party sync that a reorder is in progress, so
     * it can hold its publish until the row is dropped instead of sending one
     * for every neighbour the drag crosses. See [PartySync.beginQueueDrag].
     */
    onQueueDragActiveChange: (Boolean) -> Unit = {},
    onClearQueue: () -> Unit,
    onQueueSongMenu: (Int, Song) -> Unit = { _, _ -> },
    onQueueSwipeToQueue: suspend (Int, Song) -> Boolean = { _, _ -> false },
    queueUndoNotice: @Composable (HazeState) -> Unit = {},
    onQueueBulkAction: suspend (List<Song>, QueueBulkAction) -> Boolean = { _, _ -> false },
    onQueueRemoveEntries: suspend (List<QueueEntryIdentity>) -> Unit = {},
    onQueueAddAllToPlaylist: (List<Song>) -> Unit = {},
    /** The platform's Settings-backed AutoMix control, sized by the queue row. */
    queueAutoMixControl: (@Composable (Modifier) -> Unit)? = null,
    onOpenMenu: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    /**
     * Opens an artist's page. [browseId] is null for anyone but the lead credit:
     * a track carries a channel id for its main artist and nothing for the rest,
     * so the host resolves those by [name].
     */
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    /** Return to the queue-level page named by the caption above the player. */
    onOpenPlaybackSource: () -> Unit,
    /**
     * Open Listen Together, from the party half of the output capsule.
     *
     * The player does not decide whether it has to get out of the way first:
     * the settings page it opens is drawn under the player sheet, and closing
     * the sheet is the caller's business.
     */
    onListenTogether: () -> Unit,
    onClose: () -> Unit = {},
    onMoment: () -> Unit = {},
    lyrics: List<LyricLine>?,
    lyricsSource: LyricsSource?,
    lyricsProviderStates: Map<LyricsSource, LyricsProviderState>,
    onSelectLyricsProvider: (LyricsSource) -> Unit,
    lyricsUnavailable: Boolean,
    lyricsOffsetOpen: Boolean,
    onDismissLyricsOffset: () -> Unit,
    /** The width of the window the player is in — see [fullBleedArtworkAvailable]. */
    windowWidth: Dp,
    /**
     * The window's height, alongside [windowWidth] — needed for exactly one
     * thing: telling a portrait window apart from a landscape one, in
     * [landscapePlayerAvailable]. Width alone can't; a big tablet's portrait
     * width comfortably clears a phone's landscape width.
     */
    windowHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val video = showsMusicVideo(song)
    val sideways = landscapePlayerAvailable(windowWidth, windowHeight)
    // On a phone a music video's full screen is the phone turned. A tablet
    // ignores being asked to turn, so there it is a layout switched in place.
    val inPlace = minOf(windowWidth, windowHeight) >= IN_PLACE_VIDEO_FULLSCREEN_MIN_SIDE
    var filled by rememberSaveable { mutableStateOf(false) }
    // Whether it was this screen that asked for the turn, and so should undo it.
    var turned by remember { mutableStateOf(false) }
    LaunchedEffect(sideways) { if (!sideways) turned = false }
    LaunchedEffect(inPlace, video) { if (!inPlace || !video) filled = false }
    val fullScreen = video && if (inPlace) filled else sideways
    val orientation = rememberScreenOrientation()
    val fill = { if (inPlace) filled = true else { turned = true; orientation.landscape() } }
    val unfill = { if (inPlace) filled = false else { turned = false; orientation.portrait() } }

    var drawer by remember { mutableStateOf<Drawer?>(null) }
    var card by remember { mutableStateOf<LyricsShareRequest?>(null) }
    val openOutput = rememberOutputPicker { drawer = Drawer.OUTPUT }
    val party by PlayerPlatform.host.party.collectAsStateWithLifecycle()
    val busy = isLoading || audioVersionSwitching
    // First, so anything opened over the video closes before it.
    PlayerBackHandler(enabled = if (inPlace) fullScreen else sideways && (video || turned), onBack = unfill)
    PlayerBackHandler(enabled = drawer != null) { drawer = null }
    PlayerBackHandler(enabled = card != null) { card = null }

    val overlays: @Composable (HazeState) -> Unit = { haze ->
        when (drawer) {
            Drawer.OUTPUT -> AudioOutputSheet(
                hazeState = haze,
                accountName = accountName,
                onDismiss = { drawer = null },
                onOpenPipeline = { drawer = Drawer.PIPELINE },
                onOpenCast = { drawer = Drawer.CAST },
            )
            Drawer.PIPELINE -> AudioPipelineDialog(haze, isPlaying) { drawer = null }
            Drawer.CAST -> PlayerPlatform.host.CastDialog(haze) { drawer = null }
            Drawer.PARTY -> ListenTogetherMembersSheet(
                hazeState = haze,
                onDismiss = { drawer = null },
                onManage = { drawer = null; onListenTogether() },
            )
            Drawer.QUALITY -> VideoQualitySheet(haze) { drawer = null }
            Drawer.LYRICS -> LyricsProviderSheet(haze, lyricsSource, lyricsProviderStates, onSelectLyricsProvider, { drawer = null })
            null -> Unit
        }
        card?.let { PlayerPlatform.host.LyricsShareSheet(haze, it) { card = null } }
        if (lyricsOffsetOpen) LyricsOffsetSheet(hazeState = haze, onDismiss = onDismissLyricsOffset)
        MixViewOverlay(hazeState = haze)
    }

    if (fullScreen) {
        val locked = rememberControlsLocked()
        Dressed(rememberRemoteArtworkUrl(song)) {
            Box(modifier.fillMaxSize()) {
                val haze = remember { HazeState() }
                FullscreenVideoPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    onExitFullscreen = unfill,
                    onOpenQuality = { drawer = Drawer.QUALITY },
                    modifier = Modifier.hazeSource(haze),
                    scrubber = { Seek(song, position, durationMs, busy, locked, onSeekFraction, openOutput) },
                    transport = { Transport(isPlaying, busy, !locked && (hasPrevious || durationMs > 0), !locked && hasNext, onPrevious, onPlayPause, onNext, plain = true) },
                )
                overlays(haze)
            }
        }
        return
    }

    // In the look whose picture fills the phone, a music video fills it too.
    val film = Style.look == Look.FILM && !sideways
    val clip = rememberCanvasArtwork(song).takeUnless { video }
    val behind = film && !video && clip == null && filmVideoAllowed(song)
    Player(
        song = song,
        queue = queue,
        queueIndex = queueIndex,
        isPlaying = isPlaying,
        isLoading = busy,
        position = position,
        durationMs = durationMs,
        hasPrevious = hasPrevious,
        hasNext = hasNext,
        canLike = signedIn || song.usesDeviceLikes(signedIn),
        likeStatus = likeStatus,
        lyrics = lyrics,
        lyricsUnavailable = lyricsUnavailable,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        previousRestarts = previousRestarts,
        onBlockedControl = onBlockedControl,
        onSeekFraction = onSeekFraction,
        onToggleLike = onToggleLike,
        onOpenMenu = onOpenMenu,
        onOpenArtist = onOpenArtist,
        onParty = { if (party.inParty) drawer = Drawer.PARTY else onListenTogether() },
        onOutput = openOutput,
        onClose = onClose,
        onMoment = onMoment,
        onSource = onOpenPlaybackSource,
        lyricsPane = { pane ->
            Words(song, isPlaying, position, lyrics, lyricsSource, lyricsUnavailable, onSeek, { drawer = Drawer.LYRICS }, { card = it }, pane)
        },
        queuePane = { pane ->
            InlineQueue(
                queue = queue,
                currentIndex = queueIndex,
                autoplayEnabled = autoplayEnabled,
                controlsLocked = rememberControlsLocked(),
                hazeState = remember { HazeState() },
                onJumpTo = onJumpTo,
                onRemove = onRemoveFromQueue,
                onMove = onMoveInQueue,
                onClear = onClearQueue,
                onSongMenu = onQueueSongMenu,
                onSwipeToQueue = onQueueSwipeToQueue,
                undoNotice = queueUndoNotice,
                selection = remember { QueueSelectionState() },
                onBulkAction = onQueueBulkAction,
                onRemoveSelected = onQueueRemoveEntries,
                onAddAllToPlaylist = onQueueAddAllToPlaylist,
                onDragActiveChange = onQueueDragActiveChange,
                modifier = pane,
                playbackControls = {
                    QueuePlaybackControls(
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        autoplayEnabled = autoplayEnabled,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onToggleAutoplay = onToggleAutoplay,
                        autoMixControl = queueAutoMixControl,
                    )
                },
                repeatMode = queueRepeatMode,
                presentationPending = queuePresentationPending,
            )
        },
        overlays = overlays,
        sideways = sideways,
        corner = if (film && video) { { VideoCornerControls(fullscreen = false, onToggleFullscreen = fill, onOpenQuality = { drawer = Drawer.QUALITY }, modifier = it) } } else null,
        video = if (video && !film) { { room -> VideoPicture(song, room, fill) { drawer = Drawer.QUALITY } } } else null,
        moving = when {
            film && video -> { m -> MusicVideoSurface(song.videoId, m, fit = false) }
            clip != null -> { m -> CanvasArtworkPlayer(canvas = clip, isPlaying = isPlaying, bottomFade = if (film) 0f else .5f, modifier = m) }
            behind -> { m -> PlayerPlatform.host.MusicVideoBehind(song, m) }
            else -> null
        },
    )
}

/**
 * Whether [song] may have its music video behind the player: the listener turned
 * that on, this connection may carry it, and the search for a short clip, which
 * is looped and far smaller, has had its chance.
 */
@Composable
private fun filmVideoAllowed(song: Song): Boolean {
    val metered by PlayerSettings.meteredConnection.collectAsStateWithLifecycle()
    val onMobile by PlayerSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val waited by produceState(false, song.videoId) { value = false; delay(CLIP_CHANCE_MS); value = true }
    return Style.filmVideo && waited && (metered != true || onMobile)
}

private const val CLIP_CHANCE_MS = 3_000L

/** The music video in the cover's place, with full screen and its quality in the corner. */
@Composable
private fun VideoPicture(song: Song, modifier: Modifier, onFill: () -> Unit, onQuality: () -> Unit) {
    val aspect by PlayerPlatform.host.musicVideoAspect.collectAsStateWithLifecycle()
    var drawn by remember(song.videoId) { mutableStateOf(false) }
    Box(modifier, Alignment.Center) {
        Box(Modifier.aspectRatio(aspect.coerceIn(.8f, 2.4f)).clip(RoundedCornerShape(26.dp))) {
            if (!drawn) VideoLoadingBackdrop(Modifier.matchParentSize())
            MusicVideoSurface(song.videoId, fit = true, onRenderedChanged = { drawn = it }, modifier = Modifier.matchParentSize())
            VideoCornerControls(fullscreen = false, onToggleFullscreen = onFill, onOpenQuality = onQuality, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp))
        }
    }
}

/**
 * Whether the player takes its landscape shape: the sleeve and the lyrics /
 * output / queue row in the left column, and the right column showing the
 * credits and transport, the lyrics or the queue — one of the three at a time.
 *
 * The same answer for a tablet and a phone on its side. Both are asked the
 * same question, the window's own proportions, rather than what kind of
 * device this is.
 *
 * Width alone isn't enough: a tablet held upright can be as wide as a phone
 * held sideways, and the two-column layout is a landscape shape, not a "wide
 * enough" one. Upright, every device gets the portrait player — a tall window
 * is the shape it was drawn for.
 */
fun landscapePlayerAvailable(windowWidth: Dp, windowHeight: Dp): Boolean =
    windowWidth > windowHeight && windowWidth >= LANDSCAPE_PLAYER_MIN_WIDTH

private val LANDSCAPE_PLAYER_MIN_WIDTH = 560.dp

/**
 * The smallest window side from which a music video's full screen is a layout
 * switched in place rather than a turn of the screen: Android's large-screen
 * line, past which it ignores an app's orientation requests anyway.
 */
private val IN_PLACE_VIDEO_FULLSCREEN_MIN_SIDE = 600.dp

internal fun DrawScope.drawCropped(image: ImageBitmap, alpha: Float = 1f) {
    if (size.width <= 0f || size.height <= 0f) return
    val scale = maxOf(size.width / image.width, size.height / image.height)
    val srcWidth = (size.width / scale).roundToInt().coerceIn(1, image.width)
    val srcHeight = (size.height / scale).roundToInt().coerceIn(1, image.height)
    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - srcWidth) / 2, (image.height - srcHeight) / 2),
        srcSize = IntSize(srcWidth, srcHeight),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha,
    )
}

/** An animated cover's frame, and where in its clip it was taken. */
@Immutable
internal class CanvasStill(val url: String, val image: ImageBitmap, val positionMs: Long)

internal val PLAYER_GUTTER = 30.dp
internal val PLAYER_MAX_WIDTH = 560.dp
