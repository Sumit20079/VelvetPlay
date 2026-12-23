package com.music.velvet.widgets

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import kotlin.math.max

/** The app's own letters, and the hand its notes are written in. */
internal class Letters(val regular: Typeface, val semi: Typeface, val bold: Typeface, val heavy: Typeface, val hand: Typeface)

/** The cover's colours, as the app wears them. */
internal class Dye(val deep: Int, val mid: Int, val lift: Int, val accent: Int)

/** What pressing somewhere on a widget does. */
internal sealed interface Tap {
    data object Toggle : Tap
    data object Next : Tap
    data object Previous : Tap
    /** Opens the app at [place]. */
    data class Go(val place: String) : Tap
    /** Plays something without opening it. See WidgetTaps. */
    data class Do(val what: String, val which: String = "") : Tap
}

internal class Zone(val at: RectF, val tap: Tap, val label: String)

/**
 * Draws a widget, in dp. A widget is one picture with places to press on it: what
 * a launcher lets an app lay out can't be round, cut, tinted or lettered the way
 * these are.
 */
internal class Pen(private val c: Canvas, val w: Float, val h: Float, val letters: Letters) {
    val zones = ArrayList<Zone>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun press(x: Float, y: Float, wide: Float, tall: Float, tap: Tap, label: String) { zones += Zone(RectF(x, y, x + wide, y + tall), tap, label) }

    private fun fill(color: Int) = paint.apply { reset(); isAntiAlias = true; isFilterBitmap = true; this.color = color }

    fun block(x: Float, y: Float, wide: Float, tall: Float, corner: Float, color: Int) = c.drawRoundRect(x, y, x + wide, y + tall, corner, corner, fill(color))
    fun circle(x: Float, y: Float, r: Float, color: Int) = c.drawCircle(x, y, r, fill(color))
    fun ring(x: Float, y: Float, r: Float, color: Int, width: Float) = c.drawCircle(x, y, r, fill(color).apply { style = Paint.Style.STROKE; strokeWidth = width })
    fun arc(x: Float, y: Float, r: Float, share: Float, color: Int, width: Float) = c.drawArc(
        x - r, y - r, x + r, y + r, -90f, 360f * share, false, fill(color).apply { style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND },
    )

    /** Everything in [draw] is cut to a rounded block. */
    fun cut(x: Float, y: Float, wide: Float, tall: Float, corner: Float, draw: () -> Unit) {
        // Drawn on a layer and masked: clipping to a path leaves the edge jagged.
        val layer = c.saveLayer(x, y, x + wide, y + tall, null)
        draw()
        val mask = c.saveLayer(x, y, x + wide, y + tall, Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN) })
        block(x, y, wide, tall, corner, -1)
        c.restoreToCount(mask)
        c.restoreToCount(layer)
    }

    /** [bitmap] filling the block, its middle kept. Its [ground] shows where there is none. */
    fun picture(bitmap: Bitmap?, x: Float, y: Float, wide: Float, tall: Float, corner: Float, ground: Int) {
        if (bitmap == null) return block(x, y, wide, tall, corner, ground)
        val s = max(wide / bitmap.width, tall / bitmap.height)
        val at = Matrix().apply { setScale(s, s); postTranslate(x + (wide - bitmap.width * s) / 2, y + (tall - bitmap.height * s) / 2) }
        fill(-1).shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(at) }
        c.drawRoundRect(x, y, x + wide, y + tall, corner, corner, paint)
    }

    fun shade(x: Float, y: Float, wide: Float, tall: Float, from: Int, to: Int) {
        fill(-1).shader = LinearGradient(0f, y, 0f, y + tall, from, to, Shader.TileMode.CLAMP)
        c.drawRect(x, y, x + wide, y + tall, paint)
    }

    /** A record: its grooves, the cover for a label, and the hole. */
    fun record(cover: Bitmap?, x: Float, y: Float, r: Float, label: Float, dye: Dye, hole: Boolean) {
        for (i in 5 downTo 1) circle(x, y + r * .02f * i, r + i * 1.4f, 0x12000000)
        circle(x, y, r, mix(0xFF0B0A0B.toInt(), dye.deep, .22f))
        var groove = r * .975f
        var i = 0
        while (groove > label * 1.06f) { ring(x, y, groove, if (i % 7 == 0) 0x24FFFFFF else 0x10FFFFFF, .55f); groove -= r * .026f; i++ }
        picture(cover, x - label, y - label, label * 2, label * 2, label, dye.lift)
        if (hole) circle(x, y, r * .062f, dye.deep)
    }

    private fun pen(face: Typeface, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = face; textSize = size; this.color = color; isLinearText = true }

    /** One line with its top at [y]: a little smaller before it is cut short. Gives back where it ends. */
    fun line(text: String, x: Float, y: Float, size: Float, face: Typeface, color: Int, room: Float, middle: Boolean = false): Float {
        val p = pen(face, size, color)
        while (p.measureText(text) > room && p.textSize > size * .82f) p.textSize -= .5f
        val shown = TextUtils.ellipsize(text, p, room, TextUtils.TruncateAt.END).toString()
        val at = if (middle) x - p.measureText(shown) / 2 else x
        // Set on the line the full size would have stood on.
        c.drawText(shown, at, y + size * .94f, p)
        return y + size * LINE
    }

    fun wide(text: String, size: Float, face: Typeface) = pen(face, size, 0).measureText(text)

    /** As many as [lines] lines, smaller until all of it fits, down to [least]. */
    fun words(text: String, x: Float, y: Float, size: Float, least: Float, face: Typeface, color: Int, room: Float, lines: Int, tight: Float = 1.12f): Float {
        var layout: StaticLayout
        var now = size
        while (true) {
            val p = pen(face, now, color)
            layout = StaticLayout.Builder.obtain(text, 0, text.length, p, room.toInt().coerceAtLeast(1)).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(0f, tight / (p.fontMetrics.descent - p.fontMetrics.ascent) * now).build()
            if (now <= least || !(0 until layout.lineCount).any { layout.getEllipsisCount(it) > 0 }) break
            now -= 1f
        }
        c.save(); c.translate(x, y); layout.draw(c); c.restore()
        return y + layout.height
    }

    fun glyph(path: Path, x: Float, y: Float, size: Float, color: Int) {
        val s = size / 24f
        c.save()
        c.translate(x - size / 2, y - size / 2); c.scale(s, s)
        c.drawPath(path, fill(color).apply { style = Paint.Style.FILL_AND_STROKE; strokeWidth = 1.1f; strokeJoin = Paint.Join.ROUND })
        c.restore()
    }

    companion object {
        const val LINE = 1.24f
        val PLAY: Path = PathParser.createPathFromPathData("M9 6.4v11.2l8.6-5.6z")
        val PAUSE: Path = PathParser.createPathFromPathData("M7.4 6.2h1.7v11.6H7.4zM14.9 6.2h1.7v11.6h-1.7z")
        val NEXT: Path = PathParser.createPathFromPathData("M6.6 6.8l7.6 5.2-7.6 5.2zM16.6 6.8h1v10.4h-1z")
        val PREVIOUS: Path = PathParser.createPathFromPathData("M17.4 17.2L9.8 12l7.6-5.2zM6.4 6.8h1v10.4h-1z")
        val HEART: Path = PathParser.createPathFromPathData("M12 20.4l-1.3-1.2C6 15 2.9 12.2 2.9 8.6 2.9 5.8 5.1 3.7 7.8 3.7c1.6 0 3.2.7 4.2 1.9 1-1.2 2.6-1.9 4.2-1.9 2.7 0 4.9 2.1 4.9 4.9 0 3.6-3.1 6.4-7.8 10.6z")
        val MIC: Path = PathParser.createPathFromPathData("M12 14c1.66 0 2.99-1.34 2.99-3L15 5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zm5.3-3c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z")
        val PENCIL: Path = PathParser.createPathFromPathData("M4 17.4V20h2.6L16.9 9.7l-2.6-2.6zM19.6 7a.7.7 0 0 0 0-1l-1.6-1.6a.7.7 0 0 0-1 0l-1.3 1.3 2.6 2.6z")
        val MOON: Path = PathParser.createPathFromPathData("M12 3.6c-4.6 0-8.4 3.8-8.4 8.4s3.8 8.4 8.4 8.4 8.4-3.8 8.4-8.4c0-.4 0-.8-.1-1.2-1 1.3-2.4 2.1-4.1 2.1-2.8 0-5.1-2.3-5.1-5.1 0-1.7.8-3.1 2.1-4.1-.4-.1-.8-.1-1.2-.1z")

        fun mix(a: Int, b: Int, share: Float): Int = ColorUtils.blendARGB(a, b, share)
        fun fade(color: Int, alpha: Float): Int = ColorUtils.setAlphaComponent(color, (alpha * 255).toInt())
        /** [color] at another lightness, and no greyer than [atLeast]. */
        fun lit(color: Int, light: Float, atLeast: Float = 0f): Int {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            if (hsl[1] > .08f) hsl[1] = hsl[1].coerceAtLeast(atLeast)
            hsl[2] = light
            return ColorUtils.HSLToColor(hsl)
        }
    }
}
