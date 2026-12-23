package com.music.bitchord

import com.music.bitchord.connect.openServer
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicReference

/** Another app holding Connect's port used to kill the app at launch, on every launch. */
class ConnectPortTest {
    private fun uncaughtDuring(block: () -> Unit): Throwable? {
        val seen = AtomicReference<Throwable?>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> seen.set(e) }
        try { block(); Thread.sleep(1500) } finally { Thread.setDefaultUncaughtExceptionHandler(before) }
        return seen.get()
    }

    @Test
    fun `a taken port falls back to a free one`() {
        ServerSocket().use { other ->
            other.bind(InetSocketAddress("0.0.0.0", 0))
            assertNull(uncaughtDuring {
                runBlocking {
                    val (server, port) = openServer(other.localPort) { routing { } }!!
                    assertNotEquals(other.localPort, port)
                    server.stop(0, 0)
                }
            })
        }
    }

    @Test
    fun `losing the port at the last moment is not a crash`() {
        ServerSocket().use { other ->
            other.bind(InetSocketAddress("0.0.0.0", 0))
            assertNull(uncaughtDuring {
                runBlocking { assertNull(openServer(other.localPort, probe = { it }) { routing { } }) }
            })
        }
    }

    @Test
    fun `a free port is used as asked`() {
        val free = ServerSocket(0).use { it.localPort }
        runBlocking {
            val (server, port) = openServer(free) { routing { } }!!
            assertEquals(free, port)
            server.stop(0, 0)
        }
    }
}
