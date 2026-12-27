package com.music.velvet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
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
        Places(tabs, selected, onSelect, onReselect)
    }
}

/** How much wider the chosen place is than the others, for the room its name needs. */
private const val WIDER = .7f

/** Where the capsule is, counted in places: 1.5 is halfway from the second to the third. */
private class Capsule(private val count: Int) {
    /** Left edge and width of place [i], out of [room], while the capsule is at [at]. */
    fun span(i: Int, at: Float, room: Float, gap: Float): Pair<Float, Float> {
        val unit = (room - gap * (count - 1)) / (count + WIDER)
        fun wide(n: Int) = unit * (1f + WIDER * (1f - kotlin.math.abs(n - at)).coerceIn(0f, 1f))
        return (0 until i).sumOf { (wide(it) + gap).toDouble() }.toFloat() to wide(i)
    }

    /** Left and right edge of the capsule itself. */
    fun edges(at: Float, room: Float, gap: Float): Pair<Float, Float> {
        val near = at.toInt().coerceIn(0, count - 1); val far = (near + 1).coerceAtMost(count - 1); val part = at - near
        val (left, wide) = span(near, at, room, gap); val (left2, wide2) = span(far, at, room, gap)
        return (left + (left2 - left) * part) to (left + wide + (left2 + wide2 - left - wide) * part)
    }
}

/**
 * The places, and the capsule that lights the one that is open. A tap on a
 * place sends it there; held, it comes along under the finger and opens
 * whichever place it is let go on.
 */
@Composable
private fun Places(tabs: List<DockTab>, selected: Int, onSelect: (Int) -> Unit, onReselect: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val chosen = tabs.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val capsule = remember(tabs.size) { Capsule(tabs.size) }
    val head = remember { Animatable(chosen.toFloat()) }
    // The back of it comes after the front, so that it stretches as it goes, and gathers itself again.
    val tail by animateFloatAsState(head.value, spring(.78f, 420f), label = "tail")
    var held by remember { mutableStateOf(false) }
    val grown by animateFloatAsState(if (held) 1f else 0f, spring(.6f, 500f), label = "held")
    LaunchedEffect(chosen, held) { if (!held) head.animateTo(chosen.toFloat(), spring(.82f, 380f)) }
    val lit by remember { derivedStateOf { head.value.roundToInt() } }
    val select by rememberUpdatedState(onSelect)
    val now by rememberUpdatedState(chosen)
    val places by rememberUpdatedState(tabs)
    val gap = 4.dp
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Layout(
        { tabs.forEachIndexed { i, tab -> Place(tab, i == lit) { if (tab.id == selected) onReselect() else onSelect(tab.id) } } },
        Modifier.fillMaxWidth().padding(6.dp)
            .drawBehind {
                val between = gap.toPx()
                val (l1, r1) = capsule.edges(head.value.coerceIn(0f, tabs.size - 1f), size.width, between)
                val (l2, r2) = capsule.edges(tail.coerceIn(0f, tabs.size - 1f), size.width, between)
                val out = 4.dp.toPx() * grown
                val left = minOf(l1, l2) - out; val right = maxOf(r1, r2) + out
                // What it gains in length it gives up in height.
                val thin = (kotlin.math.abs(l1 - l2) / size.width * size.height * .55f).coerceAtMost(size.height * .18f)
                val top = -out + thin / 2; val high = size.height + out * 2 - thin
                val x = if (mirrored) size.width - right else left
                drawRoundRect(tint.accent, Offset(x, top), Size(right - left, high), CornerRadius(26.dp.toPx() + out))
                if (grown > 0f) drawRoundRect(Color.White.copy(alpha = .5f * grown.coerceIn(0f, 1f)), Offset(x, top), Size(right - left, high), CornerRadius(26.dp.toPx() + out), style = Stroke(1.5.dp.toPx()))
            }
            .pointerInput(capsule, mirrored) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    fun along(x: Float) = if (mirrored) size.width - x else x
                    val from = along(down.position.x)
                    val (left, right) = capsule.edges(head.value.coerceIn(0f, tabs.size - 1f), size.width.toFloat(), gap.toPx())
                    if (from !in left..right) return@awaitEachGesture
                    // Taken hold of by holding it, or by moving off with it at once.
                    var lifted = false
                    withTimeoutOrNull(HOLD_MS) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) { lifted = true; break }
                            if (kotlin.math.abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) break
                            if (kotlin.math.abs(change.position.y - down.position.y) > viewConfiguration.touchSlop * 2) { lifted = true; break }
                        }
                    }
                    if (lifted) return@awaitEachGesture
                    held = true
                    haptics.play(Haptic.Tap)
                    val unit = (size.width - gap.toPx() * (tabs.size - 1)) / (tabs.size + WIDER) + gap.toPx()
                    val start = head.value
                    var over = start.roundToInt()
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            // Kept from the places under it: letting go is not a tap on one.
                            change.consume()
                            if (!change.pressed) break
                            val at = (start + (along(change.position.x) - from) / unit).coerceIn(0f, tabs.size - 1f)
                            scope.launch { head.snapTo(at) }
                            val near = at.roundToInt()
                            if (near != over) { over = near; haptics.play(Haptic.Tick) }
                        }
                        if (over != now) { haptics.play(Haptic.Select); places.getOrNull(over)?.let { select(it.id) } }
                    } finally { held = false }
                }
            },
    ) { measurables, constraints ->
        val room = constraints.maxWidth.toFloat(); val between = gap.toPx()
        val at = head.value.coerceIn(0f, tabs.size - 1f)
        val spans = measurables.indices.map { capsule.span(it, at, room, between) }
        val placed = measurables.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(spans[i].second.roundToInt().coerceAtLeast(0))) }
        layout(constraints.maxWidth, placed.maxOfOrNull { it.height } ?: 0) { placed.forEachIndexed { i, p -> p.placeRelative(spans[i].first.roundToInt(), 0) } }
    }
}

private const val HOLD_MS = 170L

@Composable
private fun Place(tab: DockTab, on: Boolean, onClick: () -> Unit) {
    val tint = LocalTint.current
    val ink by animateColorAsState(if (on) tint.deep else Color.White.copy(alpha = .8f), label = "tab ink")
    Row(
        Modifier
            .tap(onClick = onClick)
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
