package com.music.velvet

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.music.bitchord.MainActivity
import com.music.bitchord.data.settings.AppSettings
import com.music.velvet.ui.Crop
import com.music.velvet.ui.OwnMark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * A picture of the listener's own to open the app with. The app's icon in the
 * drawer is fixed when an app is built, so theirs goes on the home screen as a
 * shortcut to it, and inside wherever the app's mark would be.
 */
object Logo {
    private const val ID = "velvet_logo"
    private const val NAME = "velvet_logo_name"
    private const val CROP = "velvet_logo_crop"
    private const val INSIDE = "velvet_logo_inside"

    private fun file(context: Context) = File(context.filesDir, "velvet_logo.jpg")

    val name: String get() = AppSettings.note(NAME) ?: "Velvet Play"
    val inside: Boolean get() = AppSettings.note(INSIDE) == "yes"
    val crop: Crop get() = AppSettings.note(CROP)?.split(' ')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 3 }?.let { (z, x, y) -> Crop(z, x, y) } ?: Crop()

    fun name(to: String) = AppSettings.note(NAME, to)
    fun crop(to: Crop) = AppSettings.note(CROP, "${to.zoom} ${to.x} ${to.y}")

    /** As the app starts: puts their mark back where it was. */
    fun open(context: Context, scope: CoroutineScope) {
        if (inside) scope.launch(Dispatchers.IO) { photo(context)?.let { wear(it, crop) } }
    }

    suspend fun photo(context: Context): Bitmap? = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(file(context).path) }.getOrNull() }

    /** Keeps a copy of the picked photo, the right way up and no larger than it needs to be. */
    suspend fun take(context: Context, from: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val open = { context.contentResolver.openInputStream(from)!! }
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open().use { BitmapFactory.decodeStream(it, null, size) }
            var step = 1
            while (max(size.outWidth, size.outHeight) / (step * 2) >= 1200) step *= 2
            val raw = open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = step }) }!!
            val turn = when (open().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
            val upright = if (turn == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(turn.toFloat()) }, true)
            // On white: a drawing with nothing behind it would come out black.
            val flat = Bitmap.createBitmap(upright.width, upright.height, Bitmap.Config.ARGB_8888)
            Canvas(flat).apply { drawColor(0xFFFFFFFF.toInt()); drawBitmap(upright, 0f, 0f, null) }
            file(context).outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            crop(Crop())
            flat
        }.getOrNull()
    }

    fun wearInside(on: Boolean, photo: Bitmap, crop: Crop) {
        AppSettings.note(INSIDE, if (on) "yes" else null)
        if (on) wear(photo, crop) else OwnMark.picture = null
    }

    private fun wear(photo: Bitmap, crop: Crop) { OwnMark.picture = cut(photo, crop, 192, 192f).asImageBitmap() }

    fun placed(context: Context) = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).any { it.id == ID && it.isEnabled }

    /** Asks the home screen to take it, or changes the one that is there. False where the home screen won't have any. */
    fun put(context: Context, photo: Bitmap, crop: Crop): Boolean {
        // A home screen cuts its own shape out of the middle two thirds.
        val icon = IconCompat.createWithAdaptiveBitmap(cut(photo, crop, 432, 288f))
        val shortcut = ShortcutInfoCompat.Builder(context, ID)
            .setShortLabel(name.ifBlank { "Velvet Play" }).setIcon(icon)
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            .build()
        if (placed(context)) return ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut))
        return ShortcutManagerCompat.isRequestPinShortcutSupported(context) && ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    /** A square of [size] with the crop filling the middle [inner] of it, and what is round it in the photo beyond. Its edges run on where the photo ends. */
    private fun cut(photo: Bitmap, crop: Crop, size: Int, inner: Float): Bitmap {
        val (left, top, side) = crop.square(photo.width, photo.height)
        val scale = inner / side
        val edge = (size - inner) / 2f
        val place = Matrix().apply { setScale(scale, scale); postTranslate(edge - left * scale, edge - top * scale) }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(place) } }
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { Canvas(it).drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint) }
    }

    /** Their mark on a picture that is being made, [size] square with its bottom left at [left], [bottom]. False if they have none. */
    fun draw(canvas: Canvas, left: Float, bottom: Float, size: Float): Boolean {
        val mark = OwnMark.picture?.asAndroidBitmap() ?: return false
        val box = RectF(left, bottom - size, left + size, bottom)
        val shader = BitmapShader(mark, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix().apply { setScale(size / mark.width, size / mark.height); postTranslate(left, bottom - size) }) }
        canvas.drawRoundRect(box, size * .3f, size * .3f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
        return true
    }
}
