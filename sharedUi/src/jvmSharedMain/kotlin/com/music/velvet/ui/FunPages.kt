package com.music.velvet.ui

import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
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
import com.music.bitchord.ui.player.formatTime
import com.music.velvet.Guess
import com.music.velvet.Question
import com.music.velvet.Reason
import com.music.velvet.Round
import com.music.velvet.Sky
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

// ---- Why this song? ----

/** The real reasons a song is playing, and what to do about them. [reasons] is null while they are looked up. */
@Composable
fun WhyDrawer(song: Song?, reasons: List<Reason>?, onDismiss: () -> Unit, onMore: (Song) -> Unit, onLess: (Song) -> Unit, onStop: (name: String) -> Unit) {
    MenuDrawer(song, onDismiss, { Text(stringResource(Res.string.why), Modifier.padding(horizontal = 24.dp), Color.White, style = MaterialTheme.typography.headlineLarge) }) { now ->
        val tint = LocalTint.current
        Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(15.dp)) {
            if (reasons == null) Box(Modifier.fillMaxWidth().height(120.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(32.dp), tint.accent, 4.dp) }
            reasons.orEmpty().forEach { reason ->
                val (what, more) = reason.words()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(reason.art, 200, Modifier.size(58.dp), RoundedCornerShape(19.dp))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(what, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(more, color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp)) {
                WordBlock(Icons.Rounded.ThumbUp, stringResource(Res.string.why_more), Modifier.weight(1f), tint.accent, tint.deep) { onMore(now) }
                WordBlock(Icons.Rounded.ThumbDown, stringResource(Res.string.why_less), Modifier.weight(1f)) { onLess(now) }
            }
            reasons?.firstOrNull { it.kind == Reason.Kind.LOVES || it.kind == Reason.Kind.ASKED }?.let { reason ->
                Text(
                    stringResource(Res.string.why_stop, reason.name), Modifier.fillMaxWidth().tap { onStop(reason.name) }.padding(vertical = 12.dp), tint.accent, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Reason.words(): Pair<String, String> = when (kind) {
    Reason.Kind.PICKED -> stringResource(Res.string.why_picked) to stringResource(Res.string.why_picked_detail)
    Reason.Kind.ASKED -> stringResource(Res.string.why_asked, name) to stringResource(Res.string.why_asked_detail)
    Reason.Kind.LOVES -> stringResource(Res.string.why_loves, name) to stringResource(Res.string.why_loves_detail, count)
    Reason.Kind.AFTER -> stringResource(Res.string.why_after, name) to stringResource(Res.string.why_after_detail)
    Reason.Kind.TONGUE -> stringResource(Res.string.why_tongue, name) to stringResource(Res.string.why_tongue_detail)
    Reason.Kind.MOOD -> stringResource(Res.string.why_mood, name.lowercase()) to stringResource(Res.string.why_mood_detail)
    Reason.Kind.AGAIN -> stringResource(Res.string.why_again, count) to stringResource(Res.string.why_again_detail)
    Reason.Kind.NEVER -> stringResource(Res.string.why_never) to stringResource(Res.string.why_never_detail)
    Reason.Kind.RADIO -> stringResource(Res.string.why_radio) to stringResource(Res.string.why_radio_detail)
}

// ---- A month in five cards ----

/** What a month of listening came to. */
data class Month(
    val month: YearMonth,
    val totalMs: Long,
    /** From Monday on. */
    val weekdays: List<Long>,
    val songs: List<Pair<Song, Int>>,
    val artists: List<Pair<String, String?>>,
    val newSongs: List<Song>,
    val newCount: Int,
)

const val MONTH_CARDS = 5

/** The five cards, one after the other: a tap turns them, and a finger held down stops them. */
@Composable
fun MonthPage(month: Month, start: Int = 0, onClose: () -> Unit, onShare: (GraphicsLayer) -> Unit) {
    var at by remember { mutableIntStateOf(start) }
    var held by remember { mutableStateOf(false) }
    val run = remember { Animatable(0f) }
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(at, held) {
        if (held) return@LaunchedEffect
        // Carries on from where a held finger stopped it.
        run.animateTo(1f, tween(((1f - run.value) * 7000).toInt(), easing = LinearEasing))
        if (at < MONTH_CARDS - 1) { run.snapTo(0f); at++ }
    }
    val arts = listOf((month.songs.getOrNull(2) ?: month.songs.firstOrNull())?.first?.thumbnailUrl, month.songs.firstOrNull()?.first?.thumbnailUrl, month.artists.firstOrNull()?.second, month.newSongs.firstOrNull()?.thumbnailUrl ?: month.songs.getOrNull(1)?.first?.thumbnailUrl, month.songs.getOrNull(1)?.first?.thumbnailUrl)
    val picture = rememberGraphicsLayer()
    Dressed(arts[at] ?: arts[0]) {
        val tint = LocalTint.current
        Box(Modifier.fillMaxSize().background(tint.deep)) {
            // Only the card is in the picture that is shared, not the buttons on it.
            Box(Modifier.fillMaxSize().drawWithContent { picture.record { this@drawWithContent.drawContent() }; drawLayer(picture) }.background(tint.deep)) {
                AnimatedContent(at, transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(420)) }, label = "month card") { card -> MonthCard(month, card, arts[card] ?: arts[0]) }
            }
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { held = true; tryAwaitRelease(); held = false },
                        onTap = { spot -> if (spot.x < size.width * .32f) { if (at > 0) at-- } else if (at < MONTH_CARDS - 1) at++ else close() },
                        // Being held is not a tap.
                        onLongPress = {},
                    )
                },
            )
            LaunchedEffect(at) { run.snapTo(0f) }
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
                    repeat(MONTH_CARDS) { i ->
                        Spacer(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .3f)).drawBehind { drawRect(Color.White, size = Size(size.width * (if (i < at) 1f else if (i == at) run.value else 0f), size.height)) })
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.End) { BlockButton(Icons.Rounded.Close, stringResource(Res.string.close), onClose, Modifier.size(48.dp), tint.deep.copy(alpha = .5f), iconSize = 25.dp, shape = RoundedCornerShape(19.dp)) }
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    WordBlock(null, if (at < MONTH_CARDS - 1) stringResource(Res.string.mini_next) else stringResource(Res.string.close), Modifier.weight(1f), Color.White.copy(alpha = .18f)) { if (at < MONTH_CARDS - 1) at++ else onClose() }
                    BlockButton(Icons.Rounded.Share, stringResource(Res.string.mini_share), { onShare(picture) }, Modifier.size(56.dp), tint.accent, tint.deep, 27.dp)
                }
            }
        }
    }
}

@Composable
private fun MonthCard(month: Month, card: Int, art: String?) {
    val tint = LocalTint.current
    val name = month.month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
    Box(Modifier.fillMaxSize()) {
        Cover(art, 1080, Modifier.fillMaxSize(), RectangleShape)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.deep.copy(alpha = .72f), .3f to tint.deep.copy(alpha = .12f), .58f to tint.deep.copy(alpha = .84f), 1f to tint.deep)))
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 96.dp)) {
            Text(stringResource(Res.string.mini, name), Modifier.padding(end = 64.dp), Color.White, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.weight(1f))
            when (card) {
                0 -> {
                    Text(stringResource(Res.string.mini_listened), color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Loud(longTime(month.totalMs))
                    val best = month.weekdays.indices.maxBy { month.weekdays[it] }
                    Text(stringResource(Res.string.mini_day, DayOfWeek.of(best + 1).getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())), Modifier.padding(top = 4.dp, bottom = 18.dp), Color.White, style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth().height(132.dp), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
                        month.weekdays.forEachIndexed { i, ms ->
                            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Bottom, Alignment.CenterHorizontally) {
                                Box(Modifier.weight(1f, fill = false).fillMaxWidth().fillMaxHeight((ms / month.weekdays[best].coerceAtLeast(1).toFloat()).coerceIn(.06f, 1f)).clip(RoundedCornerShape(12.dp)).background(if (i == best) tint.accent else Color.White.copy(alpha = .3f)))
                                Text(DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()), Modifier.padding(top = 6.dp), Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
                1 -> month.songs.firstOrNull()?.let { (song, plays) ->
                    Cover(song.thumbnailUrl, 1080, Modifier.size(190.dp), RoundedCornerShape(38.dp))
                    Text(stringResource(Res.string.mini_song), Modifier.padding(top = 20.dp), Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(song.title, color = tint.accent, style = MaterialTheme.typography.displayMedium.roomFor(song.title), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${song.artist}\n${stringResource(Res.string.mini_plays, plays)}", Modifier.padding(top = 4.dp), Color.White, style = MaterialTheme.typography.titleLarge)
                }
                2 -> {
                    Text(stringResource(Res.string.mini_artist), color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Loud(month.artists.firstOrNull()?.first.orEmpty())
                    Ranks(month.artists.drop(1).take(3).map { it.first to it.second }, 2)
                }
                3 -> {
                    Text(stringResource(Res.string.mini_new), color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Loud(stringResource(Res.string.mini_new_songs, month.newCount))
                    Text(stringResource(Res.string.mini_new_detail), Modifier.padding(bottom = 16.dp), Color.White, style = MaterialTheme.typography.titleLarge)
                    Ranks(month.newSongs.take(3).map { it.title to it.thumbnailUrl }, null)
                }
                else -> {
                    Loud(longTime(month.totalMs))
                    Text(stringResource(Res.string.mini_top_songs), Modifier.padding(top = 10.dp, bottom = 10.dp), Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
                    Ranks(month.songs.take(4).map { it.first.title to it.first.thumbnailUrl }, 1)
                    Text(stringResource(Res.string.mini_top_artists), Modifier.padding(top = 16.dp, bottom = 4.dp), Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
                    Text(month.artists.take(4).joinToString(", ") { it.first }, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(Res.string.mini_from), Modifier.padding(top = 16.dp), tint.accent, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun Loud(text: String) {
    val big = MaterialTheme.typography.displayLarge
    val size = if (text.length <= 8) 1.42f else if (text.length <= 14) 1.1f else .84f
    Text(text, color = LocalTint.current.accent, style = big.copy(fontSize = big.fontSize * size, lineHeight = big.fontSize * size * 1.04f), maxLines = 3, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Ranks(rows: List<Pair<String, String?>>, from: Int?) = Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
    rows.forEachIndexed { i, (name, art) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (from != null) Text("${from + i}", Modifier.width(30.dp), LocalTint.current.accent, style = MaterialTheme.typography.titleLarge)
            Cover(art, 200, Modifier.size(46.dp), RoundedCornerShape(16.dp))
            Text(name, Modifier.padding(start = 13.dp), Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---- Guess the song ----

/** Where a question has got to. */
sealed interface Asked {
    data object Loading : Asked
    /** [run] is how much of the three seconds has gone. */
    data object Playing : Asked
    data object Waiting : Asked
    data object Lost : Asked
    data class Answered(val with: Song) : Asked
}

@Composable
fun GuessPage(question: Question, number: Int, of: Int, points: Int, asked: Asked, contentPadding: PaddingValues, onAnswer: (Song) -> Unit, onAgain: () -> Unit, sent: Boolean = false, onNext: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val answered = (asked as? Asked.Answered)?.with
    BoxWithConstraints(Modifier.fillMaxSize().padding(contentPadding)) {
    // All of it on one screen: nobody can scroll and listen at once. What gives way on a short one is the wave.
    val spare = maxHeight - 555.dp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Text(stringResource(Res.string.guess_at, number, of), Modifier.weight(1f), Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.guess_points, points), color = tint.accent, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(34.dp)).background(tint.accent).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val run by animateFloatAsState(if (asked == Asked.Playing) 1f else 0f, if (asked == Asked.Playing) tween(3000, easing = LinearEasing) else tween(200), label = "clip")
            Bars(20, question.song.videoId, Modifier.fillMaxWidth().height((84.dp + spare).coerceIn(36.dp, 116.dp))) { share -> if (share <= run || answered != null) tint.deep else tint.deep.copy(alpha = .24f) }
            Text(
                when {
                    answered == null -> stringResource(if (asked == Asked.Loading) Res.string.guess_getting else Res.string.guess_which)
                    answered == question.song -> stringResource(Res.string.guess_right)
                    else -> stringResource(Res.string.guess_wrong, Guess.short(question.song))
                },
                Modifier.padding(vertical = 12.dp), tint.deep, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 2,
            )
            WordBlock(
                if (answered != null || asked == Asked.Lost) null else Icons.Rounded.Replay,
                stringResource(if (asked == Asked.Lost) Res.string.guess_lost_song else if (answered != null) Res.string.guess_next else Res.string.guess_again),
                fill = tint.deep, ink = tint.accent, onClick = if (answered != null || asked == Asked.Lost) onNext else onAgain,
            )
        }
        Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(9.dp)) {
            for (answer in question.answers) {
                val right = answer == question.song
                val fill by animateColorAsState(
                    when { answered == null -> Color.White.copy(alpha = .12f); right -> RIGHT; answer == answered -> WRONG; else -> Color.White.copy(alpha = .06f) }, label = "answer",
                )
                val ink = if (answered != null && (right || answer == answered)) Color(0xFF10160F) else Color.White
                Row(
                    Modifier.fillMaxWidth().tap(enabled = answered == null && asked != Asked.Loading) { haptics.play(if (right) Haptic.ToggleOn else Haptic.ToggleOff); onAnswer(answer) }.raised(RoundedCornerShape(26.dp), fill).height((60.dp + (spare + 48.dp).coerceAtMost(0.dp) / 4).coerceAtLeast(48.dp)).padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Guess.short(answer), Modifier.weight(1f), ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (answered != null && right) Icon(Icons.Rounded.Check, null, Modifier.size(26.dp), ink)
                }
            }
        }
        if (spare > 60.dp) Text(stringResource(if (sent) Res.string.guess_same else Res.string.guess_own), Modifier.fillMaxWidth().padding(vertical = 16.dp), Color.White.copy(alpha = .64f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    }
}

private val RIGHT = Color(0xFFB5E8A8)
private val WRONG = Color(0xFFFFB39C)

/** A wave of [count] bars that is [seed]'s own. */
@Composable
private fun Bars(count: Int, seed: String, modifier: Modifier, heights: List<Float>? = null, colour: (share: Float) -> Color) {
    val tall = remember(seed, count, heights) {
        heights ?: List(count) { i -> val x = seed.hashCode() * .0001f + i; (.32f + .68f * abs(sin(x * 1.9f) * sin(x * .53f + 1f))) * (if (i < 2 || i > count - 3) .5f else 1f) }
    }
    Spacer(
        modifier.drawBehind {
            val gap = size.width / count * .36f
            val wide = (size.width - gap * (count - 1)) / count
            tall.forEachIndexed { i, h ->
                val high = (size.height * h.coerceIn(.08f, 1f)).coerceAtLeast(wide)
                drawRoundRect(colour((i + .5f) / count), Offset(i * (wide + gap), (size.height - high) / 2), Size(wide, high), CornerRadius(wide / 2))
            }
        },
    )
}

/** Something to say instead of a round: that it is being got ready, or that there is too little to ask about. */
@Composable
fun GuessWait(few: Boolean, contentPadding: PaddingValues, sent: Boolean = false) = Column(Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = PAGE_GUTTER)) {
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        if (!few) CircularProgressIndicator(Modifier.size(40.dp), LocalTint.current.accent, 4.dp) else Icon(Icons.Rounded.MusicNote, null, Modifier.size(76.dp), LocalTint.current.accent)
        Text(stringResource(if (!few) Res.string.guess_getting else if (sent) Res.string.guess_lost else Res.string.guess_few), Modifier.padding(top = 18.dp, start = 16.dp, end = 16.dp), Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun GuessDone(right: Int, of: Int, best: Boolean, missed: List<Song>, against: Round?, contentPadding: PaddingValues, onPlay: (Song) -> Unit, /** Null where a friend couldn't hear these. */ onSend: (() -> Unit)?, onAgain: () -> Unit) {
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(14.dp)) {
        Text(stringResource(Res.string.guess_done), color = Color.White, style = MaterialTheme.typography.headlineLarge)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(tint.accent).padding(horizontal = 24.dp, vertical = 16.dp)) {
            val big = MaterialTheme.typography.displayLarge
            Row {
                Text("$right", Modifier.alignByBaseline(), tint.deep, style = big.copy(fontSize = big.fontSize * 2f, lineHeight = big.fontSize * 2.05f))
                Text(" " + stringResource(Res.string.guess_of, of), Modifier.alignByBaseline(), tint.deep, style = MaterialTheme.typography.displaySmall)
            }
            val theirs = against?.points
            Text(
                when {
                    theirs != null && right > theirs -> stringResource(Res.string.guess_won, against.by, theirs)
                    theirs != null && right < theirs -> stringResource(Res.string.guess_lost, against.by, theirs)
                    theirs != null -> stringResource(Res.string.guess_tie, against.by, theirs)
                    best -> stringResource(Res.string.guess_best)
                    right >= of * .7f -> stringResource(Res.string.guess_good)
                    right >= of * .4f -> stringResource(Res.string.guess_fair)
                    else -> stringResource(Res.string.guess_poor)
                },
                Modifier.padding(top = 2.dp, bottom = 6.dp), tint.deep, style = MaterialTheme.typography.titleLarge,
            )
        }
        if (missed.isNotEmpty()) {
            Text(stringResource(Res.string.guess_missed), Modifier.padding(top = 6.dp), Color.White, style = MaterialTheme.typography.titleLarge)
            for (song in missed) Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(song.thumbnailUrl, 200, Modifier.size(56.dp), RoundedCornerShape(19.dp))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(Guess.short(song), color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BlockButton(Icons.Rounded.PlayArrow, stringResource(Res.string.play), { onPlay(song) }, Modifier.size(48.dp), iconSize = 26.dp, shape = RoundedCornerShape(19.dp))
            }
        }
        Column(Modifier.fillMaxWidth().raised(RoundedCornerShape(28.dp), if (Style.worn == Shade.BLACK) Color.Transparent else tint.mid.copy(alpha = .8f)).padding(18.dp)) {
            Text(stringResource(Res.string.guess_friend), color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(Res.string.guess_friend_detail), Modifier.padding(top = 2.dp), Color.White.copy(alpha = .78f), style = MaterialTheme.typography.bodyMedium)
        }
        if (onSend != null) WordBlock(Icons.AutoMirrored.Rounded.Send, stringResource(Res.string.guess_send), Modifier.fillMaxWidth(), tint.accent, tint.deep, onSend)
        WordBlock(null, stringResource(Res.string.guess_play), Modifier.fillMaxWidth(), onClick = onAgain)
        Spacer(Modifier.height(12.dp))
    }
}

// ---- Best parts mix ----

/** Only the part of each song that people go back to. [part] is null while the whole of one plays. */
@Composable
fun BestPage(
    song: Song,
    number: Int,
    of: Int,
    playing: Boolean,
    positionMs: () -> Long,
    lengthMs: Long,
    part: LongRange?,
    /** How often each stretch of it is replayed, where that is known. */
    heat: List<Float>,
    next: Song?,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onWhole: () -> Unit,
) = Dressed(song.thumbnailUrl) {
    val tint = LocalTint.current
    BoxWithConstraints(Modifier.fillMaxSize().background(tint.deep)) {
        Cover(song.thumbnailUrl, 1080, Modifier.fillMaxWidth().height(maxHeight * .56f).melt(.5f), RectangleShape)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 22.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                BlockButton(Icons.Rounded.Close, stringResource(Res.string.close), onClose, Modifier.size(50.dp), tint.deep.copy(alpha = .6f), iconSize = 26.dp, shape = RoundedCornerShape(20.dp))
                Text(stringResource(Res.string.best_at, number, of), Modifier.clip(RoundedCornerShape(20.dp)).background(tint.deep.copy(alpha = .6f)).padding(horizontal = 18.dp, vertical = 13.dp), Color.White, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(Res.string.best), color = tint.accent, style = MaterialTheme.typography.titleMedium)
            Text(song.title, color = Color.White, style = MaterialTheme.typography.displayMedium.roomFor(song.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = tint.accent, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Bars(46, song.videoId, Modifier.padding(top = 14.dp).fillMaxWidth().height(78.dp), remember(heat) { spread(heat, 46) }) { share ->
                val at = (share * lengthMs).toLong()
                val lit = part == null || at in part
                if (!lit) Color.White.copy(alpha = .22f) else if (at <= positionMs()) tint.accent else tint.accent.copy(alpha = .5f)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp)) {
                Text(if (part == null) stringResource(Res.string.best_whole_on) else stringResource(Res.string.best_playing, formatTime(part.first), formatTime(part.last)), Modifier.weight(1f), tint.accent, style = MaterialTheme.typography.titleSmall)
                Text(formatTime(lengthMs), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.titleSmall)
            }
            Transport(playing, false, true, true, onPrevious, onPlayPause, onNext, false)
            if (part != null) WordBlock(Icons.Rounded.MusicNote, stringResource(Res.string.best_whole), Modifier.padding(top = 14.dp).fillMaxWidth(), onClick = onWhole)
            Row(Modifier.padding(top = 16.dp).height(50.dp), verticalAlignment = Alignment.CenterVertically) {
                if (next != null) {
                    Cover(next.thumbnailUrl, 200, Modifier.size(48.dp), RoundedCornerShape(17.dp))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(Res.string.best_next, next.title), color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val end = part?.last ?: lengthMs
                        val left by remember(end) { androidx.compose.runtime.derivedStateOf { ((end - positionMs()) / 1000).coerceAtLeast(0).toInt() } }
                        Text(stringResource(Res.string.best_in, left), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** [heat] in [count] bars that make a wave worth looking at. Null for none. */
private fun spread(heat: List<Float>, count: Int): List<Float>? {
    if (heat.size < 8) return null
    val bars = List(count) { i -> val from = i * heat.size / count; heat.subList(from, maxOf(from + 1, (i + 1) * heat.size / count)).average().toFloat() }
    val low = bars.min(); val high = bars.max()
    return bars.mapIndexed { i, h -> .22f + .7f * (if (high > low) (h - low) / (high - low) else .5f) + (if (i % 2 == 0) .06f else -.04f) }
}

@Composable
fun BestWait(found: Int, none: Boolean, contentPadding: PaddingValues) = Column(Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = PAGE_GUTTER)) {
    Text(stringResource(Res.string.best), Modifier.padding(top = 8.dp), Color.White, style = MaterialTheme.typography.displayMedium)
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        if (none) Icon(Icons.Rounded.MusicNote, null, Modifier.size(76.dp), LocalTint.current.accent) else CircularProgressIndicator(Modifier.size(40.dp), LocalTint.current.accent, 4.dp)
        Text(stringResource(if (none) Res.string.best_none else Res.string.best_looking), Modifier.padding(top = 18.dp), Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (!none && found > 0) Text(stringResource(Res.string.best_found, found), Modifier.padding(top = 4.dp), Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyLarge)
    }
}

// ---- Rain songs ----

/** Songs that go with what the sky is doing, for the top of Home. */
data class SkyCard(val sky: Sky, val city: String, val songs: List<Song>)

@Composable
fun SkyCard.now(): String = stringResource(when (sky) { Sky.RAIN -> Res.string.sky_now_rain; Sky.STORM -> Res.string.sky_now_storm; Sky.HOT -> Res.string.sky_now_hot; Sky.NIGHT -> Res.string.sky_now_night }, city)
@Composable
fun SkyCard.title(): String = stringResource(when (sky) { Sky.RAIN -> Res.string.sky_title_rain; Sky.STORM -> Res.string.sky_title_storm; Sky.HOT -> Res.string.sky_title_hot; Sky.NIGHT -> Res.string.sky_title_night })

@Composable
fun SkyPage(
    on: Boolean,
    onOn: (Boolean) -> Unit,
    city: String?,
    /** Whether the last one typed couldn't be found. */
    lost: Boolean,
    finding: Boolean,
    /** Whether the city is the one the phone is in. */
    here: Boolean,
    /** Whether the phone was asked and couldn't, or may not, say. */
    unknown: Boolean,
    onHere: () -> Unit,
    onCity: (String) -> Unit,
    wanted: Set<Sky>,
    onWanted: (Set<Sky>) -> Unit,
    card: SkyCard?,
    contentPadding: PaddingValues,
    onPlay: (SkyCard) -> Unit,
) {
    val tint = LocalTint.current
    var typing by remember(city, here) { mutableStateOf(city == null) }
    var text by remember(city) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(typing, on) { if (typing && on && city != null) { delay(150); runCatching { focus.requestFocus() } } }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.sky))
        Row(Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth().clip(RoundedCornerShape(34.dp)).background(Brush.linearGradient(listOf(tint.lift, tint.mid))).padding(20.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (card != null && on) {
                    Text(card.now(), color = tint.accent, style = MaterialTheme.typography.titleMedium)
                    Text(card.title(), color = Color.White, style = MaterialTheme.typography.displaySmall)
                } else {
                    Icon(Icons.Rounded.WaterDrop, null, Modifier.size(34.dp), tint.accent)
                    Text(if (!on) stringResource(Res.string.sky_off) else if (city == null) stringResource(Res.string.sky_type_first) else stringResource(Res.string.sky_now_none, city), Modifier.padding(top = 8.dp), Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
            if (card != null && on && card.songs.isNotEmpty()) BlockButton(Icons.Rounded.PlayArrow, stringResource(Res.string.play), { onPlay(card) }, Modifier.size(68.dp), tint.accent, tint.deep, 38.dp, RoundedCornerShape(26.dp))
        }
        SettingBlock {
            SettingRow(stringResource(Res.string.sky_match), detail = stringResource(Res.string.sky_match_detail), checked = on, onCheck = onOn)
            if (on) {
                if (typing) Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    fun go() { if (text.isNotBlank()) onCity(text.trim()) }
                    BasicTextField(
                        text, { text = it.take(60) }, Modifier.weight(1f).focusRequester(focus), singleLine = true, textStyle = MaterialTheme.typography.titleMedium.copy(color = Color.White), cursorBrush = SolidColor(tint.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { go() },
                        decorationBox = { field ->
                            Box(Modifier.raised(RoundedCornerShape(18.dp), Color.White.copy(alpha = .11f)).height(48.dp).padding(horizontal = 16.dp), Alignment.CenterStart) {
                                if (text.isEmpty()) Text(stringResource(Res.string.sky_type), color = Color.White.copy(alpha = .54f), style = MaterialTheme.typography.titleMedium)
                                field()
                            }
                        },
                    )
                    if (finding) CircularProgressIndicator(Modifier.padding(horizontal = 14.dp).size(24.dp), tint.accent, 3.dp) else Pill(stringResource(Res.string.sky_find), true, onClick = ::go)
                } else SettingRow(city.orEmpty(), Icons.Rounded.LocationCity, if (here) stringResource(Res.string.sky_follows) else null, trailing = { Pill(stringResource(Res.string.sky_change)) { typing = true } })
                if (typing && !here && !finding) SettingRow(stringResource(Res.string.sky_here), Icons.Rounded.NearMe, stringResource(Res.string.sky_here_detail), onClick = onHere)
                if (unknown) Text(stringResource(Res.string.sky_unknown), Modifier.padding(horizontal = 20.dp, vertical = 4.dp), Color(0xFFFFB39C), style = MaterialTheme.typography.bodyMedium)
                if (lost) Text(stringResource(Res.string.sky_no_city), Modifier.padding(horizontal = 20.dp, vertical = 4.dp), Color(0xFFFFB39C), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(Res.string.sky_note), Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp), Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (on) {
            Text(stringResource(Res.string.sky_also), Modifier.padding(start = PAGE_GUTTER, top = 26.dp, bottom = 12.dp), Color.White, style = MaterialTheme.typography.titleLarge)
            Row(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(10.dp)) {
                for ((sky, icon, label) in listOf(Triple(Sky.HOT, Icons.Rounded.WbSunny, Res.string.sky_hot), Triple(Sky.STORM, Icons.Rounded.Thunderstorm, Res.string.sky_storm), Triple(Sky.NIGHT, Icons.Rounded.Nightlight, Res.string.sky_night))) {
                    val chosen = sky in wanted
                    val ink = if (chosen) tint.deep else Color.White
                    val name = stringResource(label)
                    Column(
                        Modifier.weight(1f).semantics { contentDescription = name }.tap { onWanted(if (chosen) wanted - sky else wanted + sky) }.raised(RoundedCornerShape(26.dp), if (chosen) tint.accent else Color.White.copy(alpha = .11f)).padding(16.dp),
                        Arrangement.spacedBy(8.dp),
                    ) { Icon(icon, null, Modifier.size(30.dp), ink); Text(name, color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
