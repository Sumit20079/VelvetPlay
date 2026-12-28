package com.music.velvet.ui

import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.velvet.Packed
import com.music.velvet.Wake
import org.jetbrains.compose.resources.stringResource
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private fun clock(time: LocalTime, whole: Boolean): String = time.format(DateTimeFormatter.ofPattern(if (whole) "H:mm" else "h:mm"))
private fun half(time: LocalTime, whole: Boolean): String = if (whole) "" else time.format(DateTimeFormatter.ofPattern("a", Locale.ENGLISH))

/** Setting the alarm. */
@Composable
fun WakePage(
    wake: Wake,
    now: ZonedDateTime,
    /** Whether the phone counts to 24. */
    whole: Boolean,
    saved: Boolean,
    /** The phone's own alarm volume is all the way down. */
    silent: Boolean,
    /** The phone won't let it come up over the lock screen. */
    hidden: Boolean,
    /** The phone may close the app overnight. */
    drowsy: Boolean,
    contentPadding: PaddingValues,
    onOn: (Boolean) -> Unit,
    onTime: () -> Unit,
    onDay: (Int) -> Unit,
    onSong: () -> Unit,
    onFresh: (Boolean) -> Unit,
    onQuiet: (Boolean) -> Unit,
    onSnooze: () -> Unit,
    onAllow: () -> Unit,
    onAwake: () -> Unit,
    onNotAwake: () -> Unit,
) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val soft = Color.White.copy(alpha = .74f)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(16.dp)) {
        val ink = if (wake.on) tint.deep else Color.White
        Column(Modifier.fillMaxWidth().tap(onClick = onTime).raised(RoundedCornerShape(38.dp), if (wake.on) tint.accent else Color.White.copy(alpha = .1f)).padding(start = 24.dp, end = 22.dp, top = 14.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val at = LocalTime.of(wake.hour, wake.minute); val big = MaterialTheme.typography.displayLarge
                Row(Modifier.weight(1f)) {
                    Text(clock(at, whole), Modifier.alignByBaseline(), ink, style = big.copy(fontSize = big.fontSize * 1.75f, lineHeight = big.fontSize * 1.9f), maxLines = 1)
                    if (!whole) Text(half(at, whole), Modifier.alignByBaseline().padding(start = 6.dp), ink, style = MaterialTheme.typography.titleLarge)
                }
                // On its own colour the switch would not be seen: it takes the other one.
                CompositionLocalProvider(LocalTint provides if (wake.on) tint.copy(accent = tint.deep, deep = tint.accent) else tint) { Flip(wake.on, { haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff); onOn(it) }) }
            }
            Text(
                if (!wake.on) stringResource(Res.string.wake_off) else {
                    val left = Duration.between(now, wake.next(now)).plusSeconds(59).toMinutes()
                    if (left < 60) stringResource(Res.string.wake_in_minutes, left.toInt()) else if (left < 48 * 60) stringResource(Res.string.wake_in_hours, (left / 60).toInt(), (left % 60).toInt()) else stringResource(Res.string.wake_in_days, (left / 1440).toInt())
                },
                color = ink.copy(alpha = .86f), style = MaterialTheme.typography.titleMedium,
            )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp)) {
            for (day in DayOfWeek.entries) {
                val on = day.value in wake.days
                val name = day.getDisplayName(TextStyle.FULL, Locale.getDefault())
                Box(
                    Modifier.weight(1f).tap { haptics.play(Haptic.Select); onDay(day.value) }.raised(RoundedCornerShape(20.dp), if (on) tint.accent else Color.White.copy(alpha = .1f)).height(52.dp).semantics { selected = on; contentDescription = name },
                    Alignment.Center,
                ) { Text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = if (on) tint.deep else soft, style = MaterialTheme.typography.titleMedium) }
            }
        }
        if (wake.days.isEmpty()) Text(stringResource(Res.string.wake_once), color = soft, style = MaterialTheme.typography.bodyMedium)
        if (silent) Notice(stringResource(Res.string.wake_silent), null, null)
        if (hidden) Notice(stringResource(Res.string.wake_hidden), stringResource(Res.string.wake_allow), onAllow)
        if (drowsy) KeepAwake(stringResource(Res.string.awake_alarm), onAwake, onNotAwake)
        val song = wake.song
        Column(Modifier.fillMaxWidth().raised(RoundedCornerShape(32.dp), tint.lift.copy(alpha = .62f)).padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (song != null) Cover(song.art, 240, Modifier.size(72.dp), RoundedCornerShape(24.dp))
                else Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = .1f)), Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, Modifier.size(34.dp), tint.accent) }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(song?.title ?: stringResource(Res.string.wake_no_song), color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (song != null) Text(song.artist, color = soft, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Pill(stringResource(if (song == null) Res.string.wake_choose else Res.string.wake_change), onClick = onSong)
            }
            if (song != null && (saved || wake.on)) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (saved) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint.accent) else CircularProgressIndicator(Modifier.size(18.dp), tint.accent, 2.5.dp)
                Text(stringResource(if (saved) Res.string.wake_saved else Res.string.wake_saving), color = tint.accent, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Column {
            Choice(stringResource(Res.string.wake_fresh), stringResource(Res.string.wake_fresh_detail)) { Flip(wake.fresh, onFresh) }
            Choice(stringResource(Res.string.wake_quiet), stringResource(Res.string.wake_quiet_detail)) { Flip(wake.quiet, onQuiet) }
            Choice(stringResource(Res.string.wake_snooze), stringResource(Res.string.wake_snooze_detail)) { Pill(stringResource(Res.string.wake_minutes, wake.snooze), onClick = onSnooze) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Asks for the phone to let the app be, saying first what for. */
@Composable
fun KeepAwake(why: String, onAllow: () -> Unit, onNo: () -> Unit, modifier: Modifier = Modifier) {
    val tint = LocalTint.current
    Column(modifier.fillMaxWidth().raised(RoundedCornerShape(30.dp), tint.lift.copy(alpha = .62f)).padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BatterySaver, null, Modifier.size(28.dp), tint.accent)
            Text(why, Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleSmall)
        }
        Row(Modifier.align(Alignment.End), Arrangement.spacedBy(8.dp)) {
            Pill(stringResource(Res.string.awake_no), onClick = onNo)
            Pill(stringResource(Res.string.wake_allow), true, onClick = onAllow)
        }
    }
}

@Composable
private fun Notice(text: String, act: String?, onAct: (() -> Unit)?) = Row(Modifier.fillMaxWidth().raised(RoundedCornerShape(26.dp), Color(0xFFFFB39C)).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f), Color(0xFF2A0F07), style = MaterialTheme.typography.titleSmall)
    if (act != null && onAct != null) Text(act, Modifier.padding(start = 10.dp).tap(onClick = onAct).clip(RoundedCornerShape(18.dp)).background(Color(0xFF2A0F07)).padding(horizontal = 16.dp, vertical = 11.dp), Color(0xFFFFD9CC), style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Choice(name: String, detail: String, act: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(detail, color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium)
    }
    act()
}

/** Over the lock screen while it rings. Made to be hit half asleep: the way to more sleep is the largest thing on it. */
@Composable
fun WakeRing(
    name: String,
    time: LocalTime,
    whole: Boolean,
    date: LocalDate,
    song: Packed?,
    snooze: Int,
    onSnooze: () -> Unit,
    onStop: () -> Unit,
    /** Null where it is only a tone. */
    onKeep: (() -> Unit)?,
) = Dressed(song?.art) {
    val tint = LocalTint.current
    Box(Modifier.fillMaxSize().background(tint.deep)) {
        if (song?.art != null) Cover(song.art, 1080, Modifier.fillMaxSize(), RectangleShape)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.deep.copy(alpha = .62f), .34f to tint.deep.copy(alpha = .3f), .58f to tint.deep.copy(alpha = .72f), .8f to tint.deep)))
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val hello = stringResource(when (time.hour) { in 4..11 -> Res.string.wake_morning; in 12..16 -> Res.string.wake_afternoon; else -> Res.string.wake_evening })
            Text(if (name.isBlank()) hello else "$hello, $name", Modifier.padding(top = 26.dp), Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            val big = MaterialTheme.typography.displayLarge
            Row {
                Text(clock(time, whole), Modifier.alignByBaseline(), Color.White, style = big.copy(fontSize = big.fontSize * 2.4f, lineHeight = big.fontSize * 2.5f), maxLines = 1)
                if (!whole) Text(half(time, whole), Modifier.alignByBaseline().padding(start = 6.dp), Color.White, style = MaterialTheme.typography.titleLarge)
            }
            Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            if (song != null) Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 18.dp)) {
                Text(song.title, color = Color.White, style = MaterialTheme.typography.headlineLarge.roomFor(song.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = tint.accent, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().tap(onClick = onSnooze).raised(RoundedCornerShape(36.dp), tint.accent).height(104.dp),
                Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Alarm, null, Modifier.size(32.dp), tint.deep)
                Text(stringResource(Res.string.wake_more, snooze), color = tint.deep, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            }
            Row(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(12.dp)) {
                Quiet(stringResource(Res.string.wake_stop), Modifier.weight(1f), onStop)
                if (onKeep != null) Quiet(stringResource(Res.string.wake_keep), Modifier.weight(1.24f), onKeep)
            }
        }
    }
}

@Composable
private fun Quiet(label: String, modifier: Modifier, onClick: () -> Unit) = Box(modifier.tap(onClick = onClick).raised(RoundedCornerShape(30.dp), Color.White.copy(alpha = .2f)).height(76.dp), Alignment.Center) {
    Text(label, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1)
}

/** A song to be woken by. */
@Composable
fun WakeSongs(words: String, onWords: (String) -> Unit, /** Null while they are looked for. */ songs: List<Song>?, chosen: String?, contentPadding: PaddingValues, onPick: (Song) -> Unit) {
    val tint = LocalTint.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            BasicTextField(
                words, { onWords(it.take(80)) }, Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER), singleLine = true, textStyle = MaterialTheme.typography.titleMedium.copy(color = Color.White), cursorBrush = SolidColor(tint.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                decorationBox = { field ->
                    Box(Modifier.raised(RoundedCornerShape(24.dp), Color.White.copy(alpha = .11f)).height(56.dp).padding(horizontal = 20.dp), Alignment.CenterStart) {
                        if (words.isEmpty()) Text(stringResource(Res.string.wake_search), color = Color.White.copy(alpha = .6f), style = MaterialTheme.typography.titleMedium)
                        field()
                    }
                },
            )
        }
        if (words.isBlank() && !songs.isNullOrEmpty()) item { Text(stringResource(Res.string.wake_loved), Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 20.dp, bottom = 8.dp), Color.White, style = MaterialTheme.typography.titleLarge) } else item { Spacer(Modifier.height(12.dp)) }
        if (songs == null) item { Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(34.dp), tint.accent, 4.dp) } }
        else if (songs.isEmpty()) item { Text(stringResource(Res.string.wake_none), Modifier.padding(horizontal = PAGE_GUTTER, vertical = 24.dp), Color.White.copy(alpha = .74f), style = MaterialTheme.typography.titleMedium) }
        items(songs.orEmpty(), key = { it.videoId }) { song ->
            val on = song.videoId == chosen
            Row(Modifier.fillMaxWidth().tap { onPick(song) }.padding(horizontal = PAGE_GUTTER, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(song.thumbnailUrl, 200, Modifier.size(56.dp), RoundedCornerShape(19.dp))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(song.title, color = if (on) tint.accent else Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (on) Icon(Icons.Rounded.Check, null, Modifier.size(26.dp), tint.accent)
            }
        }
    }
}
