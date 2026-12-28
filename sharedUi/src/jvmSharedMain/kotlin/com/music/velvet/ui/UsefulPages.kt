package com.music.velvet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.ThinSlider
import com.music.bitchord.ui.player.formatTime
import com.music.velvet.Packing
import com.music.velvet.Stale
import com.music.velvet.Tongue
import com.music.velvet.Trip
import org.jetbrains.compose.resources.stringResource
import java.text.DateFormatSymbols
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/** "386 MB", "1.9 GB": never more figures than mean anything. */
fun sizeText(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> "%.1f GB".format(Locale.getDefault(), bytes / 1e9)
    bytes >= 10_000_000L || bytes == 0L -> "${(bytes / 1e6).roundToInt()} MB"
    bytes >= 1_000_000L -> "%.1f MB".format(Locale.getDefault(), bytes / 1e6)
    else -> "${(bytes / 1000).coerceAtLeast(1)} KB"
}

/** "3h 20m". */
fun longTime(ms: Long): String { val m = (ms / 60_000L).toInt(); return if (m < 60) "${m}m" else if (m % 60 == 0) "${m / 60}h" else "${m / 60}h ${m % 60}m" }

/** Where packing for a trip has got to. */
data class Bag(val saved: Int, val of: Int, val waiting: Boolean)

const val TRIP_LEAST = 30
const val TRIP_MOST = 720

/** Songs for a journey with no signal: how long it is, and what for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripPage(
    minutes: Int,
    onMinutes: (Int) -> Unit,
    kinds: Set<Packing>,
    onKinds: (Set<Packing>) -> Unit,
    tongue: Tongue,
    wifi: Boolean,
    onWifi: (Boolean) -> Unit,
    clear: Boolean,
    onClear: (Boolean) -> Unit,
    /** What would be packed. Null while it is being chosen. */
    songs: List<Song>?,
    bytes: Long,
    /** What was packed last, if it is still there or on its way. */
    bag: Bag?,
    contentPadding: PaddingValues,
    onPack: () -> Unit,
    onPlay: () -> Unit,
    onDrop: () -> Unit,
) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.trip))
        if (bag != null) SettingBlock(above = 0.dp) {
            SettingRow(
                stringResource(if (bag.saved >= bag.of) Res.string.trip_packed else if (bag.waiting) Res.string.trip_waiting else Res.string.trip_packing), Icons.Rounded.Luggage, stringResource(Res.string.trip_state, bag.saved, bag.of),
            )
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
                if (bag.saved > 0) Pill(stringResource(Res.string.trip_play), true, Icons.Rounded.PlayArrow, onPlay)
                Pill(stringResource(Res.string.trip_drop), onClick = onDrop)
            }
        }
        Column(
            Modifier.padding(horizontal = PAGE_GUTTER).padding(top = if (bag == null) 0.dp else 14.dp).fillMaxWidth().raised(RoundedCornerShape(32.dp), if (Style.worn == Shade.BLACK) Color.Transparent else tint.mid.copy(alpha = .8f)).padding(20.dp),
        ) {
            Text(stringResource(Res.string.trip_long), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.titleSmall)
            Text(longTime(minutes * 60_000L), color = tint.accent, style = MaterialTheme.typography.displayLarge)
            ThinSlider(
                value = (minutes - TRIP_LEAST) / (TRIP_MOST - TRIP_LEAST).toFloat(),
                onValueChange = { onMinutes((TRIP_LEAST + (it * (TRIP_MOST - TRIP_LEAST) / 10).roundToInt() * 10)) },
                idleHeight = 13.dp, activeHeight = 22.dp, activeColor = tint.accent, inactiveColor = Color.White.copy(alpha = .16f), modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(stringResource(Res.string.trip_what), Modifier.padding(start = PAGE_GUTTER, top = 24.dp, bottom = 12.dp), Color.White, style = MaterialTheme.typography.titleLarge)
        FlowRow(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            for (kind in Packing.entries) {
                val on = kind in kinds
                val label = when (kind) {
                    Packing.LIKED -> stringResource(Res.string.trip_liked)
                    Packing.NEW -> stringResource(Res.string.trip_new)
                    Packing.CALM -> stringResource(Res.string.trip_calm)
                    Packing.LOUD -> stringResource(Res.string.trip_loud)
                    Packing.TONGUE -> tongue.label
                }
                Pill(label, on, Icons.Rounded.Check.takeIf { on }) { haptics.play(Haptic.Select); onKinds(if (on) kinds - kind else kinds + kind) }
            }
        }
        SettingBlock(above = 20.dp) {
            SettingRow(stringResource(Res.string.trip_wifi), checked = wifi, onCheck = onWifi)
            SettingRow(stringResource(Res.string.trip_clear), detail = stringResource(Res.string.trip_clear_detail), checked = clear, onCheck = onClear)
        }
        Row(Modifier.padding(horizontal = PAGE_GUTTER).padding(top = 22.dp, bottom = 14.dp).height(62.dp), verticalAlignment = Alignment.CenterVertically) {
            if (songs == null) {
                CircularProgressIndicator(Modifier.size(28.dp), tint.accent, 3.5.dp)
                Text(stringResource(Res.string.trip_looking), Modifier.padding(start = 16.dp), Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
            } else if (songs.isEmpty()) Text(stringResource(Res.string.trip_empty), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
            else {
                val covers = songs.mapNotNull { it.thumbnailUrl }.distinct().take(3)
                covers.forEachIndexed { i, art -> Cover(art, 200, Modifier.offset(x = (-18 * i).dp).border(3.dp, tint.deep, RoundedCornerShape(20.dp)).padding(3.dp).size(56.dp), RoundedCornerShape(18.dp)) }
                Column(Modifier.offset(x = (-18 * (covers.size - 1).coerceAtLeast(0)).dp).padding(start = 14.dp)) {
                    Text(stringResource(Res.string.trip_bag, songs.size, longTime(Trip.length(songs))), color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(if (bytes == 0L) stringResource(Res.string.trip_free) else stringResource(Res.string.trip_size, sizeText(bytes)), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        val ready = !songs.isNullOrEmpty()
        WordBlock(Icons.Rounded.Luggage, stringResource(Res.string.trip_pack), Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth().graphicsLayer { alpha = if (ready) 1f else .4f }, tint.accent, tint.deep) { if (ready) onPack() }
        Spacer(Modifier.height(24.dp))
    }
}

/** What the app took off the phone's data plan. [week] ends with today. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataPage(
    week: List<Pair<LocalDate, Long>>,
    /** In megabytes. 0 for none. */
    limit: Int,
    onLimit: (Int) -> Unit,
    lighter: Boolean,
    onLighter: (Boolean) -> Unit,
    lighterNow: Boolean,
    contentPadding: PaddingValues,
) {
    val tint = LocalTint.current
    val today = week.last().second
    val whole = limit * 1_000_000L
    var changing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.data))
        Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
            val (number, unit) = sizeText(today).split(' ')
            Row(verticalAlignment = Alignment.Bottom) {
                Text(number, Modifier.alignByBaseline(), tint.accent, style = MaterialTheme.typography.displayLarge.copy(fontSize = MaterialTheme.typography.displayLarge.fontSize * 1.5f, lineHeight = MaterialTheme.typography.displayLarge.fontSize * 1.6f))
                Text(" $unit", Modifier.alignByBaseline(), tint.accent, style = MaterialTheme.typography.displaySmall)
            }
            Text(if (limit == 0) stringResource(Res.string.data_today) else stringResource(Res.string.data_today_limit, sizeText(whole)), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
            if (limit > 0) Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(20.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = .15f))) {
                Box(Modifier.fillMaxWidth((today / whole.toFloat()).coerceIn(.03f, 1f)).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(if (today >= whole) OVER else tint.accent))
            }
            Box(Modifier.padding(top = 18.dp).fillMaxWidth().raised(RoundedCornerShape(32.dp), if (Style.worn == Shade.BLACK) Color.Transparent else tint.mid.copy(alpha = .8f)).padding(18.dp)) { Days(week, whole) }
        }
        SettingBlock {
            SettingRow(
                stringResource(Res.string.data_limit),
                trailing = { Pill(if (limit == 0) stringResource(Res.string.data_none) else sizeText(whole)) { changing = !changing } },
            )
            if (changing) FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                for (mb in listOf(0, 100, 200, 300, 500, 1000, 1500, 2000)) Pill(if (mb == 0) stringResource(Res.string.data_none) else sizeText(mb * 1_000_000L), mb == limit) { onLimit(mb); changing = false }
            }
            if (limit > 0) SettingRow(
                stringResource(Res.string.data_lighter), checked = lighter, onCheck = onLighter,
                detail = if (lighterNow) stringResource(Res.string.data_now) else stringResource(Res.string.data_lighter_detail, sizeText((whole * LIGHTER_AT).toLong())),
            )
        }
        Text(stringResource(Res.string.data_note), Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 24.dp), Color.White.copy(alpha = .64f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

/** How much of the day's limit is gone when the sound gets lighter. */
const val LIGHTER_AT = 5 / 6.0
private val OVER = Color(0xFFFF9B75)

@Composable
private fun Days(week: List<Pair<LocalDate, Long>>, limit: Long) {
    val tint = LocalTint.current
    val top = maxOf(week.maxOf { it.second }, limit, 20_000_000L).toFloat()
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(9.dp), Alignment.Bottom) {
        week.forEachIndexed { i, (day, bytes) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    // The line goes right across, in as many pieces as there are days.
                    Modifier.fillMaxWidth().height(152.dp).drawBehind {
                        if (limit > 0) {
                            val y = size.height - (size.height - 22.dp.toPx()) * (limit / top)
                            drawLine(Color.White.copy(alpha = .5f), Offset(if (i == 0) 0f else -9.dp.toPx(), y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
                        }
                    },
                    Alignment.BottomCenter,
                ) {
                    val share = bytes / top
                    Box(Modifier.fillMaxWidth().padding(top = 22.dp).fillMaxHeight(share.coerceIn(.035f, 1f)).clip(RoundedCornerShape(11.dp)).background(if (limit in 1..bytes) OVER else if (i == week.lastIndex) tint.accent else Color.White.copy(alpha = .28f)))
                }
                Text(sizeText(bytes).substringBefore(' ').let { if (bytes >= 1_000_000_000L) "${it}G" else if (bytes < 1_000_000L) "0" else it.substringBefore('.') }, Modifier.padding(top = 7.dp), Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Text(if (i == week.lastIndex) stringResource(Res.string.data_today_short) else day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

/** Downloads nobody has played in months. */
@Composable
fun CleanPage(found: List<Stale>?, picked: Set<String>, onPick: (Set<String>) -> Unit, contentPadding: PaddingValues, onFree: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        if (found == null || found.isEmpty()) {
            PageName(stringResource(Res.string.clean))
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                if (found == null) CircularProgressIndicator(Modifier.size(38.dp), tint.accent, 4.dp) else Icon(Icons.Rounded.Check, null, Modifier.size(76.dp), tint.accent)
                Text(stringResource(if (found == null) Res.string.clean_working else Res.string.clean_none), Modifier.padding(top = 14.dp), Color.White, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                if (found != null) Text(stringResource(Res.string.clean_none_detail), Modifier.padding(top = 6.dp), Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f)) {
            item {
                PageName(stringResource(Res.string.clean))
                Column(Modifier.padding(horizontal = PAGE_GUTTER).padding(bottom = 12.dp)) {
                    Text(sizeText(found.sumOf { it.bytes }), color = tint.accent, style = MaterialTheme.typography.displayLarge.copy(fontSize = MaterialTheme.typography.displayLarge.fontSize * 1.4f, lineHeight = MaterialTheme.typography.displayLarge.fontSize * 1.5f))
                    Text(stringResource(Res.string.clean_detail), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
                }
            }
            items(found, key = { it.id }) { one ->
                val on = one.id in picked
                Row(
                    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { haptics.play(Haptic.Select); onPick(if (on) picked - one.id else picked + one.id) }.padding(horizontal = PAGE_GUTTER, vertical = 7.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    Cover(one.art, 200, Modifier.size(60.dp), RoundedCornerShape(19.dp))
                    Column(Modifier.weight(1f)) {
                        Text(one.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            one.last?.let { stringResource(Res.string.clean_last, monthOf(it), sizeText(one.bytes)) } ?: stringResource(Res.string.clean_never, sizeText(one.bytes)),
                            color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).then(if (on) Modifier.background(tint.accent) else Modifier.border(2.dp, Color.White.copy(alpha = .5f), RoundedCornerShape(11.dp))), Alignment.Center,
                    ) { if (on) Icon(Icons.Rounded.Check, null, Modifier.size(22.dp), tint.deep) }
                }
            }
            item { Text(stringResource(Res.string.clean_note), Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 16.dp), Color.White.copy(alpha = .64f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
        }
        val freed = found.filter { it.id in picked }.sumOf { it.bytes }
        WordBlock(
            Icons.Rounded.DeleteSweep, if (freed == 0L) stringResource(Res.string.clean_nothing) else stringResource(Res.string.clean_do, sizeText(freed)),
            Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = contentPadding.calculateBottomPadding() + 10.dp).fillMaxWidth().graphicsLayer { alpha = if (freed == 0L) .4f else 1f }, tint.accent, tint.deep,
        ) { if (freed > 0) onFree() }
    }
}

private fun monthOf(time: Long): String {
    val then = Calendar.getInstance().apply { timeInMillis = time }
    val year = then.get(Calendar.YEAR)
    return DateFormatSymbols.getInstance().months[then.get(Calendar.MONTH)] + if (year == Calendar.getInstance().get(Calendar.YEAR)) "" else " $year"
}

/** Says what is wrong, to where it can be put right. */
@Composable
fun ReportPage(
    text: String,
    onText: (String) -> Unit,
    picture: ImageBitmap?,
    onPicture: () -> Unit,
    onNoPicture: () -> Unit,
    app: String,
    phone: String,
    android: String,
    /** How long the last few songs took to be found; empty before the first. */
    waits: String,
    contentPadding: PaddingValues,
    onPost: () -> Unit,
    onCopy: () -> Unit,
) {
    val tint = LocalTint.current
    val ready = text.isNotBlank()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(14.dp)) {
        Box(Modifier.offset(x = -PAGE_GUTTER)) { PageName(stringResource(Res.string.report)) }
        Text(stringResource(Res.string.report_what), color = Color.White, style = MaterialTheme.typography.titleLarge)
        BasicTextField(
            text, onText, Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.titleMedium.copy(color = Color.White), cursorBrush = SolidColor(tint.accent),
            decorationBox = { field ->
                Box(Modifier.fillMaxWidth().raised(RoundedCornerShape(28.dp), Color.White.copy(alpha = .1f)).defaultMinSize(minHeight = 140.dp).padding(18.dp)) {
                    if (text.isEmpty()) Text(stringResource(Res.string.report_hint), color = Color.White.copy(alpha = .5f), style = MaterialTheme.typography.titleMedium)
                    field()
                }
            },
        )
        if (picture == null) WordBlock(Icons.Rounded.AddPhotoAlternate, stringResource(Res.string.report_add), Modifier.fillMaxWidth(), onClick = onPicture)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Image(picture, null, Modifier.size(78.dp, 104.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(stringResource(Res.string.report_added), color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.report_check), color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium)
            }
            BlockButton(Icons.Rounded.Close, stringResource(Res.string.report_drop), onNoPicture, Modifier.size(48.dp), iconSize = 24.dp, shape = RoundedCornerShape(19.dp))
        }
        Column(Modifier.fillMaxWidth().raised(RoundedCornerShape(30.dp), if (Style.worn == Shade.BLACK) Color.Transparent else tint.mid.copy(alpha = .7f)).padding(20.dp), Arrangement.spacedBy(9.dp)) {
            Text(stringResource(Res.string.report_sent), color = Color.White, style = MaterialTheme.typography.titleMedium)
            for ((what, value) in listOf(Res.string.report_app to app, Res.string.report_phone to phone, Res.string.report_android to android, Res.string.report_waits to waits)) if (value.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
                Text(stringResource(what), color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.bodyLarge)
                Text(value, Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End, maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            Text(stringResource(Res.string.report_never), color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(Res.string.report_public), Modifier.fillMaxWidth().padding(top = 6.dp), Color.White.copy(alpha = .72f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        val faded = Modifier.fillMaxWidth().graphicsLayer { alpha = if (ready) 1f else .4f }
        WordBlock(Icons.Rounded.BugReport, stringResource(Res.string.report_post), faded, tint.accent, tint.deep) { if (ready) onPost() }
        WordBlock(null, stringResource(Res.string.report_copy), faded) { if (ready) onCopy() }
        Spacer(Modifier.height(10.dp))
    }
}

/** One link for whatever app a friend listens in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareDrawer(song: Song?, /** Where in it they are now. Null for a song that isn't playing. */ atMs: Long?, onDismiss: () -> Unit, onSend: (Song, fromMs: Long?) -> Unit, onCopy: (Song, fromMs: Long?) -> Unit) {
    MenuDrawer(song, onDismiss, { MenuHeading(it.title, it.artist, it.thumbnailUrl) }) { now ->
        val tint = LocalTint.current
        // As it was when the drawer opened: it would run away under the finger.
        val at = remember(now.videoId) { atMs?.takeIf { it > 15_000 } }
        var from by remember(now.videoId) { mutableStateOf(false) }
        Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.share_title), color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (app in listOf("Spotify", "Apple Music", "YouTube Music", "YouTube", "Velvet Play")) Text(app, Modifier.clip(RoundedCornerShape(17.dp)).background(Color.White.copy(alpha = .11f)).padding(horizontal = 14.dp, vertical = 8.dp), Color.White, style = MaterialTheme.typography.titleSmall)
            }
        }
        if (at != null) Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { SettingRow(stringResource(Res.string.share_from, formatTime(at)), detail = stringResource(Res.string.share_from_detail), checked = from, onCheck = { from = it }) }
        Column(Modifier.padding(horizontal = 24.dp).padding(top = if (at == null) 16.dp else 0.dp), Arrangement.spacedBy(10.dp)) {
            WordBlock(Icons.AutoMirrored.Rounded.Send, stringResource(Res.string.share_send), Modifier.fillMaxWidth(), tint.accent, tint.deep) { onSend(now, at.takeIf { from }) }
            WordBlock(Icons.Rounded.Link, stringResource(Res.string.share_copy), Modifier.fillMaxWidth()) { onCopy(now, at.takeIf { from }) }
        }
    }
}

/** Offers to play a link that was copied somewhere else. */
@Composable
fun PasteCard(open: Boolean, onPlay: () -> Unit, onQueue: () -> Unit, onNo: () -> Unit) {
    AnimatedVisibility(open) {
        val tint = LocalTint.current
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tint.accent).padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Link, null, Modifier.size(28.dp), tint.deep)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(stringResource(Res.string.paste_title), color = tint.deep, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(Res.string.paste_detail), color = tint.deep.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
                }
                BlockButton(Icons.Rounded.Close, stringResource(Res.string.paste_no), onNo, Modifier.size(46.dp), tint.deep.copy(alpha = .13f), tint.deep, 24.dp, RoundedCornerShape(18.dp))
            }
            Row(Modifier.padding(top = 12.dp, end = 6.dp), Arrangement.spacedBy(10.dp)) {
                WordBlock(Icons.Rounded.PlayArrow, stringResource(Res.string.paste_play), Modifier.weight(1f), tint.deep, tint.accent, onPlay)
                WordBlock(null, stringResource(Res.string.paste_queue), Modifier.weight(1f), tint.deep.copy(alpha = .13f), tint.deep, onQueue)
            }
        }
    }
}
