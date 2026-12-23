package com.music.velvet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.player.PlayerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Something that follows a finger and then settles by itself. The finger's
 * moves are taken there and then: handed to a coroutine instead, the last of
 * them could land after the finger had gone, stop the way back and leave a
 * cover stuck half off the screen.
 */
internal class Glide(from: Float) {
    var at by mutableFloatStateOf(from)
        private set
    private var run: Job? = null

    fun drag(to: Float) { run?.cancel(); at = to }

    /** Runs [steps], which move it with [to], until done or caught by a finger or by a newer run. */
    fun run(scope: CoroutineScope, steps: suspend Glide.() -> Unit) { run?.cancel(); run = scope.launch { steps() } }

    suspend fun to(target: Float, spec: AnimationSpec<Float>, velocity: Float = 0f) = animate(at, target, velocity, spec) { v, _ -> at = v }
}

/**
 * Where the cover is under a finger carrying it off, in widths of itself. Made
 * anew with each song, so its first frame is already in place.
 */
internal class Slide(from: Float, private val before: Before) {
    val glide = Glide(from)
    val at get() = glide.at
    var width by mutableFloatStateOf(1f)
    internal class Before(var index: Int, var id: String) { var swiped = 0 }
    fun swiped(way: Int) { before.swiped = way }
}

/** [neighbours]: whether the songs either side are drawn too, and so already in place when a swipe ends. */
@Composable
internal fun rememberSlide(song: Song, queueIndex: Int, neighbours: Boolean): Slide {
    val before = remember { Slide.Before(queueIndex, song.videoId) }
    val slide = remember(song.videoId) {
        val from = when {
            before.id == song.videoId -> 0f
            before.swiped != 0 -> if (neighbours) 0f else before.swiped.toFloat()
            queueIndex < before.index -> -1f
            else -> 1f
        }
        Slide(from, before)
    }
    SideEffect {
        before.index = queueIndex
        if (before.id != song.videoId) { before.id = song.videoId; before.swiped = 0 }
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(slide) { if (slide.at != 0f) slide.glide.run(scope) { to(0f, Calm) } }
    return slide
}

/** Swiped aside for the next song or the one before. */
internal fun Modifier.skips(
    slide: Slide,
    enabled: Boolean,
    locked: Boolean,
    canNext: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    /** Whether Previous would only start this song again: the cover comes back then. */
    previousRestarts: () -> Boolean,
    onBlocked: () -> Unit,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    onSizeChanged { slide.width = it.width.toFloat().coerceAtLeast(1f) }.draggable(
        rememberDraggableState { delta ->
            if (locked) return@rememberDraggableState
            // Pulls back when there is nothing that way, so it never looks as though there was.
            val give = if (slide.at < 0f && !canNext) .3f else 1f
            slide.glide.drag((slide.at + delta * give / slide.width).coerceIn(-1f, 1f))
        },
        Orientation.Horizontal,
        enabled = enabled,
        onDragStopped = { velocity ->
            if (locked) return@draggable onBlocked()
            val speed = velocity / slide.width
            val go = slide.at + speed * .12f
            val way = when { go < -.32f && canNext -> 1; go > .32f && !previousRestarts() -> -1; else -> 0 }
            if (go > .32f && way == 0) onPrevious()
            slide.glide.run(scope) {
                if (way != 0) {
                    to(-way.toFloat(), spring(1f, 520f), speed)
                    slide.swiped(way)
                    if (way > 0) onNext() else onPrevious()
                    // The next song brings its own slide. If none comes, never leave the player without its cover.
                    delay(1_200)
                }
                to(0f, Calm)
            }
        },
    )
}

/** Counts double taps on a cover, for the heart that answers them. */
internal class Taps { var count by mutableIntStateOf(0) }

/** Tapped twice: liked. Never takes a like away. */
@Composable
internal fun Modifier.likes(taps: Taps, enabled: Boolean, onLike: () -> Unit): Modifier {
    val like by rememberUpdatedState(onLike)
    return if (!enabled) this else pointerInput(Unit) { detectTapGestures(onDoubleTap = { taps.count++; like() }) }
}

@Composable
internal fun BoxScope.Heart(taps: Taps) {
    val beat = remember { Animatable(0f) }
    LaunchedEffect(taps.count) {
        if (taps.count == 0) return@LaunchedEffect
        beat.snapTo(.01f)
        beat.animateTo(1f, spring(.42f, 520f))
        delay(260)
        beat.animateTo(0f, tween(220))
    }
    Icon(
        Icons.Rounded.Favorite, null,
        Modifier.align(Alignment.Center).size(132.dp).graphicsLayer { alpha = beat.value.coerceIn(0f, 1f); scaleX = .4f + beat.value * .6f; scaleY = scaleX },
        LocalTint.current.accent,
    )
}

/** Turns once in [seconds] while [on]. In degrees, for a draw or layer block. Held still under Reduce animation. */
@Composable
private fun turning(on: Boolean, seconds: Float): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    val still by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    LaunchedEffect(on, still) {
        if (!on || still) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            angle.floatValue = (angle.floatValue + (now - last) / 1e9f * 360f / seconds) % 360f
            last = now
        }
    }
    return angle
}

/**
 * The song itself, for the looks that stand it in a frame instead of running it
 * to the edges. [progress] is how far through the song it is.
 */
@Composable
internal fun Stage(look: Look, song: Song, art: String?, isPlaying: Boolean, progress: () -> Float, modifier: Modifier) =
    BoxWithConstraints(modifier, Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        when (look) {
            Look.VINYL -> Vinyl(art, isPlaying, progress, minOf(side, 380.dp))
            Look.CASSETTE -> minOf(maxWidth, 440.dp, maxHeight * CASSETTE_RATIO).let { Cassette(song, art, isPlaying, progress, Modifier.size(it, it / CASSETTE_RATIO)) }
            Look.MINIMAL -> Framed(art, isPlaying, side * .86f, 52.dp)
            Look.QUIET -> Framed(art, isPlaying, side, 26.dp)
            Look.PRINT -> Printed(art, isPlaying, side)
            else -> Framed(art, isPlaying, side, 30.dp)
        }
    }

@Composable
private fun Framed(art: String?, isPlaying: Boolean, side: Dp, corner: Dp) {
    // Steps back a little while nothing plays.
    val scale by animateFloatAsState(if (isPlaying) 1f else .93f, spring(.62f, 260f), label = "framed")
    val shape = RoundedCornerShape(corner)
    Cover(art, 1080, Modifier.size(side).graphicsLayer { scaleX = scale; scaleY = scale }.shadow(26.dp, shape), shape)
}

/** A record with the cover for its label, and an arm that follows the song inwards. */
@Composable
private fun Vinyl(art: String?, isPlaying: Boolean, progress: () -> Float, side: Dp) {
    val tint = LocalTint.current
    val angle = turning(isPlaying, 3.6f)
    // Off the record while paused, on it while it plays.
    val arm by animateFloatAsState(if (isPlaying) 1f else 0f, spring(.8f, 90f), label = "arm")
    Box(Modifier.size(side)) {
        val black = lerp(Color(0xFF0B0B0C), tint.deep, .25f)
        Canvas(Modifier.fillMaxSize().shadow(30.dp, CircleShape)) {
            val r = size.minDimension / 2
            drawCircle(black)
            var ring = r * .97f
            var i = 0
            while (ring > r * .44f) {
                drawCircle(Color.White.copy(alpha = if (i % 9 == 0) .11f else .035f), ring, style = Stroke(1f))
                ring -= r * .0125f
                i++
            }
            // The light in the room, which doesn't turn with the record.
            val sheen = listOf(0f, .13f, 0f, 0f, 0f, .13f, 0f, 0f, 0f).map { Color.White.copy(alpha = it) }
            rotate(24f) { drawCircle(Brush.sweepGradient(sheen), r * .985f) }
            drawCircle(Color.White.copy(alpha = .1f), r - 1f, style = Stroke(1.5f))
        }
        Box(Modifier.align(Alignment.Center).size(side * .43f).graphicsLayer { rotationZ = angle.value }) {
            Cover(art, 544, Modifier.fillMaxSize(), CircleShape)
            Canvas(Modifier.fillMaxSize()) { drawCircle(Color.Black.copy(alpha = .35f), size.minDimension / 2, style = Stroke(size.minDimension * .02f)) }
        }
        Box(Modifier.align(Alignment.Center).size(side * .035f).clip(CircleShape).background(tint.accent))
        Canvas(Modifier.fillMaxSize()) { drawArm(arm, progress().coerceIn(0f, 1f), tint.accent) }
    }
}

private fun DrawScope.drawArm(on: Float, through: Float, accent: Color) {
    val s = size.minDimension
    val pivot = Offset(s * .955f, s * .085f)
    // From the outer groove to the label, and clear of the record when it rests.
    val turn = lerp(-17f, lerp(3f, 24f, through), on)
    rotate(turn, pivot) {
        val metal = Color(0xFFE9E6E1)
        val elbow = Offset(s * .925f, s * .56f)
        val head = Offset(s * .845f, s * .69f)
        drawLine(Color.Black.copy(alpha = .3f), pivot + Offset(5f, 9f), elbow + Offset(5f, 9f), s * .019f, StrokeCap.Round)
        drawLine(metal, pivot, elbow, s * .016f, StrokeCap.Round)
        drawLine(metal, elbow, head, s * .016f, StrokeCap.Round)
        rotate(32f, head) { drawRoundRect(accent, head - Offset(s * .023f, s * .012f), Size(s * .046f, s * .082f), CornerRadius(s * .012f)) }
    }
    drawCircle(Color.Black.copy(alpha = .35f), s * .062f, pivot + Offset(3f, 6f))
    drawCircle(Color(0xFF2B2B2E), s * .058f, pivot)
    drawCircle(accent, s * .02f, pivot)
}

private const val CASSETTE_RATIO = 1.56f

/** A tape: the reels turn, and wind from the left one to the right as the song goes by. */
@Composable
private fun Cassette(song: Song, art: String?, isPlaying: Boolean, progress: () -> Float, modifier: Modifier) {
    val tint = LocalTint.current
    val angle = turning(isPlaying, 3.4f)
    val shell = lerp(tint.lift, Color.White, .08f)
    BoxWithConstraints(modifier.shadow(28.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(shell)) {
        val w = maxWidth
        // The paper label: the cover along its top, the song's name on it.
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = w * .045f).size(w * .89f, w * .425f)
                .clip(RoundedCornerShape(16.dp)).background(lerp(tint.accent, Color.White, .3f)),
        ) {
            Cover(art, 720, Modifier.fillMaxWidth().aspectRatio(3.1f), RoundedCornerShape(0.dp))
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = w * .018f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("A", Modifier.clip(RoundedCornerShape(6.dp)).background(tint.deep).padding(horizontal = 7.dp), tint.accent, style = MaterialTheme.typography.titleSmall)
                Text(
                    song.title, Modifier.padding(start = 9.dp), tint.deep, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val s = size.width
            // Screws in the corners, and the foot where the heads go in.
            for (x in listOf(.035f, .965f)) for (y in listOf(.055f, .945f)) drawCircle(Color.Black.copy(alpha = .3f), s * .012f, Offset(s * x, size.height * y))
            val foot = Path().apply {
                moveTo(s * .2f, size.height); lineTo(s * .235f, size.height * .835f); lineTo(s * .765f, size.height * .835f); lineTo(s * .8f, size.height); close()
            }
            drawPath(foot, Color.Black.copy(alpha = .2f))
            for (x in listOf(.31f, .43f, .57f, .69f)) drawCircle(Color.Black.copy(alpha = .4f), s * .013f, Offset(s * x, size.height * .925f))
            // The window, over the label.
            val window = Rect(Offset(s * .5f - s * .25f, s * .2f), Size(s * .5f, s * .17f))
            drawRoundRect(Color(0xFF121013), window.topLeft, window.size, CornerRadius(s * .085f))
            val through = progress().coerceIn(0f, 1f)
            val left = Offset(window.left + s * .085f, window.center.y)
            val right = Offset(window.right - s * .085f, window.center.y)
            // As much tape on the two together at any moment, so the areas add up and not the widths.
            fun wound(share: Float) = sqrt(lerp(.048f * .048f, .08f * .08f, share)) * s
            for ((at, share) in listOf(left to 1f - through, right to through)) {
                drawCircle(Color(0xFF4A3024), wound(share), at)
                drawCircle(Color.Black.copy(alpha = .25f), wound(share), at, style = Stroke(1.5f))
                drawCircle(Color(0xFFF4F0EA), s * .037f, at)
                rotate(angle.value, at) {
                    for (t in 0 until 6) rotate(t * 60f, at) {
                        drawRoundRect(Color(0xFF121013), at + Offset(-s * .0055f, -s * .034f), Size(s * .011f, s * .015f), CornerRadius(3f))
                    }
                }
                drawCircle(Color(0xFF121013), s * .017f, at)
            }
        }
    }
}
