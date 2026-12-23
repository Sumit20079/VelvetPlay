package com.music.bitchord.widget

import com.music.velvet.widgets.VelvetWidget

// The addresses of the first three widgets. A launcher knows a placed widget by
// the name of its class, so these stay where they were: one already on a home
// screen is redrawn as the new one instead of going blank.

/** Now the Cover. */
class MediaWidgetSquare : VelvetWidget()

/** Now the Vinyl. */
class MediaWidgetWide : VelvetWidget()

/** Now the Strip. */
class MediaWidgetPill : VelvetWidget()
