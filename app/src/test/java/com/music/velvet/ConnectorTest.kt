package com.music.velvet

import com.music.velvet.Asked.ids
import com.music.velvet.Asked.words
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectorTest {
    private val key = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff"

    /** The same as TestConnectorAddress in backend/connector_test.go: the two must agree, or the link leads nowhere. */
    @Test fun addressIsTheServers() {
        assertEquals("3b252c37c0c6df2491fa3415c19775da", Connector.addressOf(key))
        val link = Connector.linkOf(key)
        assertEquals("https://velvetplay-party.onrender.com/c/3b252c37c0c6df2491fa3415c19775da/mcp", link)
        assertFalse(key in link)
    }

    @Test fun readsWhatIsAsked() {
        val args = Json.parseToJsonElement("""{"ids":["dQw4w9WgXcQ", 7, " ", null, {"a":1}],"query":"  rain  ","name":" "}""").jsonObject
        assertEquals(listOf("dQw4w9WgXcQ", "7"), args.ids())
        assertEquals("rain", args.words("query"))
        assertThrows(Refused::class.java) { args.words("name") }
        assertThrows(Refused::class.java) { Json.parseToJsonElement("""{"ids":[]}""").jsonObject.ids() }
        assertThrows(Refused::class.java) { Json.parseToJsonElement("""{"ids":"one"}""").jsonObject.ids() }
    }

    @Test fun tellsSongsFromLists() {
        assertTrue(Asked.looksLikeSong("dQw4w9WgXcQ"))
        listOf("VLPLabc", "MPREb_abcdefg", "UCabcdefghijklmnop", "local:abcde", "velvet:late", "velvet:repeat").forEach { assertFalse(it, Asked.looksLikeSong(it)) }
    }
}
