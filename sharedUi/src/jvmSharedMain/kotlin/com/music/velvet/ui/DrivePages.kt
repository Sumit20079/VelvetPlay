package com.music.velvet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FiberNew
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** What the buttons at the bottom of driving mode can be. */
enum class DriveKey(internal val icon: ImageVector, internal val label: StringResource) {
    SAY(Icons.Rounded.Mic, Res.string.drive_say),
    LIKED(Icons.Rounded.Favorite, Res.string.drive_liked),
    SAVED(Icons.Rounded.Download, Res.string.drive_saved),
    REPEAT(Icons.Rounded.Repeat, Res.string.drive_repeat),
    NEW(Icons.Rounded.FiberNew, Res.string.drive_new),
    CALM(Icons.Rounded.SelfImprovement, Res.string.drive_calm),
    LIKE(Icons.Rounded.FavoriteBorder, Res.string.drive_like),
}

/**
 * The player with nothing small on it: everything can be hit without looking
 * for it. Upright, or on its side in a holder.
 */
@Composable
fun DrivePage(
    title: String?,
    artist: String,
    art: String?,
    playing: Boolean,
    progress: () -> Float,
    clock: String,
    keys: List<DriveKey>,
    liked: Boolean,
    /** What is being said, while it listens for a song. */
    hearing: String?,
    swipes: Boolean,
    onLeave: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onKey: (DriveKey) -> Unit,
) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val next = rememberUpdatedState { haptics.play(Haptic.SkipNext); onNext() }
    val previous = rememberUpdatedState { haptics.play(Haptic.SkipPrevious); onPrevious() }
    val name = title ?: stringResource(Res.string.drive_nothing_on)
    val quiet = lerp(tint.deep, tint.mid, .75f)
    val head: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(clock, Modifier.weight(1f), Color.White, style = MaterialTheme.typography.displayMedium.copy(fontSize = 46.sp))
            Row(
                Modifier.tap(onClick = onLeave).clip(RoundedCornerShape(26.dp)).background(tint.deep.copy(alpha = .72f)).height(64.dp).padding(horizontal = 20.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) { Icon(Icons.Rounded.Close, null, Modifier.size(28.dp), Color.White); Text(stringResource(Res.string.drive_leave), color = Color.White, style = MaterialTheme.typography.titleLarge) }
        }
        Spacer(Modifier.weight(1f))
        if (hearing != null) {
            Icon(Icons.Rounded.Mic, null, Modifier.size(48.dp), tint.accent)
            Text(hearing.ifBlank { stringResource(Res.string.drive_listening) }, color = Color.White, style = MaterialTheme.typography.displaySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else {
            Text(name, color = Color.White, style = MaterialTheme.typography.displayMedium.copy(fontSize = if (name.length > 22) 34.sp else 44.sp, lineHeight = if (name.length > 22) 38.sp else 48.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(artist, Modifier.padding(top = 2.dp), tint.accent, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(
            Modifier.padding(top = 14.dp, bottom = 16.dp).fillMaxWidth().height(15.dp).drawBehind {
                val round = CornerRadius(size.height / 2)
                drawRoundRect(Color.White.copy(alpha = .22f), cornerRadius = round)
                drawRoundRect(tint.accent, size = Size((size.width * progress().coerceIn(0f, 1f)).coerceAtLeast(size.height), size.height), cornerRadius = round)
            },
        )
    }
    val play: @Composable (Modifier) -> Unit = { m ->
        Big(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (playing) Res.string.pause else Res.string.play), 136.dp, tint.accent, tint.deep, 54.dp, m) { haptics.play(if (playing) Haptic.Pause else Haptic.Resume); onPlayPause() }
    }
    val back: @Composable (Modifier) -> Unit = { m -> Big(Icons.Rounded.SkipPrevious, stringResource(Res.string.widget_previous), 70.dp, quiet, Color.White, 44.dp, m) { previous.value() } }
    val on: @Composable (Modifier) -> Unit = { m -> Big(Icons.Rounded.SkipNext, stringResource(Res.string.widget_next), 116.dp, lerp(tint.mid, tint.accent, .24f), Color.White, 46.dp, m) { next.value() } }
    val shortcuts: @Composable RowScope.() -> Unit = {
        for (key in keys) Column(
            Modifier.weight(1f).fillMaxHeight().tap { haptics.play(Haptic.Select); onKey(key) }.clip(RoundedCornerShape(38.dp)).background(if (key == DriveKey.SAY && hearing != null) tint.accent else quiet),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            val ink = if (key == DriveKey.SAY && hearing != null) tint.deep else Color.White
            Icon(if (key == DriveKey.LIKE && liked) Icons.Rounded.Favorite else key.icon, null, Modifier.size(46.dp), if (key == DriveKey.LIKE && liked) tint.accent else ink)
            Text(stringResource(key.label), Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp), ink, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
    val swipe = if (!swipes) Modifier else Modifier.pointerInput(Unit) {
        var far = 0f
        detectHorizontalDragGestures(
            onDragStart = { far = 0f },
            onDragEnd = { if (abs(far) > 72.dp.toPx()) if (far < 0) next.value() else previous.value() },
        ) { _, dx -> far += dx }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(tint.deep).then(swipe)) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(.45f).fillMaxHeight()) {
                    Picture(art, tint, Modifier.fillMaxSize(), sideways = true)
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 24.dp, top = 14.dp, bottom = 8.dp, end = 12.dp), content = head)
                }
                Column(Modifier.weight(.55f).fillMaxHeight().padding(14.dp), Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth().weight(.65f), Arrangement.spacedBy(12.dp)) { back(Modifier.weight(.22f).fillMaxHeight()); play(Modifier.weight(.44f).fillMaxHeight()); on(Modifier.weight(.34f).fillMaxHeight()) }
                    Row(Modifier.fillMaxWidth().weight(.35f), Arrangement.spacedBy(12.dp), content = shortcuts)
                }
            }
        } else {
            Picture(art, tint, Modifier.fillMaxWidth().height(maxHeight * .44f), sideways = false)
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(.37f).padding(horizontal = 4.dp), content = head)
                play(Modifier.fillMaxWidth().weight(.25f))
                Row(Modifier.fillMaxWidth().weight(.2f), Arrangement.spacedBy(12.dp)) { back(Modifier.weight(.33f).fillMaxHeight()); on(Modifier.weight(.67f).fillMaxHeight()) }
                Row(Modifier.fillMaxWidth().weight(.18f), Arrangement.spacedBy(12.dp), content = shortcuts)
            }
        }
    }
}

@Composable
private fun Picture(art: String?, tint: Tint, modifier: Modifier, sideways: Boolean) = Box(modifier) {
    Cover(art, 1080, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.deep.copy(alpha = .5f), .3f to tint.deep.copy(alpha = .1f), .72f to tint.deep.copy(alpha = .86f), 1f to tint.deep)))
    if (sideways) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(.5f to Color.Transparent, 1f to tint.deep)))
}

@Composable
private fun Big(icon: ImageVector, label: String, size: Dp, fill: Color, ink: Color, round: Dp, modifier: Modifier, onClick: () -> Unit) =
    Box(modifier.tap(onClick = onClick).clip(RoundedCornerShape(round)).background(fill), Alignment.Center) { Icon(icon, label, Modifier.size(size), ink) }

/** A Bluetooth device driving mode can start with. */
data class Car(val address: String, val name: String)

/** Driving mode, put in order before the engine is on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriveSetup(
    auto: Boolean,
    onAuto: (Boolean) -> Unit,
    car: Car?,
    /** Null until they ask to choose. */
    cars: List<Car>?,
    onChoose: () -> Unit,
    onCar: (Car) -> Unit,
    /** Set where it can't come up by itself yet. */
    onAllow: (() -> Unit)?,
    sayName: Boolean,
    onSayName: (Boolean) -> Unit,
    swipes: Boolean,
    onSwipes: (Boolean) -> Unit,
    screenOn: Boolean,
    onScreenOn: (Boolean) -> Unit,
    keys: List<DriveKey>,
    onKeys: (List<DriveKey>) -> Unit,
    contentPadding: PaddingValues,
    onStart: () -> Unit,
) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    var changing by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.drive))
        WordBlock(Icons.Rounded.DirectionsCar, stringResource(Res.string.drive_start), Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth(), tint.accent, tint.deep, onStart)
        SettingBlock {
            SettingRow(stringResource(Res.string.drive_auto), detail = stringResource(Res.string.drive_auto_detail), checked = auto, onCheck = onAuto)
            if (auto) {
                SettingRow(
                    car?.name ?: stringResource(Res.string.drive_pick), Icons.Rounded.DirectionsCar,
                    trailing = { Pill(stringResource(if (car == null) Res.string.drive_choose else Res.string.drive_change), onClick = onChoose) },
                )
                if (cars != null && cars.isEmpty()) Text(stringResource(Res.string.drive_none), Modifier.padding(horizontal = 20.dp, vertical = 8.dp), Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium)
                cars?.forEach { ChoiceRow(it.name, it.address == car?.address) { onCar(it) } }
                if (onAllow != null) SettingRow(stringResource(Res.string.drive_over), Icons.Rounded.Layers, stringResource(Res.string.drive_over_detail), onClick = onAllow)
            }
        }
        SettingBlock {
            SettingRow(stringResource(Res.string.drive_name), detail = stringResource(Res.string.drive_name_detail), checked = sayName, onCheck = onSayName)
            SettingRow(stringResource(Res.string.drive_swipe), detail = stringResource(Res.string.drive_swipe_detail), checked = swipes, onCheck = onSwipes)
            SettingRow(stringResource(Res.string.drive_screen), detail = stringResource(Res.string.drive_screen_detail), checked = screenOn, onCheck = onScreenOn)
        }
        Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 24.dp), Arrangement.spacedBy(10.dp)) {
            Column {
                Text(stringResource(Res.string.drive_keys), color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(stringResource(Res.string.drive_keys_detail), color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                keys.forEachIndexed { i, key ->
                    val on = changing == i
                    val ink = if (on) tint.deep else Color.White
                    Column(
                        Modifier.weight(1f).tap { haptics.play(Haptic.Select); changing = if (on) null else i }.raised(RoundedCornerShape(28.dp), if (on) tint.accent else Color.White.copy(alpha = .11f)).height(96.dp),
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        Icon(key.icon, null, Modifier.size(32.dp), ink)
                        Text(stringResource(key.label), Modifier.padding(top = 5.dp), ink, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
            }
            changing?.let { slot ->
                FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                    for (key in DriveKey.entries) if (key == keys[slot] || key !in keys) Pill(stringResource(key.label), key == keys[slot], key.icon) { onKeys(keys.toMutableList().also { it[slot] = key }); changing = null }
                }
            }
        }
        Text(stringResource(Res.string.drive_before), Modifier.fillMaxWidth().padding(vertical = 26.dp), tint.accent, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}
