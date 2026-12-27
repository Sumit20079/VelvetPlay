package com.music.velvet.ui

import com.music.bitchord.data.model.Song
import com.music.velvet.Heard
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.velvet.Mood
import com.music.velvet.Taste
import com.music.velvet.TasteCode
import com.music.velvet.Tongue
import org.jetbrains.compose.resources.stringResource

/** What is played, worked out from listening: each with its share of the most played, 0 to 1. */
data class Guess(
    val artists: List<Pair<Taste.Artist, Float>> = emptyList(),
    val tongues: List<Pair<Tongue, Float>> = emptyList(),
    val moods: List<Pair<Mood, Float>> = emptyList(),
)

/** What the app thinks the listener likes, each of it theirs to turn up or down. */
@Composable
fun TastePage(guess: Guess, contentPadding: PaddingValues, onMatch: () -> Unit, onPick: () -> Unit) {
    val said by Taste.said.collectAsStateWithLifecycle()
    // What was said comes along even where nothing played shows it.
    val artists = remember(guess, said.artists) {
        val known = guess.artists.mapTo(HashSet()) { Taste.key(it.first.name) }
        (guess.artists + said.artists.filterKeys { it !in known }.values.filter { it.vote != 0 }.map { it to 0f }).take(24)
    }
    val tongues = remember(guess, said.tongues) { (guess.tongues + said.tongues.filterValues { it != 0 }.keys.filter { t -> guess.tongues.none { it.first == t } }.map { it to 0f }) }
    val moods = remember(guess) { guess.moods + Mood.entries.filter { m -> guess.moods.none { it.first == m } }.map { it to 0f } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.taste), stringResource(Res.string.taste_detail))
        SettingBlock(above = 4.dp) {
            SettingRow(stringResource(Res.string.taste_match), Icons.Rounded.Groups, stringResource(Res.string.taste_match_detail), onClick = onMatch)
            SettingRow(stringResource(Res.string.taste_pick), Icons.Rounded.Tune, onClick = onPick)
        }
        if (artists.isEmpty()) {
            SettingBlock(stringResource(Res.string.taste_artists)) { SettingRow(stringResource(Res.string.taste_empty), detail = stringResource(Res.string.taste_empty_detail)) }
        } else {
            SettingBlock(stringResource(Res.string.taste_artists)) {
                for ((artist, share) in artists) {
                    VoteRow(artist.name, share, said.artists[Taste.key(artist.name)]?.vote ?: 0, { Cover(artist.art, 200, Modifier.size(46.dp), CircleShape) }) { Taste.vote(artist, it) }
                }
            }
        }
        if (tongues.isNotEmpty()) SettingBlock(stringResource(Res.string.taste_languages)) {
            for ((tongue, share) in tongues) VoteRow(tongue.label, share, said.tongues[tongue] ?: 0) { Taste.vote(tongue, it) }
        }
        SettingBlock(stringResource(Res.string.taste_moods)) {
            for ((mood, share) in moods) VoteRow(mood.label, share, said.moods[mood] ?: 0) { Taste.vote(mood, it) }
        }
        if (said.neverArtists.isNotEmpty() || said.neverSongs.isNotEmpty()) {
            SettingBlock(stringResource(Res.string.taste_never), stringResource(Res.string.taste_never_detail)) {
                for (artist in said.neverArtists) Forgive(artist.name, stringResource(Res.string.taste_never_artist), artist.art, true) { Taste.forgive(artist) }
                for (track in said.neverSongs) Forgive(track.title, track.artist, track.art, false) { Taste.forgive(track) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Forgive(title: String, detail: String, art: String?, round: Boolean, onClick: () -> Unit) = SettingRow(
    title, detail = detail, lead = { Cover(art, 200, Modifier.size(42.dp), if (round) CircleShape else RoundedCornerShape(14.dp)) },
    trailing = { Icon(Icons.Rounded.Close, null, Modifier.size(24.dp), Color.White.copy(alpha = .6f)) }, onClick = onClick,
)

@Composable
private fun VoteRow(name: String, share: Float, vote: Int, lead: (@Composable () -> Unit)? = null, onVote: (Int) -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        lead?.invoke()
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(name, color = Color.White.copy(alpha = if (vote < 0) .5f else 1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (share > 0f) {
                Box(Modifier.padding(top = 6.dp, end = 10.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = .1f))) {
                    Box(Modifier.fillMaxWidth(share.coerceIn(.04f, 1f)).height(5.dp).clip(RoundedCornerShape(3.dp)).background(tint.accent.copy(alpha = if (vote < 0) .35f else .9f)))
                }
            }
        }
        // Pressed again, the opinion is taken back.
        for ((way, icon, label) in listOf(Triple(Taste.LESS, Icons.Rounded.Remove, Res.string.taste_less), Triple(Taste.MORE, Icons.Rounded.Add, Res.string.taste_more))) {
            val on = vote == way
            BlockButton(
                icon, stringResource(label) + ": " + name, { haptics.play(Haptic.Select); onVote(if (on) 0 else way) }, Modifier.size(42.dp),
                if (on) (if (way > 0) tint.accent else Color.White.copy(alpha = .85f)) else Color.White.copy(alpha = .1f), if (on) tint.deep else Color.White, 23.dp, RoundedCornerShape(15.dp),
            )
        }
    }
}

/** The first questions: languages, then a few artists from them. Two taps each and it is over. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickStart(
    /** Artists worth offering somebody who listens in these languages, pictures and all. Null while they load. */
    artistsFor: @Composable (Set<Tongue>) -> List<Taste.Artist>?,
    onSkip: () -> Unit = {},
    onDone: (Set<Tongue>, List<Taste.Artist>) -> Unit,
) {
    val tint = LocalTint.current
    var step by rememberSaveable { mutableStateOf(0) }
    // What was picked last time is still picked.
    val tongues = remember { Taste.said.value.tongues.filterValues { it == Taste.MORE }.keys.toMutableStateList() }
    val artists = remember { Taste.asked().toMutableStateList() }
    Column(Modifier.fillMaxSize().background(tint.deep).velvetPage(tint).statusBarsPadding().navigationBarsPadding().padding(bottom = 14.dp)) {
        Spacer(Modifier.height(24.dp))
        PageName(stringResource(if (step == 0) Res.string.start_title else Res.string.start_artists), stringResource(Res.string.start_detail).takeIf { step == 0 })
        AnimatedContent(step, Modifier.weight(1f), label = "start") { at ->
            if (at == 0) {
                FlowRow(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER, vertical = 6.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
                    for (tongue in Tongue.entries) {
                        val on = tongue in tongues
                        Box(
                            Modifier.weight(1f).tap { if (on) tongues -= tongue else tongues += tongue }.height(74.dp).clip(RoundedCornerShape(26.dp)).background(if (on) tint.accent else Color.White.copy(alpha = .09f)).padding(horizontal = 18.dp),
                            Alignment.CenterStart,
                        ) { Text(tongue.label, color = if (on) tint.deep else Color.White, style = MaterialTheme.typography.titleLarge) }
                    }
                }
            } else {
                val offered = artistsFor(tongues.toSet())
                LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = PAGE_GUTTER, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(offered.orEmpty(), key = { it.name }) { artist ->
                        val on = artists.any { Taste.key(it.name) == Taste.key(artist.name) }
                        Column(Modifier.tap { if (on) artists.removeAll { Taste.key(it.name) == Taste.key(artist.name) } else artists += artist }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                Cover(artist.art, 400, Modifier.fillMaxWidth().aspectRatio(1f), CircleShape)
                                if (on) Box(Modifier.matchParentSize().clip(CircleShape).background(tint.accent.copy(alpha = .72f)), Alignment.Center) { Icon(Icons.Rounded.Check, null, Modifier.size(46.dp), tint.deep) }
                            }
                            Text(artist.name, Modifier.padding(top = 8.dp), if (on) tint.accent else Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 10.dp), Arrangement.spacedBy(8.dp)) {
            WordBlock(null, stringResource(Res.string.start_skip)) { onSkip() }
            WordBlock(null, stringResource(if (step == 0) Res.string.start_next else Res.string.start_done), Modifier.weight(1f), tint.accent, tint.deep) {
                if (step == 0) step = 1 else onDone(tongues.toSet(), artists.toList())
            }
        }
    }
}

/** Two people's codes against each other. */
@Composable
fun MatchPage(mine: TasteCode?, contentPadding: PaddingValues, onSend: (String) -> Unit) {
    val tint = LocalTint.current
    var pasted by rememberSaveable { mutableStateOf("") }
    val theirs = remember(pasted) { TasteCode.decode(pasted) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.taste_match))
        if (mine != null && theirs != null) {
            val match = remember(mine, theirs) { mine.match(theirs) }
            Column(
                Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(tint.accent).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("${match.percent}%", color = tint.deep, style = MaterialTheme.typography.displayLarge)
                Text(listOf(mine.name, theirs.name).filter { it.isNotBlank() }.joinToString(" + ") + " " + stringResource(Res.string.match_alike), color = tint.deep, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
            SettingBlock(stringResource(Res.string.match_both)) {
                if (match.artists.isEmpty()) SettingRow(stringResource(Res.string.match_none))
                match.artists.take(8).forEach { SettingRow(it) }
            }
            if (match.songs.isNotEmpty()) SettingBlock(stringResource(Res.string.match_songs)) { match.songs.take(8).forEach { (title, artist) -> SettingRow(title, detail = artist) } }
            if (match.tongues.isNotEmpty()) SettingBlock(stringResource(Res.string.match_speak)) { SettingRow(match.tongues.joinToString { it.label }) }
        }
        SettingBlock(stringResource(Res.string.match_theirs), stringResource(Res.string.match_bad).takeIf { pasted.isNotBlank() && theirs == null }) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                if (pasted.isEmpty()) Text(stringResource(Res.string.match_paste), color = Color.White.copy(alpha = .5f), style = MaterialTheme.typography.bodyLarge)
                BasicTextField(
                    pasted, { pasted = it }, Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White), maxLines = 4, cursorBrush = SolidColor(tint.accent),
                )
            }
        }
        SettingBlock(stringResource(Res.string.match_yours), stringResource(Res.string.match_yours_detail)) {
            if (mine == null) SettingRow(stringResource(Res.string.taste_empty), detail = stringResource(Res.string.taste_empty_detail))
            else SettingRow(stringResource(Res.string.match_send), Icons.Rounded.Share, onClick = { onSend(mine.encode()) })
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Taste worked out from [heard], and from [saved]: what is in the listener's
 * playlists counts as played once, so a new phone isn't a blank one.
 */
fun guessFrom(heard: List<Heard>, saved: List<Song> = emptyList()): Guess {
    val all = heard.map { it.song to it.plays.toFloat() } + saved.map { it to 1f }
    if (all.isEmpty()) return Guess()
    fun <T> List<Pair<T, Float>>.shares(): List<Pair<T, Float>> {
        val sums = LinkedHashMap<T, Float>()
        for ((what, weight) in this) sums[what] = (sums[what] ?: 0f) + weight
        val most = sums.values.maxOrNull()?.takeIf { it > 0f } ?: return emptyList()
        return sums.map { (what, sum) -> what to sum / most }.filter { it.second > .02f }.sortedByDescending { it.second }
    }
    // Under the first name in the credit: a guest on a song isn't why it was played.
    val faces = HashMap<String, Taste.Artist>()
    val artists = all.mapNotNull { (song, weight) ->
        val name = song.artists.firstOrNull()?.name ?: song.artist.split(",", "&", "•").first().trim()
        val key = Taste.key(name).ifEmpty { return@mapNotNull null }
        val seen = faces[key]
        if (seen == null || (seen.id == null && song.artistId != null)) faces[key] = Taste.Artist(name, song.artistId, song.thumbnailUrl)
        key to weight
    }.shares().take(20).map { (key, share) -> faces.getValue(key) to share }
    return Guess(
        artists,
        all.map { (song, weight) -> Tongue.of(song.title, song.artist) to weight }.shares().filter { it.second > .05f },
        all.flatMap { (song, weight) -> Mood.of(song.title, song.albumName).map { it to weight } }.let { all ->
            // One or two songs are no mood of theirs.
            val songs = all.groupingBy { it.first }.eachCount()
            all.filter { songs.getValue(it.first) >= 3 }
        }.shares(),
    )
}
