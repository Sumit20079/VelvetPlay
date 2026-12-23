package com.music.velvet

import androidx.compose.foundation.layout.fillMaxWidth
import com.music.velvet.ui.tap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.velvet.ui.SideRow
import com.music.velvet.ui.Slide
import com.music.velvet.ui.rememberSlide
import com.music.velvet.ui.skips
import com.music.velvet.ui.swipesTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a finger does to the things that follow it. */
class MotionTest {
    private class Hand(content: @Composable () -> Unit) {
        val scene = ImageComposeScene(400, 800, content = content)
        var now = 0L
        fun frames(n: Int) = repeat(n) { scene.render(now); now += 16_000_000L }
        init { frames(3) }

        /** Long enough for whatever moves to stop. A cover that was carried off waits by the clock for its song, so this does too. */
        fun settled(skipped: () -> Int) { frames(60); if (skipped() > 0) { Thread.sleep(1_300); frames(60) } }

        /** [steps] moves of [by] each, a frame apart, then lifted. */
        fun swipe(from: Offset, by: Offset, steps: Int) {
            var at = from
            fun send(type: PointerEventType) { scene.sendPointerEvent(type, at, timeMillis = now / 1_000_000, type = PointerType.Touch); frames(1) }
            send(PointerEventType.Press)
            repeat(steps) { at += by; send(PointerEventType.Move) }
            send(PointerEventType.Release)
        }
    }

    private val song = Song(videoId = "a", title = "A", artist = "B", thumbnailUrl = null, durationText = null)

    private fun cover(canNext: Boolean, then: Hand.(Slide, () -> Int) -> Unit) {
        lateinit var slide: Slide
        var next = 0
        Hand {
            slide = rememberSlide(song, 0, true)
            Box(Modifier.fillMaxSize().skips(slide, true, false, canNext, { next++ }, {}, { true }, {}))
        }.apply { then(slide) { next } }
    }

    @Test fun aCoverLetGoOfComesBack() = cover(true) { slide, next ->
        // Slowly and not far: every distance it could be left at.
        for (steps in 3..12) {
            swipe(Offset(300f, 400f), Offset(-9f, 1f), steps)
            settled(next)
            assertEquals(0f, slide.at, .001f, "after $steps moves")
        }
    }

    @Test fun aCoverWithNothingAfterItComesBack() = cover(false) { slide, next ->
        swipe(Offset(380f, 400f), Offset(-40f, 0f), 8)
        frames(120)
        assertEquals(0f, slide.at, .001f)
        assertEquals(0, next())
    }

    @Test fun aCoverCarriedOffGoesOnAndIsNeverLeftOff() = cover(true) { slide, next ->
        swipe(Offset(380f, 400f), Offset(-40f, 0f), 8)
        frames(60)
        assertEquals(1, next())
        settled(next)
        assertEquals(0f, slide.at, .001f)
    }

    @Test fun aRowLeavesASlantedSwipeToThePage() {
        val list = LazyListState()
        var rowAt = { 0 }
        val hand = Hand {
            LazyColumn(Modifier.fillMaxSize(), list) {
                item { val row = Row(); rowAt = row }
                items(20) { Box(Modifier.size(400.dp, 200.dp)) }
            }
        }
        hand.swipe(Offset(200f, 100f), Offset(-7f, -8f), 14)
        hand.frames(60)
        assertEquals(0, rowAt())
        assertTrue(list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
    }

    @Test fun aSwipeAcrossThePageChangesTheTab() {
        var went = emptyList<Int>()
        var rowAt = { 0 }
        val hand = Hand {
            Column(Modifier.fillMaxSize().swipesTabs(true, { it > 0 }, { went = went + it })) {
                rowAt = Row()
                Box(Modifier.size(400.dp, 300.dp))
            }
        }
        // On the page itself.
        hand.swipe(Offset(300f, 450f), Offset(-20f, 2f), 8); hand.frames(60)
        assertEquals(listOf(1), went)
        // No place to the left.
        hand.swipe(Offset(100f, 450f), Offset(20f, 2f), 8); hand.frames(60)
        assertEquals(listOf(1), went)
        // Down the page.
        hand.swipe(Offset(300f, 450f), Offset(-3f, 20f), 8); hand.frames(60)
        assertEquals(listOf(1), went)
        // A row with more to show keeps the swipe...
        hand.swipe(Offset(300f, 60f), Offset(-20f, 0f), 6); hand.frames(120)
        assertTrue(rowAt() > 0)
        assertEquals(listOf(1), went)
        // ...until it is at its end.
        repeat(8) { hand.swipe(Offset(350f, 60f), Offset(-40f, 0f), 8); hand.frames(120); if (went.size > 1) return }
        error("the row never handed it on")
    }

    /** A page that is all buttons in a list, which is what the pages are. */
    @Test fun aSwipeAcrossAButtonDoesNotPressIt() {
        var went = 0; var pressed = 0
        val hand = Hand {
            Box(Modifier.fillMaxSize().swipesTabs(true, { true }, { went += it })) {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize()) {
                    items(12) { Box(Modifier.fillMaxWidth().height(100.dp).tap { pressed++ }) }
                }
            }
        }
        hand.swipe(Offset(350f, 450f), Offset(-20f, 0f), 12); hand.frames(60)
        assertEquals(0, pressed); assertEquals(1, went)
        // In very few, very long steps, as on a slow phone.
        hand.swipe(Offset(350f, 450f), Offset(-150f, 0f), 2); hand.frames(60)
        assertEquals(0, pressed); assertEquals(2, went)
        hand.swipe(Offset(350f, 450f), Offset(0f, 0f), 1); hand.frames(60)
        assertEquals(1, pressed); assertEquals(2, went)
    }

    @Composable
    private fun Row(): () -> Int {
        val state = androidx.compose.foundation.lazy.rememberLazyListState()
        com.music.velvet.ui.Sideways {
            androidx.compose.foundation.lazy.LazyRow(state = state) { items(6) { Box(Modifier.size(140.dp, 120.dp)) } }
        }
        return { state.firstVisibleItemIndex * 140 + state.firstVisibleItemScrollOffset }
    }
}
