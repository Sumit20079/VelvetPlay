package com.music.velvet.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.velvet.Intros
import org.jetbrains.compose.resources.stringResource

/** Says that nothing is being remembered, for as long as nothing is. */
@Composable
fun PrivateStrip(modifier: Modifier = Modifier, onOff: () -> Unit) {
    val tint = LocalTint.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(tint.deep.copy(alpha = .9f)).padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(27.dp), tint.accent)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.private_on), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.private_on_detail), color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.bodySmall)
        }
        Pill(stringResource(Res.string.private_off), true, onClick = onOff)
    }
}

/** Asks before the phone's own speaker is used. */
@Composable
fun SpeakerDrawer(open: Boolean, always: Boolean, onAlways: (Boolean) -> Unit, onWait: () -> Unit, onLoud: () -> Unit, onDismiss: () -> Unit) {
    MenuDrawer(Unit.takeIf { open }, onDismiss, {
        val tint = LocalTint.current
        Column(Modifier.padding(horizontal = 24.dp)) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(27.dp)).background(tint.accent), Alignment.Center) { Icon(Icons.Rounded.VolumeUp, null, Modifier.size(42.dp), tint.deep) }
            Text(stringResource(Res.string.guard_title), Modifier.padding(top = 16.dp), Color.White, style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(Res.string.guard_detail), Modifier.padding(top = 4.dp), Color.White.copy(alpha = .76f), style = MaterialTheme.typography.bodyLarge)
        }
    }) {
        val tint = LocalTint.current
        Column(Modifier.padding(horizontal = 24.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp)) {
            WordBlock(Icons.Rounded.Headphones, stringResource(Res.string.guard_wait), Modifier.fillMaxWidth(), tint.accent, tint.deep, onWait)
            WordBlock(null, stringResource(Res.string.guard_loud), Modifier.fillMaxWidth(), onClick = onLoud)
        }
        Box(Modifier.padding(horizontal = 10.dp)) { SettingRow(stringResource(Res.string.guard_always), detail = stringResource(Res.string.guard_always_detail), checked = always, onCheck = onAlways) }
    }
}

/** Offers to leave out the beginning of a song that is always jumped over. */
@Composable
fun SkipOffer(song: Song) {
    val offer by Intros.offer.collectAsState()
    var last by remember { mutableStateOf(offer) }
    val now = offer?.takeIf { it.id == song.videoId }
    if (now != null) last = now
    val shown = last ?: return
    AnimatedVisibility(now != null) {
        val tint = LocalTint.current
        Column(Modifier.padding(bottom = 16.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(tint.accent).padding(18.dp)) {
            Text(stringResource(Res.string.skip_offer, stringResource(Res.string.skip_seconds, shown.seconds)), color = tint.deep, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(Res.string.skip_offer_detail), Modifier.padding(top = 3.dp), tint.deep.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                WordBlock(null, stringResource(Res.string.skip_yes), Modifier.weight(1f), tint.deep, tint.accent) { Intros.accept(shown) }
                WordBlock(null, stringResource(Res.string.skip_no), Modifier.weight(1f), tint.deep.copy(alpha = .14f), tint.deep) { Intros.refuse(shown) }
            }
        }
    }
}

/** The stretch at the start of the bar that is left out, hatched. */
@Composable
internal fun SkippedPart(song: Song, durationMs: Long, modifier: Modifier) {
    val kept by Intros.kept.collectAsState()
    val seconds = kept.starts[song.videoId] ?: return
    if (durationMs <= 0) return
    val tint = LocalTint.current
    Canvas(modifier) {
        val end = size.width * (seconds * 1000f / durationMs).coerceIn(0f, 1f)
        drawContext.canvas.save()
        drawContext.canvas.clipRect(0f, 0f, end, size.height)
        drawRect(tint.deep.copy(alpha = .72f))
        val step = 9.dp.toPx()
        var x = -size.height
        while (x < end + size.height) { drawLine(tint.accent, Offset(x, size.height), Offset(x + size.height * .6f, 0f), 4.dp.toPx()); x += step }
        drawContext.canvas.restore()
    }
}

/** The line being sung, with the one before it, small enough to float over a page. [surface] is what it is made of. */
@Composable
fun FloatingWords(before: String, now: String, art: String?, surface: Modifier, onOpen: () -> Unit, onClose: () -> Unit) {
    // Glass can have anything behind it.
    val lit = Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 1f), 8f)
    Row(surface.tap(stringResource(Res.string.float_open), onClick = onOpen).padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
        Cover(art, 200, Modifier.size(56.dp), RoundedCornerShape(20.dp))
        AnimatedContent(
            before to now, Modifier.weight(1f),
            transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 3 }) togetherWith (fadeOut(tween(160)) + slideOutVertically(tween(300)) { -it / 3 }) },
            label = "floating words",
        ) { (was, isNow) ->
            Column {
                if (was.isNotBlank()) Text(was, Modifier.graphicsLayer { alpha = .8f }, Color.White, style = MaterialTheme.typography.bodyMedium.copy(shadow = lit), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(isNow, color = Color.White, style = MaterialTheme.typography.titleLarge.copy(shadow = lit), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        BlockButton(Icons.Rounded.Close, stringResource(Res.string.float_close), onClose, Modifier.size(46.dp), Color.White.copy(alpha = .16f), iconSize = 24.dp, shape = RoundedCornerShape(19.dp))
    }
}
