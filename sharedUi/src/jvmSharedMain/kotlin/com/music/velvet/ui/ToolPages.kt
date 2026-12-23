package com.music.velvet.ui

import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Check
import com.music.velvet.Untidy
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.player.ThinSlider
import com.music.bitchord.ui.player.formatTime
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import org.jetbrains.compose.resources.stringResource

/** Where naming a song has got to. */
sealed interface Hearing {
    data object Idle : Hearing
    /** The microphone has not been allowed. */
    data object Deaf : Hearing
    data object Listening : Hearing
    data object Thinking : Hearing
    data object Nothing : Hearing
    data object Offline : Hearing
    data class Found(val title: String, val artist: String, val art: String?) : Hearing
}

/** Names the song playing in the room. */
@Composable
fun HearPage(state: Hearing, contentPadding: PaddingValues, onListen: () -> Unit, onStop: () -> Unit, onPlay: (Hearing.Found) -> Unit) {
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = PAGE_GUTTER), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.hear_title), Modifier.fillMaxWidth().padding(top = 8.dp), Color.White, style = MaterialTheme.typography.displayMedium)
        AnimatedContent(state, Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center, label = "hearing") { now ->
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                if (now is Hearing.Found) {
                    Cover(now.art, 1080, Modifier.size(260.dp), RoundedCornerShape(44.dp))
                    Text(now.title, Modifier.padding(top = 20.dp), Color.White, style = MaterialTheme.typography.headlineLarge.roomFor(now.title), textAlign = TextAlign.Center, maxLines = 2)
                    Text(now.artist, Modifier.padding(top = 2.dp), tint.accent, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = 2)
                    Row(Modifier.padding(top = 22.dp), Arrangement.spacedBy(8.dp)) {
                        WordBlock(Icons.Rounded.PlayArrow, stringResource(Res.string.hear_find), Modifier.weight(1f), tint.accent, tint.deep) { onPlay(now) }
                        BlockButton(Icons.Rounded.Refresh, stringResource(Res.string.hear_again), onListen)
                    }
                } else {
                    val busy = now == Hearing.Listening || now == Hearing.Thinking
                    val beat = rememberInfiniteTransition(label = "hearing")
                    val pulse = beat.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "pulse")
                    Box(Modifier.size(300.dp), Alignment.Center) {
                        if (busy) for (i in 0..2) Box(
                            Modifier.size(190.dp).graphicsLayer { val p = (pulse.value + i / 3f) % 1f; scaleX = 1f + p * .6f; scaleY = scaleX; alpha = (1f - p) * .4f }
                                .clip(RoundedCornerShape(66.dp)).background(tint.accent),
                        )
                        BlockButton(
                            if (busy) Icons.Rounded.GraphicEq else Icons.Rounded.Mic, stringResource(Res.string.hear_title), if (busy) onStop else onListen,
                            Modifier.size(190.dp), tint.accent, tint.deep, 84.dp, RoundedCornerShape(66.dp),
                        )
                    }
                    Text(
                        stringResource(
                            when (now) {
                                Hearing.Listening -> Res.string.hear_listening
                                Hearing.Thinking -> Res.string.hear_thinking
                                Hearing.Nothing -> Res.string.hear_nothing
                                Hearing.Offline -> Res.string.hear_offline
                                Hearing.Deaf -> Res.string.hear_mic
                                else -> Res.string.hear_idle
                            },
                        ),
                        Modifier.padding(horizontal = 24.dp), Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Text(stringResource(Res.string.hear_note), Modifier.padding(bottom = 18.dp), Color.White.copy(alpha = .5f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

/** Music for a set time. [left] is null while nothing is running. */
@Composable
fun FocusPage(
    minutes: Int,
    onMinutes: (Int) -> Unit,
    ownMusic: Boolean,
    onOwnMusic: (Boolean) -> Unit,
    leftMs: Long?,
    doneToday: Int,
    contentPadding: PaddingValues,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding), horizontalAlignment = Alignment.CenterHorizontally) {
        PageName(stringResource(Res.string.focus), stringResource(Res.string.focus_detail).takeIf { leftMs == null })
        Box(Modifier.padding(vertical = 12.dp).size(290.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(14.dp)) {
                val whole = minutes * 60_000f
                val share = if (leftMs == null) minutes / FOCUS_MOST.toFloat() else (leftMs / whole).coerceIn(0f, 1f)
                val line = Stroke(22.dp.toPx(), cap = StrokeCap.Round)
                drawArc(Color.White.copy(alpha = .1f), 0f, 360f, false, style = line)
                drawArc(tint.accent, -90f, 360f * share, false, size = Size(size.width, size.height), style = line)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (leftMs == null) "$minutes" else formatTime(leftMs), color = Color.White, style = MaterialTheme.typography.displayLarge)
                Text(if (leftMs == null) "min" else stringResource(Res.string.focus_left), color = tint.accent, style = MaterialTheme.typography.titleMedium)
            }
        }
        if (leftMs == null) {
            ThinSlider(
                value = (minutes - FOCUS_LEAST) / (FOCUS_MOST - FOCUS_LEAST).toFloat(),
                onValueChange = { onMinutes(FOCUS_LEAST + (it * (FOCUS_MOST - FOCUS_LEAST) / 5).toInt() * 5) },
                idleHeight = 13.dp, activeHeight = 22.dp, activeColor = tint.accent, inactiveColor = Color.White.copy(alpha = .16f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 34.dp),
            )
            SettingBlock(stringResource(Res.string.focus_music)) {
                ChoiceRow(stringResource(Res.string.focus_mix), !ownMusic) { onOwnMusic(false) }
                ChoiceRow(stringResource(Res.string.focus_playing), ownMusic) { onOwnMusic(true) }
            }
        }
        WordBlock(
            if (leftMs == null) Icons.Rounded.PlayArrow else Icons.Rounded.Stop, stringResource(if (leftMs == null) Res.string.focus_start else Res.string.focus_stop),
            Modifier.padding(horizontal = PAGE_GUTTER, vertical = 20.dp).fillMaxWidth(), if (leftMs == null) tint.accent else Color.White.copy(alpha = .14f), if (leftMs == null) tint.deep else Color.White,
        ) { if (leftMs == null) onStart() else onStop() }
        if (doneToday > 0) Text(stringResource(Res.string.focus_done, doneToday), color = Color.White.copy(alpha = .6f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(20.dp))
    }
}

const val FOCUS_LEAST = 5
const val FOCUS_MOST = 120

enum class Tone { RING, NOTIFY, ALARM }

/** Where making a ringtone has got to. */
enum class Cutting { READY, SAVING, WORKING, DONE, FAILED }

/** A piece of a song, cut out and set as the phone's own sound. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RingtonePage(
    song: Song,
    lengthMs: Long,
    startMs: Long,
    onStart: (Long) -> Unit,
    seconds: Int,
    onSeconds: (Int) -> Unit,
    state: Cutting,
    listening: Boolean,
    contentPadding: PaddingValues,
    onListen: () -> Unit,
    onSet: (Tone) -> Unit,
) {
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.tone))
        Row(Modifier.padding(horizontal = PAGE_GUTTER), verticalAlignment = Alignment.CenterVertically) {
            Cover(rememberRemoteArtworkUrl(song), 400, Modifier.size(84.dp), RoundedCornerShape(25.dp))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(song.title, color = Color.White, style = MaterialTheme.typography.titleLarge.roomFor(song.title), maxLines = 2)
                Text(song.artist, color = tint.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
            if (state != Cutting.SAVING) {
                BlockButton(if (listening) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, stringResource(if (listening) Res.string.tone_stop else Res.string.tone_play), onListen, Modifier.size(60.dp), tint.accent, tint.deep, 32.dp)
            }
        }
        // Up here, where it is seen: under the last block it would be behind what is playing.
        if (state != Cutting.READY) SettingBlock {
            val busy = state == Cutting.SAVING || state == Cutting.WORKING
            SettingRow(
                stringResource(when (state) { Cutting.SAVING -> Res.string.tone_needs; Cutting.WORKING -> Res.string.tone_working; Cutting.DONE -> Res.string.tone_done; else -> Res.string.tone_failed }),
                if (state == Cutting.DONE) Icons.Rounded.Check else Icons.Rounded.ErrorOutline.takeIf { !busy },
                lead = if (busy) ({ CircularProgressIndicator(Modifier.size(24.dp), tint.accent, 3.dp) }) else null,
            )
        }
        SettingBlock(above = 22.dp) {
            val last = (lengthMs - seconds * 1000L).coerceAtLeast(0L)
            SlideRow(stringResource(Res.string.tone_start), formatTime(startMs), startMs.toFloat(), 0f..last.toFloat().coerceAtLeast(1f), 0) { onStart(it.toLong()) }
            Text(stringResource(Res.string.tone_length), Modifier.padding(start = 20.dp, top = 6.dp, bottom = 10.dp), Color.White, style = MaterialTheme.typography.titleMedium)
            FlowRow(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                for (s in listOf(10, 20, 30, 40)) Pill(stringResource(Res.string.tone_seconds, s), seconds == s) { onSeconds(s) }
            }
        }
        SettingBlock(stringResource(Res.string.tone_set)) {
            val ready = state != Cutting.SAVING && state != Cutting.WORKING
            SettingRow(stringResource(Res.string.tone_ring), Icons.Rounded.Phone, enabled = ready, onClick = { onSet(Tone.RING) })
            SettingRow(stringResource(Res.string.tone_notify), Icons.Rounded.Notifications, enabled = ready, onClick = { onSet(Tone.NOTIFY) })
            SettingRow(stringResource(Res.string.tone_alarm), Icons.Rounded.Alarm, enabled = ready, onClick = { onSet(Tone.ALARM) })
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** The songs played most, kept on the phone by themselves. [count] is 0 while it is off. */
@Composable
fun AutoSavePage(
    count: Int,
    onCount: (Int) -> Unit,
    anyNetwork: Boolean,
    onAnyNetwork: (Boolean) -> Unit,
    saved: Int,
    contentPadding: PaddingValues,
    onNow: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.auto_save), stringResource(Res.string.auto_save_detail))
        SettingBlock(above = 4.dp) { SettingRow(stringResource(Res.string.auto_save), Icons.Rounded.DownloadDone, checked = count > 0, onCheck = { onCount(if (it) 50 else 0) }) }
        if (count > 0) {
            SettingBlock(stringResource(Res.string.auto_save_count), stringResource(Res.string.auto_save_state, saved, count)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) { for (n in listOf(25, 50, 100, 200)) Pill("$n", count == n) { onCount(n) } }
            }
            SettingBlock(stringResource(Res.string.auto_save_net)) {
                ChoiceRow(stringResource(Res.string.auto_save_wifi), !anyNetwork) { onAnyNetwork(false) }
                ChoiceRow(stringResource(Res.string.auto_save_any), anyNetwork) { onAnyNetwork(true) }
            }
            WordBlock(null, stringResource(Res.string.auto_save_now), Modifier.padding(horizontal = PAGE_GUTTER, vertical = 20.dp).fillMaxWidth(), LocalTint.current.accent, LocalTint.current.deep, onNow)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Songs a playlist holds twice, and songs in it that no longer play, where that could be told ([checkedGone]). [found] is null while looking. */
@Composable
fun TidyPage(title: String, found: Untidy?, failed: Boolean, contentPadding: PaddingValues, checkedGone: Boolean = true, onTakeOut: (List<Song>) -> Unit) {
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(title, stringResource(Res.string.tidy_detail))
        when {
            failed -> SettingBlock(above = 4.dp) { SettingRow(stringResource(Res.string.tidy_failed)) }
            found == null -> SettingBlock(above = 4.dp) { SettingRow(stringResource(Res.string.tidy_looking)) }
            found.repeats.isEmpty() && found.gone.isEmpty() -> SettingBlock(above = 4.dp) {
                SettingRow(stringResource(Res.string.tidy_fine), Icons.Rounded.DownloadDone, stringResource(if (checkedGone) Res.string.tidy_fine_detail else Res.string.tidy_fine_here))
            }
            else -> for ((name, note, songs) in listOf(Triple(Res.string.tidy_repeats, Res.string.tidy_repeats_note, found.repeats), Triple(Res.string.tidy_gone, Res.string.tidy_gone_note, found.gone))) {
                if (songs.isEmpty()) continue
                SettingBlock(stringResource(name), stringResource(note)) {
                    for (song in songs) SettingRow(song.title, detail = song.artist, lead = { Cover(song.thumbnailUrl, 200, Modifier.size(42.dp), RoundedCornerShape(14.dp)) })
                }
                WordBlock(null, stringResource(Res.string.tidy_take_out, songs.size), Modifier.padding(horizontal = PAGE_GUTTER, vertical = 14.dp).fillMaxWidth(), tint.accent, tint.deep) { onTakeOut(songs) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
