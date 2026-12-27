package com.music.velvet

import kotlinx.serialization.Serializable

/** What earbuds do with the world outside. */
enum class Noise { CANCEL, OFF, HEAR }

/** Charge of each part in percent, null where it isn't known. [whole] is for a pair that only gives one number. */
data class Charge(val left: Int? = null, val right: Int? = null, val case: Int? = null, val whole: Int? = null) {
    /** This, with what [new] knows better. A closed case says nothing of itself, so what it last said stays. */
    fun with(new: Charge) = Charge(new.left ?: left, new.right ?: right, new.case ?: case, new.whole ?: whole)
}

/**
 * The messages OnePlus and OPPO earbuds understand, as written down by the
 * QuickBuds project (GPL-3.0, github.com/spizganed/QuickBuds) from captures of
 * their own. Only what the card for them needs: their charge, and what they do
 * with the noise around.
 */
object BudsTalk {
    /** The service their own app talks to. */
    const val SERVICE = "0000079A-D102-11E1-9B23-00025B00A5A5"

    /** Google's, for the charge alone. It can be open while something else holds [SERVICE]. */
    const val FAST_PAIR = "df21fe2c-2515-4fdb-8886-f12c4d67927c"

    class Message(val command: Int, val body: ByteArray)

    private const val HELLO = 0x0100
    private const val CHARGE = 0x0106
    private const val NOISE = 0x010C
    private const val TELL_ME = 0x0205
    private const val SET_NOISE = 0x0404
    private const val NEWS = 0x0204
    private const val REPLY = 0x8000

    fun message(command: Int, turn: Int, vararg body: Int): ByteArray =
        (intArrayOf(0xAA, 7 + body.size, 0, 0, command and 0xFF, command shr 8, turn, body.size, 0) + body).map { it.toByte() }.toByteArray()

    /** Said on meeting: hello, tell me when the charge, the wearing or the noise changes, and how are they now. */
    fun greeting(): List<ByteArray> = listOf(message(HELLO, 0), message(TELL_ME, 1, 3, 1, 2, 3), message(NOISE, 2, 1, 1), message(CHARGE, 0xF0))
    fun ask(noise: Noise, turn: Int): ByteArray = message(SET_NOISE, turn, 1, 1, when (noise) { Noise.OFF -> 1; Noise.CANCEL -> 2; Noise.HEAR -> 4 })
    fun askNoise(turn: Int): ByteArray = message(NOISE, turn, 1, 1)

    /** Cuts what comes off the wire into messages. A piece of one is kept until the rest is here. */
    class Ear {
        private var held = ByteArray(0)

        fun hear(bytes: ByteArray): List<Message> {
            held += bytes
            val said = ArrayList<Message>()
            while (true) {
                val start = held.indexOf(0xAA.toByte())
                if (start < 0) { held = ByteArray(0); break }
                if (start > 0) held = held.copyOfRange(start, held.size)
                // The length is written seven bits at a time.
                var size = 0; var wide = 0
                do {
                    val at = 1 + wide
                    if (at >= held.size) return said
                    size = size or ((held[at].toInt() and 0x7F) shl (7 * wide)); wide++
                } while (held[wide].toInt() and 0x80 != 0 && wide < 3)
                if (size < 2 || size > 4096) { held = held.copyOfRange(1, held.size); continue }
                if (held.size < 1 + wide + size) break
                val part = held.copyOfRange(1 + wide, 1 + wide + size)
                held = held.copyOfRange(1 + wide + size, held.size)
                // Long ones come in slices. Nothing wanted here is that long.
                if (size < 7 || part[0].toInt() and 0x07 != 0) continue
                fun at(i: Int) = part[i].toInt() and 0xFF
                said += Message(at(2) or (at(3) shl 8), part.copyOfRange(7, (7 + (at(5) or (at(6) shl 8))).coerceAtMost(part.size)))
            }
            return said
        }
    }

    fun charge(message: Message): Charge? {
        // An answer has a word on how it went in front of the list, news has what it is news of.
        if (message.command != (CHARGE or REPLY) && !(message.command == NEWS && message.body.firstOrNull()?.toInt() == 1)) return null
        val list = message.body.drop(1).map { it.toInt() and 0xFF }
        val count = list.firstOrNull() ?: return null
        if (count == 0 || list.size < 1 + count * 2) return null
        val of = (0 until count).associate { list[1 + it * 2] to (list[2 + it * 2] and 0x7F) }.filterValues { it in 1..100 }
        return Charge(of[1], of[2], of[3]).takeIf { of.isNotEmpty() }
    }

    fun noise(message: Message): Noise? {
        if (message.command != (NOISE or REPLY) && !(message.command == NEWS && message.body.firstOrNull()?.toInt() == 3)) return null
        val said = message.body.drop(1).map { it.toInt() and 0xFF }
        // Anything else is about what a press and hold goes through, not about what is on.
        if (said.size < 3 || said[0] != 1 || said[1] != 1) return null
        val mask = said[2] or ((said.getOrNull(3) ?: 0) shl 8)
        return when {
            mask and 0x0304 != 0 -> Noise.HEAR
            mask and 0x08F2 != 0 -> Noise.CANCEL
            mask and 0x0009 != 0 -> Noise.OFF
            else -> null
        }
    }

    /** Whether what was asked for was refused, and why: they only do it while one of them is in an ear. */
    enum class Answer { DONE, NOT_WORN, REFUSED }
    fun answer(message: Message): Answer? = if (message.command != (SET_NOISE or REPLY)) null else when (message.body.firstOrNull()?.toInt()) { 0 -> Answer.DONE; 0x0E -> Answer.NOT_WORN; else -> Answer.REFUSED }

    /** The charge out of Google's stream: group, code, how long, and then left, right and case. */
    fun fastPair(bytes: ByteArray): Charge? {
        var at = 0
        while (at + 4 <= bytes.size) {
            val size = (bytes[at + 2].toInt() and 0xFF shl 8) or (bytes[at + 3].toInt() and 0xFF)
            if (at + 4 + size > bytes.size) return null
            if (bytes[at].toInt() == 3 && bytes[at + 1].toInt() == 3 && size >= 3) {
                fun part(i: Int) = (bytes[at + 4 + i].toInt() and 0x7F).takeIf { it in 1..100 }
                return Charge(part(0), part(1), part(2)).takeIf { it != Charge() }
            }
            at += 4 + size
        }
        return null
    }
}

/** An equalizer as it was left, to be put back. */
@Serializable
data class Sounding(val on: Boolean, val mode: String, val x: Int, val y: Int, val focused: Boolean, val balance: Float, val bands: List<Float>)

/** Which headphones have an equalizer of their own, and the one for everything else. */
@Serializable
data class OwnSounds(val of: Map<String, Sounding> = emptyMap(), val rest: Sounding? = null, /** Whose is on. */ val on: String? = null) {
    /** The music now comes out of [name]. Gives what to remember, and what to put on, if it is to change. */
    fun moved(name: String, now: Sounding): Pair<OwnSounds, Sounding?> {
        if (name == on) return this to null
        // Whatever was changed while they were on is theirs.
        val kept = if (on == null) copy(rest = now) else copy(of = of + (on to now))
        val theirs = kept.of[name]
        return if (theirs != null) kept.copy(on = name) to theirs else if (on != null) kept.copy(on = null) to kept.rest else this to null
    }

    fun give(name: String, now: Sounding) = copy(of = of + (name to now), rest = if (on == null) now else rest, on = name)
    fun take(name: String): Pair<OwnSounds, Sounding?> = copy(of = of - name, on = on.takeIf { it != name }) to rest.takeIf { on == name }
}
