package com.music.velvet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Against messages that were caught on their way, as QuickBuds wrote them down. */
class BudsTest {
    private fun wire(hex: String) = hex.split(' ').map { it.toInt(16).toByte() }.toByteArray()
    private fun hear(hex: String) = BudsTalk.Ear().hear(wire(hex)).single()
    private fun ByteArray.hex() = joinToString(" ") { "%02X".format(it) }

    @Test fun whatIsSaid() {
        assertEquals("AA 07 00 00 00 01 00 00 00", BudsTalk.message(0x0100, 0).hex())
        assertEquals("AA 0A 00 00 04 04 06 03 00 01 01 01", BudsTalk.ask(Noise.OFF, 6).hex())
        assertEquals("AA 0A 00 00 04 04 07 03 00 01 01 02", BudsTalk.ask(Noise.CANCEL, 7).hex())
        assertEquals("AA 0B 00 00 05 02 01 04 00 03 01 02 03", BudsTalk.greeting()[1].hex())
    }

    @Test fun whatIsHeard() {
        assertEquals(Noise.OFF, BudsTalk.noise(hear("AA 0C 00 00 04 02 FF 05 00 03 01 01 08 00")))
        assertEquals(Noise.HEAR, BudsTalk.noise(hear("AA 0C 00 00 04 02 FF 05 00 03 01 01 00 01")))
        assertEquals(Noise.CANCEL, BudsTalk.noise(hear("AA 0C 00 00 0C 81 02 05 00 00 01 01 80 00")))
        // What a press and hold goes through is not what is on.
        assertNull(BudsTalk.noise(hear("AA 0C 00 00 04 02 FF 05 00 03 02 01 07 00")))
        assertEquals(Charge(100, 100, 80), BudsTalk.charge(hear("AA 0F 00 00 06 81 F0 08 00 00 03 01 64 02 64 03 50")))
        assertEquals(Charge(right = 90, case = null), BudsTalk.charge(hear("AA 0D 00 00 04 02 FF 06 00 01 02 02 DA 03 00")))
        assertEquals(BudsTalk.Answer.NOT_WORN, BudsTalk.answer(hear("AA 08 00 00 04 84 06 01 00 0E")))
    }

    @Test fun piecesAreWaitedFor() {
        val ear = BudsTalk.Ear()
        val all = wire("00 13 AA 0C 00 00 04 02 FF 05 00 03 01 01 08 00 AA 08 00 00 04 84 06 01 00 00")
        assertEquals(0, ear.hear(all.copyOfRange(0, 9)).size)
        assertEquals(1, ear.hear(all.copyOfRange(9, 20)).size)
        assertEquals(BudsTalk.Answer.DONE, BudsTalk.answer(ear.hear(all.copyOfRange(20, all.size)).single()))
    }

    @Test fun theOtherWayToTheCharge() {
        assertEquals(Charge(85, 90, null), BudsTalk.fastPair(wire("03 01 00 03 75 41 0D 03 03 00 03 55 DA 7F")))
        assertNull(BudsTalk.fastPair(wire("03 01 00 03 75 41")))
    }

    private fun sound(x: Int) = Sounding(true, "BANDS", x, 0, false, 0f, listOf(x.toFloat()))

    @Test fun eachPairKeepsItsOwnSound() {
        var kept = OwnSounds().give("Buds", sound(1))
        // Turned up while they were on, and then they were put away.
        val (away, back) = kept.moved("Phone", sound(2))
        assertEquals(sound(1), back, "everything else sounds as before")
        val (again, theirs) = away.moved("Buds", sound(5))
        assertEquals(sound(2), theirs, "and they sound as they were left")
        assertEquals(sound(5), again.moved("Phone", sound(2)).second)
        // A pair nobody gave a sound of its own changes nothing.
        assertNull(away.moved("Speaker", sound(5)).second)
        kept = again.take("Buds").first
        assertNull(kept.moved("Buds", sound(5)).second)
    }
}
