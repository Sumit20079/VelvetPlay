package com.music.velvet

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.music.bitchord.data.settings.AppSettings

/**
 * Whether the phone lets the app be while its screen is off. Some makers close
 * what they aren't told to keep, which is an alarm that never rings and a party
 * that drops out. Asked where it matters and nowhere else, with the reason next
 * to it, and never again once they say no.
 */
object Awake {
    fun allowed(context: Context): Boolean = context.getSystemService<PowerManager>()?.isIgnoringBatteryOptimizations(context.packageName) != false

    /** The phone's own question; its list of apps where a maker has taken the question out. */
    @SuppressLint("BatteryLife")
    fun ask(context: Context) {
        val app = Uri.parse("package:${context.packageName}")
        for (way in listOf(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))) {
            if (runCatching { context.startActivity(way) }.isSuccess) return
        }
    }

    internal fun refused(what: String) = AppSettings.note("velvet_awake_$what") == "no"
    internal fun refuse(what: String) = AppSettings.note("velvet_awake_$what", "no")
}

/** What to do about it on the page for [what]: allow it, or don't ask there again. Null while there is nothing to ask. */
class AwakeAsk(val allow: () -> Unit, val refuse: () -> Unit)

@Composable
fun rememberAwakeAsk(what: String): AwakeAsk? {
    val context = LocalContext.current
    var look by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { look++ }
    var no by remember(what) { mutableStateOf(Awake.refused(what)) }
    val allowed = remember(look) { Awake.allowed(context) }
    return if (allowed || no) null else remember(what) { AwakeAsk({ Awake.ask(context) }) { Awake.refuse(what); no = true } }
}
