package com.music.velvet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The card's side of the link, against earbuds that are made of nothing but their answers. */
class BudsLinkTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val kept = CopyOnWriteArrayList<Met>()
    @AfterTest fun end() = scope.cancel()

    private inner class Fake(val joins: Long = 200, val closed: Boolean = false, val deaf: Int = 0, val noiseless: Boolean = false) : BudsLink.Phone {
        val lines = AtomicInteger(); val said = CopyOnWriteArrayList<Int>(); var noise = 0x80
        override val services = setOf(BudsTalk.SERVICE.lowercase())
        override val level = 90
        override fun line(service: String, secure: Boolean) = object : BudsLink.Line {
            val out = LinkedBlockingQueue<ByteArray>(); var shut = false
            override fun connect() { Thread.sleep(joins); if (closed || shut) throw IOException(); lines.incrementAndGet() }
            override fun read(room: ByteArray): Int { val m = out.take(); if (m.isEmpty()) throw IOException(); m.copyInto(room); return m.size }
            override fun close() { shut = true; out.put(ByteArray(0)) }
            override fun write(message: ByteArray) {
                if (shut) throw IOException()
                val command = (message[4].toInt() and 0xFF) or (message[5].toInt() shl 8)
                said += command
                if (said.size <= deaf) return
                when (command) {
                    0x0106 -> out.put(BudsTalk.message(0x8106, 1, 0, 2, 1, 85, 2, 90))
                    0x010C -> if (!noiseless) out.put(BudsTalk.message(0x810C, 1, 0, 1, 1, noise, 0))
                    0x0404 -> { noise = when (message.last().toInt()) { 1 -> 0x08; 2 -> 0x80; else -> 0x04 }; out.put(BudsTalk.message(0x8404, 1, 0)) }
                }
            }
        }
    }

    private fun link(fake: Fake, met: Met = Met()) = BudsLink(scope, met, { kept += it }) { fake }
    private fun until(ms: Long = 3_000, what: () -> Boolean) { val end = System.nanoTime() + ms * 1_000_000; while (!what()) { check(System.nanoTime() < end) { "never happened" }; Thread.sleep(5) } }

    @Test fun theButtonsAreThereBeforeTheAnswer() {
        val fake = Fake(joins = 600); val link = link(fake, Met(true, Noise.CANCEL, true))
        // At once, before anything has been started.
        assertTrue(link.now.value.able); assertEquals(Noise.CANCEL, link.now.value.noise); assertTrue(link.now.value.ears)
        link.enter()
        until(300) { link.now.value.charge.whole == 90 }
        assertFalse(link.now.value.sure); assertTrue(link.now.value.asking)
        until { !link.now.value.asking }
        assertEquals(Charge(85, 90, whole = 90), link.now.value.charge); assertTrue(link.now.value.sure)
    }

    @Test fun aPairNeverMetIsGuessedRight() {
        val fake = Fake(joins = 500); val link = link(fake); link.enter()
        until(300) { link.now.value.able && link.now.value.ears }
        until { !link.now.value.asking }
        assertEquals(Met(true, Noise.CANCEL, true), kept.last())
    }

    @Test fun comingBackSoonNeedsNoNewLink() {
        val fake = Fake(); val link = link(fake); link.enter(); until { !link.now.value.asking }
        link.leave(); Thread.sleep(200); link.enter()
        assertFalse(link.now.value.asking); assertTrue(link.now.value.sure)
        assertEquals(1, fake.lines.get())
    }

    @Test fun aPressBeforeTheyAreJoinedIsKept() {
        val fake = Fake(joins = 500); val link = link(fake, Met(true, Noise.CANCEL, true)); link.enter()
        link.ask(Noise.HEAR); assertEquals(Noise.HEAR, link.now.value.asked)
        until { link.now.value.noise == Noise.HEAR && link.now.value.asked == null }
        assertEquals(1, fake.said.count { it == 0x0404 })
    }

    @Test fun aSlowPairIsAskedAgain() {
        val fake = Fake(deaf = 4); val link = link(fake); link.enter()
        until(4_000) { !link.now.value.asking }
        assertTrue(link.now.value.sure); assertEquals(1, fake.lines.get())
    }

    @Test fun aPhoneThatKeepsThemToItself() {
        val link = link(Fake(closed = true)); link.enter()
        until { !link.now.value.asking }
        assertTrue(link.now.value.shutOut); assertFalse(link.now.value.able); assertEquals(true, kept.last().shutOut)
    }

    @Test fun onesWithoutNoiseControl() {
        val link = link(Fake(noiseless = true)); link.enter()
        until(5_000) { !link.now.value.asking }
        assertFalse(link.now.value.able); assertFalse(link.now.value.shutOut); assertEquals(Met(false, null, true), kept.last())
    }

    @Test fun leavingEarlyTeachesNothing() {
        val fake = Fake(joins = 400); val link = link(fake); link.enter(); Thread.sleep(100); link.hang(); Thread.sleep(900)
        assertTrue(kept.isEmpty()); assertFalse(link.now.value.shutOut)
        link.enter(); until { !link.now.value.asking }; assertTrue(link.now.value.sure)
    }
}
