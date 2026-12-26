package com.music.velvet.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min
import kotlin.math.roundToInt

/** The square of a photo that is its logo: [zoom] into its shorter side, and how far from the middle, in shorter sides. */
data class Crop(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f) {
    /** Kept inside a photo of this size. */
    fun within(width: Int, height: Int): Crop {
        val short = min(width, height).toFloat()
        val z = zoom.coerceIn(1f, 6f)
        val sideX = (width / short - 1f / z) / 2f
        val sideY = (height / short - 1f / z) / 2f
        return Crop(z, x.coerceIn(-sideX, sideX), y.coerceIn(-sideY, sideY))
    }

    /** Its left, top and side, in the photo's own pixels. */
    fun square(width: Int, height: Int): Triple<Float, Float, Float> {
        val short = min(width, height).toFloat()
        val side = short / zoom
        return Triple(width / 2f + x * short - side / 2f, height / 2f + y * short - side / 2f, side)
    }
}

/** The listener's own mark, worn wherever the app would show its own. Null for the app's. */
object OwnMark {
    var picture by mutableStateOf<ImageBitmap?>(null)
}

/** Draws [app], the app's own mark, or theirs in its place. */
@Composable
fun Mark(height: Dp, app: @Composable () -> Unit) {
    val own = OwnMark.picture ?: return app()
    Image(own, null, Modifier.size(height).clip(RoundedCornerShape(height * .3f)))
}

/** A picture of the listener's own to open the app with. */
@Composable
fun LogoPage(
    photo: ImageBitmap?,
    crop: Crop,
    onCrop: (Crop) -> Unit,
    name: String,
    onName: (String) -> Unit,
    inside: Boolean,
    onInside: (Boolean) -> Unit,
    /** Whether it is on the home screen already. */
    placed: Boolean,
    contentPadding: PaddingValues,
    onPick: () -> Unit,
    onPut: () -> Unit,
) {
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.logo_title), if (photo == null) stringResource(Res.string.logo_empty) else null)
        Column(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(16.dp)) {
            if (photo == null) {
                Column(
                    Modifier.fillMaxWidth().tap(onClick = onPick).height(268.dp).clip(RoundedCornerShape(34.dp)).background(Color.White.copy(alpha = .07f)),
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(64.dp), tint.accent)
                    Text(stringResource(Res.string.logo_pick), Modifier.padding(top = 10.dp), Color.White, style = MaterialTheme.typography.titleLarge)
                }
                return@Column
            }
            val now by rememberUpdatedState(crop)
            Box(Modifier.fillMaxWidth().height(268.dp).clip(RoundedCornerShape(34.dp)).background(tint.deep)) {
                Canvas(
                    Modifier.fillMaxSize().pointerInput(photo) {
                        val frame = FRAME.toPx()
                        detectTransformGestures { _, pan, zoom, _ ->
                            val z = (now.zoom * zoom).coerceIn(1f, 6f)
                            onCrop(Crop(z, now.x - pan.x / frame / z, now.y - pan.y / frame / z).within(photo.width, photo.height))
                        }
                    },
                ) {
                    val frame = FRAME.toPx()
                    val at = Offset((size.width - frame) / 2, (size.height - frame) / 2)
                    photo(photo, crop, at, frame)
                    val hole = Path().apply { addRoundRect(RoundRect(Rect(at, Size(frame, frame)), CornerRadius(frame * .3f))) }
                    clipPath(hole, ClipOp.Difference) { drawRect(tint.deep.copy(alpha = .7f)) }
                    drawPath(hole, Color.White, style = Stroke(3.dp.toPx()))
                }
                BlockButton(
                    Icons.Rounded.AddPhotoAlternate, stringResource(Res.string.logo_change), onPick, Modifier.align(Alignment.BottomEnd).padding(14.dp).size(52.dp),
                    tint.accent, tint.deep, 27.dp, RoundedCornerShape(20.dp),
                )
            }
            Text(stringResource(Res.string.logo_hint), Modifier.fillMaxWidth(), Color.White.copy(alpha = .62f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = .085f)).height(60.dp).padding(horizontal = 20.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Text(stringResource(Res.string.logo_name), color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.titleMedium)
                BasicTextField(
                    name, { onName(it.replace("\n", "").take(24)) }, Modifier.weight(1f), singleLine = true, cursorBrush = SolidColor(tint.accent),
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = Color.White, textAlign = TextAlign.End),
                )
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(tint.lift, tint.mid))).padding(horizontal = 18.dp, vertical = 15.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.logo_home), color = Color.White, style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(60.dp).clip(RoundedCornerShape(19.dp))) { photo(photo, crop, Offset.Zero, size.width) }
                        Text(name, Modifier.padding(top = 6.dp), Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    repeat(3) { Box(Modifier.weight(1f), Alignment.TopCenter) { Box(Modifier.size(60.dp).clip(RoundedCornerShape(19.dp)).background(Color.White.copy(alpha = .17f))) } }
                }
            }
        }
        if (photo != null) {
            SettingBlock { SettingRow(stringResource(Res.string.logo_inside), detail = stringResource(Res.string.logo_inside_detail), checked = inside, onCheck = onInside) }
            Text(stringResource(Res.string.logo_drawer), Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp), Color.White.copy(alpha = .62f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            WordBlock(null, stringResource(if (placed) Res.string.logo_update else Res.string.logo_put), Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth(), tint.accent, tint.deep, onPut)
        }
        Spacer(Modifier.height(24.dp))
    }
}

private val FRAME = 212.dp

/** Draws [image] so that its [crop] fills the square of [side] at [at], with whatever is round it round it. */
private fun DrawScope.photo(image: ImageBitmap, crop: Crop, at: Offset, side: Float) {
    val (left, top, cut) = crop.square(image.width, image.height)
    val scale = side / cut
    drawImage(
        image, IntOffset.Zero, IntSize(image.width, image.height),
        IntOffset((at.x - left * scale).roundToInt(), (at.y - top * scale).roundToInt()),
        IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt()),
        filterQuality = FilterQuality.Medium,
    )
}
