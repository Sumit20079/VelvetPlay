package com.music.velvet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.IOException

/** How a pair was found to be last time, so that their card can be drawn before they answer. */
@Serializable
data class Met(/** Null while it was never found out. */ val able: Boolean? = null, val noise: Noise? = null, val ears: Boolean = false, val shutOut: Boolean = false)

/**
 * What goes on between the card for a pair of earbuds and the earbuds. Joining
 * them takes a second or two and nothing makes that shorter, so the card starts
 * from what is remembered, a press made meanwhile waits for them, and the link
 * outlives the card for a little while.
 *
 * [scope] has to be one where waiting on a line holds nobody up.
 */
class BudsLink(private val scope: CoroutineScope, met: Met, private val keep: (Met) -> Unit, private val find: () -> Phone?) {
    /** The earbuds, as the phone knows them. */
    interface Phone { val services: Set<String>; val level: Int?; fun line(service: String, secure: Boolean): Line? }
    interface Line { fun connect(); fun read(room: ByteArray): Int; fun write(message: ByteArray); fun close() }

    data class Now(
        val charge: Charge = Charge(), val noise: Noise? = null, /** Asked for, and not yet said to be so. */ val asked: Noise? = null,
        /** They do something about noise, as far as is known. */ val able: Boolean = false,
        /** Left and right each have a charge, as far as is known. */ val ears: Boolean = false,
        val asking: Boolean = true, /** [noise] is from them, not from memory. */ val sure: Boolean = false,
        val notWorn: Boolean = false, val shutOut: Boolean = false,
    )

    private var met = met
    private val _now = MutableStateFlow(Now(noise = met.noise, able = met.able == true, ears = met.ears, shutOut = met.shutOut))
    val now: StateFlow<Now> = _now.asStateFlow()
    @Volatile private var line: Line? = null
    @Volatile private var open = false
    @Volatile private var pending: Noise? = null
    private var link: Job? = null
    private var leaving: Job? = null
    private var wait: Job? = null
    private var turn = 0x10

    /** Their card is on screen. */
    @Synchronized fun enter() {
        leaving?.cancel()
        if (link?.isActive == true) return
        _now.update { it.copy(charge = Charge(), asking = true, sure = false, notWorn = false) }
        link = scope.launch { meet() }
    }

    /** It is not any more, but may well be again in a moment. */
    @Synchronized fun leave() { leaving?.cancel(); leaving = scope.launch { delay(LINGER); hang() } }

    @Synchronized fun hang() { leaving?.cancel(); wait?.cancel(); link?.cancel(); link = null; pending = null; runCatching { line?.close() }; _now.update { it.copy(asked = null, asking = false) } }

    fun ask(noise: Noise) {
        _now.update { it.copy(asked = noise, notWorn = false) }
        // Left where the link finds it before looking whether there is one, or it could fall in between.
        pending = noise
        val there = open
        if (there) { pending = null; scope.launch { say(BudsTalk.ask(noise, next())) } } else enter()
        wait?.cancel()
        // They have the last word: what they never confirmed isn't shown as if they had.
        wait = scope.launch { delay(if (there) 3_000 else 9_000); pending = null; _now.update { it.copy(asked = null) } }
    }

    private suspend fun meet() {
        val phone = find() ?: return _now.update { it.copy(asking = false, able = false) }
        val speaks = phone.services.any { it.equals(BudsTalk.SERVICE, true) }
        _now.update { it.copy(charge = it.charge.with(Charge(whole = phone.level)), able = speaks && met.able != false, ears = met.ears || speaks && met.able == null) }
        val joined = speaks && talk(phone)
        // Left before it came to anything, which says nothing about them.
        currentCoroutineContext().ensureActive()
        if (!joined) {
            _now.update { it.copy(able = false, noise = null, asked = null, shutOut = speaks) }
            if (speaks && met.able != true) remember(met.copy(able = false, noise = null, shutOut = true))
            if (phone.services.any { it.equals(BudsTalk.FAST_PAIR, true) }) chargeOnly(phone)
        }
        _now.update { it.copy(asking = false) }
    }

    /** True once they have said something. Stays here for as long as they go on. */
    private suspend fun talk(phone: Phone): Boolean {
        for (secure in listOf(true, false)) {
            val line = join(phone, BudsTalk.SERVICE, secure) ?: continue
            var spoke = false
            // Asked quickly first. A pair that can't follow is asked again with time to think.
            val nudge = scope.launch {
                delay(1_000)
                if (!known()) for (message in BudsTalk.greeting()) { runCatching { line.write(message) }; delay(120) }
                delay(2_000)
                // A line that says nothing in this time is somebody else's, or isn't what it claims to be.
                if (!spoke) { delay(1_500); if (!spoke) runCatching { line.close() } }
                if (spoke) settle()
            }
            try {
                delay(80)
                for (message in BudsTalk.greeting()) { line.write(message); delay(30) }
                open = true
                pending?.let { pending = null; say(BudsTalk.ask(it, next())) }
                val ear = BudsTalk.Ear(); val room = ByteArray(1024)
                while (currentCoroutineContext().isActive) {
                    val size = line.read(room)
                    if (size < 0) break
                    for (message in ear.hear(room.copyOf(size))) { spoke = true; heard(message) }
                    if (known()) settle()
                }
            } catch (_: IOException) {
            } finally { open = false; nudge.cancel(); runCatching { line.close() }; if (this.line === line) this.line = null }
            if (spoke) return true
        }
        return false
    }

    private fun known() = _now.value.let { it.sure && (it.charge.left != null || it.charge.right != null) }

    /** Everything that was asked is answered, or won't be. */
    private fun settle() {
        if (!_now.value.asking) return
        _now.update { it.copy(asking = false, able = it.sure, shutOut = false, ears = it.charge.left != null || it.charge.right != null) }
        _now.value.let { remember(Met(it.able, it.noise.takeIf { _ -> it.able }, it.ears)) }
    }

    private fun remember(new: Met) { if (new != met) { met = new; keep(new) } }

    private fun heard(message: BudsTalk.Message) {
        BudsTalk.charge(message)?.let { new -> _now.update { it.copy(charge = it.charge.with(new)) } }
        BudsTalk.noise(message)?.let { new ->
            _now.update { it.copy(noise = new, sure = true, able = true, shutOut = false, asked = it.asked.takeIf { asked -> asked != new }) }
            if (!_now.value.asking) remember(met.copy(able = true, noise = new, shutOut = false))
        }
        when (BudsTalk.answer(message)) {
            BudsTalk.Answer.NOT_WORN -> _now.update { it.copy(asked = null, notWorn = true) }
            BudsTalk.Answer.REFUSED -> _now.update { it.copy(asked = null) }
            BudsTalk.Answer.DONE -> scope.launch { delay(250); say(BudsTalk.askNoise(next())) }
            null -> Unit
        }
    }

    @Synchronized private fun next(): Int { turn = if (turn >= 0xB0) 0x10 else turn + 1; return turn }
    private fun say(message: ByteArray) { runCatching { line?.write(message) } }

    private suspend fun chargeOnly(phone: Phone) {
        val line = join(phone, BudsTalk.FAST_PAIR, true) ?: return
        val hush = scope.launch { delay(3_000); runCatching { line.close() } }
        var said = ByteArray(0); val room = ByteArray(256)
        try {
            while (said.size < 2_000) {
                val size = line.read(room)
                if (size < 0) break
                said += room.copyOf(size)
                val charge = BudsTalk.fastPair(said) ?: continue
                _now.update { it.copy(charge = it.charge.with(charge)) }
                break
            }
        } catch (_: IOException) {} finally { hush.cancel(); runCatching { line.close() }; if (this.line === line) this.line = null }
    }

    private suspend fun join(phone: Phone, service: String, secure: Boolean): Line? {
        if (!currentCoroutineContext().isActive) return null
        val new = phone.line(service, secure) ?: return null
        line = new
        val late = scope.launch { delay(6_000); runCatching { new.close() } }
        return try { new.connect(); new } catch (_: Exception) { runCatching { new.close() }; if (line === new) line = null; null } finally { late.cancel() }
    }

    companion object { const val LINGER = 45_000L }
}
