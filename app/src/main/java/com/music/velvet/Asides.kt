package com.music.velvet

import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Lyrics
import com.music.velvet.ui.WhyDrawer
import androidx.compose.runtime.produceState
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.model.PlaybackSourceType
import android.widget.Toast
import androidx.compose.material.icons.rounded.HelpOutline
import com.music.velvet.ui.ShareDrawer
import androidx.compose.ui.platform.LocalContext
import com.music.velvet.ui.SpeakerDrawer
import com.music.velvet.ui.MenuRow
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.DirectionsCar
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
    private var shared by mutableStateOf<Pair<Song, Long?>?>(null)
    private var asked by mutableStateOf<Pair<Song, Song?>?>(null)
    private var overPlayer by mutableStateOf(false)

    fun keep(song: Song, overPlayer: Boolean) { this.overPlayer = overPlayer; moment = song }
    /** [atMs] is where the song is now, if it is the one playing. */
    fun share(song: Song, atMs: Long?, overPlayer: Boolean) { this.overPlayer = overPlayer; shared = song to atMs }
    /** Why [song] is here. [after] is the one the app put it after, if it chose it by itself. */
    fun why(song: Song, after: Song?, overPlayer: Boolean) { this.overPlayer = overPlayer; asked = song to after }
    fun sound(overPlayer: Boolean) { this.overPlayer = overPlayer; sound = true }

    /** Called once in each place they can be: the player has a window of its own. */
    @Composable
    fun Here(player: Boolean) {
        val here = overPlayer == player
        // The player going down takes what stood on it along.
        if (player) DisposableEffect(Unit) { onDispose { if (overPlayer) { moment = null; sound = false; shared = null; asked = null } } }
        KeepMoment(moment.takeIf { here }) { moment = null }
        SoundDrawer(sound && here) { sound = false }
        val context = LocalContext.current
        val about = asked?.takeIf { here }
        val reasons by produceState<List<Reason>?>(null, about) {
            value = null
            // One tapped on Home was put forward by the app all the same.
            value = about?.let { (song, after) -> Why.of(song, ListeningStats.heard(), Taste.said.value, after, picked = !song.fromAutoplay && song.playbackSourceType != PlaybackSourceType.HOME && song.playbackSourceType != null) }
        }
        fun said(words: String) { asked = null; Toast.makeText(context, words, Toast.LENGTH_SHORT).show() }
        fun artist(song: Song) = Taste.Artist(ListeningStats.primaryArtist(song.artist) ?: song.artist, song.artistId, song.thumbnailUrl)
        WhyDrawer(
            about?.first, reasons, { asked = null }, { Taste.vote(artist(it), Taste.MORE); said(context.getString(R.string.taste_said_more)) }, { Taste.vote(artist(it), Taste.LESS); said(context.getString(R.string.why_said_less)) },
        ) { Taste.quiet(it); said(context.getString(R.string.why_said_stop, it)) }
        ShareDrawer(shared?.first.takeIf { here }, shared?.second, { shared = null }, { song, from -> shared = null; Links.send(context, song, from) }, { song, from -> shared = null; Links.copy(context, song, from) })
    }
}

/** Asks whether the phone's own speaker will do, wherever they are when they press play. */
@Composable
fun GuardHere(play: () -> Unit) {
    val asking by SpeakerGuard.asking.collectAsStateWithLifecycle()
    val always by SpeakerGuard.on.collectAsStateWithLifecycle()
    SpeakerDrawer(asking, always, SpeakerGuard::set, onWait = SpeakerGuard::waitForThem, onLoud = { SpeakerGuard.outLoud(play) }, onDismiss = SpeakerGuard::never)
}

/** What the playing song's menu has beyond any other's. */
@Composable
fun PlayingBlocks(song: Song, onDone: () -> Unit, onWhy: () -> Unit, onMoment: () -> Unit, onSound: () -> Unit, onParty: () -> Unit, onTakes: () -> Unit, onLoop: () -> Unit) {
    val how by Sound.how.collectAsStateWithLifecycle()
    MenuBlocks {
        MenuBlock(Icons.Rounded.StickyNote2, stringResource(R.string.moment_short), onClick = onMoment)
        MenuBlock(Icons.Rounded.GraphicEq, stringResource(R.string.sound_short), !how.plain, onSound)
        MenuBlock(Icons.Rounded.Groups, stringResource(R.string.party_short), onClick = onParty)
    }
    MenuRow(stringResource(R.string.why), Icons.Rounded.HelpOutline, { onDone(); onWhy() })
    val intros by Intros.kept.collectAsStateWithLifecycle()
    intros.starts[song.videoId]?.let { seconds ->
        MenuRow(stringResource(R.string.intro_back), Icons.Rounded.FirstPage, { Intros.forget(song); onDone() }, description = stringResource(R.string.intro_back_detail, "%d:%02d".format(seconds / 60, seconds % 60)))
    }
    MenuRow(stringResource(R.string.takes), Icons.Rounded.LibraryMusic, onTakes)
    MenuRow(stringResource(R.string.loop), Icons.Rounded.Repeat, onLoop)
    val floating by Floating.on.collectAsStateWithLifecycle()
    MenuRow(stringResource(R.string.floating), Icons.Rounded.Lyrics, { Floating.set(!floating) }, description = stringResource(if (floating) R.string.floating_is_on else R.string.floating_is_off))
    MenuRow(stringResource(R.string.driving), Icons.Rounded.DirectionsCar, { onDone(); Driving.start() })
}
