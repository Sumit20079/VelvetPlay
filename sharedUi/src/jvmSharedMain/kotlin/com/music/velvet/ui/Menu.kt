package com.music.velvet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.player.PlayerBackHandler
import com.music.bitchord.ui.utils.containSheetGestures
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * What can be done with [item], on a drawer that rises from the foot of the
 * phone, where a thumb is. Null shuts it. It keeps its last item until it has
 * left the screen, so call it always, not only while there is one.
 */
@Composable
fun <T : Any> MenuDrawer(
    item: T?,
    onDismiss: () -> Unit,
    heading: @Composable (T) -> Unit,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var last by remember { mutableStateOf(item) }
    if (item != null) last = item
    val shown = last ?: return
    val open = item != null
    // 1 is out of sight below, 0 is up. In the drawer's own heights.
    val down = remember { Animatable(1f) }
    var height by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) {
        if (open) down.animateTo(0f, spring(.86f, 420f)) else { down.animateTo(1f, tween(190)); last = null }
    }
    PlayerBackHandler(enabled = open, onBack = onDismiss)

    val tint = LocalTint.current
    Box(Modifier.fillMaxSize().containSheetGestures()) {
        Spacer(
            Modifier.fillMaxSize().graphicsLayer { alpha = 1f - down.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = .56f))
                .clickable(remember { MutableInteractionSource() }, null, open, onClick = onDismiss),
        )
        BoxWithConstraints(Modifier.align(Alignment.BottomCenter).widthIn(max = 560.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier
                    .offset { IntOffset(0, (down.value * height).roundToInt()) }
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * .86f)
                    .onSizeChanged { height = it.height.toFloat() }
                    .pointerInput(Unit) {}
                    .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                    .background(lerp(tint.mid, tint.deep, .3f))
                    .draggable(
                        rememberDraggableState { dy -> scope.launch { down.snapTo((down.value + dy / height).coerceAtLeast(0f)) } },
                        Orientation.Vertical,
                        onDragStopped = { velocity -> if (velocity > 900f || down.value > .3f) onDismiss() else down.animateTo(0f, spring(.86f, 420f)) },
                    )
                    .navigationBarsPadding(),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 12.dp).size(46.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .3f)))
                heading(shown)
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 14.dp)) { content(shown) }
            }
        }
    }
}

/** What the drawer is about. */
@Composable
fun MenuHeading(title: String, subtitle: String, cover: String?, round: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.tap(onClick = onClick)).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(cover, 200, Modifier.size(64.dp), RoundedCornerShape(if (round) 32.dp else 19.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge.roomFor(title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = LocalTint.current.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The few things a menu is opened for most, as blocks across its top. */
@Composable
fun MenuBlocks(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp), content = content)

@Composable
fun RowScope.MenuBlock(icon: ImageVector, label: String, on: Boolean = false, onClick: () -> Unit) {
    val tint = LocalTint.current
    val ink = if (on) tint.deep else Color.White
    Column(
        Modifier.weight(1f).tap(onClick = onClick).height(76.dp).clip(RoundedCornerShape(24.dp)).background(if (on) tint.accent else Color.White.copy(alpha = .1f)).padding(horizontal = 4.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(26.dp), ink)
        Text(label, Modifier.padding(top = 4.dp), ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A breath between one kind of thing and the next. */
@Composable
fun MenuGap() = Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp).height(1.dp).background(Color.White.copy(alpha = .08f)))

@Composable
fun MenuRow(
    label: String,
    icon: ImageVector?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    tint: Color? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val accent = LocalTint.current.accent
    Row(
        modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(enabled = enabled, onClick = onClick))
            .graphicsLayer { alpha = if (enabled) 1f else .4f }.heightIn(min = 52.dp).padding(horizontal = 24.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp), Alignment.Center) { if (icon != null) Icon(icon, null, Modifier.size(25.dp), tint ?: accent) }
        Column(Modifier.weight(1f).padding(start = 18.dp)) {
            Text(label, color = tint?.takeIf { it != accent } ?: Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (description != null) {
                Text(description, color = Color.White.copy(alpha = .6f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (value != null) Text(value, Modifier.padding(start = 12.dp), tint ?: accent, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        trailing?.invoke()
    }
}
