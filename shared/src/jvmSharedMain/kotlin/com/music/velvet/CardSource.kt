package com.music.velvet

import com.music.bitchord.data.model.TopPick

/** What the music started from this card is marked as coming from, so that the card can tell when it is playing. */
val TopPick.source: String get() = browseId ?: watch?.playlistId ?: mood?.name ?: kind.name
