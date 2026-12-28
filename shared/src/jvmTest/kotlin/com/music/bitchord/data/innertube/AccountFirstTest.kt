package com.music.bitchord.data.innertube

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A song asked for through the account gets help sooner, and only then. */
class AccountFirstTest {
    private val before = Innertube.cookie

    @AfterTest fun back() { Innertube.cookie = before }

    @Test fun `signed in goes through the account, and is not waited on for long`() {
        Innertube.cookie = "SAPISID=x"
        assertTrue(InnerTubeXResolver.asksAccountFirst(emptySet()))
        assertTrue(StreamResolver.patienceMs(accountFirst = true) < 500)
    }

    @Test fun `signed out, or refused for this song, does not`() {
        Innertube.cookie = null
        assertFalse(InnerTubeXResolver.asksAccountFirst(emptySet()))
        Innertube.cookie = "SAPISID=x"
        assertFalse(InnerTubeXResolver.asksAccountFirst(setOf("WEB_REMIX")))
    }
}
