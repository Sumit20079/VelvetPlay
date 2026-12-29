package com.music.velvet.ui

import com.music.bitchord.sharedui.resources.keep_moment
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.ui.graphics.lerp
import com.music.bitchord.sharedui.resources.more_controls
import com.music.bitchord.sharedui.resources.less_controls
import com.music.bitchord.ui.player.KeepScreenOn
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.audio_output
import com.music.bitchord.sharedui.resources.like
import com.music.bitchord.sharedui.resources.listen_together
import com.music.bitchord.sharedui.resources.open_lyrics
import com.music.bitchord.sharedui.resources.more
import com.music.bitchord.sharedui.resources.widget_next
import com.music.bitchord.sharedui.resources.pause
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.widget_previous
import com.music.bitchord.sharedui.resources.this_phone
import com.music.bitchord.sharedui.resources.up_next
import androidx.compose.material.icons.rounded.Cast
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.ArtistCreditsMarquee
import com.music.bitchord.ui.player.CurrentLyricStrip
import com.music.bitchord.ui.player.artistCredits
import com.music.bitchord.ui.player.PlaybackQualityLabel
import com.music.bitchord.ui.player.iconFor
import com.music.bitchord.ui.player.outputLabel
import com.music.bitchord.ui.player.PlayerBackHandler
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.ui.player.PlayerSettings
import com.music.bitchord.ui.player.ThinSlider
import com.music.bitchord.ui.player.formatTime
import com.music.bitchord.ui.player.rememberControlsLocked
import com.music.bitchord.ui.player.rememberLyricPlayhead
import com.music.bitchord.ui.player.rememberPlayerScrub
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import com.music.bitchord.ui.theme.HideStatusBar
import com.music.bitchord.ui.theme.StatusBarIcons
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.jetbrains.compose.resources.stringResource

internal enum class Pane { COVER, LYRICS, QUEUE }

/** Everything inside wears the cover at [url]. */
@Composable
fun Dressed(url: String?, spare: String? = null, content: @Composable () -> Unit) {
    val tint = rememberTint(url, spare)
    CompositionLocalProvider(LocalTint provides tint) { MaterialTheme(tint.colorScheme(), typography = MaterialTheme.typography, content = content) }
}

/**
 * The player. In its first look the cover fills the top of the phone and melts
 * into its own colour, with everything you press a solid, soft block under it;
 * the others stand a record, a tape or a framed cover there. See [Look].
 *
 * Lyrics and the queue open in the cover's place, which folds away to the
 * corner. On its side, the cover and the controls stand next to each other.
 */
@Composable
internal fun Player(
    song: Song,
    queue: List<Song>,
    queueIndex: Int,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    hasPrevious: Boolean,
    hasNext: Boolean,
    canLike: Boolean,
    likeStatus: LikeStatus,
    lyrics: List<LyricLine>?,
    lyricsUnavailable: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    /** Whether Previous would only start this song again. */
    previousRestarts: () -> Boolean,
    onBlockedControl: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    /** Opens who is listening along, or the page to start that on. */
    onParty: () -> Unit,
    /** Writes something down to be kept with this song. */
    onMoment: () -> Unit = {},
    onOutput: () -> Unit,
    onClose: () -> Unit = {},
    /** Goes to where the song is playing from. */
    onSource: () -> Unit = {},
    lyricsPane: @Composable (Modifier) -> Unit,
    queuePane: @Composable (Modifier) -> Unit,
    /** The drawers that rise over the player, given what they blur. */
    overlays: @Composable (HazeState) -> Unit,
    sideways: Boolean = false,
    look: Look = Style.look,
    /** The music video, where the song is one: it stands in the cover's place. */
    video: (@Composable (Modifier) -> Unit)? = null,
    /** What stands in the top corner over a video that fills the phone. */
    corner: (@Composable (Modifier) -> Unit)? = null,
    /** A cover that moves, laid over the still one. */
    moving: (@Composable (Modifier) -> Unit)? = null,
    start: Pane? = null,
) {
    StatusBarIcons(dark = false)
    val hideStatusBar by PlayerSettings.hideStatusBar.collectAsStateWithLifecycle()
    HideStatusBar(hideStatusBar)

    val art = rememberRemoteArtworkUrl(song)
    val haptics = rememberHaptics()
    val locked = rememberControlsLocked()
    val haze = remember { HazeState() }
    val home = if (look == Look.LYRICS && video == null) Pane.LYRICS else Pane.COVER
    var pane by remember(home) { mutableStateOf(start ?: home) }
    fun toggle(to: Pane) {
        haptics.play(Haptic.Select)
        pane = when {
            pane != to -> to
            to == home -> Pane.COVER
            else -> home
        }
    }
    PlayerBackHandler(enabled = pane != home && pane != Pane.COVER) { pane = home }
    KeepScreenOn(pane == Pane.LYRICS)

    // The first look, held upright, is the one that runs the cover to the edges.
    val bleeds = !sideways && video == null && (look == Look.VELVET || look == Look.LYRICS)
    // The two bare looks are laid out by themselves; on its side the phone has only the one player.
    val clean = look.clean && !sideways
    // The one whose picture is behind everything. The stage in front of it only takes the swipes and taps.
    val film = look == Look.FILM && !sideways && video == null
    val taps = remember { Taps() }
    val like = { if (canLike && likeStatus != LikeStatus.LIKE) onToggleLike() }
    val progress = { if (durationMs > 0) position.positionMs / durationMs.toFloat() else 0f }
    val next = { haptics.play(Haptic.SkipNext); onNext() }
    val previous = { haptics.play(Haptic.SkipPrevious); onPrevious() }
    val restarts = { !hasPrevious || previousRestarts() }

    val stage: @Composable (Modifier) -> Unit = { room ->
        if (video != null) {
            video(room)
        } else {
            val slide = rememberSlide(song, queueIndex, neighbours = false)
            Box(
                room.skips(slide, true, locked, hasNext, next, previous, restarts, onBlockedControl).likes(taps, canLike, like)
                    .graphicsLayer { translationX = slide.at * size.width * 1.15f },
                Alignment.Center,
            ) {
                if (clean && look == Look.PRINT) BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
                    val side = minOf(maxWidth, maxHeight - 46.dp)
                    Column(Modifier.width(side)) {
                        Printed(art, isPlaying, side)
                        Seek(song, position, durationMs, isLoading, locked, onSeekFraction, onOutput, thickness = 5.dp, plainTimes = true)
                    }
                } else if (!film) Stage(look, song, art, isPlaying, progress, Modifier.fillMaxSize())
                Heart(taps)
            }
        }
    }
    val play: @Composable (Dp) -> Unit = { size ->
        PlayButton(isPlaying, isLoading, Modifier.size(size), CircleShape, lerp(LocalTint.current.accent, Color.White, .4f)) { haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() }
    }
    val title: @Composable () -> Unit = title@{
        SkipOffer(song)
        if (film) return@title FilmTitle(song, canLike, likeStatus, onToggleLike, onOpenArtist, onOpenMenu)
        if (clean) return@title CleanTitle(look, song, canLike, likeStatus, onToggleLike, onOpenArtist) { play(82.dp) }
        Title(song, canLike, likeStatus, onToggleLike, onOpenArtist, look, sideways)
        if (look != Look.MINIMAL) LyricLineNow(song, lyrics, lyricsUnavailable, position, isPlaying, durationMs) { toggle(Pane.LYRICS) }
    }
    val canPrevious = !locked && (hasPrevious || durationMs > 0)
    val controls: @Composable ColumnScope.() -> Unit = controls@{
        if (clean) {
            AnimatedContent(look == Look.PRINT && pane == Pane.COVER, transitionSpec = { fadeIn(tween(240, 60)) togetherWith fadeOut(tween(120)) }, label = "controls") { print ->
                if (print) Column {
                    PrintRow(canPrevious, !locked && hasNext, previous, next, canLike, likeStatus, onToggleLike) { toggle(Pane.QUEUE) }
                    WordsCard(song, queue.getOrNull(queueIndex + 1), lyrics.takeUnless { lyricsUnavailable }, position, isPlaying, { toggle(Pane.LYRICS) }) { toggle(Pane.QUEUE) }
                } else Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 12.dp)) {
                    Seek(song, position, durationMs, isLoading, locked, onSeekFraction, onOutput, thickness = 4.dp, inline = true)
                    Spacer(Modifier.height(10.dp))
                    OneRow(pane, canPrevious, !locked && hasNext, previous, next, ::toggle) { play(92.dp) }
                }
            }
            return@controls
        }
        if (film) {
            Spacer(Modifier.height(4.dp))
            Seek(song, position, durationMs, isLoading, locked, onSeekFraction, onOutput, thickness = 3.dp, inline = true)
            OneRow(pane, canPrevious, !locked && hasNext, previous, next, ::toggle) { play(68.dp) }
            return@controls
        }
        // The smallest look keeps the rest out of sight until asked, and brings it out with a page open.
        var all by rememberSaveable { mutableStateOf(false) }
        val whole = look != Look.MINIMAL || all || pane != Pane.COVER || sideways
        val plain = look == Look.CLASSIC || look == Look.MINIMAL || look.clean
        Seek(song, position, durationMs, isLoading, locked, onSeekFraction, onOutput, bare = !whole, thickness = if (plain) 5.dp else 11.dp)
        Spacer(Modifier.height(if (sideways) 8.dp else 14.dp))
        if (whole) {
            Transport(isPlaying, isLoading, !locked && (hasPrevious || durationMs > 0), !locked && hasNext, onPrevious, onPlayPause, onNext, plain)
        } else {
            PlayButton(isPlaying, isLoading, Modifier.align(Alignment.CenterHorizontally).size(96.dp), CircleShape) { haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() }
        }
        Spacer(Modifier.height(if (sideways) 8.dp else 12.dp))
        if (whole) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                val still = if (plain) Color.Transparent else Color.White.copy(alpha = .12f)
                PanePill(Icons.Rounded.Lyrics, stringResource(Res.string.open_lyrics), pane == Pane.LYRICS, still, Modifier.weight(1f)) { toggle(Pane.LYRICS) }
                PanePill(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(Res.string.up_next), pane == Pane.QUEUE, still, Modifier.weight(1f)) { toggle(Pane.QUEUE) }
                val party by PlayerPlatform.host.party.collectAsStateWithLifecycle()
                val tint = LocalTint.current
                // Who is listening along, while anyone is. Otherwise that is in the menu, and this keeps a moment.
                if (party.inParty) BlockButton(Icons.Rounded.Groups, stringResource(Res.string.listen_together), onParty, Modifier.size(54.dp, 52.dp), tint.accent, tint.deep, 25.dp)
                else BlockButton(Icons.Rounded.StickyNote2, stringResource(Res.string.keep_moment), onMoment, Modifier.size(54.dp, 52.dp), still, iconSize = 24.dp)
                BlockButton(Icons.Rounded.MoreHoriz, stringResource(Res.string.more), onOpenMenu, Modifier.size(54.dp, 52.dp), still, iconSize = 26.dp)
            }
        }
        if (look == Look.MINIMAL && !sideways && pane == Pane.COVER) {
            BlockButton(
                if (all) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                stringResource(if (all) Res.string.less_controls else Res.string.more_controls), { all = !all },
                Modifier.align(Alignment.CenterHorizontally).size(56.dp, 40.dp), Color.Transparent, Color.White.copy(alpha = .6f),
            )
        }
    }

    Dressed(art, song.still()) {
        val tint = LocalTint.current
        Box(Modifier.fillMaxSize()) {
            if (sideways) {
                Row(
                    Modifier.fillMaxSize().hazeSource(haze).velvetPage(tint, full = true).windowInsetsPadding(WindowInsets.safeDrawing)
                        .wrapContentWidth().widthIn(max = 1180.dp).padding(horizontal = 24.dp, vertical = 16.dp),
                    Arrangement.spacedBy(28.dp), Alignment.CenterVertically,
                ) {
                    AnimatedContent(pane, Modifier.weight(1f).fillMaxHeight(), transitionSpec = { PaneChange }, label = "pane") { shown ->
                        when (shown) {
                            Pane.COVER -> stage(Modifier.fillMaxSize())
                            Pane.LYRICS -> lyricsPane(Modifier.fillMaxSize())
                            Pane.QUEUE -> queuePane(Modifier.fillMaxSize())
                        }
                    }
                    Column(Modifier.weight(1f)) { title(); controls() }
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize().hazeSource(haze).then(if (clean) Modifier.cleanPage(look, tint) else Modifier.velvetPage(tint, full = true))) {
                    val density = LocalDensity.current
                    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    // What the controls leave free, measured while the cover is up and held while it isn't.
                    var controlsHeight by remember { mutableIntStateOf(with(density) { 408.dp.roundToPx() }) }
                    var foldedHeight by remember { mutableIntStateOf(with(density) { 250.dp.roundToPx() }) }

                    if (film) FilmPicture(song, art, moving, pane == Pane.COVER, Modifier.fillMaxSize())

                    // Under the cover, so it opens out from behind it.
                    AnimatedContent(
                        pane,
                        Modifier.fillMaxWidth().padding(top = top + 90.dp).height(maxHeight - top - 90.dp - with(density) { foldedHeight.toDp() }),
                        transitionSpec = { PaneChange },
                        label = "pane",
                    ) { shown ->
                        when (shown) {
                            Pane.COVER -> Spacer(Modifier.fillMaxSize())
                            Pane.LYRICS -> lyricsPane(Modifier.fillMaxSize().padding(horizontal = 24.dp))
                            Pane.QUEUE -> queuePane(Modifier.fillMaxSize().padding(horizontal = 24.dp))
                        }
                    }

                    val fold = animateFloatAsState(if (pane == Pane.COVER && bleeds) 0f else 1f, spring(.86f, 330f), label = "fold")
                    if (bleeds || pane != Pane.COVER) {
                        val coverHeight = with(density) { (maxHeight - controlsHeight.toDp() + 74.dp).coerceIn(180.dp, maxWidth * 1.22f) }
                        val open = pane == Pane.COVER
                        Sleeve(
                            song, queue, queueIndex, dimmed = !isPlaying, fold = { fold.value },
                            slide = rememberSlide(song, queueIndex, neighbours = true),
                            moving = moving.takeIf { open },
                            modifier = Modifier.sleeve({ fold.value }, coverHeight, top + 22.dp, 60.dp, 24.dp),
                            touch = { slide ->
                                if (open) skips(slide, true, locked, hasNext, next, previous, restarts, onBlockedControl).likes(taps, canLike, like)
                                else tap { pane = Pane.COVER }
                            },
                        ) { Heart(taps) }
                    }
                    AnimatedVisibility(
                        !bleeds && pane == Pane.COVER,
                        Modifier.fillMaxWidth().padding(top = top + if (clean) 56.dp else 26.dp).height((maxHeight - top - (if (clean) 56.dp else 26.dp) - with(density) { controlsHeight.toDp() }).coerceAtLeast(120.dp)),
                        enter = fadeIn(tween(260, 90)) + scaleIn(tween(260, 90), .9f), exit = fadeOut(tween(140)) + scaleOut(tween(140), .92f),
                    ) {
                        stage(Modifier.fillMaxSize().padding(horizontal = if (video != null) 14.dp else 28.dp, vertical = 14.dp))
                    }
                    ReturningNote(song, pane == Pane.COVER && video == null, Modifier.align(Alignment.TopCenter).padding(top = top + maxWidth * .56f).width(minOf(276.dp, maxWidth * .72f)))
                    // The song beside its folded cover.
                    AnimatedVisibility(
                        pane != Pane.COVER,
                        Modifier.padding(start = 98.dp, end = 24.dp, top = top + 22.dp).height(60.dp),
                        enter = fadeIn(tween(220, 160)),
                        exit = fadeOut(tween(90)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(song.title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, style = MaterialTheme.typography.titleSmall, color = tint.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (canLike) LikeBlock(likeStatus, onToggleLike)
                        }
                    }
                    AnimatedVisibility(clean && pane == Pane.COVER, enter = fadeIn(tween(260, 90)), exit = fadeOut(tween(120))) {
                        CleanTop(look, song, onClose, onSource, onOpenMenu, Modifier.padding(top = top + 6.dp))
                    }
                    if (film && pane == Pane.COVER) OutputIcon(onOutput, Modifier.align(Alignment.TopStart).padding(top = top + 10.dp, start = 14.dp))
                    if (corner != null && pane == Pane.COVER) corner(Modifier.align(Alignment.TopEnd).padding(top = top + 10.dp, end = 14.dp))
                    if (!clean || pane != Pane.COVER) Box(
                        Modifier.align(Alignment.TopCenter).padding(top = top + 6.dp).size(46.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .55f)),
                    )

                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .onSizeChanged { if (pane == Pane.COVER) controlsHeight = maxOf(it.height, if (bleeds) foldedHeight else 0) else foldedHeight = it.height }
                            .then(if (look == Look.PRINT && clean && pane == Pane.COVER) Modifier else Modifier.navigationBarsPadding().padding(bottom = 14.dp))
                            .padding(horizontal = 24.dp),
                    ) {
                        AnimatedVisibility(
                            pane == Pane.COVER,
                            enter = fadeIn(tween(220, 120)) + expandVertically(spring(.9f, 380f), Alignment.Bottom),
                            exit = fadeOut(tween(110)) + shrinkVertically(spring(.9f, 380f), Alignment.Bottom),
                        ) { Column { title() } }
                        controls()
                    }
                }
            }
            overlays(haze)
        }
    }
}

private val PaneChange = (fadeIn(tween(260, 90)) + slideInVertically(spring(.85f, 380f)) { it / 12 }) togetherWith fadeOut(tween(140))

/** The song and who it is by. In the middle for the smallest look, to the left with the heart beside it for the rest. */
@Composable
private fun Title(
    song: Song,
    canLike: Boolean,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    look: Look,
    sideways: Boolean,
) {
    val tint = LocalTint.current
    val centred = look == Look.MINIMAL && !sideways
    val small = sideways || look == Look.CLASSIC || centred
    Row(verticalAlignment = if (small) Alignment.CenterVertically else Alignment.Bottom) {
        Turn(song, Modifier.weight(1f).padding(end = if (centred) 0.dp else 14.dp)) { now -> Column(Modifier.fillMaxWidth(), horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start) {
            Text(
                now.title,
                style = (if (small) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge).roomFor(now.title),
                color = Color.White,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
                maxLines = if (sideways) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (small) 2.dp else 4.dp))
            ArtistCreditsMarquee(
                text = now.artist,
                credits = remember(now.artist, now.artists, now.artistId) { artistCredits(now.artist, now.artists, now.artistId) },
                style = (if (small) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge).copy(fontWeight = MaterialTheme.typography.bodyLarge.fontWeight),
                color = tint.accent,
                onOpenArtist = onOpenArtist,
            )
        } }
        if (canLike && !centred) LikeBlock(likeStatus, onToggleLike)
    }
    if (centred) Spacer(Modifier.height(18.dp))
}

/**
 * Between full-bleed and a small square in the corner. Read in layout, so the
 * fold moves the picture without recomposing the player.
 */
private fun Modifier.sleeve(
    fold: () -> Float,
    height: androidx.compose.ui.unit.Dp,
    top: androidx.compose.ui.unit.Dp,
    small: androidx.compose.ui.unit.Dp,
    inset: androidx.compose.ui.unit.Dp,
) = layout { measurable, constraints ->
    val f = fold().coerceIn(0f, 1f)
    val w = lerp(constraints.maxWidth.toFloat(), small.toPx(), f).toInt()
    val h = lerp(height.toPx(), small.toPx(), f).toInt()
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { placeable.place(lerp(0f, inset.toPx(), f).toInt(), lerp(0f, top.toPx(), f).toInt()) }
}

/** The cover, and the ones either side of it when it is swiped. */
@Composable
private fun Sleeve(
    song: Song,
    queue: List<Song>,
    queueIndex: Int,
    dimmed: Boolean,
    fold: () -> Float,
    slide: Slide,
    moving: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier,
    touch: @Composable Modifier.(Slide) -> Modifier,
    over: @Composable BoxScope.() -> Unit,
) {
    val light by animateFloatAsState(if (dimmed) .62f else 1f, tween(420), label = "paused")
    Box(modifier.touch(slide).onSizeChanged { slide.width = it.width.toFloat().coerceAtLeast(1f) }) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    shape = RoundedCornerShape(lerp(0.dp, 18.dp, fold().coerceIn(0f, 1f)))
                    clip = true
                }
                .drawWithContent {
                    drawContent()
                    val f = fold().coerceIn(0f, 1f)
                    drawRect(
                        Brush.verticalGradient(
                            .5f to Color.Black,
                            .78f to Color.Black.copy(alpha = lerp(.55f, 1f, f)),
                            1f to Color.Black.copy(alpha = f),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            for (step in -1..1) {
                val shown = if (step == 0) song else queue.getOrNull(queueIndex + step) ?: continue
                Cover(
                    rememberRemoteArtworkUrl(shown),
                    1080,
                    Modifier
                        .fillMaxSize()
                        .offset { IntOffset(((slide.at + step) * slide.width).toInt(), 0) }
                        .graphicsLayer { alpha = light },
                    RectangleShape,
                    shown.still(),
                )
            }
        }
        // Outside the layer above: a video has its own surface, which takes no mask but its own.
        moving?.invoke(Modifier.fillMaxSize().graphicsLayer { translationX = slide.at * slide.width })
        over()
    }
}

@Composable
private fun LikeBlock(status: LikeStatus, onClick: () -> Unit) {
    val tint = LocalTint.current
    val on = status == LikeStatus.LIKE
    val haptics = rememberHaptics()
    val pop by animateFloatAsState(if (on) 1f else .92f, spring(.32f, 500f), label = "like")
    BlockButton(
        if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        stringResource(Res.string.like),
        { haptics.play(if (on) Haptic.ToggleOff else Haptic.ToggleOn); onClick() },
        Modifier.size(54.dp).graphicsLayer { scaleX = pop; scaleY = pop },
        ink = if (on) tint.accent else Color.White,
    )
}

@Composable
private fun LyricLineNow(
    song: Song,
    lyrics: List<LyricLine>?,
    unavailable: Boolean,
    position: PlaybackPosition,
    isPlaying: Boolean,
    durationMs: Long,
    onClick: () -> Unit,
) {
    val on by PlayerSettings.syncedLyrics.collectAsStateWithLifecycle()
    val hidden by PlayerSettings.hideLyricsPreview.collectAsStateWithLifecycle()
    // No line at all for a song without words: an apology is not worth a row.
    if (!on || hidden || unavailable || lyrics.isNullOrEmpty()) return Spacer(Modifier.height(16.dp))
    Box(Modifier.padding(top = 10.dp)) {
        CurrentLyricStrip(
            lines = lyrics,
            trackKey = song.videoId,
            playhead = rememberLyricPlayhead(position),
            isPlaying = isPlaying && position.advancing,
            durationMs = durationMs,
            lyricsUnavailable = false,
            loadingText = "",
            onClick = onClick,
        )
    }
}

@Composable
internal fun Seek(
    song: Song,
    position: PlaybackPosition,
    durationMs: Long,
    isLoading: Boolean,
    locked: Boolean,
    onSeekFraction: (Float) -> Unit,
    onOutput: () -> Unit,
    /** Only the bar, for a look that keeps its times to itself. */
    bare: Boolean = false,
    thickness: Dp = 11.dp,
    /** The times at either end of the bar, on the same line. */
    inline: Boolean = false,
    /** The times under the bar and nothing between them. */
    plainTimes: Boolean = false,
) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val scrub = rememberPlayerScrub(song.videoId, position, durationMs)
    val shown by remember(scrub, durationMs) { derivedStateOf { scrub.shown(position.positionMs, durationMs) } }
    val mixing by PlayerSettings.smartMixInProgress.collectAsStateWithLifecycle()
    val mix by PlayerSettings.smartTransitionWindow.collectAsStateWithLifecycle()
    val whole by PlayerSettings.showTotalDuration.collectAsStateWithLifecycle()
    val left = when {
        // A song brought back from last time has no length until it is played.
        durationMs <= 0 -> ""
        whole -> formatTime(durationMs)
        else -> "-" + formatTime(((1f - shown) * durationMs).toLong())
    }
    val time: @Composable (String, TextAlign) -> Unit = { text, align ->
        Text(text, Modifier.width(50.dp), Color.White.copy(alpha = if (inline || plainTimes) .62f else .8f), style = MaterialTheme.typography.labelLarge, maxLines = 1, textAlign = align)
    }
    val bar: @Composable (Modifier) -> Unit = { room -> Box(room, Alignment.Center) {
        ThinSlider(
            value = shown,
            onValueChange = {
                if (!locked) PlayerPlatform.host.onAutoMixScrubIntent()
                scrub.drag(it)
            },
            onValueChangeFinished = {
                haptics.play(Haptic.Select)
                scrub.release(onSeekFraction)
            },
            mixing = mixing && !scrub.scrubbing,
            transitionWindow = mix?.takeIf { !scrub.scrubbing && it.end > it.start }?.let { it.start..it.end },
            idleHeight = thickness,
            activeHeight = 20.dp,
            activeColor = tint.accent,
            inactiveColor = Color.White.copy(alpha = .17f),
            modifier = Modifier.fillMaxWidth(),
        )
        if (!scrub.scrubbing) SkippedPart(song, durationMs, Modifier.fillMaxWidth().height(thickness).clip(RoundedCornerShape(thickness / 2)))
    } }
    if (inline) return Row(verticalAlignment = Alignment.CenterVertically) {
        time(formatTime((shown * durationMs).toLong()), TextAlign.Start)
        bar(Modifier.weight(1f))
        time(left, TextAlign.End)
    }
    Column {
        bar(Modifier.fillMaxWidth())
        if (plainTimes) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { time(formatTime((shown * durationMs).toLong()), TextAlign.Start); time(left, TextAlign.End) }
        else if (!bare) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Lets the label between them sit in the true middle whatever the times are.
            Text(formatTime((shown * durationMs).toLong()), Modifier.width(54.dp), Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Box(Modifier.weight(1f).padding(horizontal = 4.dp), Alignment.Center) { OutputPill(song, onOutput) }
            Text(
                left, Modifier.width(54.dp), Color.White.copy(alpha = .8f),
                style = MaterialTheme.typography.labelLarge, maxLines = 1, textAlign = TextAlign.End,
            )
        }
    }
}

/** Where the song is heard, as an icon alone: over a picture there is no room for its name. */
@Composable
private fun OutputIcon(onClick: () -> Unit, modifier: Modifier) {
    val haptics = rememberHaptics()
    val device = PlayerPlatform.host.rememberAudioOutputs().firstOrNull { it.isActive }
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    BlockButton(
        if (cast.connectedName != null) Icons.Rounded.Cast else device?.let(::iconFor) ?: Icons.Rounded.Headphones, stringResource(Res.string.audio_output),
        { haptics.play(Haptic.Select); onClick() }, modifier.size(46.dp), Color.Transparent, iconSize = 24.dp,
    )
}

/** What the music comes out of, by its name, and the way to change it. */
@Composable
private fun OutputPill(song: Song, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val device = PlayerPlatform.host.rememberAudioOutputs().firstOrNull { it.isActive }
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val name = cast.connectedName ?: device?.let { outputLabel(it, null) } ?: stringResource(Res.string.this_phone)
    Row(
        Modifier.tap(stringResource(Res.string.audio_output), onClick = { haptics.play(Haptic.Select); onClick() }).height(38.dp).raised(RoundedCornerShape(19.dp), Color.White.copy(alpha = .14f)).padding(start = 11.dp, end = 14.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        Icon(if (cast.connectedName != null) Icons.Rounded.Cast else device?.let(::iconFor) ?: Icons.Rounded.Headphones, stringResource(Res.string.audio_output), Modifier.size(20.dp), LocalTint.current.accent)
        // A maker's name in front of a long one says nothing the rest doesn't.
        Text(if (name.length > 18 && ' ' in name) name.substringAfter(' ') else name, Modifier.padding(start = 7.dp).weight(1f, false), Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PlaybackQualityLabel(song, Modifier.padding(start = 6.dp))
    }
}

/** Play is the whole width it can get; the skips are blocks either side. */
@Composable
internal fun Transport(
    isPlaying: Boolean,
    isLoading: Boolean,
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    /** One round button and two bare skips, for the look that wants a familiar player. */
    plain: Boolean = false,
) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    if (plain) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            BlockButton(Icons.Rounded.SkipPrevious, stringResource(Res.string.widget_previous), { haptics.play(Haptic.SkipPrevious); onPrevious() }, Modifier.size(68.dp), Color.Transparent, iconSize = 46.dp, enabled = canPrevious)
            PlayButton(isPlaying, isLoading, Modifier.size(80.dp), CircleShape) { haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() }
            BlockButton(Icons.Rounded.SkipNext, stringResource(Res.string.widget_next), { haptics.play(Haptic.SkipNext); onNext() }, Modifier.size(68.dp), Color.Transparent, iconSize = 46.dp, enabled = canNext)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        BlockButton(
            Icons.Rounded.SkipPrevious, stringResource(Res.string.widget_previous), { haptics.play(Haptic.SkipPrevious); onPrevious() },
            Modifier.size(82.dp, 76.dp), iconSize = 38.dp, shape = RoundedCornerShape(28.dp), enabled = canPrevious,
        )
        // Rounder at rest, squarer while it plays: the state is in the shape as well as the glyph.
        val corner by animateDpAsState(if (isPlaying) 26.dp else 38.dp, spring(.6f, 420f), label = "play corner")
        PlayButton(isPlaying, isLoading, Modifier.weight(1f).height(76.dp), RoundedCornerShape(corner)) { haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() }
        BlockButton(
            Icons.Rounded.SkipNext, stringResource(Res.string.widget_next), { haptics.play(Haptic.SkipNext); onNext() },
            Modifier.size(82.dp, 76.dp), iconSize = 38.dp, shape = RoundedCornerShape(28.dp), enabled = canNext,
        )
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean, isLoading: Boolean, modifier: Modifier, shape: Shape, fill: Color = LocalTint.current.accent, onClick: () -> Unit) {
    val tint = LocalTint.current
    Box(modifier.tap(onClick = onClick).raised(shape, fill), Alignment.Center) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(32.dp), tint.deep, 4.dp)
        } else {
            PlayGlyph(isPlaying, stringResource(if (isPlaying) Res.string.pause else Res.string.play), Modifier.size(46.dp), tint.deep)
        }
    }
}

@Composable
private fun PanePill(icon: ImageVector, label: String, on: Boolean, still: Color, modifier: Modifier, onClick: () -> Unit) {
    val tint = LocalTint.current
    val fill by animateColorAsState(if (on) tint.accent else still, label = "pill")
    val ink by animateColorAsState(if (on) tint.deep else Color.White, label = "pill ink")
    Row(
        modifier.tap(onClick = onClick).height(52.dp).raised(RoundedCornerShape(22.dp), fill).padding(horizontal = 5.dp),
        Arrangement.Center,
        Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), ink)
        FitText(label, Modifier.padding(start = 5.dp), ink, MaterialTheme.typography.titleSmall)
    }
}
