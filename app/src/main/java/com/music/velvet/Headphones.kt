package com.music.velvet

import kotlinx.coroutines.flow.MutableSharedFlow
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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

/** The paired earbuds of one name, and how the phone gets to them. */
@SuppressLint("MissingPermission")
object Buds {
    private const val KEY = "velvet_buds"
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val links = HashMap<String, BudsLink>()
    private var met: Map<String, Met>? = null

    /** One for each pair, which is there from one opening of the panel to the next. */
    fun of(context: Context, name: String): BudsLink = links.getOrPut(name) {
        val app = context.applicationContext
        BudsLink(scope, met()[name] ?: Met(), { keep(name, it) }) { named(app, name)?.let(::Paired) }
    }

    @Synchronized private fun met() = met ?: (AppSettings.note(KEY)?.let { runCatching { json.decodeFromString<Map<String, Met>>(it) }.getOrNull() } ?: emptyMap()).also { met = it }
    @Synchronized private fun keep(name: String, new: Met) { met = met() + (name to new); AppSettings.note(KEY, json.encodeToString(met())) }

    private class Paired(private val device: BluetoothDevice) : BudsLink.Phone {
        override val services = device.uuids.orEmpty().map { it.uuid.toString().lowercase() }.toSet()

        /** The one number the phone itself shows for them. */
        override val level = runCatching { device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int }.getOrNull()?.takeIf { it in 1..100 }

        override fun line(service: String, secure: Boolean): BudsLink.Line? {
            val id = UUID.fromString(service)
            val socket = runCatching { if (secure) device.createRfcommSocketToServiceRecord(id) else device.createInsecureRfcommSocketToServiceRecord(id) }.getOrNull() ?: return null
            return object : BudsLink.Line {
                override fun connect() = socket.connect()
                override fun read(room: ByteArray) = socket.inputStream.read(room)
                override fun write(message: ByteArray) = socket.outputStream.write(message)
                override fun close() = socket.close()
            }
        }
    }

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

/** Under the output that is playing, where that is something worn. */
@Composable
fun HeadphonesHere(output: AudioOutputDevice, onDone: () -> Unit) {
    if (output.kind != AudioOutputKind.BLUETOOTH && output.kind != AudioOutputKind.WIRED && output.kind != AudioOutputKind.USB) return
    val context = LocalContext.current
    val wireless = output.kind == AudioOutputKind.BLUETOOTH
    val buds = remember(output.id, output.name) { if (wireless) Buds.of(context, output.name) else null }
    // Coming back counts as well: the noise can be changed on their own page.
    LifecycleResumeEffect(buds) { buds?.enter(); onPauseOrDispose { buds?.leave() } }
    val now by (buds?.now ?: remember { MutableStateFlow(BudsLink.Now(asking = false)) }).collectAsStateWithLifecycle()
    val sounds by OwnSound.kept.collectAsStateWithLifecycle()
    val on by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val preset by AppSettings.equalizerPreset.collectAsStateWithLifecycle()
    // Known by the name the player itself has for it, which is what tells when it is on.
    val name = OwnSound.nameOf(AudioOutputStatus.current.collectAsStateWithLifecycle().value)
    HeadphoneCard(
        now.charge, now.asked ?: now.noise, now.able, now.ears, now.asking, now.sure, now.notWorn, now.shutOut,
        own = name in sounds.of, sound = if (on) preset.localizedLabel() else stringResource(com.music.bitchord.R.string.off),
        onNoise = { buds?.ask(it) },
        onOwn = { own: Boolean -> OwnSound.set(name.orEmpty(), own) }.takeIf { name != null },
        onEqualizer = { onDone(); OwnSound.equalizer.tryEmit(Unit) },
        // Their own page wants the same link.
        onMore = { buds?.hang(); Buds.openTheirPage(context) }.takeIf { wireless },
    )
}
