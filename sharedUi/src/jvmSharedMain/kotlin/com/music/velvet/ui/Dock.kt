package com.music.velvet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.now_playing
import com.music.bitchord.sharedui.resources.pause
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import org.jetbrains.compose.resources.stringResource

/** One of the dock's places. [id] is whatever the caller calls that place. */
data class DockTab(val id: Int, val label: String, val icon: ImageVector)

/**
 * The song and the way round the app, as one object at the foot of the screen:
 * what is playing above, its progress as the seam, the places below.
 */
@Composable
fun Dock(
    tabs: List<DockTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onReselect: () -> Unit,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    /** Read while drawing only. */
    progress: () -> Float,
    onPlayPause: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    /** Swipe up to open and sideways to skip, from the host. */
    gestures: Modifier = Modifier,
    /** Null draws the dock solid, for phones or people that would rather not blur. */
    haze: HazeState? = null,
) {
    val tint = LocalTint.current
    val shape = RoundedCornerShape(32.dp)
    // Kept after the song goes, so the bar closes over it rather than over a hole.
    var last by remember { mutableStateOf(song) }
    if (song != null) last = song
    Column(
        modifier
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (haze == null) {
                    Modifier.background(if (Style.worn == Shade.BLACK) Color.Black else MaterialTheme.colorScheme.surfaceVariant)
                } else {
                    Modifier.hazeEffect(
                        haze,
                        HazeStyle(
                            backgroundColor = tint.deep,
                            tint = HazeTint(tint.mid.copy(alpha = .66f)),
                            blurRadius = 28.dp,
                            noiseFactor = 0f,
                        ),
                    )
                },
            )
            .border(1.dp, Color.White.copy(alpha = .09f), shape),
    ) {
        AnimatedVisibility(
            song != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            last?.let { NowBar(it, isPlaying, isLoading, progress, onPlayPause, onExpand, gestures) }
        }
        Row(
            Modifier.fillMaxWidth().padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEach { tab ->
                val on = tab.id == selected
                // The chosen place takes the room its name needs.
                val share by animateFloatAsState(if (on) 1.7f else 1f, Calm, label = "tab")
                Place(tab, on, Modifier.weight(share)) { if (on) onReselect() else onSelect(tab.id) }
            }
        }
    }
}

@Composable
private fun Place(tab: DockTab, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint = LocalTint.current
    val fill by animateColorAsState(if (on) tint.accent else Color.Transparent, label = "tab fill")
    val ink by animateColorAsState(if (on) tint.deep else Color.White.copy(alpha = .8f), label = "tab ink")
    Row(
        modifier
            .tap(onClick = onClick)
            .clip(RoundedCornerShape(26.dp))
            .background(fill)
            .height(50.dp)
            .semantics { selected = on; contentDescription = tab.label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, null, Modifier.size(26.dp), tint = ink)
        AnimatedVisibility(on) {
            Text(
                tab.label,
                Modifier.padding(start = 8.dp),
                color = ink,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun NowBar(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    progress: () -> Float,
    onPlayPause: () -> Unit,
    onExpand: () -> Unit,
    gestures: Modifier,
) {
    val tint = LocalTint.current
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .then(gestures)
                .tap(stringResource(Res.string.now_playing), onClick = onExpand)
                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Crossfade(rememberRemoteArtworkUrl(song), label = "cover") { url ->
                Cover(url, 160, Modifier.size(50.dp), RoundedCornerShape(18.dp))
            }
            Turn(song, Modifier.weight(1f).padding(horizontal = 12.dp)) { now -> Column(Modifier.fillMaxWidth()) {
                Text(
                    now.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    now.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint.accent.copy(alpha = .85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } }
            if (isLoading) {
                Box(Modifier.size(width = 60.dp, height = 46.dp), Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), tint.accent, 3.dp)
                }
            } else {
                Box(
                    Modifier.size(width = 60.dp, height = 46.dp).tap(onClick = onPlayPause).raised(RoundedCornerShape(22.dp), Color.White.copy(alpha = .12f)),
                    Alignment.Center,
                ) { PlayGlyph(isPlaying, stringResource(if (isPlaying) Res.string.pause else Res.string.play), Modifier.size(28.dp), Color.White) }
            }
        }
        Spacer(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(3.dp).drawBehind {
                val y = size.height / 2
                val at = progress().coerceIn(0f, 1f) * size.width
                drawLine(Color.White.copy(alpha = .14f), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                if (at > 0f) drawLine(tint.accent, Offset(0f, y), Offset(at, y), size.height, StrokeCap.Round)
            },
        )
    }
}
