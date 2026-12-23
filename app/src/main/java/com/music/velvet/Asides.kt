package com.music.velvet

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.velvet.ui.KeepMoment
import com.music.velvet.ui.MenuBlock
import com.music.velvet.ui.MenuBlocks
import com.music.velvet.ui.SoundDrawer

/** The drawers of our own that rise over the player, or over a page when it is down. */
object Asides {
    internal var moment by mutableStateOf<Song?>(null)
    internal var sound by mutableStateOf(false)
    private var overPlayer by mutableStateOf(false)

    fun keep(song: Song, overPlayer: Boolean) { this.overPlayer = overPlayer; moment = song }
    fun sound(overPlayer: Boolean) { this.overPlayer = overPlayer; sound = true }

    /** Called once in each place they can be: the player has a window of its own. */
    @Composable
    fun Here(player: Boolean) {
        val here = overPlayer == player
        // The player going down takes what stood on it along.
        if (player) DisposableEffect(Unit) { onDispose { if (overPlayer) { moment = null; sound = false } } }
        KeepMoment(moment.takeIf { here }) { moment = null }
        SoundDrawer(sound && here) { sound = false }
    }
}

/** What the playing song's menu has beyond any other's. */
@Composable
fun PlayingBlocks(onMoment: () -> Unit, onSound: () -> Unit, onParty: () -> Unit) {
    val how by Sound.how.collectAsStateWithLifecycle()
    MenuBlocks {
        MenuBlock(Icons.Rounded.StickyNote2, stringResource(R.string.moment_short), onClick = onMoment)
        MenuBlock(Icons.Rounded.GraphicEq, stringResource(R.string.sound_short), !how.plain, onSound)
        MenuBlock(Icons.Rounded.Groups, stringResource(R.string.party_short), onClick = onParty)
    }
}
