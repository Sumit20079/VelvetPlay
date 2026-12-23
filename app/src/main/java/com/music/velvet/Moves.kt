package com.music.velvet

import androidx.compose.animation.ContentTransform
import com.music.bitchord.ui.navigation.AppDestination
import com.music.velvet.ui.Growth
import com.music.velvet.ui.pageSlide
import com.music.velvet.ui.tabSlide

/** The tabs by MainActivity's numbers, from left to right: Radio opens off Home, and Explore off Search. */
private val ACROSS = listOf(0, 2, 3, 4, 1)

/** The dock's own places. A swipe goes between these. */
private val PLACES = listOf(0, 3, 4)

/** The tab a swipe leads to from [tab]: 1 is to the right, -1 to the left. */
internal fun besideTab(tab: Int, way: Int): Int? = when (tab) {
    2 -> if (way < 0) 0 else 3
    1 -> if (way < 0) 4 else null
    else -> PLACES.getOrNull(PLACES.indexOf(tab) + way)
}

/** How the page area goes [from] one page [to] the next. [depths] holds how many pages were open when each was on top. */
internal fun pageMove(from: AppDestination, to: AppDestination, depths: Map<String, Int>): ContentTransform {
    if (from is AppDestination.Tab && to is AppDestination.Tab) {
        Growth.move(null, true)
        return tabSlide(right = ACROSS.indexOf(to.index) > ACROSS.indexOf(from.index))
    }
    val opening = (depths[to.key] ?: 0) >= (depths[from.key] ?: 0)
    val page = (if (opening) to else from) as? AppDestination.Release
    return pageSlide(opening, grows = Growth.move(page?.browseId, opening))
}
