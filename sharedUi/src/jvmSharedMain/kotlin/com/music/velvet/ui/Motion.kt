package com.music.velvet.ui

import com.music.bitchord.data.model.Song
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs

// How everything in the app moves: soft slides and fades, and nothing that bounces.

/** For whatever a finger lets go of, and whatever moves as far as the screen is wide. */
internal val Calm = spring<Float>(1f, 300f)
private fun <T> calm(): FiniteAnimationSpec<T> = spring(1f, 300f)
private val Settle = CubicBezierEasing(.2f, .7f, .2f, 1f)

// ---- From one page to another ----

/** One place in the dock for another: both slide, the way the eye goes along the dock. */
fun tabSlide(right: Boolean): ContentTransform {
    val way = if (right) 1 else -1
    return ContentTransform(
        slideInHorizontally(calm()) { it * way }, slideOutHorizontally(calm()) { -it * way }, sizeTransform = SizeTransform(clip = false),
    )
}

/** A page opened over another, or closed again. One that grows out of a cover brings its own movement, and only fades. */
fun pageSlide(opening: Boolean, grows: Boolean): ContentTransform = when {
    grows && opening -> fadeIn(tween(220)) togetherWith fadeOut(tween(260))
    grows -> ContentTransform(fadeIn(tween(260)), fadeOut(tween(260, 90)), targetContentZIndex = -1f)
    opening -> (fadeIn(tween(220, 40)) + slideInHorizontally(calm()) { it / 7 }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(calm()) { -it / 14 })
    else -> ContentTransform(
        fadeIn(tween(220, 40)) + slideInHorizontally(calm()) { -it / 14 }, fadeOut(tween(180)) + slideOutHorizontally(calm()) { it / 7 }, targetContentZIndex = -1f,
    )
}

/** The page being drawn, so what is on it can move with its coming and going. */
val LocalPage = compositionLocalOf<AnimatedVisibilityScope?> { null }

// ---- A cover that becomes the page it opens ----

/** A cover, as it was when it was pressed. */
internal class Shot(val id: String, val at: Rect, val corner: Float, val art: String?, val time: Long)

/** Which cover each open page came out of, and which page is coming or going now. */
object Growth {
    private var last: Shot? = null
    private val opened = HashMap<String, Shot>()
    internal var moving: String? = null
        private set

    internal fun press(shot: Shot) { last = shot }
    internal fun of(id: String?): Shot? = opened[id]

    /** Page [id] is opening, or closing; null for any other change. True when it grows out of a cover, or goes back into one. */
    fun move(id: String?, opening: Boolean): Boolean {
        moving = id
        if (id == null) return false
        if (opening) {
            // Pressed and then opened from somewhere else entirely is not that.
            val from = last?.takeIf { it.id == id && it.at.width > 0f && System.nanoTime() - it.time < 2_000_000_000L }
            if (from != null) opened[id] = from else if (opened[id]?.let { System.nanoTime() - it.time > 2_000_000_000L } == true) opened.remove(id)
        }
        return id in opened
    }
}

/** Where a card's cover is, for the page that grows out of it. */
internal class Spot { var at: LayoutCoordinates? = null }

/** On the cover. */
internal fun Modifier.spot(spot: Spot): Modifier = onPlaced { spot.at = it }

/** On the card the cover belongs to, which opens the page [id]. [art] is the picture as the cover draws it, and so already here. */
internal fun Modifier.opens(id: String?, spot: Spot, corner: Dp, art: String?): Modifier = if (id == null) this else pointerInput(id, art) {
    awaitPointerEventScope {
        while (true) {
            if (awaitPointerEvent(PointerEventPass.Initial).type != PointerEventType.Press) continue
            val at = spot.at?.takeIf { it.isAttached } ?: continue
            Growth.press(Shot(id, Rect(at.localToRoot(Offset.Zero), Size(at.size.width.toFloat(), at.size.height.toFloat())), corner.toPx(), art, System.nanoTime()))
        }
    }
}

/** On the picture at the top of the page [id]: out of the cover that was tapped, and back into it. */
@Composable
internal fun Modifier.grown(id: String?): Modifier {
    val page = LocalPage.current ?: return this
    val shot = Growth.of(id) ?: return this
    val open by page.transition.animateFloat({ spring(1f, 260f) }, "grown") { if (it == EnterExitState.Visible || Growth.moving != id) 1f else 0f }
    var at by remember { mutableStateOf(Rect.Zero) }
    val from = shot.at
    return onGloballyPositioned { at = Rect(it.localToRoot(Offset.Zero), Size(it.size.width.toFloat(), it.size.height.toFloat())) }.graphicsLayer {
        val t = open
        if (t >= 1f || at.width <= 0f) return@graphicsLayer
        val now = Rect(lerp(from.topLeft, at.topLeft, t), Size(lerp(from.width, at.width, t), lerp(from.height, at.height, t)))
        // Never squeezed: as large as fills the frame, the rest cut off.
        val s = maxOf(now.width / at.width, now.height / at.height)
        val cut = Offset((at.width - now.width / s) / 2, (at.height - now.height / s) / 2)
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = s; scaleY = s
        translationX = now.left - at.left - cut.x * s
        translationY = now.top - at.top - cut.y * s
        shape = Frame(Rect(cut, Size(now.width / s, now.height / s)), shot.corner * (1f - t) / s)
        clip = true
    }
}

private class Frame(private val rect: Rect, private val corner: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(rect, CornerRadius(corner)))
}

// ---- Arriving ----

/** Eases a page's rows in, one after another, the first time they are there. Not again on coming back, and not while scrolling. */
class Arrival internal constructor(internal var since: Long?)

val LocalArrival = compositionLocalOf<Arrival?> { null }

/** [ready] once the page has its rows, as opposed to standing in for them. */
@Composable
fun Arrives(ready: Boolean, content: @Composable () -> Unit) {
    var done by rememberSaveable { mutableStateOf(false) }
    val arrival = remember { Arrival(null) }
    if (ready && !done && arrival.since == null) arrival.since = System.nanoTime()
    LaunchedEffect(ready) { if (ready) done = true }
    CompositionLocalProvider(LocalArrival provides arrival, content = content)
}

/** [order] down the page, from 0. */
fun Modifier.arrives(order: Int): Modifier = composed {
    val since = LocalArrival.current?.since
    val waits = remember { since != null && System.nanoTime() - since < 450_000_000L }
    if (!waits) return@composed Modifier
    val here = remember { Animatable(0f) }
    LaunchedEffect(Unit) { here.animateTo(1f, tween(460, 45 * order.coerceAtMost(7), Settle)) }
    graphicsLayer { alpha = here.value; translationY = (1f - here.value) * 26.dp.toPx() }
}

/** What belongs to a song: goes over to the next one's softly, where it used to change in one frame. */
@Composable
internal fun Turn(song: Song, modifier: Modifier = Modifier, content: @Composable (Song) -> Unit) = AnimatedContent(
    song, modifier, contentKey = { it.videoId }, label = "song",
    transitionSpec = { (fadeIn(tween(300, 90)) + slideInHorizontally(calm()) { it / 12 }) togetherWith fadeOut(tween(150)) using SizeTransform(clip = false) },
) { content(it) }

// ---- Fingers ----

/**
 * Round anything that scrolls sideways inside a page that scrolls down. A thumb
 * going down the page never goes quite straight, and a row that takes the first
 * few pixels sideways for itself runs off with it.
 */
@Composable
fun Sideways(content: @Composable () -> Unit) {
    val usual = LocalViewConfiguration.current
    val firm = remember(usual) { object : ViewConfiguration by usual { override val touchSlop get() = usual.touchSlop * 1.8f } }
    CompositionLocalProvider(LocalViewConfiguration provides firm, content = content)
}

/** A [LazyRow] inside [Sideways]. */
@Composable
fun SideRow(modifier: Modifier = Modifier, contentPadding: PaddingValues, horizontalArrangement: Arrangement.Horizontal, content: LazyListScope.() -> Unit) =
    Sideways { LazyRow(modifier, contentPadding = contentPadding, horizontalArrangement = horizontalArrangement, content = content) }

/**
 * A swipe across the page goes to the place beside this one in the dock. A row
 * under the finger that can still move that way keeps the swipe.
 */
@Composable
fun Modifier.swipesTabs(
    enabled: Boolean,
    /** Whether there is a place that way: 1 to the right, -1 to the left. */
    can: (Int) -> Boolean,
    go: (Int) -> Unit,
): Modifier {
    val glide = remember { Glide(0f) }
    val scope = rememberCoroutineScope()
    val on by rememberUpdatedState(enabled)
    val may by rememberUpdatedState(can)
    val move by rememberUpdatedState(go)
    val hand = remember {
        object : NestedScrollConnection {
            var width = 1f
            /** Whether a row has moved under this finger, which makes the whole swipe the row's. */
            var rowed = false
            var held = false

            fun drag(dx: Float) {
                held = true
                val to = glide.at + dx
                glide.drag(glide.at + dx * if (may(if (to < 0f) 1 else -1)) .6f else .16f)
            }

            fun drop(velocity: Float) {
                if (!held) return
                held = false
                val way = if (glide.at < 0f) 1 else -1
                if (may(way) && (abs(glide.at) > width * .15f || -velocity * way > width * .9f) && -velocity * way > -width * .5f) move(way)
                glide.run(scope) { to(0f, Calm) }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!held || source != NestedScrollSource.UserInput) return Offset.Zero
                drag(available.x)
                return Offset(available.x, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!on || source != NestedScrollSource.UserInput) return Offset.Zero
                // Not against Offset.Zero: a row at its end says it took -0.0.
                if (consumed.x != 0f || consumed.y != 0f) rowed = true
                if (rowed || abs(available.x) <= abs(available.y)) return Offset.Zero
                drag(available.x)
                return Offset(available.x, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!held) return Velocity.Zero
                drop(available.x)
                return Velocity(available.x, 0f)
            }
        }
    }
    return nestedScroll(hand)
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                hand.rowed = false
                hand.width = size.width.toFloat().coerceAtLeast(1f)
                val speed = VelocityTracker().apply { addPointerInputChange(down) }
                var ours = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    speed.addPointerInputChange(change)
                    if (!change.pressed) break
                    if (ours) {
                        hand.drag(change.positionChange().x)
                        change.consume()
                        continue
                    }
                    // The touch itself comes round again here, and a button under it always takes that.
                    if (change.position == down.position) continue
                    // A list or a row took it.
                    if (!on || change.isConsumed) return@awaitEachGesture
                    val moved = change.position - down.position
                    if (moved.getDistance() < viewConfiguration.touchSlop * 2.2f) continue
                    if (abs(moved.x) < abs(moved.y) * 1.7f) return@awaitEachGesture
                    ours = true
                    change.consume()
                }
                if (ours) hand.drop(speed.calculateVelocity().x)
            }
        }
        .graphicsLayer { translationX = glide.at }
}

// ---- Play and pause ----

/** One shape that is a triangle or two bars, and melts from the one into the other. */
@Composable
fun PlayGlyph(playing: Boolean, label: String?, modifier: Modifier, color: Color) {
    val bars by animateFloatAsState(if (playing) 1f else 0f, tween(280, easing = Settle), label = "play")
    val path = remember { Path() }
    Canvas(if (label == null) modifier else modifier.semantics { contentDescription = label }) {
        val u = size.minDimension / 24f
        // Each half of the triangle becomes a bar. Corners are listed the same way round in both.
        fun half(play: FloatArray, pause: FloatArray) {
            for (i in 0..3) {
                val x = lerp(play[i * 2], pause[i * 2], bars) * u
                val y = lerp(play[i * 2 + 1], pause[i * 2 + 1], bars) * u
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        path.rewind()
        half(PLAY_NEAR, PAUSE_NEAR); half(PLAY_FAR, PAUSE_FAR)
        drawPath(path, color)
        // The soft corners of the icons it stands among.
        drawPath(path, color, style = Stroke(2.4f * u, join = StrokeJoin.Round))
    }
}

private val PLAY_NEAR = floatArrayOf(9.2f, 6.9f, 13.4f, 9.55f, 13.4f, 14.45f, 9.2f, 17.1f)
private val PLAY_FAR = floatArrayOf(13.3f, 9.49f, 17.3f, 12f, 17.3f, 12f, 13.3f, 14.51f)
private val PAUSE_NEAR = floatArrayOf(7.2f, 6.2f, 8.8f, 6.2f, 8.8f, 17.8f, 7.2f, 17.8f)
private val PAUSE_FAR = floatArrayOf(15.2f, 6.2f, 16.8f, 6.2f, 16.8f, 17.8f, 15.2f, 17.8f)
