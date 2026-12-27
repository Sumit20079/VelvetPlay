package com.music.velvet

import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What the listener has said about their taste, as opposed to what the app
 * works out from what they play: who and what they want more or less of, and
 * what they never want to hear again. Everything the app picks by itself is
 * passed through here. What they pick themselves is not.
 */
object Taste {
    const val MORE = 1
    const val LESS = -1

    @Serializable
    data class Artist(val name: String, val id: String? = null, val art: String? = null, val vote: Int = 0)

    @Serializable
    data class Track(val id: String, val title: String, val artist: String, val art: String? = null)

    @Serializable
    data class Said(
        /** By [key] of their name. Those with a vote, and those picked at the start. */
        val artists: Map<String, Artist> = emptyMap(),
        val tongues: Map<Tongue, Int> = emptyMap(),
        val moods: Map<Mood, Int> = emptyMap(),
        val neverSongs: List<Track> = emptyList(),
        val neverArtists: List<Artist> = emptyList(),
        /** By [key] of their name: liked well enough, but not to be used to find other songs by. */
        val quiet: Set<String> = emptySet(),
        /** Whether the first questions were answered, or waved away. */
        val asked: Boolean = false,
    )

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private var save: (String) -> Unit = {}
    private val _said = MutableStateFlow(Said())
    val said: StateFlow<Said> = _said.asStateFlow()

    /** [text] is what [save] was last given. */
    fun open(text: String?, save: (String) -> Unit) {
        this.save = save
        _said.value = text?.let { runCatching { json.decodeFromString(Said.serializer(), it) }.getOrNull() } ?: Said()
    }

    private fun change(edit: (Said) -> Said) {
        _said.value = edit(_said.value)
        save(json.encodeToString(Said.serializer(), _said.value))
    }

    fun vote(artist: Artist, vote: Int) = change { it.copy(artists = it.artists + (key(artist.name) to artist.copy(vote = vote)), quiet = if (vote == MORE) it.quiet - key(artist.name) else it.quiet) }

    /** Stops [name]'s songs being what others are found by. Theirs still play. */
    fun quiet(name: String) = change { it.copy(quiet = it.quiet + key(name), artists = it.artists.mapValues { (k, a) -> if (k == key(name) && a.vote == MORE) a.copy(vote = 0) else a }) }
    /** Whether [credit]'s songs may be used to find others. */
    fun leads(credit: String): Boolean { val quiet = _said.value.quiet; return quiet.isEmpty() || names(credit).none { it in quiet } }
    fun vote(tongue: Tongue, vote: Int) = change { it.copy(tongues = it.tongues + (tongue to vote)) }
    fun vote(mood: Mood, vote: Int) = change { it.copy(moods = it.moods + (mood to vote)) }

    /** The first questions, answered. Either list may be empty. What was picked before and isn't any more is let go of. */
    fun start(tongues: Set<Tongue>, artists: List<Artist>) = change { said ->
        val names = artists.mapTo(HashSet()) { key(it.name) }
        said.copy(
            asked = true,
            tongues = said.tongues.filterValues { it != MORE } + tongues.associateWith { MORE },
            artists = said.artists.mapValues { (k, a) -> if (a.vote == MORE && k !in names) a.copy(vote = 0) else a } + artists.associate { key(it.name) to it.copy(vote = MORE) },
        )
    }

    /** The first questions, waved away: everything stays as it was. */
    fun later() = change { it.copy(asked = true) }

    /** Puts the first questions again. What was answered before stays. */
    fun askAgain() = change { it.copy(asked = false) }

    fun neverAgain(song: Song) = change { said ->
        if (said.neverSongs.any { it.id == song.videoId }) said
        else said.copy(neverSongs = listOf(Track(song.videoId, song.title, song.artist, song.thumbnailUrl)) + said.neverSongs)
    }

    fun neverAgain(artist: Artist) = change { said ->
        said.copy(neverArtists = listOf(artist) + said.neverArtists.filter { key(it.name) != key(artist.name) }, artists = said.artists - key(artist.name))
    }

    fun forgive(track: Track) = change { said -> said.copy(neverSongs = said.neverSongs.filter { it.id != track.id }) }
    fun forgive(artist: Artist) = change { said -> said.copy(neverArtists = said.neverArtists.filter { key(it.name) != key(artist.name) }) }

    // ---- What it does to a list ----

    private fun voteOf(credit: String): Int = _said.value.artists.let { all -> names(credit).mapNotNull { all[it]?.vote?.takeIf { v -> v != 0 } }.minOrNull() ?: 0 }

    /** Fit to be put forward by the app itself: neither never wanted, nor by somebody they want less of. */
    fun welcomes(song: Song): Boolean = allows(song) && voteOf(song.artist) != LESS
    fun welcomes(artist: String): Boolean = voteOf(artist) != LESS && _said.value.neverArtists.none { key(it.name) in names(artist) }
    /** Those they asked for more of. */
    fun asked(): List<Artist> = _said.value.artists.values.filter { it.vote == MORE }

    fun allows(song: Song): Boolean = allows(song.videoId, song.title, song.artist)

    /** Something on a shelf: a song by its id, an artist or a release by who it is by. */
    fun allows(item: ShelfItem): Boolean {
        val said = _said.value
        if (said.neverSongs.isEmpty() && said.neverArtists.isEmpty()) return true
        // An artist's own card is titled with their name.
        return allows(item.videoId, item.title, item.subtitle) && (item.videoId != null || said.neverArtists.none { key(it.name) == key(item.title) })
    }

    private fun allows(id: String?, title: String, credit: String): Boolean {
        val said = _said.value
        // Another upload of the same song is still that song.
        if (id != null && said.neverSongs.any { it.id == id || (songKey(it.title, it.artist) == songKey(title, credit)) }) return false
        if (said.neverArtists.isEmpty()) return true
        val names = names(credit)
        return said.neverArtists.none { key(it.name) in names }
    }

    /**
     * How much this is wanted, going only by what was said: 0 is no opinion.
     * An artist outweighs a language, and a language a mood.
     */
    fun weigh(song: Song): Int {
        val said = _said.value
        val artist = voteOf(song.artist)
        val tongue = said.tongues[Tongue.of(song.title, song.artist)] ?: 0
        val moods = Mood.of(song.title, song.albumName).sumOf { said.moods[it] ?: 0 }.coerceIn(-1, 1)
        return artist * 4 + tongue * 2 + moods
    }

    /**
     * [songs] as this listener would have them: what is never wanted gone, what
     * is wanted less gone as well unless that leaves too few, the rest with the
     * most wanted brought forward. Songs nothing was said about keep their order.
     */
    fun arrange(songs: List<Song>, atLeast: Int = 5): List<Song> {
        val allowed = songs.filter(::allows)
        val weighed = allowed.map { it to weigh(it) }
        val wanted = weighed.filter { it.second >= 0 }.sortedByDescending { it.second }.map { it.first }
        if (wanted.size >= atLeast) return wanted
        return wanted + weighed.filter { it.second < 0 }.sortedByDescending { it.second }.map { it.first }
    }

    /** [arrange], with nobody twice within three songs where it can be helped: a station of one artist is no station. */
    fun mix(songs: List<Song>): List<Song> {
        val left = arrange(songs).toMutableList()
        val lately = ArrayDeque<String>()
        return List(left.size) {
            val next = left.firstOrNull { key(it.artist) !in lately } ?: left.first()
            left.remove(next)
            lately.addLast(key(next.artist))
            if (lately.size > 2) lately.removeFirst()
            next
        }
    }

    // ---- Names ----

    fun key(name: String): String = name.lowercase().trim().removePrefix("the ").replace(Regex("\\s+"), " ")

    /** Everyone credited in "A, B & C feat. D". */
    fun names(credit: String): Set<String> = credit.split(SPLIT).mapTo(LinkedHashSet()) { key(it) }.apply { remove("") }

    /** The same for two uploads of one song: "(Official Video)", "[4K]" and a second artist don't count. "(Live)" and "(Remix)" do. */
    fun songKey(title: String, credit: String): String {
        val name = title.lowercase().replace(BRACKETS) { if (NOISE in it.value && OTHER_TAKE !in it.value) " " else it.value }.substringBefore(" | ").substringBefore(" ft.").substringBefore(" feat").replace(NOT_LETTERS, " ").trim().replace(Regex("\\s+"), " ")
        return name.ifEmpty { title.lowercase().trim() } + "|" + names(credit).firstOrNull().orEmpty()
    }

    private val SPLIT = Regex("\\s*(?:,|&|•|·|\\+| x | feat\\.? | ft\\.? | and | with )\\s*", RegexOption.IGNORE_CASE)
    private val BRACKETS = Regex("\\([^)]*\\)|\\[[^]]*]|\\{[^}]*\\}")
    private val NOISE = Regex("\\b(?:official|video|audio|lyrics?|lyrical|hd|hq|4k|8k|full|visuali[sz]er|mv|from|feat|ft|with|explicit|remaster(?:ed)?)\\b")
    private val OTHER_TAKE = Regex("\\b(?:live|remix|mix|mashup|acoustic|unplugged|reprise|cover|version|slowed|reverb|lo-?fi|instrumental|karaoke|sped|edit|duet|part)\\b")
    private val NOT_LETTERS = Regex("[^\\p{L}\\p{M}\\p{N}]+")
}
