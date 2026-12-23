package com.music.velvet.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.ThinSlider
import kotlin.math.roundToInt

/** The name of a page that is a list of things to set, large, over them. */
@Composable
fun PageName(text: String, detail: String? = null) = Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = 14.dp)) {
    Text(text, color = Color.White, style = MaterialTheme.typography.displayMedium.roomFor(text))
    if (detail != null) Text(detail, Modifier.padding(top = 6.dp), Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyLarge)
}

/** Things that belong together, on one block. */
@Composable
fun SettingBlock(name: String? = null, note: String? = null, above: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    if (name != null) {
        Text(name, Modifier.padding(start = PAGE_GUTTER + 4.dp, end = PAGE_GUTTER, top = above + 12.dp, bottom = 10.dp), Color.White, style = MaterialTheme.typography.titleLarge)
    } else {
        Spacer(Modifier.height(above))
    }
    Column(Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color.White.copy(alpha = .065f)).padding(vertical = 6.dp), content = content)
    if (note != null) {
        Text(note, Modifier.padding(start = PAGE_GUTTER + 6.dp, end = PAGE_GUTTER + 6.dp, top = 9.dp), Color.White.copy(alpha = .55f), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * One thing to set or open. [checked] makes it a switch; otherwise [onClick]
 * opens something, and [value] says what it is set to now.
 */
@Composable
fun SettingRow(
    title: String,
    icon: ImageVector? = null,
    detail: String? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    checked: Boolean? = null,
    onCheck: (Boolean) -> Unit = {},
    painter: Painter? = null,
    /** Drawn instead of the icon's own block. */
    lead: (@Composable () -> Unit)? = null,
    under: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val tint = LocalTint.current
    val act = when {
        !enabled -> Modifier
        checked != null -> Modifier.toggleable(checked, role = Role.Switch, onValueChange = onCheck)
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Row(
        Modifier.fillMaxWidth().then(act).graphicsLayer { alpha = if (enabled) 1f else .42f }.heightIn(min = 62.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) {
            Box(Modifier.size(42.dp), Alignment.Center) { lead() }
        } else if (icon != null || painter != null) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(tint.lift.copy(alpha = .8f)), Alignment.Center) {
                if (painter != null) Icon(painter, null, Modifier.size(23.dp), tint.accent) else if (icon != null) Icon(icon, null, Modifier.size(23.dp), tint.accent)
            }
        }
        Column(Modifier.weight(1f).padding(start = if (icon == null && painter == null && lead == null) 6.dp else 14.dp, end = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f, fill = false), Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (badge != null) Tag(badge)
            }
            if (under != null) under() else if (detail != null) {
                Text(detail, Modifier.padding(top = 1.dp), Color.White.copy(alpha = .62f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        when {
            trailing != null -> trailing()
            checked != null -> Flip(checked, null, enabled = enabled)
            else -> {
                if (value != null) Text(value, color = tint.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(24.dp), Color.White.copy(alpha = .4f))
            }
        }
    }
}

@Composable
fun Tag(text: String) = Text(
    text, Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(LocalTint.current.accent.copy(alpha = .18f)).padding(horizontal = 7.dp, vertical = 2.dp),
    LocalTint.current.accent, style = MaterialTheme.typography.labelSmall, maxLines = 1,
)

/** On or off: a block that slides along a block. */
@Composable
fun Flip(on: Boolean, onFlip: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    val at = animateFloatAsState(if (on) 1f else 0f, spring(.7f, 620f), label = "flip")
    val track by animateColorAsState(if (on) tint.accent else Color.White.copy(alpha = .16f), label = "flip track")
    val thumb by animateColorAsState(if (on) tint.deep else Color.White.copy(alpha = .85f), label = "flip thumb")
    Box(
        modifier
            .then(if (onFlip == null) Modifier else Modifier.toggleable(on, enabled = enabled, role = Role.Switch) { haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff); onFlip(it) })
            .size(54.dp, 34.dp).clip(RoundedCornerShape(13.dp)).background(track),
        Alignment.CenterStart,
    ) {
        Box(Modifier.offset { IntOffset((4.dp + 20.dp * at.value).roundToPx(), 0) }.size(26.dp).clip(RoundedCornerShape(10.dp)).background(thumb))
    }
}

/** One of several. */
@Composable
fun ChoiceRow(title: String, chosen: Boolean, detail: String? = null, enabled: Boolean = true, onClick: () -> Unit) = SettingRow(
    title, detail = detail, enabled = enabled, onClick = onClick,
    trailing = {
        val tint = LocalTint.current
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(10.dp)).background(if (chosen) tint.accent else Color.White.copy(alpha = .12f)), Alignment.Center) {
            if (chosen) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint.deep)
        }
    },
)

/** A number, set by sliding. [stops] counts the places it can rest, ends included; 0 for anywhere. */
@Composable
fun SlideRow(
    title: String,
    value: String,
    at: Float,
    range: ClosedFloatingPointRange<Float>,
    stops: Int,
    icon: ImageVector? = null,
    detail: String? = null,
    onSlide: (Float) -> Unit,
) {
    SettingRow(title, icon, detail, trailing = { Text(value, color = LocalTint.current.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1) })
    val span = range.endInclusive - range.start
    ThinSlider(
        value = if (span == 0f) 0f else ((at - range.start) / span).coerceIn(0f, 1f),
        onValueChange = { f ->
            val snapped = if (stops > 1) (f * (stops - 1)).roundToInt() / (stops - 1f) else f
            onSlide(range.start + snapped * span)
        },
        idleHeight = 11.dp,
        activeHeight = 18.dp,
        activeColor = LocalTint.current.accent,
        inactiveColor = Color.White.copy(alpha = .16f),
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
    )
}
