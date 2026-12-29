package com.music.velvet.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.close_player
import com.music.bitchord.sharedui.resources.like
import com.music.bitchord.sharedui.resources.more
import com.music.bitchord.sharedui.resources.open_lyrics
import com.music.bitchord.sharedui.resources.playing_from_short
import com.music.bitchord.sharedui.resources.queue
import com.music.bitchord.sharedui.resources.up_next
import com.music.bitchord.sharedui.resources.widget_next
import com.music.bitchord.sharedui.resources.widget_previous
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.ArtistCreditsMarquee
import com.music.bitchord.ui.player.PlayerSettings
import com.music.bitchord.ui.player.artistCredits
import com.music.bitchord.ui.player.rememberLyricClock
import com.music.bitchord.ui.player.rememberLyricPlayhead
import com.music.bitchord.playback.PlaybackPosition
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// The two bare players. Quiet is the cover, the name, one line and one row of
// buttons. Print stands Play beside the name, with the song's words on a card
// at the foot of the phone.

internal val Look.clean get() = this == Look.QUIET || this == Look.PRINT

private val SOFT = Color.White.copy(alpha = .62f)

/** Nearly black, with the cover's colour only a glow behind it. */
internal fun Modifier.cleanPage(look: Look, tint: Tint): Modifier = composed {
    val mid = animateColorAsState(lerp(tint.mid, Color.Black, .12f), tween(700), label = "glow")
    val deep = animateColorAsState(lerp(tint.deep, Color.Black, .55f), tween(700), label = "page")
    drawBehind {
        drawRect(deep.value)
        if (look == Look.QUIET) drawRect(Brush.radialGradient(0f to mid.value, .55f to mid.value.copy(alpha = .3f), 1f to Color.Transparent, center = Offset(size.width / 2, size.height * .26f), radius = size.width * 1.25f))
        else drawRect(Brush.verticalGradient(0f to mid.value.copy(alpha = .62f), .62f to Color.Transparent))
    }
}

@Composable
private fun Bare(icon: ImageVector, label: String, size: Dp, ink: Color = Color.White, enabled: Boolean = true, onClick: () -> Unit) =
    Box(Modifier.size(maxOf(size, 48.dp)).tap(enabled = enabled, onClick = onClick), Alignment.Center) {
        Icon(icon, label, Modifier.size(size), if (enabled) ink else ink.copy(alpha = .3f))
    }

/** What stands along the top: a way out and the menu, or where the song is playing from and the menu. */
@Composable
internal fun CleanTop(look: Look, song: Song, onClose: () -> Unit, onSource: () -> Unit, onMenu: () -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        if (look == Look.QUIET) {
            Bare(Icons.Rounded.KeyboardArrowDown, stringResource(Res.string.close_player), 34.dp, SOFT, onClick = onClose)
        } else {
            Column(Modifier.weight(1f).tap(onClick = onSource).padding(start = 12.dp)) {
                Text(stringResource(Res.string.playing_from_short), color = SOFT, style = MaterialTheme.typography.bodyMedium)
                Text(
                    song.radioName ?: song.playbackSource ?: song.albumName ?: stringResource(Res.string.queue), color = Color.White,
                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Bare(Icons.Rounded.MoreHoriz, stringResource(Res.string.more), 29.dp, SOFT, onClick = onMenu)
    }
}

/** The printed cover: cut square at its foot, where the song's own line runs under it. */
@Composable
internal fun Printed(art: String?, isPlaying: Boolean, side: Dp) {
    val light by animateFloatAsState(if (isPlaying) 1f else .72f, tween(420), label = "paused")
    val shape = RoundedCornerShape(26.dp, 26.dp, 8.dp, 8.dp)
    Cover(art, 1080, Modifier.size(side).shadow(22.dp, shape).graphicsLayer { alpha = light }, shape)
}

@Composable
internal fun CleanTitle(
    look: Look,
    song: Song,
    canLike: Boolean,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    onOpenArtist: (String?, String) -> Unit,
    /** Stands at the end of the line in Print. */
    play: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Turn(song, Modifier.weight(1f).padding(end = 14.dp)) { now ->
            Column {
                Text(now.title, color = Color.White, style = MaterialTheme.typography.headlineLarge.roomFor(now.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                ArtistCreditsMarquee(
                    now.artist, credits = remember(now.artist, now.artists, now.artistId) { artistCredits(now.artist, now.artists, now.artistId) },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = MaterialTheme.typography.bodyLarge.fontWeight), color = SOFT, onOpenArtist = onOpenArtist,
                )
            }
        }
        if (look == Look.PRINT) play() else if (canLike) BareHeart(likeStatus, onToggleLike)
    }
}

@Composable
private fun BareHeart(status: LikeStatus, onToggle: () -> Unit) {
    val haptics = rememberHaptics()
    val on = status == LikeStatus.LIKE
    Bare(if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(Res.string.like), 29.dp, if (on) LocalTint.current.accent else SOFT) {
        haptics.play(if (on) Haptic.ToggleOff else Haptic.ToggleOn); onToggle()
    }
}

/** Film's song: one small line of it, for the picture to have the rest. */
@Composable
internal fun FilmTitle(song: Song, canLike: Boolean, likeStatus: LikeStatus, onToggleLike: () -> Unit, onOpenArtist: (String?, String) -> Unit, onMenu: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Turn(song, Modifier.weight(1f).padding(end = 10.dp)) { now ->
            Column {
                Text(now.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ArtistCreditsMarquee(
                    now.artist, credits = remember(now.artist, now.artists, now.artistId) { artistCredits(now.artist, now.artists, now.artistId) },
                    style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = .78f), onOpenArtist = onOpenArtist,
                )
            }
        }
        if (canLike) BareHeart(likeStatus, onToggleLike)
        Bare(Icons.Rounded.MoreHoriz, stringResource(Res.string.more), 27.dp, SOFT, onClick = onMenu)
    }
}

/** The one row of Quiet, and of Print while its words or its queue are open. */
@Composable
internal fun OneRow(
    pane: Pane,
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPane: (Pane) -> Unit,
    play: @Composable () -> Unit,
) {
    val lit = LocalTint.current.accent
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Bare(Icons.Rounded.Lyrics, stringResource(Res.string.open_lyrics), 27.dp, if (pane == Pane.LYRICS) lit else SOFT) { onPane(Pane.LYRICS) }
        Bare(Icons.Rounded.SkipPrevious, stringResource(Res.string.widget_previous), 46.dp, enabled = canPrevious, onClick = onPrevious)
        play()
        Bare(Icons.Rounded.SkipNext, stringResource(Res.string.widget_next), 46.dp, enabled = canNext, onClick = onNext)
        Bare(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(Res.string.up_next), 29.dp, if (pane == Pane.QUEUE) lit else SOFT) { onPane(Pane.QUEUE) }
    }
}

/** The skips to one side and the rest to the other: Play is up by the name. */
@Composable
internal fun PrintRow(
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    canLike: Boolean,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    onQueue: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Bare(Icons.Rounded.SkipPrevious, stringResource(Res.string.widget_previous), 46.dp, enabled = canPrevious, onClick = onPrevious)
        Spacer(Modifier.width(24.dp))
        Bare(Icons.Rounded.SkipNext, stringResource(Res.string.widget_next), 46.dp, enabled = canNext, onClick = onNext)
        Spacer(Modifier.weight(1f))
        if (canLike) BareHeart(likeStatus, onToggleLike)
        Spacer(Modifier.width(12.dp))
        Bare(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(Res.string.up_next), 29.dp, SOFT, onClick = onQueue)
    }
}

/**
 * The words being sung and the two lines after them, on a card that is pulled
 * up into the whole song. A song without words has what plays next on it.
 */
@Composable
internal fun WordsCard(
    song: Song,
    next: Song?,
    lyrics: List<LyricLine>?,
    position: PlaybackPosition,
    isPlaying: Boolean,
    onWords: () -> Unit,
    onQueue: () -> Unit,
) {
    val tint = LocalTint.current
    val wanted by PlayerSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lines = lyrics.orEmpty().filter { it.text.isNotBlank() }
    val words = wanted && lines.isNotEmpty()
    val open = if (words) onWords else onQueue
    val fill by animateColorAsState(lerp(tint.lift, tint.mid, .25f), tween(700), label = "card")
    val lift = remember { Glide(0f) }
    val scope = rememberCoroutineScope()
    val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        Modifier.offset { IntOffset(0, (lift.at * .5f).roundToInt()) }.fillMaxWidth().height(138.dp + foot + 40.dp).offset(y = 40.dp)
            .draggable(
                rememberDraggableState { lift.drag((lift.at + it).coerceIn(-160f, 0f)) }, Orientation.Vertical,
                onDragStopped = { speed -> if (speed < -500f || lift.at < -90f) open(); lift.run(scope) { to(0f, Calm) } },
            )
            .tap(onClick = open).clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)).background(fill).padding(horizontal = 24.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 11.dp).size(44.dp, 4.dp).clip(CircleShape).background(Color.White.copy(alpha = .28f)))
        if (words) {
            val clock = rememberLyricClock(song.videoId, rememberLyricPlayhead(position), isPlaying && position.advancing)
            val at by remember(lines) { derivedStateOf { lines.indexOfLast { it.timeMs <= clock.longValue }.coerceAtLeast(0) } }
            AnimatedContent(at, transitionSpec = {
                (fadeIn(tween(300, 60)) + slideInVertically(tween(420)) { it / 5 }) togetherWith (fadeOut(tween(180)) + slideOutVertically(tween(420)) { -it / 5 }) using SizeTransform(clip = false)
            }, label = "words") { now ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 0..2) Text(
                        lines.getOrNull(now + i)?.text.orEmpty(), color = Color.White.copy(alpha = if (i == 0) 1f else .42f),
                        style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Text(stringResource(Res.string.up_next), color = tint.accent, style = MaterialTheme.typography.titleSmall)
            Text(next?.title ?: "—", Modifier.padding(top = 3.dp), Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(next?.artist.orEmpty(), color = Color.White.copy(alpha = .6f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
