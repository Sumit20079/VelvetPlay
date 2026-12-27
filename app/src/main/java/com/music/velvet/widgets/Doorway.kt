package com.music.velvet.widgets

import com.music.velvet.Driving
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.MainActivity
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.PlayerDeepLink
import com.music.bitchord.ui.navigation.AppRoute
import com.music.velvet.Asides
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Where in the app a widget leads. Left standing until the app is up and has gone there. */
object Doorway {
    const val PLAYER = "player"
    const val MOMENT = "moment"
    const val FOCUS = "focus"
    const val HEAR = "hear"
    const val REPLAY = "replay"
    const val DRIVE = "drive"
    const val WAKE = "wake"
    private const val EXTRA = "velvet.place"

    private val _asked = MutableStateFlow<String?>(null)
    val asked: StateFlow<String?> = _asked.asStateFlow()

    fun consume(intent: Intent?) {
        val place = intent?.getStringExtra(EXTRA) ?: return
        // An activity is handed the same intent again whenever it is made anew.
        intent.removeExtra(EXTRA)
        _asked.value = place
    }

    fun gone() { _asked.value = null }

    internal fun to(context: Context, place: String): PendingIntent = PendingIntent.getActivity(
        context, place.hashCode(), intent(context, place), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal fun intent(context: Context, place: String): Intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .apply { if (place == PLAYER) putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true) else putExtra(EXTRA, place) }
}

/** Goes where a widget asked, once there is somewhere to go from. */
@Composable
fun Doorman(song: Song?, playerUp: Boolean, go: (AppRoute) -> Unit) {
    val place by Doorway.asked.collectAsStateWithLifecycle()
    val playing by rememberUpdatedState(song)
    val up by rememberUpdatedState(playerUp)
    LaunchedEffect(place) {
        when (place ?: return@LaunchedEffect) {
            Doorway.HEAR -> go(AppRoute.Hear)
            Doorway.FOCUS -> go(AppRoute.Focus)
            Doorway.WAKE -> go(AppRoute.Wake)
            Doorway.REPLAY -> go(AppRoute.Replay)
            Doorway.DRIVE -> Driving.start()
            // The last song is only known once the player has been reached.
            Doorway.MOMENT -> withTimeoutOrNull(4_000) { snapshotFlow { playing }.filterNotNull().first() }?.let { Asides.keep(it, up) } ?: go(AppRoute.Moments)
        }
        Doorway.gone()
    }
}
