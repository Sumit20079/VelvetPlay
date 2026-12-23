package com.music.velvet

import android.content.Context
import android.widget.Toast
import androidx.media3.common.Player
import com.music.bitchord.R
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.toSong

/** Stops [song], or everything by its artist, being played by itself, beginning with the queue as it stands. */
fun neverAgain(context: Context, song: Song, wholeArtist: Boolean, player: Player?) {
    if (wholeArtist) Taste.neverAgain(artistOf(song)) else Taste.neverAgain(song)
    Toast.makeText(context, R.string.never_again_told, Toast.LENGTH_LONG).show()
    // Everybody's queue in a party, not this listener's to weed.
    if (player == null || ListenTogether.state.value.inParty) return
    fun unwanted(index: Int) = !Taste.allows(player.getMediaItemAt(index).toSong())
    for (i in player.mediaItemCount - 1 downTo 0) if (i != player.currentMediaItemIndex && unwanted(i)) player.removeMediaItem(i)
    val now = player.currentMediaItemIndex
    if (now !in 0 until player.mediaItemCount || !unwanted(now)) return
    if (player.hasNextMediaItem()) { player.seekToNextMediaItem(); player.removeMediaItem(now) } else player.pause()
}

fun forgive(song: Song) {
    val said = Taste.said.value
    said.neverSongs.filter { it.id == song.videoId || Taste.songKey(it.title, it.artist) == Taste.songKey(song.title, song.artist) }.forEach(Taste::forgive)
    val names = Taste.names(song.artist)
    said.neverArtists.filter { Taste.key(it.name) in names }.forEach(Taste::forgive)
}

private fun artistOf(song: Song): Taste.Artist {
    val lead = song.artists.firstOrNull()
    return Taste.Artist(lead?.name ?: song.artist.split(",", "&").first().trim(), lead?.browseId ?: song.artistId, song.thumbnailUrl)
}
