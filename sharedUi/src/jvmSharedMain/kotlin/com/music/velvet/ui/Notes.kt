package com.music.velvet.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.at_night
import com.music.bitchord.sharedui.resources.in_afternoon
import com.music.bitchord.sharedui.resources.in_evening
import com.music.bitchord.sharedui.resources.in_morning
import com.music.bitchord.sharedui.resources.keep_it
import com.music.bitchord.sharedui.resources.keep_moment
import com.music.bitchord.sharedui.resources.keep_moment_ask
import com.music.bitchord.sharedui.resources.keep_moment_detail
import com.music.bitchord.sharedui.resources.moment_forget
import com.music.bitchord.sharedui.resources.moments
import com.music.bitchord.sharedui.resources.moments_detail
import com.music.bitchord.sharedui.resources.moments_empty
import com.music.bitchord.sharedui.resources.moments_empty_detail
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.velvet.Moment
import com.music.velvet.Moments
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val PAPER = Color(0xFFFFF3C9)
private val INK = Color(0xFF33260A)

/** "14 March, 11:20 at night". The year only when it isn't this one. */
@Composable
fun whenKept(time: Long): String {
    val at = remember(time) { Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()) }
    val part = when (at.hour) {
        in 5..11 -> Res.string.in_morning
        in 12..16 -> Res.string.in_afternoon
        in 17..20 -> Res.string.in_evening
        else -> Res.string.at_night
    }
    val day = if (at.year == LocalDate.now().year) "d MMMM, h:mm" else "d MMMM yyyy, h:mm"
    return DateTimeFormatter.ofPattern(day).format(at) + " " + stringResource(part)
}

@Composable
private fun written(size: Int) = TextStyle(color = INK, fontFamily = face(Lettering.HAND), fontWeight = FontWeight.W400, fontSize = size.sp, lineHeight = (size * 1.2f).sp)

/** A slip of paper with a strip of tape across its top. [turn] is how crooked it hangs. */
@Composable
private fun Paper(turn: Float, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.graphicsLayer { rotationZ = turn }, Alignment.TopCenter) {
        Column(
            Modifier.padding(top = 12.dp).fillMaxWidth().shadow(14.dp, RoundedCornerShape(4.dp)).background(PAPER, RoundedCornerShape(4.dp))
                .padding(start = 20.dp, end = 18.dp, top = 24.dp, bottom = 14.dp),
        ) { content() }
        Box(Modifier.size(92.dp, 26.dp).graphicsLayer { rotationZ = 2f }.background(Color.White.copy(alpha = .5f)))
    }
}

/** The last song a note was brought back for, so it comes once each time the song is played and not each time the player is opened. */
private var returned: String? = null

/** The note left with [song] the last time, taped over its cover for a while. A tap or a push sends it off sooner. */
@Composable
internal fun ReturningNote(song: Song, shown: Boolean, modifier: Modifier) {
    var note by remember { mutableStateOf<Moment?>(null) }
    var up by remember { mutableStateOf(false) }
    LaunchedEffect(song.videoId, shown) {
        if (!shown) { up = false; return@LaunchedEffect }
        if (returned == song.videoId) return@LaunchedEffect
        up = false
        val due = Moments.due(song)
        returned = song.videoId
        if (due == null) return@LaunchedEffect
        delay(900)
        note = due
        up = true
        // Long enough to read, however much there is.
        delay(6_000L + due.text.length * 55L)
        up = false
    }
    val here by animateFloatAsState(if (up) 1f else 0f, if (up) Calm else tween(420), label = "note", finishedListener = { if (it == 0f) { note = null } })
    val words = note ?: return
    Paper(
        -4f,
        modifier.graphicsLayer {
            alpha = (here * 1.6f).coerceAtMost(1f)
            // Laid on from above, and slips off downwards.
            translationY = (1f - here) * (if (up) -70.dp else 120.dp).toPx()
            rotationZ = (1f - here) * if (up) -7f else 11f
        }.pointerInput(Unit) { detectDragGestures(onDragEnd = { up = false }) { change, _ -> change.consume() } }.tap { up = false },
    ) {
        Text(words.text, style = written(if (words.text.length > 80) 23 else 28))
        Text(whenKept(words.time), Modifier.padding(top = 9.dp), INK.copy(alpha = .62f), style = MaterialTheme.typography.labelLarge)
    }
}

/** Writes a note for [song], on the paper it will come back on. */
@Composable
fun KeepMoment(song: Song?, onDismiss: () -> Unit) {
    MenuDrawer(song, onDismiss, { MenuHeading(it.title, it.artist, it.thumbnailUrl) }) { now ->
        var text by rememberSaveable(now.videoId) { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(350); runCatching { focus.requestFocus() } }
        val tint = LocalTint.current
        Column(Modifier.imePadding().padding(horizontal = 24.dp)) {
            Paper(-1.5f, Modifier.padding(top = 4.dp, bottom = 10.dp)) {
                BasicTextField(
                    text, { text = it.take(Moments.LONGEST) }, Modifier.fillMaxWidth().defaultMinSize(minHeight = 96.dp).focusRequester(focus),
                    textStyle = written(26), cursorBrush = SolidColor(INK),
                    decorationBox = { field ->
                        Box {
                            if (text.isEmpty()) Text(stringResource(Res.string.keep_moment_ask), style = written(26).copy(color = INK.copy(alpha = .4f)))
                            field()
                        }
                    },
                )
                Text(whenKept(remember { System.currentTimeMillis() }), Modifier.padding(top = 8.dp), INK.copy(alpha = .62f), style = MaterialTheme.typography.labelLarge)
            }
            Text(stringResource(Res.string.keep_moment_detail), Modifier.padding(vertical = 8.dp), Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium)
            WordBlock(null, stringResource(Res.string.keep_it), Modifier.fillMaxWidth().graphicsLayer { alpha = if (text.isBlank()) .4f else 1f }, tint.accent, tint.deep) {
                if (text.isNotBlank()) { Moments.keep(now, text); onDismiss() }
            }
        }
    }
}

/** Every note there is, two to a row. */
@Composable
fun MomentsPage(all: List<Moment>, contentPadding: PaddingValues, onPlay: (Moment) -> Unit, onForget: (Moment) -> Unit) {
    Arrives(all.isNotEmpty()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
            item { PageName(stringResource(Res.string.moments), stringResource(Res.string.moments_detail).takeIf { all.isNotEmpty() }) }
            if (all.isEmpty()) item { Empty(Icons.Rounded.StickyNote2, stringResource(Res.string.moments_empty), stringResource(Res.string.moments_empty_detail)) }
            // Down each side in turn, so notes of different lengths don't leave holes.
            item {
                Row(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(16.dp)) {
                    for (side in 0..1) Column(Modifier.weight(1f)) {
                        all.forEachIndexed { i, moment -> if (i % 2 == side) Pinned(moment, TURNS[i % TURNS.size], Modifier.arrives(i / 2).padding(top = 22.dp), { onPlay(moment) }) { onForget(moment) } }
                    }
                }
            }
        }
    }
}

private val TURNS = listOf(-2.6f, 1.8f, 2.4f, -1.6f, -2f, 2.8f)

@Composable
private fun Pinned(moment: Moment, turn: Float, modifier: Modifier, onPlay: () -> Unit, onForget: () -> Unit) {
    Box(modifier) {
        Paper(turn, Modifier.tap(onClick = onPlay)) {
            Text(moment.text, style = written(21))
            Text(whenKept(moment.time), Modifier.padding(top = 7.dp), INK.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall)
            Row(Modifier.padding(top = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(moment.art, 160, Modifier.size(34.dp), RoundedCornerShape(10.dp))
                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                    Text(moment.title, color = INK, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(moment.artist, color = INK.copy(alpha = .62f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // In the corner the tape leaves free.
        Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp).size(38.dp).tap(stringResource(Res.string.moment_forget), onClick = onForget), Alignment.Center) {
            Icon(Icons.Rounded.Close, stringResource(Res.string.moment_forget), Modifier.size(17.dp), INK.copy(alpha = .42f))
        }
    }
}
