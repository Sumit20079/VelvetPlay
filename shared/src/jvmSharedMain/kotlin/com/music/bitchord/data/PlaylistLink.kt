package com.music.bitchord.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val LINK = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private val YOUTUBE_PLAYLIST = Regex("""[A-Za-z0-9_-]{12,}""")

/** The first link in [text], since "Share" often pastes a sentence around it; [text] itself if there is none. */
fun firstLinkIn(text: String): String = LINK.find(text)?.value ?: text.trim()

/**
 * The playlist a YouTube or YouTube Music link points at, or null.
 * Mixes (`RD…`) are not playlists: YouTube makes them up afresh for each listener.
 */
fun youtubePlaylistId(text: String): String? {
    val url = firstLinkIn(text).toHttpUrlOrNull() ?: return null
    val host = url.host
    if (host != "youtu.be" && host != "youtube.com" && !host.endsWith(".youtube.com")) return null
    return url.queryParameter("list")
        ?.removePrefix("VL")
        ?.takeIf { YOUTUBE_PLAYLIST.matches(it) && !it.startsWith("RD") }
}
