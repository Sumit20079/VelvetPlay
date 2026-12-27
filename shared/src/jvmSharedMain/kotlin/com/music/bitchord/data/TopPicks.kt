package com.music.bitchord.data

import java.util.Collections
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.model.ArtistPage
import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.velvet.Taste
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.data.model.WatchTarget
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.music.bitchord.data.model.normalizedArtistName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

/**
 * Builds Home's "Top Picks for You" row out of what the account already tells
 * YouTube Music, and starts the queue behind a card when it is tapped.
 *
 * Every card comes from YouTube's own data:
 *  - the listener's top artists are ranked from their YouTube listening
 *    history (the feed Recents was just built from, so normally no request),
 *    with this app's own play counts as a second opinion;
 *  - the three top artists' landing pages (one request each, in parallel)
 *    supply the latest release, the artist photos, related artists, and the
 *    header's Mix and Shuffle queues;
 *  - My Supermix, Discover Mix and New Release Mix come off Home's Mixed for
 *    you shelf when it is already loaded, or the Mixed for you page if not;
 *  - a mood is a fixed category id, so it costs nothing until tapped.
 *
 * A card with nothing behind it is left out rather than filled with a
 * placeholder. Queues are fetched only on tap.
 */
object TopPicks {

    private const val TAG = "BitChord"

    /** How many artists get a page fetched — and so a card. */
    private const val ARTISTS = 3

    /**
     * How far down the listener's chart those artists are drawn from. Every
     * build draws afresh, weighted toward the top, so the row changes each
     * time it is built without leaving the listener's own taste.
     */
    private const val ARTIST_POOL = 10

    /** How much of yesterday's affinity survives each build. */
    private const val AFFINITY_DECAY = 0.6

    /** How heavily learned affinity tips the ranking over today's signals. */
    private const val AFFINITY_WEIGHT = 1.5

    /** Affinity is a taste profile, not a history: keep only the strongest names. */
    private const val AFFINITY_LIMIT = 200

    /** One artist's chart play count stops counting past this, so one binge can't take over. */
    private const val PLAYS_CAP = 50

    /** What each saved song is worth to its artist, against one play in the history. */
    private const val SAVED_WEIGHT = 0.75

    /** Songs by one artist counted from playlists: an imported discography is one taste, not ninety. */
    private const val SAVED_CAP = 20

    /** Playlist tracks a station card carries to draw its radios from. */
    private const val SEEDS_KEPT = 20

    /** How many artists and picks are remembered for rotation. */
    private const val RECENT_LIMIT = 60

    private const val ARTIST_PREFIX = "artist:"
    private const val PICK_PREFIX = "pick:"


    /**
     * What this app knows about the listener's taste without asking YouTube:
     * its own Replay chart. Second to the account's history when signed in,
     * and all there is when signed out.
     */
    data class LocalTaste(
        val artists: List<ArtistRef> = emptyList(),
        val songs: List<Song> = emptyList(),
        val genres: List<String> = emptyList(),
        /**
         * Play counts by artist channel, from this app's own Replay chart.
         * [artists] is already in that order, but the counts let a heavily
         * played artist outweigh a merely recent one when the two disagree.
         */
        val artistPlays: Map<String, Int> = emptyMap(),
        /** Artists in the listener's playlists and how many songs of each they saved — see [PlaylistTaste]. */
        val playlistArtists: List<Pair<ArtistRef, Int>> = emptyList(),
        /** The songs of those playlists. */
        val playlistSongs: List<Song> = emptyList(),
    )

    /**
     * What one build leaves behind for the next: the row, plus the two pieces
     * of memory that steer the row that follows it — the listener's learned
     * artist affinity, and the artists and picks that have just been shown.
     */
    data class Build(
        val picks: List<TopPick>,
        val affinity: Map<String, Double> = emptyMap(),
        val recent: List<String> = emptyList(),
    )

    /**
     * Builds the row.
     *
     * [affinity] and [recent] are the previous build's memory (see [Stored]).
     * Affinity slowly reinforces artists the listener actually plays; recent
     * names the artists and picks that have just been on the row, so the next
     * one leads somewhere else before it returns to a familiar face. Both are
     * optional, so a first run and every existing stored row build exactly as
     * they did before.
     */
    suspend fun build(
        homeShelves: List<HomeShelf>,
        local: LocalTaste,
        now: LocalDateTime = LocalDateTime.now(),
        affinity: Map<String, Double> = emptyMap(),
        recent: List<String> = emptyList(),
        random: Random = Random.Default,
    ): Build = coroutineScope {
        val historyAsync = async { YtMusicRepository.recentHistory().getOrNull().orEmpty() }
        val mixesAsync = async { findMixes(homeShelves) }

        val history = historyAsync.await()
        // Learn first, then rank against what was learned, so today's listening
        // moves the row even on a build where the history request came back
        // empty (signed out, or offline with only the local chart).
        val learned = updateAffinity(affinity, history, local)
        val recentArtists = recent.asSequence()
            .filter { it.startsWith(ARTIST_PREFIX) }
            .map { it.removePrefix(ARTIST_PREFIX) }
            .toSet()
        // What they said counts for as much as a shelf full of somebody's songs, and nobody they want less of is put forward.
        val asked = Taste.asked().mapNotNull { artist -> artist.id?.let { ArtistRef(name = artist.name, browseId = it) to SAVED_CAP } }
        val ranked = rankArtists(history, local.artists, learned, local.playlistArtists + asked).filter { Taste.welcomes(it.name) }
        // Drawing from the whole pool, freshest-first, is the discovery half:
        // an artist on the last row sits behind every artist that wasn't.
        val picked = withPlaylistArtist(
            selectArtists(ranked.take(ARTIST_POOL), ARTISTS, recentArtists, random),
            (local.playlistArtists.map { it.first } + asked.map { it.first }).filter { Taste.welcomes(it.name) }.distinctBy { it.browseId },
            recentArtists,
            random,
        )
        val pages = picked.map { artist ->
            async { YtMusicRepository.artistLanding(artist.browseId!!).getOrNull() }
        }.awaitAll()
        val artists = picked.zip(pages).mapNotNull { (ref, page) ->
            page?.let { ArtistCard(it.copy(name = it.name ?: ref.name), ref.browseId!!) }
        }
            // One person can be two channels (an artist's own and a "Topic"
            // one, or a spelling of their name); two of them would be the
            // same face on two cards.
            .distinctBy { normalizedArtistName(it.name) }
        // Every artist face on the row is Apple Music's photo of them, not
        // YouTube's channel art: the artists themselves, and the people their
        // fans also play. Looked up together, a few at a time.
        val photos = applePhotos(artists)
        val mixes = mixesAsync.await()
        Log.d(TAG, "topPicks: history=${history.size} artists=${artists.map { it.name }} mixes=${mixes.keys}")

        // The first card is always the new release when there is one, as on
        // Apple Music; the rest come in a different order every build. A
        // release the previous row already carried is passed over for the next
        // best when there is one, so the lead doesn't sit still for days.
        val shownPicks = recent.filter { it.startsWith(PICK_PREFIX) }.toSet()
        val lead = latestRelease(artists, shownPicks)
        // One card per artist: the lead's artist must not come straight back
        // as one of the artist cards, or a single name owns half the row.
        val rest = onePerArtist(
            cards = listOf(
                personalStation(mixes, history, local, random),
                moodPick(now, local, random),
                artists.getOrNull(0)?.let { andSimilar(it, photos) },
                artists.getOrNull(1)?.let { featured(it, photos) },
                mixes[Mix.NEW_RELEASE]?.let { mix ->
                    TopPick(
                        kind = TopPickKind.NEW_RELEASE_MIX,
                        title = mix.title,
                        subtitle = mix.subtitle,
                        images = listOfNotNull(mix.thumbnailUrl),
                        watch = mix.watchTarget(),
                    )
                },
                artists.getOrNull(2)?.let { andSimilar(it, photos) },
                discoveryStation(mixes, artists, history, local, random),
            ),
            preUsed = lead?.artistName?.let(::normalizedArtistName)?.let { setOf(it) }.orEmpty(),
        ).shuffled(random)
        val picks = listOfNotNull(lead) + rest
        Build(
            picks = picks,
            affinity = learned,
            recent = recentAfter(picks, picked, recent),
        )
    }

    /**
     * [count] of [ranked] at random, the higher an artist sits the likelier —
     * the top of the chart turns up most builds, the rest often enough to
     * keep the row moving.
     */
    internal fun <T> weightedSample(
        ranked: List<T>,
        count: Int,
        random: Random = Random.Default,
    ): List<T> {
        val pool = ranked.withIndex().toMutableList()
        val picked = mutableListOf<T>()
        while (picked.size < count && pool.isNotEmpty()) {
            val weights = pool.map { (ranked.size - it.index).toDouble() }
            var roll = random.nextDouble() * weights.sum()
            val index = weights.indexOfFirst { roll -= it; roll <= 0 }.coerceAtLeast(0)
            picked += pool.removeAt(index).value
        }
        return picked
    }

    /**
     * [count] artists from [ranked], preferring names that were not on the
     * previous row.
     *
     * The fresh part of the chart is sampled first, weighted toward its top as
     * [weightedSample] does; only if there are too few fresh names does the
     * row fall back to the ones it just showed. That is what makes the row
     * change between builds without wandering off the listener's taste: a new
     * face from the same chart rather than a stranger.
     */
    internal fun selectArtists(
        ranked: List<ArtistRef>,
        count: Int,
        recent: Set<String>,
        random: Random = Random.Default,
    ): List<ArtistRef> {
        if (ranked.isEmpty() || count <= 0) return emptyList()
        val fresh = ranked.filter { it.browseId !in recent }
        val stale = ranked.filter { it.browseId in recent }
        val picked = weightedSample(fresh, count, random).toMutableList()
        if (picked.size < count) {
            picked += weightedSample(stale, count - picked.size, random)
        }
        return picked.distinctBy { it.browseId }
    }

    /**
     * [picked] with at least one artist the listener has in a playlist, where
     * there is one. A long history can outweigh a playlist imported today, and
     * someone who has just brought their music over should see it on the row.
     */
    internal fun withPlaylistArtist(
        picked: List<ArtistRef>,
        saved: List<ArtistRef>,
        recent: Set<String>,
        random: Random = Random.Default,
    ): List<ArtistRef> {
        val savedIds = saved.mapTo(HashSet()) { it.browseId }
        if (saved.isEmpty() || picked.any { it.browseId in savedIds }) return picked
        val one = selectArtists(saved.take(ARTIST_POOL), 1, recent, random)
        return if (picked.size < ARTISTS) picked + one else picked.dropLast(1) + one
    }

    /**
     * [cards] with one card per artist, first come first served. A card with no
     * artist — a mood, a station, a mix — always passes, since it names nobody
     * to duplicate. [preUsed] is for the lead, which is drawn before these and
     * whose artist must not appear again.
     */
    internal fun onePerArtist(
        cards: List<TopPick?>,
        preUsed: Set<String> = emptySet(),
    ): List<TopPick> {
        val used = preUsed.toMutableSet()
        return cards.mapNotNull { card ->
            if (card == null) {
                null
            } else {
                val artist = card.artistName?.let(::normalizedArtistName)
                if (artist == null || used.add(artist)) card else null
            }
        }
    }

    /**
     * The songs a card starts, handed over in the order they turn up, so that
     * the first of them can play while the rest are still being asked for.
     * Never called for [TopPickKind.LATEST_RELEASE], which has a page.
     *
     * My Supermix and Discover Mix are rebuilt by YouTube about once a day
     * and come back in the same order every time they're asked for, so
     * played as they are, the station opened on the same songs every time.
     * Here a random half of the mix leads, and the radios of a few tracks
     * drawn at random from the listener's history follow it.
     *
     * A Discovery Station leaves out everything already in that history (and
     * the seed artist, when it's built off an artist's Mix rather than
     * Discover Mix), so what it plays stays new to the listener.
     */
    fun arriving(pick: TopPick): Flow<List<Song>> = channelFlow {
        if (pick.kind == TopPickKind.MOOD) return@channelFlow moodQueue(pick)
        val target = pick.watch ?: return@channelFlow
        if (pick.kind != TopPickKind.PERSONAL_STATION && pick.kind != TopPickKind.DISCOVERY_STATION) {
            send(YtMusicRepository.watchQueue(target).getOrNull().orEmpty())
            return@channelFlow
        }
        val historyAsync = async { YtMusicRepository.recentHistory().getOrNull().orEmpty() }
        val mix = async { YtMusicRepository.watchQueue(target).getOrNull().orEmpty() }
        val discovery = pick.kind == TopPickKind.DISCOVERY_STATION
        val seedArtist = pick.artistName?.takeIf { discovery }?.lowercase(Locale.ROOT)
        val given = Collections.synchronizedSet(HashSet<String>())
        val lead = launch {
            // Only a discovery has to know the history before it can say anything.
            val heard = if (discovery) historyAsync.await().mapTo(HashSet()) { it.videoId } + pick.exclude else emptySet()
            val all = mix.await()
            val core = all.filter { it.videoId !in heard && (seedArtist == null || !it.artist.lowercase(Locale.ROOT).contains(seedArtist)) }
                .ifEmpty { all }.shuffled().take(STATION_FROM_MIX)
            core.mapTo(given) { it.videoId }
            if (core.isNotEmpty()) send(core)
        }
        val history = historyAsync.await()
        val heard = if (discovery) history.mapTo(HashSet()) { it.videoId } + pick.exclude else emptySet()
        // Half from what they play and half from what they saved, when there is both.
        val saved = pick.seeds.shuffled()
        val played = history.take(SEED_POOL).map { it.videoId }.shuffled()
        val seeds = (played.take(if (saved.isEmpty()) SEED_RADIOS else SEED_RADIOS - 1) + saved).distinct().take(SEED_RADIOS)
        val around = seeds.map { seed ->
            async { YtMusicRepository.watchQueue(WatchTarget(playlistId = "RDAMVM$seed", videoId = seed)).getOrNull().orEmpty() }
        }.awaitAll().flatten()
        lead.join()
        val extra = around
            .filter { it.videoId !in heard && it.videoId !in given && (seedArtist == null || !it.artist.lowercase(Locale.ROOT).contains(seedArtist)) }
            .distinctBy { it.videoId }.shuffled().take(STATION_SIZE - given.size)
        Log.d(TAG, "station ${pick.kind}: core=${given.size} radios=${seeds.size} extra=${extra.size}")
        if (extra.isNotEmpty()) send(extra)
    }

    /** History tracks a station's extra radios are seeded from: the recent end of it. */
    private const val SEED_POOL = 40
    private const val SEED_RADIOS = 3
    private const val STATION_FROM_MIX = 30
    private const val STATION_SIZE = 60

    // ---- Cards --------------------------------------------------------------

    private class ArtistCard(val page: ArtistPage, val browseId: String) {
        val name: String get() = page.name.orEmpty()

        /**
         * The page's "Fans might also like", by name, without the artist
         * themselves — YouTube can list a second channel of the same person
         * there — and without repeats. A few more than a card shows, so an
         * artist Apple has no photo of can be passed over.
         */
        val relatedNames: List<String> get() = related.keys.toList()

        /** [relatedNames] → each one's channel, which their Apple photo is checked against. */
        val related: Map<String, String> by lazy {
            val own = normalizedArtistName(name)
            page.sections
                .firstOrNull { shelf -> shelf.items.isNotEmpty() && shelf.items.all { it.browseId?.startsWith("UC") == true } }
                ?.items.orEmpty()
                .filter { it.browseId != browseId }
                .filter { normalizedArtistName(it.title).let { key -> key.isNotEmpty() && key != own } }
                .distinctBy { normalizedArtistName(it.title) }
                .take(RELATED_CANDIDATES)
                .associate { it.title to it.browseId!! }
        }
    }

    private const val RELATED_CANDIDATES = 4
    private const val PHOTO_LOOKUPS_AT_ONCE = 4

    /**
     * Apple Music photos for [artists] and the people their fans also play, by
     * name; an artist Apple has none of (or none provably theirs) is left out.
     * A card's own artist is checked against the page already in hand; a
     * related one's page is fetched only if their photo isn't known yet.
     */
    private suspend fun applePhotos(artists: List<ArtistCard>): Map<String, String> = coroutineScope {
        val catalogues = LinkedHashMap<String, suspend () -> Collection<String>>()
        artists.forEach { artist -> catalogues.putIfAbsent(artist.name) { AppleCatalogue.titlesOf(artist.page) } }
        artists.forEach { artist ->
            artist.related.forEach { (name, channel) ->
                catalogues.putIfAbsent(name) {
                    YtMusicRepository.artistLanding(channel).getOrNull()?.let(AppleCatalogue::titlesOf).orEmpty()
                }
            }
        }
        val limiter = Semaphore(PHOTO_LOOKUPS_AT_ONCE)
        catalogues.map { (name, catalogue) ->
            async { limiter.withPermit { AppleArtistPhotos.photoFor(name, catalogue)?.let { name to it } } }
        }.awaitAll().filterNotNull().toMap()
    }

    private fun latestRelease(
        artists: List<ArtistCard>,
        shownPicks: Set<String> = emptySet(),
    ): TopPick? {
        data class Candidate(val rank: Int, val artist: ArtistCard, val item: ShelfItem, val year: Int, val single: Boolean)
        val candidates = artists.flatMapIndexed { rank, artist ->
            // The release shelves are the ones of albums (MPRE… pages). Each is
            // newest first, so only its lead card is a candidate.
            artist.page.sections
                .mapNotNull { shelf -> shelf.items.firstOrNull()?.takeIf { it.browseId?.startsWith("MPRE") == true } }
                .map { item ->
                    Candidate(rank, artist, item, yearOf(item.subtitle), SINGLE.containsMatchIn(item.subtitle))
                }
        }
        // Newest year first. Within a year a single wins: a bare-year "album"
        // on a big artist's page is as often one of YouTube's auto-made
        // compilations as a real record, and a single never is.
        val ordered = candidates.sortedWith(
            compareByDescending<Candidate> { it.year }.thenByDescending { it.single }.thenBy { it.rank },
        )
        // The best release the last row didn't already carry; if every
        // candidate is one it carried, the best of them still wins — a row
        // with no lead release is worse than one repeating itself.
        val best = ordered.firstOrNull { candidate ->
            pickSignature(
                TopPickKind.LATEST_RELEASE,
                candidate.artist.name,
                candidate.item.title,
            ) !in shownPicks
        } ?: ordered.firstOrNull() ?: return null
        return TopPick(
            kind = TopPickKind.LATEST_RELEASE,
            title = best.item.title,
            subtitle = best.item.subtitle,
            artistName = best.artist.name,
            images = listOfNotNull(best.item.thumbnailUrl),
            browseId = best.item.browseId,
        )
    }

    private fun personalStation(
        mixes: Map<Mix, ShelfItem>,
        history: List<Song>,
        local: LocalTaste,
        random: Random,
    ): TopPick? {
        val watch = mixes[Mix.SUPERMIX]?.watchTarget()
            // No Supermix (signed out, or a feed without one): a radio off the
            // track the listener plays most, which is the same idea built by hand.
            // Someone who has played nothing yet still has their playlists.
            ?: (local.songs.firstOrNull(::onYouTube) ?: history.firstOrNull(::onYouTube) ?: local.playlistSongs.filter(::onYouTube).randomOrNull(random))?.let { song ->
                WatchTarget(playlistId = "RDAMVM${song.videoId}", videoId = song.videoId)
            }
            ?: return null
        return TopPick(kind = TopPickKind.PERSONAL_STATION, watch = watch, seeds = seedsOf(local, random))
    }

    private fun moodPick(now: LocalDateTime, local: LocalTaste, random: Random = Random.Default): TopPick =
        TopPick(
            kind = TopPickKind.MOOD,
            mood = moodFor(now, random),
            hints = (local.genres.map { it.lowercase(Locale.ROOT) } + regionHints()).distinct(),
        )

    private fun andSimilar(artist: ArtistCard, photos: Map<String, String>): TopPick? {
        val radio = artist.page.radio ?: return null
        // No Apple photo of the artist, no card: the big circle is the card.
        val face = photos[artist.name] ?: return null
        val related = artist.relatedNames
            .mapNotNull { photos[it] }
            // Two names can share one photo; one face per circle.
            .filter { it != face }
            .distinct()
            .take(2)
        return TopPick(
            kind = TopPickKind.ARTIST_AND_SIMILAR,
            title = artist.name,
            artistName = artist.name,
            artistBrowseId = artist.browseId,
            images = listOf(face) + related,
            watch = radio,
        )
    }

    private fun featured(artist: ArtistCard, photos: Map<String, String>): TopPick? {
        val shuffle = artist.page.shuffle ?: artist.page.radio ?: return null
        val face = photos[artist.name] ?: return null
        return TopPick(
            kind = TopPickKind.FEATURED_ARTIST,
            title = artist.name,
            subtitle = artist.page.monthlyListenerCount ?: artist.page.subscriberCountText.orEmpty(),
            artistName = artist.name,
            artistBrowseId = artist.browseId,
            images = listOf(face),
            watch = shuffle,
        )
    }

    private fun discoveryStation(
        mixes: Map<Mix, ShelfItem>,
        artists: List<ArtistCard>,
        history: List<Song>,
        local: LocalTaste,
        random: Random,
    ): TopPick? {
        val saved = local.playlistSongs.map { it.videoId }
        mixes[Mix.DISCOVER]?.watchTarget()?.let { watch ->
            return TopPick(
                kind = TopPickKind.DISCOVERY_STATION,
                watch = watch,
                exclude = saved,
                seeds = seedsOf(local, random),
            )
        }
        // No Discover Mix: the top artist's Mix with everything already heard
        // filtered out at play time — see [queue].
        val seed = artists.firstOrNull() ?: return null
        val radio = seed.page.radio ?: return null
        return TopPick(
            kind = TopPickKind.DISCOVERY_STATION,
            artistName = seed.name,
            watch = radio,
            exclude = (history.take(200).map { it.videoId } + saved).distinct(),
            seeds = seedsOf(local, random),
        )
    }

    private fun seedsOf(local: LocalTaste, random: Random): List<String> =
        local.playlistSongs.filter(::onYouTube).map { it.videoId }.shuffled(random).take(SEEDS_KEPT)

    /** A file on the phone is a song too, but there is no station to be had from it. */
    internal fun onYouTube(song: Song): Boolean = song.videoId.length == 11 && "://" !in song.videoId

    // ---- Artists ------------------------------------------------------------

    /**
     * The listener's artists, best first. Each history row counts once, with
     * a little extra the more recent it is; the app's own chart adds a smaller
     * share by position. Only artists with a channel id take part — a card
     * needs the page, and a bare name would need a search to find one.
     */
    internal fun rankArtists(
        history: List<Song>,
        local: List<ArtistRef>,
        affinity: Map<String, Double> = emptyMap(),
        saved: List<Pair<ArtistRef, Int>> = emptyList(),
    ): List<ArtistRef> {
        val scores = LinkedHashMap<String, Pair<String, Double>>()
        fun credit(id: String?, name: String, weight: Double) {
            if (id == null || !id.startsWith("UC") || name.isBlank()) return
            if (name.equals("Various Artists", ignoreCase = true)) return
            val (_, score) = scores[id] ?: (name to 0.0)
            scores[id] = name to score + weight
        }
        // The account's history is the strongest signal: every row counts
        // once, with a little extra the more recent it is.
        history.forEachIndexed { index, song ->
            val recency = 1.0 - index.toDouble() / history.size.coerceAtLeast(1)
            val lead = song.artists.firstOrNull { it.browseId != null }
            if (lead != null) credit(lead.browseId, lead.name, 1.0 + recency * 0.5)
            else credit(song.artistId, song.artist, 1.0 + recency * 0.5)
        }
        // The app's own chart is the second opinion, and all there is signed
        // out. It is also the only signal that keeps score while history is
        // unavailable, which is why it feeds [updateAffinity] too.
        local.forEachIndexed { index, artist ->
            credit(artist.browseId, artist.name, (local.size - index).toDouble() * 0.5)
        }
        // Playlists: chosen on purpose, and there before anything is played.
        saved.forEach { (artist, songs) ->
            credit(artist.browseId, artist.name, songs.coerceAtMost(SAVED_CAP) * SAVED_WEIGHT)
        }
        // Affinity is the long memory: it was built from past history and
        // charts, decayed a little each build, and only reinforces artists
        // still present in one of today's signals. A name we no longer have a
        // channel or spelling for is dropped rather than guessed at.
        if (affinity.isNotEmpty()) {
            scores.entries.toList().forEach { (id, value) ->
                val bonus = affinity[id] ?: return@forEach
                if (bonus <= 0.0) return@forEach
                scores[id] = value.first to value.second + bonus * AFFINITY_WEIGHT
            }
        }
        return scores.entries
            .sortedByDescending { it.value.second }
            .map { ArtistRef(name = it.value.first, browseId = it.key) }
    }

    /**
     * The next build's affinity map: yesterday's scores decayed, then each
     * artist in [history] credited by how recently they were heard and each
     * artist in the local chart credited by position and play count.
     *
     * Decaying before crediting is what makes it learn rather than total: a
     * month of steady listening stays near the top, a burst of one album fades
     * back over a few builds, and the row follows.
     */
    internal fun updateAffinity(
        previous: Map<String, Double>,
        history: List<Song>,
        local: LocalTaste,
    ): Map<String, Double> {
        val next = LinkedHashMap<String, Double>()
        previous.forEach { (id, score) ->
            if (id.startsWith("UC") && score > 0.0) next[id] = score * AFFINITY_DECAY
        }
        history.forEachIndexed { index, song ->
            val id = song.artists.firstOrNull { it.browseId != null }?.browseId
                ?: song.artistId
            if (id == null || !id.startsWith("UC")) return@forEachIndexed
            val recency = 1.0 - index.toDouble() / history.size.coerceAtLeast(1)
            next[id] = (next[id] ?: 0.0) + 1.0 + recency * 0.75
        }
        local.artists.forEachIndexed { index, artist ->
            val id = artist.browseId?.takeIf { it.startsWith("UC") } ?: return@forEachIndexed
            val position = (local.artists.size - index).toDouble()
            val plays = local.artistPlays[id]?.coerceAtMost(PLAYS_CAP)?.toDouble() ?: 0.0
            next[id] = (next[id] ?: 0.0) + position * 0.5 + plays * 0.2
        }
        local.playlistArtists.forEach { (artist, songs) ->
            val id = artist.browseId?.takeIf { it.startsWith("UC") } ?: return@forEach
            next[id] = (next[id] ?: 0.0) + songs.coerceAtMost(SAVED_CAP) * SAVED_WEIGHT
        }
        return next.entries
            .filter { it.value > 0.01 }
            .sortedByDescending { it.value }
            .take(AFFINITY_LIMIT)
            .associate { it.key to it.value }
    }

    /**
     * The memory the next build reads. The picks just drawn and the artists
     * they were built from are named first, then what was already remembered;
     * the list is trimmed to [RECENT_LIMIT] so it stays a rotation window
     * rather than a permanent ban.
     */
    private fun recentAfter(
        picks: List<TopPick>,
        artists: List<ArtistRef>,
        previous: List<String>,
    ): List<String> {
        val fresh = buildList {
            addAll(picks.map(::pickSignature))
            addAll(artists.mapNotNull { it.browseId?.takeIf { id -> id.startsWith("UC") } }
                .map { ARTIST_PREFIX + it })
        }
        return (fresh + previous).distinct().take(RECENT_LIMIT)
    }

    // ---- Mixes --------------------------------------------------------------

    private enum class Mix { SUPERMIX, DISCOVER, NEW_RELEASE }

    /**
     * The account's mixes. All of them are `RDTMAK…` playlists, so the id says
     * "a mix" but not which; the title does, in English. In another interface
     * language only the Supermix is placed, as the lead mix, which is where
     * YouTube puts it.
     */
    private suspend fun findMixes(homeShelves: List<HomeShelf>): Map<Mix, ShelfItem> {
        val onHome = homeShelves.flatMap { it.items }.filter { it.isMix() }
        val mixes = onHome.takeIf { it.isNotEmpty() }
            ?: YtMusicRepository.mixedForYou().getOrNull().orEmpty().filter { it.isMix() }
        if (mixes.isEmpty()) return emptyMap()
        val found = mutableMapOf<Mix, ShelfItem>()
        mixes.forEach { item ->
            val title = item.title.lowercase(Locale.ROOT)
            val kind = when {
                "supermix" in title -> Mix.SUPERMIX
                "discover" in title -> Mix.DISCOVER
                "new release" in title -> Mix.NEW_RELEASE
                else -> null
            }
            if (kind != null) found.putIfAbsent(kind, item)
        }
        if (found.isEmpty()) found[Mix.SUPERMIX] = mixes.first()
        return found
    }

    private fun ShelfItem.isMix(): Boolean =
        browseId?.removePrefix("VL")?.startsWith("RDTMAK") == true

    private fun ShelfItem.watchTarget(): WatchTarget? =
        browseId?.removePrefix("VL")?.let { WatchTarget(playlistId = it) }

    // ---- Moods --------------------------------------------------------------

    /**
     * A mood at random, leaning on the hour: most of the time one that suits
     * it (Focus mid-morning, Love late in the evening), sometimes any of
     * them. Only Apple's seven Find Your Mood moods, as on Apple Music's own
     * Top Picks — the activities live in Find Your Mood's Show all.
     */
    fun moodFor(now: LocalDateTime, random: Random = Random.Default): TopPickMood {
        val suited = when (now.hour) {
            in 5..8 -> listOf(TopPickMood.ENERGY, TopPickMood.FEEL_GOOD, TopPickMood.FOCUS)
            in 9..11 -> listOf(TopPickMood.FOCUS, TopPickMood.FEEL_GOOD, TopPickMood.ENERGY)
            in 12..16 -> listOf(TopPickMood.FEEL_GOOD, TopPickMood.FOCUS, TopPickMood.ENERGY, TopPickMood.RELAX)
            in 17..19 -> listOf(TopPickMood.ENERGY, TopPickMood.FEEL_GOOD, TopPickMood.RELAX)
            in 20..22 -> listOf(TopPickMood.LOVE, TopPickMood.RELAX, TopPickMood.HEARTBREAK, TopPickMood.FEEL_GOOD)
            else -> listOf(TopPickMood.RELAX, TopPickMood.FEELING_BLUE, TopPickMood.HEARTBREAK, TopPickMood.LOVE)
        }
        return if (random.nextFloat() < 0.7f) suited.random(random)
        else TopPickMood.entries.filter { it.isCoreMood }.random(random)
    }

    /**
     * A mood's queue: the mood's own playlists, played as they are and
     * shuffled together. Not a playlist *radio* — a radio wanders off to
     * whatever sounds like the seed, and a Love station drifted into plain
     * feel-good pop within a few tracks.
     *
     * The category is shelves of playlists by scene ("Romantic Bollywood &
     * Indian", "Pop romance", …). A shelf naming the listener's own scene
     * wins; three of its playlists are drawn at random, and each is handed over
     * as it arrives.
     */
    private suspend fun ProducerScope<List<Song>>.moodQueue(pick: TopPick) {
        val mood = pick.mood ?: return
        val shelves = YtMusicRepository.moodGenreShelves(TopPickMood.CATEGORY_BROWSE_ID, mood.params).getOrNull() ?: return
        val playlists = { shelf: HomeShelf -> shelf.items.filter { it.browseId?.startsWith("VL") == true } }
        val candidates = shelves.filter { playlists(it).isNotEmpty() }
        val score = { shelf: HomeShelf ->
            val title = shelf.title.lowercase(Locale.ROOT)
            2 * mood.shelfWords.count { it in title } + pick.hints.count { it.isNotBlank() && it in title }
        }
        val best = candidates.maxOfOrNull(score) ?: return
        // With no scene in common, any shelf of the mood will do.
        val shelf = candidates.filter { score(it) == best }.random()
        val given = Collections.synchronizedSet(HashSet<String>())
        playlists(shelf).take(6).shuffled().take(MOOD_PLAYLISTS).forEach { item ->
            launch {
                // As a watch queue, so YouTube hands over each official video's
                // song version directly; the playlist page only lists videos.
                // A row YouTube couldn't pair stays the video, and is heard as one.
                val songs = YtMusicRepository.playlistAsAudio(item.browseId!!.removePrefix("VL")).getOrNull()?.takeIf { it.isNotEmpty() }
                    ?: YtMusicRepository.browseSongs(item.browseId!!).getOrNull()?.songs.orEmpty()
                val new = songs.shuffled().filter { given.add(it.videoId) }.take(MOOD_QUEUE / MOOD_PLAYLISTS)
                if (new.isNotEmpty()) send(new)
            }
        }
    }

    private const val MOOD_PLAYLISTS = 3
    private const val MOOD_QUEUE = 60

    /**
     * A mood station for a Find Your Mood tile — the same queue the Mood for
     * You card plays, steered toward the listener's scene by [hints].
     */
    fun moodStation(mood: TopPickMood, hints: List<String> = regionHints()): TopPick =
        TopPick(kind = TopPickKind.MOOD, mood = mood, hints = hints)

    fun regionHints(): List<String> = when (Locale.getDefault().country) {
        "IN" -> listOf("bollywood", "indian", "hindi", "punjabi", "desi")
        "PK" -> listOf("pakistani", "urdu", "punjabi")
        "KR" -> listOf("k-pop", "korean")
        "JP" -> listOf("j-pop", "japanese")
        "BR" -> listOf("brazil", "sertanejo", "funk")
        "MX", "ES", "AR", "CO", "CL", "PE" -> listOf("latin", "latino", "reggaeton")
        else -> emptyList()
    }

    private val YEAR = Regex("""\b(19|20)\d{2}\b""")
    private val SINGLE = Regex("""\b(Single|EP)\b""")

    private fun yearOf(subtitle: String): Int =
        YEAR.findAll(subtitle).lastOrNull()?.value?.toIntOrNull() ?: 0

    // ---- Memory -------------------------------------------------------------

    /**
     * What one pick is called in [Build.recent]: kind, artist and title, in a
     * form that survives the feed's spelling and capitalisation drifting.
     */
    private fun pickSignature(pick: TopPick): String = pickSignature(
        kind = pick.kind,
        artist = pick.artistName.orEmpty(),
        title = pick.title,
    )

    private fun pickSignature(kind: TopPickKind, artist: String, title: String): String =
        PICK_PREFIX + kind.name + ":" + normalizedArtistName(artist) + ":" + title.trim().lowercase(Locale.ROOT)

    // ---- Storage ------------------------------------------------------------

    /** A day's row as stored on disk, so Home can paint it before any request. */
    @Serializable
    data class Stored(
        val listener: String?,
        /** The hour it was built in, e.g. `2026-10-21T15`. */
        val day: String,
        val picks: List<TopPick>,
        /** [AppleArtistPhotos]' answers, misses included, so the next build doesn't ask again. */
        val photos: Map<String, String> = emptyMap(),
        /** Artists the listener actually plays, decayed each build — see [updateAffinity]. */
        val affinity: Map<String, Double> = emptyMap(),
        /** Artists and picks the last rows carried, so the next one rotates — see [recentAfter]. */
        val recent: List<String> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(stored: Stored): String = json.encodeToString(Stored.serializer(), stored)

    fun decode(text: String): Stored? = runCatching { json.decodeFromString(Stored.serializer(), text) }.getOrNull()
}
