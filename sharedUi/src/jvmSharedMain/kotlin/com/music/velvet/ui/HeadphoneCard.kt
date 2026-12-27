package com.music.velvet.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.buds_case
import com.music.bitchord.sharedui.resources.buds_charge
import com.music.bitchord.sharedui.resources.buds_left
import com.music.bitchord.sharedui.resources.buds_more
import com.music.bitchord.sharedui.resources.buds_not_worn
import com.music.bitchord.sharedui.resources.buds_own
import com.music.bitchord.sharedui.resources.buds_own_detail
import com.music.bitchord.sharedui.resources.buds_own_off
import com.music.bitchord.sharedui.resources.buds_right
import com.music.bitchord.sharedui.resources.buds_shut
import com.music.bitchord.sharedui.resources.buds_sound
import com.music.bitchord.sharedui.resources.noise_cancel
import com.music.bitchord.sharedui.resources.noise_hear
import com.music.bitchord.sharedui.resources.noise_off
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.velvet.Charge
import com.music.velvet.Noise
import org.jetbrains.compose.resources.stringResource

/** The headphones the music is in: how charged they are, what they do with the noise, and a sound of their own. */
@Composable
fun HeadphoneCard(
    charge: Charge,
    /** Null where they can't be asked. */
    noise: Noise?,
    /** Set while it isn't known yet what they can do. */
    asking: Boolean,
    notWorn: Boolean,
    /** The phone lets nothing but itself talk to them. */
    shutOut: Boolean,
    own: Boolean,
    sound: String,
    onNoise: (Noise) -> Unit,
    onOwn: ((Boolean) -> Unit)?,
    onEqualizer: () -> Unit,
    onMore: (() -> Unit)?,
) {
    val tint = LocalTint.current
    val quiet = Color.White.copy(alpha = .7f)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = .06f)).padding(14.dp).animateContentSize(), Arrangement.spacedBy(12.dp)) {
        val parts = listOf(Res.string.buds_left to charge.left, Res.string.buds_right to charge.right, Res.string.buds_case to charge.case).filter { it.second != null }
            .ifEmpty { listOf(Res.string.buds_charge to charge.whole).filter { it.second != null } }
        if (parts.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            for ((name, level) in parts) Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(stringResource(name), Modifier.weight(1f), quiet, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$level%", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .14f))) {
                    Box(Modifier.fillMaxWidth(level!! / 100f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(if (level <= 20) LOW else tint.accent))
                }
            }
        }
        if (asking && noise == null) Row(Modifier.fillMaxWidth().height(48.dp), Arrangement.Center, Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), tint.accent, 3.dp) }
        if (noise != null) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                NoiseBlock(Icons.Rounded.NoiseAware, stringResource(Res.string.noise_cancel), noise == Noise.CANCEL, Modifier.weight(1f)) { onNoise(Noise.CANCEL) }
                NoiseBlock(Icons.Rounded.Close, stringResource(Res.string.noise_off), noise == Noise.OFF, Modifier.weight(1f)) { onNoise(Noise.OFF) }
                NoiseBlock(Icons.Rounded.Hearing, stringResource(Res.string.noise_hear), noise == Noise.HEAR, Modifier.weight(1f)) { onNoise(Noise.HEAR) }
            }
            if (notWorn) Text(stringResource(Res.string.buds_not_worn), color = tint.accent, style = MaterialTheme.typography.bodyMedium)
        }
        if (onOwn != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(Res.string.buds_own), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(if (own) Res.string.buds_own_detail else Res.string.buds_own_off), color = quiet, style = MaterialTheme.typography.bodyMedium)
                }
                Flip(own, onOwn)
            }
            if (own) Line(stringResource(Res.string.buds_sound), sound, onEqualizer)
        }
        if (onMore != null) Line(stringResource(if (shutOut && noise == null) Res.string.buds_shut else Res.string.buds_more), "", onMore)
    }
}

private val LOW = Color(0xFFFF9B85)

@Composable
private fun NoiseBlock(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val fill by animateColorAsState(if (on) tint.accent else Color.White.copy(alpha = .1f), label = "noise")
    val ink = if (on) tint.deep else Color.White
    Column(modifier.tap(onClick = { haptics.play(Haptic.Select); onClick() }).clip(RoundedCornerShape(22.dp)).background(fill).height(82.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(25.dp), ink)
        Text(label, color = ink, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, minLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Line(label: String, value: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().tap(onClick = onClick).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .08f)).height(50.dp).padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (value.isNotEmpty()) Text(value, Modifier.padding(end = 8.dp), LocalTint.current.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(20.dp), Color.White.copy(alpha = .7f))
}
