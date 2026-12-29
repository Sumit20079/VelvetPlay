package com.music.velvet

/**
 * The black bars that are part of a video itself: a film wider than 16:9 is
 * uploaded with them drawn above and below. Fed small pictures of what is on
 * screen, and says how much larger the video has to be for them to fall outside.
 */
class BlackBars {
    private var looks = 0
    private var bar = MOST

    /** 1 until enough has been seen to be sure of them. */
    var zoom = 1f
        private set

    /** Takes [pixels], a picture [width] wide in rows from the top. */
    fun see(pixels: IntArray, width: Int) {
        val rows = pixels.size / width
        fun black(row: Int) = (0 until width).all { x -> val p = pixels[row * width + x]; maxOf(p shr 16 and 255, p shr 8 and 255, p and 255) <= BLACK }
        val above = (0 until rows).firstOrNull { !black(it) } ?: return // All dark: a fade, which says nothing.
        val below = (0 until rows).first { !black(rows - 1 - it) }
        // Bars are as high above as below, so the lesser of the two is all that could be one. A dark sky is no bar for long.
        bar = minOf(bar, minOf(above, below) / rows.toFloat())
        if (++looks < ENOUGH) return
        // A row more than was seen, for the soft edge the bars have after compression.
        zoom = if (bar <= 1f / rows) 1f else 1f / (1f - 2f * (bar + 1f / rows))
    }

    private companion object {
        const val BLACK = 22
        const val ENOUGH = 3
        /** More than this is a video made to look so, not bars around one. */
        const val MOST = .19f
    }
}
