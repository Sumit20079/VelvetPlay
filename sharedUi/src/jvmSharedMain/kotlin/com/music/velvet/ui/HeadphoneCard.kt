package com.music.velvet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
    noise: Noise?,
    /** They do something about noise, or most likely do. */
    able: Boolean,
    /** Left and right each have a charge, or most likely do. */
    ears: Boolean,
    /** Set until they have answered. What is drawn meanwhile is from last time, and looks it. */
    asking: Boolean,
    /** [noise] is from them. */
    sure: Boolean,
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
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = .06f)).padding(horizontal = 14.dp).padding(top = 2.dp, bottom = 14.dp)) {
        val guess = asking && ears && charge.left == null && charge.right == null
        val levels = breath(guess); val blocks = breath(asking && !sure)
        val parts = if (guess) listOf(Res.string.buds_left to charge.whole, Res.string.buds_right to charge.whole)
            else listOf(Res.string.buds_left to charge.left, Res.string.buds_right to charge.right, Res.string.buds_case to charge.case).filter { it.second != null }
                .ifEmpty { listOf(Res.string.buds_charge to charge.whole).filter { it.second != null } }
        Piece(parts.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { for ((name, level) in parts) key(name) { Level(stringResource(name), level, levels, Modifier.weight(1f)) } }
        }
        Piece(able) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                NoiseBlock(Icons.Rounded.NoiseAware, stringResource(Res.string.noise_cancel), noise == Noise.CANCEL, blocks, Modifier.weight(1f)) { onNoise(Noise.CANCEL) }
                NoiseBlock(Icons.Rounded.Close, stringResource(Res.string.noise_off), noise == Noise.OFF, blocks, Modifier.weight(1f)) { onNoise(Noise.OFF) }
                NoiseBlock(Icons.Rounded.Hearing, stringResource(Res.string.noise_hear), noise == Noise.HEAR, blocks, Modifier.weight(1f)) { onNoise(Noise.HEAR) }
            }
        }
        Piece(able && notWorn) { Text(stringResource(Res.string.buds_not_worn), color = tint.accent, style = MaterialTheme.typography.bodyMedium) }
        if (onOwn != null) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(Res.string.buds_own), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(if (own) Res.string.buds_own_detail else Res.string.buds_own_off), color = quiet, style = MaterialTheme.typography.bodyMedium)
                }
                Flip(own, onOwn)
            }
            Piece(own) { Line(stringResource(Res.string.buds_sound), sound, onEqualizer) }
        }
        if (onMore != null) Box(Modifier.padding(top = 12.dp)) { Line(stringResource(if (shutOut && !able) Res.string.buds_shut else Res.string.buds_more), "", onMore) }
    }
}

/** How strongly to draw what isn't certain yet: it breathes for as long as that lasts, and then comes up. Read where it is drawn, so nothing is laid out again for it. */
@Composable
private fun breath(waiting: Boolean): () -> Float {
    val now = remember { Animatable(if (waiting) .5f else 1f) }
    LaunchedEffect(waiting) {
        if (!waiting) now.animateTo(1f, tween(260)) else while (true) { now.animateTo(.75f, tween(650, easing = FastOutSlowInEasing)); now.animateTo(.4f, tween(650, easing = FastOutSlowInEasing)) }
    }
    return now::value
}

/** Something that isn't always there. What is under it glides out of its way. */
@Composable
private fun Piece(shown: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(
    shown, enter = expandVertically(tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(260, 60)), exit = shrinkVertically(tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(120)),
) { Box(Modifier.padding(top = 12.dp)) { content() } }

@Composable
private fun Level(name: String, level: Int?, breath: () -> Float, modifier: Modifier) {
    val tint = LocalTint.current
    val full by animateFloatAsState((level ?: 0) / 100f, tween(420, easing = FastOutSlowInEasing), label = "level")
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Text(name, Modifier.weight(1f), Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (level == null) "" else "$level%", Modifier.graphicsLayer { alpha = breath() }, Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
        val colour = if (level != null && level <= 20) LOW else tint.accent
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .14f)).drawBehind { drawRoundRect(colour, size = size.copy(width = size.width * full), cornerRadius = CornerRadius(3.dp.toPx()), alpha = breath()) })
    }
}

private val LOW = Color(0xFFFF9B85)

@Composable
private fun NoiseBlock(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, breath: () -> Float, modifier: Modifier, onClick: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val fill by animateColorAsState(if (on) tint.accent else Color.White.copy(alpha = .1f), label = "noise")
    val ink by animateColorAsState(if (on) tint.deep else Color.White, label = "ink")
    Column(modifier.tap(onClick = { haptics.play(Haptic.Select); onClick() }).graphicsLayer { alpha = breath() }.clip(RoundedCornerShape(22.dp)).background(fill).height(82.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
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
