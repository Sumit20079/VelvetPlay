package com.music.velvet

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoSaveTest {
    @Test fun fetchesWhatIsMissingAndLetsGoWhatDroppedOff() {
        val (fetch, drop) = AutoSave.plan(wanted = listOf("a", "b", "c"), before = listOf("b", "x"), saved = setOf("b", "c", "x", "mine"))
        assertEquals(listOf("a"), fetch)
        assertEquals(listOf("x"), drop)
    }
}
