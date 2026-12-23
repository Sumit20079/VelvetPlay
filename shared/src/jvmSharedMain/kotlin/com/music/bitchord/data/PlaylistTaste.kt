package com.music.bitchord.data

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What the listener's playlists say about their taste, before they have played
 * a note here. A playlist is somebody choosing songs one at a time, so it is
 * the best thing to go on for a new listener, and worth keeping afterwards.
 *
 * Playlists kept on the device are read live. The account's own live on YouTube,
 * so a copy of them is stored and re-read once a day.
 */
object PlaylistTaste {

    /** How long the copy of the account's playlists is good for. */
    const val STALE_MS = 24L * 60 * 60 * 1000

    /** Account playlists read, besides Liked Music. */
    const val ACCOUNT_PLAYLISTS = 8

    private const val YOUTUBE_ID_LENGTH = 11

    @Serializable
    data class Track(
        val videoId: String,
        val title: String,
        val artist: String,
        val artistId: String? = null,
        val thumbnailUrl: String? = null,
    ) {
        fun toSong() = Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            artistId = artistId,
        )
    }

    @Serializable
    data class Stored(
        val listener: String? = null,
        /** When the account's playlists were last read; 0 for never. */
        val readAt: Long = 0L,
        /** Playlist id to its tracks. */
        val playlists: Map<String, List<Track>> = emptyMap(),
        /** The "New to you" row as last built, so Home can draw it at once. */
        val newToYou: List<Track> = emptyList(),
        /** "Because you play" rows as last built: the artist, and songs near theirs. */
        val because: Map<String, List<Track>> = emptyMap(),
    )

    /** [songs] as they are kept here: only ones YouTube can start a station from. */
    fun tracksOf(songs: List<Song>): List<Track> = songs
        .filter { it.localUri == null && !it.isPodcast && it.videoId.length == YOUTUBE_ID_LENGTH }
        .distinctBy { it.videoId }
        .map { song ->
            val lead = song.artists.firstOrNull { it.browseId != null }
            Track(
                videoId = song.videoId,
                title = song.title,
                artist = lead?.name ?: song.artist,
                artistId = lead?.browseId ?: song.artistId,
                thumbnailUrl = song.thumbnailUrl,
            )
        }

    /** The artists in [songs] and how many of the songs are theirs, most first. */
    fun artistsIn(songs: List<Song>): List<Pair<ArtistRef, Int>> = tracksOf(songs)
        .filter { it.artistId?.startsWith("UC") == true && it.artist.isNotBlank() }
        .groupBy { it.artistId }
        .map { (id, tracks) -> ArtistRef(name = tracks.first().artist, browseId = id) to tracks.size }
        .sortedByDescending { it.second }

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(stored: Stored): String = json.encodeToString(Stored.serializer(), stored)

    fun decode(text: String): Stored? = runCatching { json.decodeFromString(Stored.serializer(), text) }.getOrNull()
}
