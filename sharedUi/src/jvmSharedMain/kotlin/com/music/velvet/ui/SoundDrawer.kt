package com.music.velvet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.sound_always
import com.music.bitchord.sharedui.resources.sound_fast
import com.music.bitchord.sharedui.resources.sound_once
import com.music.bitchord.sharedui.resources.sound_pitch
import com.music.bitchord.sharedui.resources.sound_plain
import com.music.bitchord.sharedui.resources.sound_room
import com.music.bitchord.sharedui.resources.sound_slowed
import com.music.bitchord.sharedui.resources.sound_slowed_room
import com.music.bitchord.sharedui.resources.sound_speed
import com.music.bitchord.sharedui.resources.sound_title
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.ThinSlider
import com.music.velvet.Sound
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Slowed, sped up, with reverb: one tap for the usual ones, and three sliders to make another. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundDrawer(open: Boolean, onDismiss: () -> Unit) {
    MenuDrawer(if (open) Unit else null, onDismiss, { Text(stringResource(Res.string.sound_title), Modifier.padding(horizontal = 24.dp), Color.White, style = MaterialTheme.typography.headlineMedium) }) {
        val how by Sound.how.collectAsStateWithLifecycle()
        val always by Sound.always.collectAsStateWithLifecycle()
        val haptics = rememberHaptics()
        FlowRow(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            for (preset in Sound.Preset.entries) Pill(stringResource(preset.label), preset.how == how) { haptics.play(Haptic.Select); Sound.set(preset.how) }
        }
        Knob(Res.string.sound_speed, String.format(Locale.ROOT, "%.2f×", how.speed), how.speed, Sound.SPEEDS) { Sound.set(how.copy(speed = (it * 100).roundToInt() / 100f)) }
        Knob(Res.string.sound_pitch, signed(how.pitch), how.pitch, Sound.PITCHES) { Sound.set(how.copy(pitch = (it * 2).roundToInt() / 2f)) }
        Knob(Res.string.sound_room, "${(how.room * 100).roundToInt()}%", how.room, 0f..1f) { Sound.set(how.copy(room = (it * 20).roundToInt() / 20f)) }
        SettingRow(stringResource(Res.string.sound_always), detail = stringResource(Res.string.sound_once).takeUnless { always }, checked = always, onCheck = Sound::always)
    }
}

private fun signed(pitch: Float): String {
    val size = abs(pitch).let { if (it % 1f == 0f) it.roundToInt().toString() else it.toString() }
    return when { pitch > 0f -> "+$size"; pitch < 0f -> "−$size"; else -> "0" }
}

@Composable
private fun Knob(name: StringResource, reading: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val tint = LocalTint.current
    val long = range.endInclusive - range.start
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(name), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(reading, color = tint.accent, style = MaterialTheme.typography.titleMedium)
        }
        ThinSlider((value - range.start) / long, { onChange(range.start + it * long) }, Modifier.fillMaxWidth(), activeColor = tint.accent, inactiveColor = Color.White.copy(alpha = .16f), idleHeight = 10.dp, activeHeight = 16.dp)
    }
}

private val Sound.Preset.label get() = when (this) {
    Sound.Preset.PLAIN -> Res.string.sound_plain
    Sound.Preset.SLOWED -> Res.string.sound_slowed
    Sound.Preset.SLOWED_ROOM -> Res.string.sound_slowed_room
    Sound.Preset.FAST -> Res.string.sound_fast
}
