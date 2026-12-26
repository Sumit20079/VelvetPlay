package com.music.velvet.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.velvet.Tongue
import org.jetbrains.compose.resources.stringResource

/** The three ways to ask what a song is: let it play, sing its words, or hum it. */
enum class HearBy { PLAY, SING, HUM }

/** Where finding a song by singing it has got to. */
sealed interface Sung {
    data object Idle : Sung
    data object Deaf : Sung
    /** This phone can't turn speech into words. */
    data object Cannot : Sung
    /** What it makes of it so far. */
    data class Listening(val words: String) : Sung
    data object Nothing : Sung
    /** Null while they are being looked for. */
    data class Heard(val words: String, val songs: List<Song>?) : Sung
}

/** Names a song that is playing in the room, or only in somebody's head. */
@Composable
fun HearPage(
    by: HearBy,
    onBy: (HearBy) -> Unit,
    state: Hearing,
    onListen: () -> Unit,
    onStop: () -> Unit,
    onPlay: (Hearing.Found) -> Unit,
    sung: Sung,
    tongue: Tongue,
    onTongue: (Tongue) -> Unit,
    onSing: () -> Unit,
    onWords: (String) -> Unit,
    onPlaySong: (Song) -> Unit,
    onHum: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = PAGE_GUTTER), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.hear_title), Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), Color.White, style = MaterialTheme.typography.displayMedium)
        Ways(by, onBy)
        when (by) {
            HearBy.PLAY -> Play(state, onListen, onStop, onPlay, { onBy(HearBy.SING) }, Modifier.weight(1f))
            HearBy.SING -> Sing(sung, tongue, onTongue, onSing, onStop, onWords, onPlaySong, Modifier.weight(1f))
            HearBy.HUM -> {
                Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
                    Listener(false, Icons.Rounded.GraphicEq, onHum)
                    Say(stringResource(Res.string.hum_title), stringResource(Res.string.hum_detail))
                }
                WordBlock(null, stringResource(Res.string.hum_open), Modifier.fillMaxWidth(), LocalTint.current.accent, LocalTint.current.deep, onHum)
            }
        }
        Text(
            stringResource(when (by) { HearBy.PLAY -> Res.string.hear_note; HearBy.SING -> Res.string.sing_note; HearBy.HUM -> Res.string.hum_note }),
            Modifier.padding(top = 14.dp, bottom = 18.dp), Color.White.copy(alpha = .56f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Ways(by: HearBy, onBy: (HearBy) -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = .08f)).padding(6.dp), Arrangement.spacedBy(6.dp)) {
        for ((way, icon, label) in listOf(
            Triple(HearBy.PLAY, Icons.Rounded.MusicNote, Res.string.ask_play),
            Triple(HearBy.SING, Icons.Rounded.Mic, Res.string.ask_sing),
            Triple(HearBy.HUM, Icons.Rounded.GraphicEq, Res.string.ask_hum),
        )) {
            val on = way == by
            val ink = if (on) tint.deep else Color.White
            Row(
                Modifier.weight(1f).semantics { selected = on; role = Role.Tab }.tap { if (!on) { haptics.play(Haptic.Select); onBy(way) } }.clip(RoundedCornerShape(23.dp))
                    .background(if (on) tint.accent else Color.Transparent).height(52.dp),
                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(23.dp), ink)
                Text(stringResource(label), color = ink, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }
    }
}

/** The big button, with rings going out from it while it listens. */
@Composable
private fun Listener(busy: Boolean, icon: ImageVector, onTap: () -> Unit) {
    val tint = LocalTint.current
    Box(Modifier.size(270.dp), Alignment.Center) {
        if (busy) {
            val pulse = rememberInfiniteTransition(label = "hearing").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "pulse")
            for (i in 0..2) Box(
                Modifier.size(172.dp).graphicsLayer { val p = (pulse.value + i / 3f) % 1f; scaleX = 1f + p * .56f; scaleY = scaleX; alpha = (1f - p) * .4f }
                    .clip(RoundedCornerShape(60.dp)).background(tint.accent),
            )
        }
        BlockButton(icon, stringResource(Res.string.hear_title), onTap, Modifier.size(172.dp), tint.accent, tint.deep, 78.dp, RoundedCornerShape(60.dp))
    }
}

@Composable
private fun Say(what: String, more: String? = null) {
    Text(what, Modifier.fillMaxWidth(), Color.White, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    if (more != null) Text(more, Modifier.fillMaxWidth().padding(top = 6.dp, start = 8.dp, end = 8.dp), Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Play(state: Hearing, onListen: () -> Unit, onStop: () -> Unit, onPlay: (Hearing.Found) -> Unit, onSing: () -> Unit, modifier: Modifier) {
    val tint = LocalTint.current
    AnimatedContent(state, modifier.fillMaxWidth(), contentAlignment = Alignment.Center, label = "hearing") { now ->
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            if (now is Hearing.Found) {
                Cover(now.art, 1080, Modifier.size(240.dp), RoundedCornerShape(42.dp))
                Text(now.title, Modifier.padding(top = 20.dp), Color.White, style = MaterialTheme.typography.headlineLarge.roomFor(now.title), textAlign = TextAlign.Center, maxLines = 2)
                Text(now.artist, Modifier.padding(top = 2.dp), tint.accent, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = 2)
                Row(Modifier.padding(top = 22.dp), Arrangement.spacedBy(8.dp)) {
                    WordBlock(Icons.Rounded.PlayArrow, stringResource(Res.string.hear_find), Modifier.weight(1f), tint.accent, tint.deep) { onPlay(now) }
                    BlockButton(Icons.Rounded.Refresh, stringResource(Res.string.hear_again), onListen)
                }
                return@Column
            }
            val busy = now == Hearing.Listening || now == Hearing.Thinking
            Column(Modifier.weight(1f), Arrangement.Center, Alignment.CenterHorizontally) {
                Listener(busy, if (busy) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote, if (busy) onStop else onListen)
                when (now) {
                    Hearing.Listening -> Say(stringResource(Res.string.hear_listening), stringResource(Res.string.hear_near))
                    Hearing.Thinking -> Say(stringResource(Res.string.hear_thinking))
                    Hearing.Nothing -> Say(stringResource(Res.string.hear_nothing))
                    Hearing.Offline -> Say(stringResource(Res.string.hear_offline))
                    Hearing.Deaf -> Say(stringResource(Res.string.hear_mic))
                    else -> Say(stringResource(Res.string.hear_idle))
                }
            }
            WordBlock(null, stringResource(Res.string.hear_not_recording), Modifier.fillMaxWidth(), onClick = onSing)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sing(
    state: Sung, tongue: Tongue, onTongue: (Tongue) -> Unit, onSing: () -> Unit, onStop: () -> Unit, onWords: (String) -> Unit, onPlaySong: (Song) -> Unit, modifier: Modifier,
) {
    val tint = LocalTint.current
    var choosing by remember { mutableStateOf(false) }
    if (state is Sung.Heard) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 16.dp), Arrangement.spacedBy(12.dp)) {
            HeardWords(state.words, onSing, onWords)
            val songs = state.songs
            when {
                songs == null -> Box(Modifier.fillMaxWidth().padding(vertical = 50.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(34.dp), tint.accent, 4.dp) }
                songs.isEmpty() -> Say("", stringResource(Res.string.sing_none))
                else -> {
                    Text(stringResource(Res.string.sing_songs), Modifier.padding(top = 4.dp), Color.White, style = MaterialTheme.typography.titleLarge)
                    songs.forEachIndexed { i, song -> Hit(song, i == 0) { onPlaySong(song) } }
                }
            }
        }
    } else Column(modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        val busy = state is Sung.Listening
        Listener(busy, Icons.Rounded.Mic, if (busy) onStop else onSing)
        when (state) {
            is Sung.Listening -> Say(state.words.ifBlank { stringResource(Res.string.sing_listening) }, stringResource(Res.string.sing_real).takeIf { state.words.isBlank() })
            Sung.Deaf -> Say(stringResource(Res.string.hear_mic))
            Sung.Cannot -> Say("", stringResource(Res.string.sing_cannot))
            Sung.Nothing -> Say(stringResource(Res.string.sing_nothing))
            else -> Say(stringResource(Res.string.sing_idle), stringResource(Res.string.sing_real))
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = .085f))) {
        Row(Modifier.fillMaxWidth().tap { choosing = !choosing }.height(56.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.sing_for), Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleMedium)
            Text(tongue.label, color = tint.accent, style = MaterialTheme.typography.titleMedium)
            Icon(if (choosing) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess, null, Modifier.padding(start = 4.dp).size(24.dp), tint.accent)
        }
        if (choosing) FlowRow(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            for (t in Tongue.entries.sortedBy { it != Tongue.ENGLISH && it != Tongue.BENGALI && it != Tongue.HINDI }) Pill(t.label, t == tongue) { onTongue(t); choosing = false }
        }
    }
}

/** What the phone made of the singing, which can be put right by hand. */
@Composable
private fun HeardWords(words: String, onSing: () -> Unit, onWords: (String) -> Unit) {
    val tint = LocalTint.current
    var text by remember(words) { mutableStateOf(words) }
    var fixing by remember(words) { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(fixing) { if (fixing) focus.requestFocus() }
    fun done() { fixing = false; if (text.isNotBlank()) onWords(text.trim()) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tint.mid).padding(20.dp), Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.sing_heard), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.titleSmall)
        if (fixing) BasicTextField(
            text, { text = it }, Modifier.fillMaxWidth().focusRequester(focus), cursorBrush = SolidColor(tint.accent),
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Color.White), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { done() },
        ) else Text(words, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (fixing) Pill(stringResource(Res.string.sing_search), true, Icons.Rounded.Search, ::done) else {
                Pill(stringResource(Res.string.sing_fix), icon = Icons.Rounded.Edit) { fixing = true }
                Pill(stringResource(Res.string.sing_again), icon = Icons.Rounded.Mic, onClick = onSing)
            }
        }
    }
}

@Composable
private fun Hit(song: Song, best: Boolean, onClick: () -> Unit) {
    val tint = LocalTint.current
    Row(
        Modifier.fillMaxWidth().tap(onClick = onClick).clip(RoundedCornerShape(26.dp)).background(if (best) tint.accent.copy(alpha = .18f) else Color.White.copy(alpha = .06f)).padding(8.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Cover(song.thumbnailUrl, 240, Modifier.size(62.dp), RoundedCornerShape(20.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = tint.accent, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(end = 10.dp).size(28.dp), Color.White)
    }
}
