package com.music.velvet

import com.music.bitchord.R
import java.io.IOException

/** What went wrong, in words for a person: an exception's own are for whoever wrote the code. */
internal fun Throwable.trouble(): Int {
    val causes = generateSequence(this) { it.cause }.take(6).toList()
    val said = causes.mapNotNull { it.message }
    return when {
        said.any { it.contains("resolve host", true) || it.contains("Unable to resolve", true) } -> R.string.no_internet_connection
        said.any { "401" in it || "403" in it } -> R.string.youtube_request_rejected
        message == "No tracks here" -> R.string.no_tracks_here
        causes.any { it is IOException } -> R.string.connection_trouble
        else -> R.string.something_went_wrong
    }
}
