package com.music.velvet.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.formatTime
import com.music.velvet.Loop
import com.music.velvet.Take
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.sin

// ---- Other versions ----

@Composable
private fun Take.name(): String = when (kind) {
    Take.Kind.COVER -> song.artist
    Take.Kind.ORIGINAL -> stringResource(Res.string.take_original)
    Take.Kind.ACOUSTIC -> note.ifEmpty { stringResource(Res.string.take_acoustic) }
    Take.Kind.LIVE -> note.ifEmpty { stringResource(Res.string.take_live) }
    Take.Kind.REMASTER -> stringResource(Res.string.take_remaster)
    Take.Kind.REMIX -> note.ifEmpty { stringResource(Res.string.take_remix) }
}

/** Every recording there is of one song. A tap changes the one that plays. */
@Composable
fun TakesPage(
    /** Null until any are found. */
    takes: List<Take>?,
    waiting: Boolean,
    current: Song?,
    isPlaying: Boolean,
    title: String,
    /** Whether the one playing now is what is always to be played. */
    always: Boolean,
    onAlways: (Boolean) -> Unit,
    contentPadding: PaddingValues,
    onPlay: (Take) -> Unit,
) {
    val tint = LocalTint.current
    var chosen by rememberSaveable { mutableStateOf<Take.Kind?>(null) }
    Box(Modifier.fillMaxSize()) {
        val there = takes.orEmpty()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding() + 104.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(8.dp)) {
                    Pill(stringResource(Res.string.take_all), chosen == null) { chosen = null }
                    for ((kind, name) in listOf(Take.Kind.LIVE to Res.string.take_live, Take.Kind.ACOUSTIC to Res.string.take_acoustic, Take.Kind.REMIX to Res.string.take_remix, Take.Kind.COVER to Res.string.take_covers)) {
                        if (there.any { it.kind == kind }) Pill(stringResource(name), chosen == kind) { chosen = if (chosen == kind) null else kind }
                    }
                }
            }
            val shown = there.filter { chosen == null || it.kind == chosen }
            val own = shown.filter { it.kind != Take.Kind.COVER }
            val others = shown.filter { it.kind == Take.Kind.COVER }
            item { Spacer(Modifier.height(10.dp)) }
            items(own, key = { it.song.videoId }) { TakeRow(it, it.song.videoId == current?.videoId, isPlaying) { onPlay(it) } }
            if (others.isNotEmpty()) item { Text(stringResource(Res.string.take_others), Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 22.dp, bottom = 6.dp), Color.White, style = MaterialTheme.typography.titleLarge) }
            items(others, key = { it.song.videoId }) { TakeRow(it, it.song.videoId == current?.videoId, isPlaying) { onPlay(it) } }
            if (waiting) item { Box(Modifier.fillMaxWidth().padding(vertical = 34.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(34.dp), tint.accent, 4.dp) } }
            else if (there.size <= 1) item { Text(stringResource(Res.string.take_none), Modifier.padding(horizontal = PAGE_GUTTER, vertical = 26.dp), Color.White.copy(alpha = .74f), style = MaterialTheme.typography.titleMedium) }
        }
        if (there.size > 1 && there.any { it.song.videoId == current?.videoId }) Row(
            Modifier.align(Alignment.BottomCenter).padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = contentPadding.calculateBottomPadding() + 8.dp).fillMaxWidth().raised(RoundedCornerShape(30.dp), tint.lift).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(Res.string.take_always), color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.take_always_detail, title), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Flip(always, onAlways)
        }
    }
}

@Composable
private fun TakeRow(take: Take, on: Boolean, isPlaying: Boolean, onClick: () -> Unit) {
    val tint = LocalTint.current
    val ink = if (on) tint.deep else Color.White
    Row(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER - 10.dp, vertical = 2.dp).tap(onClick = onClick)
            .then(if (on) Modifier.raised(RoundedCornerShape(30.dp), tint.accent) else Modifier).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(take.song.thumbnailUrl, 200, Modifier.size(62.dp), RoundedCornerShape(21.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(take.name(), color = ink, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(if (take.kind == Take.Kind.COVER) take.song.title else take.song.artist, take.song.durationText).joinToString(", "), color = ink.copy(alpha = .76f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(50.dp).clip(RoundedCornerShape(20.dp)).background(if (on) Color.Transparent else Color.White.copy(alpha = .12f)), Alignment.Center) { PlayGlyph(on && isPlaying, null, Modifier.size(26.dp), ink) }
    }
}

// ---- A part, again and again ----

/** [loop] of the song playing, with a grip at each end of it. */
@Composable
fun LoopPage(
    song: Song,
    loop: Loop,
    playing: Boolean,
    positionMs: () -> Long,
    lengthMs: Long,
    heat: List<Float>,
    /** The words sung in it. */
    words: List<String>,
    speed: Float,
    onSpeed: (Float) -> Unit,
    onStart: (Long) -> Unit,
    onEnd: (Long) -> Unit,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onAgain: () -> Unit,
    onHere: () -> Unit,
) = Dressed(song.thumbnailUrl) {
    val tint = LocalTint.current
    BoxWithConstraints(Modifier.fillMaxSize().background(tint.deep)) {
        Cover(song.thumbnailUrl, 1080, Modifier.fillMaxWidth().height(maxHeight * .5f).underBar(song.thumbnailUrl).melt(.4f), RectangleShape)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 22.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                BlockButton(Icons.Rounded.Close, stringResource(Res.string.close), onClose, Modifier.size(50.dp), tint.deep.copy(alpha = .6f), iconSize = 26.dp, shape = RoundedCornerShape(20.dp))
                if (loop.times > 0) Text(if (loop.times == 1) stringResource(Res.string.loop_once) else stringResource(Res.string.loop_times, loop.times), Modifier.clip(RoundedCornerShape(20.dp)).background(tint.deep.copy(alpha = .6f)).padding(horizontal = 18.dp, vertical = 13.dp), Color.White, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(Res.string.loop_label), color = tint.accent, style = MaterialTheme.typography.titleSmall)
            Text(song.title, color = Color.White, style = MaterialTheme.typography.displaySmall.roomFor(song.title), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (words.isNotEmpty()) Row(Modifier.padding(top = 14.dp)) {
                Box(Modifier.width(4.dp).height((words.size.coerceAtMost(3) * 28).dp).clip(RoundedCornerShape(2.dp)).background(tint.accent))
                Column(Modifier.padding(start = 14.dp)) { for (line in words.take(3)) Text(line, Modifier.height(28.dp), Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Wave(song.videoId, loop, positionMs, lengthMs, heat, onStart, onEnd, Modifier.padding(top = 18.dp).fillMaxWidth().height(136.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.loop_from, formatTime(loop.startMs), formatTime(loop.endMs)), Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.loop_long, ((loop.endMs - loop.startMs + 500) / 1000).toInt()), color = tint.accent, style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                for ((at, name) in listOf(.7f to Res.string.loop_slow, .85f to Res.string.loop_bit_slow, 1f to Res.string.loop_normal)) {
                    val on = abs(at - speed) < .01f
                    Box(Modifier.weight(1f).tap { onSpeed(at) }.raised(RoundedCornerShape(22.dp), if (on) tint.accent else Color.White.copy(alpha = .12f)).height(54.dp), Alignment.Center) { Text(stringResource(name), color = if (on) tint.deep else Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                Side(stringResource(Res.string.loop_again), Modifier.weight(1f), onAgain)
                Box(Modifier.weight(1.5f).tap(onClick = onPlayPause).raised(RoundedCornerShape(32.dp), tint.accent).height(76.dp), Alignment.Center) { PlayGlyph(playing, stringResource(if (playing) Res.string.pause else Res.string.play), Modifier.size(38.dp), tint.deep) }
                Side(stringResource(Res.string.loop_here), Modifier.weight(1f), onHere)
            }
        }
    }
}

@Composable
private fun Side(label: String, modifier: Modifier, onClick: () -> Unit) = Box(modifier.tap(onClick = onClick).raised(RoundedCornerShape(28.dp), Color.White.copy(alpha = .12f)).height(76.dp).padding(horizontal = 8.dp), Alignment.Center) {
    Text(label, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

/** How much of the song the wave shows: enough round the part to move its ends, and near enough to place them by hand. */
private const val VIEW = 60_000L

@Composable
private fun Wave(seed: String, loop: Loop, positionMs: () -> Long, lengthMs: Long, heat: List<Float>, onStart: (Long) -> Unit, onEnd: (Long) -> Unit, modifier: Modifier) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val long = lengthMs.coerceAtLeast(loop.endMs)
    var held by remember { mutableIntStateOf(0) }
    // It stands still while an end is held, and gathers itself round the part when that is let go.
    val span = (loop.endMs - loop.startMs).let { (it * 2.2f).toLong().coerceIn(minOf(VIEW, long), long) }
    val middle = ((loop.startMs + loop.endMs) / 2).coerceIn(span / 2, (long - span / 2).coerceAtLeast(span / 2))
    var frozen by remember { mutableStateOf(0f to 0f) }
    val from by animateFloatAsState((middle - span / 2).toFloat(), spring(1f, 260f), label = "from")
    val wide by animateFloatAsState(span.toFloat(), spring(1f, 260f), label = "wide")
    val left = if (held != 0) frozen.first else from
    val room = if (held != 0) frozen.second else wide
    val now by rememberUpdatedState(loop); val start by rememberUpdatedState(onStart); val end by rememberUpdatedState(onEnd)
    val view by rememberUpdatedState(left to room)
    fun tall(ms: Float): Float {
        val i = ms / 900f
        val hot = if (heat.size < 8) .5f else heat[(ms / long * heat.size).toInt().coerceIn(heat.indices)]
        return (.2f + .5f * abs(sin((i.toInt() + seed.hashCode() % 97) * 1.9f) * sin(i.toInt() * .53f + 1f)) + .3f * hot).coerceIn(.08f, 1f)
    }
    Spacer(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val (l, r) = view
                fun x(ms: Long) = (ms - l) / r * size.width
                val near = if (abs(down.position.x - x(now.startMs)) <= abs(down.position.x - x(now.endMs))) 1 else 2
                if (abs(down.position.x - x(if (near == 1) now.startMs else now.endMs)) > 48.dp.toPx()) return@awaitEachGesture
                frozen = l to r; held = near
                haptics.play(Haptic.Tap); down.consume()
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        val ms = (l + change.position.x.coerceIn(0f, size.width.toFloat()) / size.width * r).toLong()
                        if (near == 1) start(ms) else end(ms)
                    }
                } finally { held = 0; haptics.play(Haptic.Select) }
            }
        }.drawBehind {
            val step = 900f; val each = size.width / (room / step)
            val bar = each * .58f
            var i = (left / step).toInt()
            while (i * step < left + room && i * step < long) {
                val ms = i * step; val x = (ms - left) / room * size.width
                val high = size.height * .82f * tall(ms)
                val inside = ms >= loop.startMs - step / 2 && ms <= loop.endMs
                val colour = if (!inside) Color.White.copy(alpha = .22f) else if (ms <= positionMs()) tint.accent else tint.accent.copy(alpha = .5f)
                drawRoundRect(colour, Offset(x, (size.height - high) / 2), Size(bar, high), CornerRadius(bar / 2))
                i++
            }
            for ((which, ms) in listOf(1 to loop.startMs, 2 to loop.endMs)) {
                val x = (ms - left) / room * size.width
                val thick = 5.dp.toPx(); val knob = (if (held == which) 32 else 26).dp.toPx()
                drawRoundRect(Color.White, Offset(x - thick / 2, 0f), Size(thick, size.height), CornerRadius(thick / 2))
                drawRoundRect(Color.White, Offset(x - knob / 2, size.height / 2 - knob * .65f), Size(knob, knob * 1.3f), CornerRadius(knob / 2))
            }
        },
    )
}
