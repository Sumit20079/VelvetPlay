package com.music.velvet

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntrosTest {
    private var saved = ""
    @BeforeTest fun fresh() = Intros.open(null) { saved = it }

    private fun play(id: String, vararg jumps: Pair<Int, Int>) {
        Intros.began(id)
        for ((from, to) in jumps) Intros.jumped(id, from * 1000L, to * 1000L)
        Intros.settled()
    }

    @Test fun asksAfterTheSameJumpThreeTimes() {
        play("a", 2 to 40); play("a", 0 to 43)
        assertNull(Intros.offer.value)
        play("b", 1 to 60)
        play("a", 5 to 42)
        assertEquals(Intros.Offer("a", 42), Intros.offer.value)
        Intros.accept(Intros.offer.value!!)
        assertEquals(42_000L, Intros.startOf("a"))
        assertEquals(0L, Intros.startOf("b"))
        Intros.open(saved) {}
        assertEquals(42_000L, Intros.startOf("a"))
    }

    @Test fun jumpsToDifferentPlacesMeanNothing() {
        play("a", 2 to 40); play("a", 0 to 90); play("a", 5 to 42)
        assertNull(Intros.offer.value)
    }

    @Test fun aJumpPutRightCountsOnce() {
        repeat(3) { play("a", 2 to 70, 71 to 41) }
        assertEquals(41, Intros.offer.value?.seconds)
    }

    @Test fun goingBackOrFurtherInIsNotAnIntro() {
        repeat(3) { play("a", 60 to 100) }
        repeat(3) { play("b", 2 to 200) }
        repeat(3) { play("c", 2 to 50, 52 to 0) }
        assertNull(Intros.offer.value)
    }

    @Test fun noMeansNo() {
        repeat(3) { play("a", 1 to 30) }
        Intros.refuse(Intros.offer.value!!)
        repeat(5) { play("a", 1 to 30) }
        assertNull(Intros.offer.value)
    }

    @Test fun theOfferGoesWithItsSong() {
        repeat(3) { play("a", 1 to 30) }
        Intros.began("b")
        assertNull(Intros.offer.value)
    }
}
