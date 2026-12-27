package com.music.velvet

import kotlinx.coroutines.flow.MutableSharedFlow
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.EqualizerMode
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.ui.player.AudioOutputDevice
import com.music.bitchord.ui.player.AudioOutputKind
import com.music.bitchord.ui.screens.localizedLabel
import com.music.velvet.ui.HeadphoneCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

/** An equalizer for each pair of headphones that was given one, put on when they are. */
object OwnSound {
    private const val KEY = "velvet_own_sound"
    private val json = Json { ignoreUnknownKeys = true }
    private val _kept = MutableStateFlow(OwnSounds())
    val kept: StateFlow<OwnSounds> = _kept.asStateFlow()
    private var watch: Job? = null

    fun open() {
        _kept.value = AppSettings.note(KEY)?.let { runCatching { json.decodeFromString<OwnSounds>(it) }.getOrNull() } ?: OwnSounds()
        if (watch != null) return
        watch = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            AudioOutputStatus.current.map(::nameOf).distinctUntilChanged().collect { name ->
                if (name == null || _kept.value.of.isEmpty()) return@collect
                val (kept, wear) = _kept.value.moved(name, now())
                keep(kept)
                wear?.let(::wear)
            }
        }
    }

    fun set(name: String, own: Boolean) {
        if (own) keep(_kept.value.give(name, now())) else { val (kept, wear) = _kept.value.take(name); keep(kept); wear?.let(::wear) }
    }

    /** By what sort of thing it is as well: a phone calls whatever is on its wire by the phone's own name. */
    fun nameOf(output: AudioOutputStatus.Snapshot): String? = if (output.activeDeviceId == null) null else "${output.routeKind.name} ${output.deviceName}"

    /** Asked for from the output panel, which has no way of its own to other pages. */
    val equalizer = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private fun keep(kept: OwnSounds) { if (kept != _kept.value) { _kept.value = kept; AppSettings.note(KEY, json.encodeToString(kept)) } }
    private fun now() = with(AppSettings) { Sounding(equalizerEnabled.value, equalizerMode.value.name, equalizerToneX.value, equalizerToneY.value, equalizerFocused.value, equalizerBalance.value, equalizerBands.value) }
    private fun wear(sound: Sounding) = with(AppSettings) {
        runCatching { setEqualizerMode(EqualizerMode.valueOf(sound.mode)) }
        setEqualizerTone(sound.x, sound.y); setEqualizerFocused(sound.focused); setEqualizerBalance(sound.balance)
        setEqualizerBands(sound.bands); setEqualizerEnabled(sound.on)
    }
}

/**
 * A pair of earbuds, for as long as their card is on screen. Their own link is
 * tried first. Some phones keep it for themselves, and then only the charge is
 * to be had, by one of the ways that are open to anybody.
 */
@SuppressLint("MissingPermission")
class Buds(private val context: Context, private val device: BluetoothDevice, private val scope: CoroutineScope) {
    data class Now(val charge: Charge = Charge(), val noise: Noise? = null, /** Asked for, and not yet said to be so. */ val asked: Noise? = null, val notWorn: Boolean = false, val asking: Boolean = true, val shutOut: Boolean = false)

    private val _now = MutableStateFlow(Now())
    val now: StateFlow<Now> = _now.asStateFlow()
    private var socket: BluetoothSocket? = null
    private var turn = 0x10
    private var wait: Job? = null

    fun open() = scope.launch(Dispatchers.IO) {
        level()?.let { whole -> _now.update { it.copy(charge = it.charge.with(Charge(whole = whole))) } }
        val services = device.uuids.orEmpty().map { it.uuid.toString().lowercase() }
        val speaks = BudsTalk.SERVICE.lowercase() in services
        val joined = speaks && talk()
        if (!joined) {
            _now.update { it.copy(shutOut = speaks) }
            if (BudsTalk.FAST_PAIR in services) chargeOnly()
        }
        _now.update { it.copy(asking = false) }
    }

    /** True once they have said something. Stays here for as long as they go on. */
    private suspend fun talk(): Boolean {
        var spoke = false
        for (secure in listOf(true, false)) {
            val line = join(BudsTalk.SERVICE, secure) ?: continue
            socket = line
            // A line that says nothing in this time is somebody else's, or isn't what it claims to be.
            val silence = scope.launch(Dispatchers.IO) { delay(5_000); if (!spoke) runCatching { line.close() } }
            try {
                delay(300)
                for (message in BudsTalk.greeting()) { line.outputStream.write(message); delay(120) }
                val ear = BudsTalk.Ear(); val room = ByteArray(1024)
                while (currentCoroutineContext().isActive) {
                    val size = line.inputStream.read(room)
                    if (size < 0) break
                    for (message in ear.hear(room.copyOf(size))) {
                        spoke = true
                        heard(message)
                    }
                    if (spoke) _now.update { it.copy(asking = false, shutOut = false) }
                }
            } catch (_: java.io.IOException) {
            } finally { silence.cancel(); runCatching { line.close() }; socket = null }
            if (spoke) return true
        }
        return spoke
    }

    private fun heard(message: BudsTalk.Message) {
        BudsTalk.charge(message)?.let { new -> _now.update { it.copy(charge = it.charge.with(new)) } }
        BudsTalk.noise(message)?.let { new -> _now.update { it.copy(noise = new, asked = it.asked.takeIf { asked -> asked != new }) } }
        when (BudsTalk.answer(message)) {
            BudsTalk.Answer.NOT_WORN -> _now.update { it.copy(asked = null, notWorn = true) }
            BudsTalk.Answer.REFUSED -> _now.update { it.copy(asked = null) }
            BudsTalk.Answer.DONE -> scope.launch(Dispatchers.IO) { delay(250); say(BudsTalk.askNoise(next())) }
            null -> Unit
        }
    }

    fun ask(noise: Noise) {
        _now.update { it.copy(asked = noise, notWorn = false) }
        scope.launch(Dispatchers.IO) { say(BudsTalk.ask(noise, next())) }
        wait?.cancel()
        // They have the last word: what they never confirmed isn't shown as if they had.
        wait = scope.launch { delay(3_000); _now.update { it.copy(asked = null) } }
    }

    private fun next(): Int { turn = if (turn >= 0xB0) 0x10 else turn + 1; return turn }
    private fun say(message: ByteArray) { runCatching { socket?.outputStream?.write(message) } }

    private suspend fun chargeOnly() {
        val line = join(BudsTalk.FAST_PAIR, true) ?: return
        val hush = scope.launch(Dispatchers.IO) { delay(3_000); runCatching { line.close() } }
        var said = ByteArray(0); val room = ByteArray(256)
        try {
            while (said.size < 2_000) {
                val size = line.inputStream.read(room)
                if (size < 0) break
                said += room.copyOf(size)
                val charge = BudsTalk.fastPair(said) ?: continue
                _now.update { it.copy(charge = it.charge.with(charge)) }
                break
            }
        } catch (_: java.io.IOException) {} finally { hush.cancel(); runCatching { line.close() } }
    }

    private suspend fun join(service: String, secure: Boolean): BluetoothSocket? {
        val id = UUID.fromString(service)
        val line = runCatching { if (secure) device.createRfcommSocketToServiceRecord(id) else device.createInsecureRfcommSocketToServiceRecord(id) }.getOrNull() ?: return null
        val late = scope.launch(Dispatchers.IO) { delay(6_000); runCatching { line.close() } }
        return try { line.connect(); line } catch (_: Exception) { runCatching { line.close() }; null } finally { late.cancel() }
    }

    /** The one number the phone itself shows for them. */
    private fun level(): Int? = runCatching { device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int }.getOrNull()?.takeIf { it in 1..100 }

    fun close() { wait?.cancel(); runCatching { socket?.close() } }

    companion object {
        /** The paired device the phone calls [name], the one that is joined before one that only has the same name. */
        fun named(context: Context, name: String): BluetoothDevice? {
            if (!Driving.seesBluetooth(context)) return null
            val paired = runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices }.getOrNull().orEmpty().filter { it.name == name || runCatching { it.alias }.getOrNull() == name }
            return paired.firstOrNull { runCatching { it.javaClass.getMethod("isConnected").invoke(it) as Boolean }.getOrDefault(false) } ?: paired.firstOrNull()
        }

        /** Where the phone keeps everything else these can do. */
        fun openTheirPage(context: Context) {
            val own = listOf("com.oplus.melody", "com.heytap.headset").firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
            for (intent in listOfNotNull(own, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}

/** Under the output that is playing, where that is something worn. */
@Composable
fun HeadphonesHere(output: AudioOutputDevice, onDone: () -> Unit) {
    if (output.kind != AudioOutputKind.BLUETOOTH && output.kind != AudioOutputKind.WIRED && output.kind != AudioOutputKind.USB) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wireless = output.kind == AudioOutputKind.BLUETOOTH
    val buds = remember(output.id, output.name) { if (wireless) Buds.named(context, output.name)?.let { Buds(context.applicationContext, it, scope) } else null }
    DisposableEffect(buds) { buds?.open(); onDispose { buds?.close() } }
    val now by (buds?.now ?: remember { MutableStateFlow(Buds.Now(asking = false)) }).collectAsStateWithLifecycle()
    val sounds by OwnSound.kept.collectAsStateWithLifecycle()
    val on by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val preset by AppSettings.equalizerPreset.collectAsStateWithLifecycle()
    // Known by the name the player itself has for it, which is what tells when it is on.
    val name = OwnSound.nameOf(AudioOutputStatus.current.collectAsStateWithLifecycle().value)
    HeadphoneCard(
        now.charge, now.asked ?: now.noise, now.asking && wireless, now.notWorn, now.shutOut,
        own = name in sounds.of, sound = if (on) preset.localizedLabel() else stringResource(com.music.bitchord.R.string.off),
        onNoise = { buds?.ask(it) },
        onOwn = { own: Boolean -> OwnSound.set(name.orEmpty(), own) }.takeIf { name != null },
        onEqualizer = { onDone(); OwnSound.equalizer.tryEmit(Unit) },
        onMore = { Buds.openTheirPage(context) }.takeIf { wireless },
    )
}
