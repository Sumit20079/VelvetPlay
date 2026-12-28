package com.music.velvet.ui

import com.music.bitchord.sharedui.resources.card_songs_format
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.sharedui.resources.station_none
import com.music.bitchord.sharedui.resources.retry
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.less
import com.music.bitchord.sharedui.resources.more
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.shuffle
import com.music.bitchord.ui.components.DownloadedBadge
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.RowMoreButton
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import org.jetbrains.compose.resources.stringResource

/**
 * The top of an album, a playlist or an artist: their picture to the edges,
 * melting into its own colour with the name standing on it, as on the player.
 */
@Composable
fun PageTop(
    title: String,
    /** Who it is by, in the page's own accent. */
    credit: String,
    meta: String,
    picture: String?,
    pictureHeight: Dp,
    /** Drawn on a wash of colour when there is no picture. */
    icon: ImageVector,
    modifier: Modifier = Modifier,
    /** The page this is the top of, for growing out of the cover that opened it. */
    id: String? = null,
    onCredit: (() -> Unit)? = null,
    /** A picture that moves, laid over the still one. */
    moving: (@Composable (Modifier) -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val tint = LocalTint.current
    Column(modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
            val wide = maxWidth >= WIDE_PAGE
            // As tall as it was, and beside the words instead of behind them.
            val frame = if (wide) Modifier.align(Alignment.TopEnd).height(pictureHeight).aspectRatio(1.5f) else Modifier.fillMaxWidth().height(pictureHeight)
            Box(frame.grown(id).underBar(picture).melt(.42f, wide)) {
                if (picture == null) {
                    Scene(title, Modifier.matchParentSize())
                    Icon(icon, null, Modifier.align(Alignment.Center).size(96.dp), Color.White.copy(alpha = .55f))
                } else {
                    // The cover it grew out of holds the place until the large one is here.
                    Growth.of(id)?.art?.let { AsyncImage(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
                    AsyncImage(picture.artworkAt(1080), null, Modifier.matchParentSize().then(if (Growth.of(id)?.art == null) Modifier.background(tint.lift) else Modifier), contentScale = ContentScale.Crop)
                }
            }
            // Beside the still, not inside its layer: a video's own surface takes no mask, so it melts itself.
            moving?.invoke(frame)
            Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = pictureHeight * .5f)) {
                // Long names step down a size instead of being cut.
                val style = if (title.length > 26) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium
                Text(title, color = Color.White, style = style.roomFor(title), maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (credit.isNotBlank()) {
                    Text(
                        credit,
                        Modifier.padding(top = 4.dp).then(if (onCredit == null) Modifier else Modifier.tap(onClick = onCredit)),
                        color = tint.accent, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (meta.isNotBlank()) {
                    Text(
                        meta, Modifier.padding(top = 3.dp), Color.White.copy(alpha = .7f),
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (actions != null) {
            Row(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 18.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically, actions,
            )
        }
    }
}

/** Play, wide and lit, with Shuffle beside it. */
@Composable
fun RowScope.PlayBlocks(onPlay: () -> Unit, onShuffle: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    WordBlock(Icons.Rounded.PlayArrow, stringResource(Res.string.play), Modifier.weight(1f), tint.accent, tint.deep) { haptics.play(Haptic.Resume); onPlay() }
    BlockButton(Icons.Rounded.Shuffle, stringResource(Res.string.shuffle), { haptics.play(Haptic.Resume); onShuffle() })
}

/** A block that is on or off: saved, followed. */
@Composable
fun ToggleBlock(on: Boolean, onIcon: ImageVector, offIcon: ImageVector, label: String, onClick: () -> Unit) {
    val tint = LocalTint.current
    val haptics = rememberHaptics()
    BlockButton(
        if (on) onIcon else offIcon, label, { haptics.play(if (on) Haptic.ToggleOff else Haptic.ToggleOn); onClick() },
        fill = if (on) tint.accent.copy(alpha = .22f) else Color.White.copy(alpha = .12f),
        ink = if (on) tint.accent else Color.White,
    )
}

/** A [BlockButton] with its word on it. */
@Composable
fun WordBlock(
    icon: ImageVector?,
    label: String,
    modifier: Modifier = Modifier,
    fill: Color = Color.White.copy(alpha = .12f),
    ink: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier.tap(onClick = onClick).height(56.dp).raised(RoundedCornerShape(22.dp), fill).padding(horizontal = 18.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 7.dp).size(27.dp), ink)
        FitText(label, color = ink, style = MaterialTheme.typography.titleMedium)
    }
}

/** An artist's songs by how much they are played: the first few, and the rest when asked for. */
@Composable
fun TopSongs(
    title: String,
    songs: List<Song>,
    current: (Song) -> Boolean,
    isPlaying: Boolean,
    onClick: (Int) -> Unit,
    onLongPress: (Song) -> Unit,
) {
    val tint = LocalTint.current
    var all by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(top = 14.dp).animateContentSize()) {
        RowTitle(title)
        songs.take(if (all) songs.size else 5).forEachIndexed { i, song ->
            val on = current(song)
            Row(
                Modifier.fillMaxWidth().longPressMenuClickable({ onClick(i) }, { onLongPress(song) })
                    .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", Modifier.width(34.dp), if (on) tint.accent else Color.White.copy(alpha = .42f), style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                Box(contentAlignment = Alignment.Center) {
                    Cover(rememberRemoteArtworkUrl(song), 200, Modifier.size(56.dp), RoundedCornerShape(17.dp))
                    if (on && isPlaying) SearchPlayingBars()
                }
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                    Text(song.title, color = if (on) tint.accent else Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val under = song.albumName ?: song.artist
                    if (under.isNotBlank()) {
                        Text(under, color = Color.White.copy(alpha = .64f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                DownloadedBadge(song.videoId, tint.accent)
                RowMoreButton({ onLongPress(song) }, tint = Color.White.copy(alpha = .6f))
            }
        }
        if (songs.size > 5) Toggle(stringResource(if (all) Res.string.less else Res.string.more), Modifier.padding(start = PAGE_GUTTER + 34.dp, top = 6.dp)) { all = !all }
    }
}

@Composable
private fun Toggle(label: String, modifier: Modifier, onClick: () -> Unit) = Text(
    label, modifier.tap(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .1f)).padding(horizontal = 16.dp, vertical = 9.dp),
    LocalTint.current.accent, style = MaterialTheme.typography.titleSmall,
)

/** One release put forward on its own, larger than the shelf it came off. */
@Composable
fun Spotlight(
    label: String,
    item: ShelfItem,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    /** Null where it can't be kept. */
    saved: Boolean?,
    saveLabel: String,
    onSave: () -> Unit,
) {
    val tint = LocalTint.current
    val spot = remember { Spot() }
    Row(
        Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 22.dp).fillMaxWidth()
            .opens(item.browseId, spot, 24.dp, item.thumbnailUrl.artworkAt(400)).longPressMenuClickable(onClick, onLongPress).clip(RoundedCornerShape(34.dp)).background(tint.lift.copy(alpha = .62f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(item.thumbnailUrl, 400, Modifier.spot(spot).size(104.dp), RoundedCornerShape(24.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(label, color = tint.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(item.title, Modifier.padding(vertical = 2.dp), Color.White, style = MaterialTheme.typography.titleLarge.roomFor(item.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle, color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (saved != null) {
            BlockButton(
                if (saved) Icons.Rounded.Check else Icons.Rounded.Add, saveLabel, onSave, Modifier.size(46.dp),
                ink = if (saved) tint.accent else Color.White, iconSize = 24.dp, shape = RoundedCornerShape(18.dp),
            )
        }
    }
}

/** A shelf of releases on someone's page. Videos keep their own shape. */
@Composable
fun PageShelf(shelf: HomeShelf, shown: Int, onClick: (ShelfItem) -> Unit, onLongPress: ((ShelfItem) -> Unit)?, onShowAll: () -> Unit) {
    Column(Modifier.padding(top = 32.dp)) {
        RowTitle(shelf.title, if (shelf.items.size > shown) onShowAll else null)
        SideRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shelf.items.take(shown)) { item ->
                CoverCard(item, Modifier.width(if (item.isVideo) 232.dp else 160.dp), if (item.isVideo) 16f / 9f else 1f, onClick = { onClick(item) }) { onLongPress?.invoke(item) }
            }
        }
    }
}

/** What there is to read about a release or a person, short until asked for the rest. */
@Composable
fun Story(title: String, text: String?, facts: List<String>, modifier: Modifier = Modifier) {
    var open by remember(text) { mutableStateOf(false) }
    var cut by remember(text) { mutableStateOf(false) }
    Column(
        modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color.White.copy(alpha = .06f))
            .then(if (cut || open) Modifier.tap { open = !open } else Modifier).padding(horizontal = 18.dp, vertical = 16.dp).animateContentSize(),
    ) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
        if (facts.isNotEmpty()) {
            Text(facts.joinToString("  ·  "), Modifier.padding(top = 3.dp), LocalTint.current.accent, style = MaterialTheme.typography.titleSmall)
        }
        if (text != null) {
            Text(
                text, Modifier.padding(top = 7.dp), Color.White.copy(alpha = .76f), style = MaterialTheme.typography.bodyLarge,
                maxLines = if (open) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!open) cut = it.hasVisualOverflow },
            )
            if (cut || open) {
                Text(stringResource(if (open) Res.string.less else Res.string.more), Modifier.padding(top = 5.dp), LocalTint.current.accent, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Nothing here, said plainly in the middle of the page. */
@Composable
fun Empty(icon: ImageVector, title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(52.dp), LocalTint.current.accent)
        Text(title, Modifier.padding(top = 14.dp), Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(detail, Modifier.padding(top = 5.dp), Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

/** Everything a card on Home would play, for when its cover is tapped and not its button. */
@Composable
fun StationPage(
    title: String,
    subtitle: String,
    picture: String?,
    /** Null until the first of them are here. */
    songs: List<Song>?,
    /** Set while more may still come. */
    waiting: Boolean,
    current: Song?,
    isPlaying: Boolean,
    contentPadding: PaddingValues,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSong: (Int) -> Unit,
    onSongMenu: (Song) -> Unit,
    onRetry: () -> Unit,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())) {
    item(key = "top") {
        PageTop(title, subtitle, if (songs.isNullOrEmpty()) "" else stringResource(Res.string.card_songs_format, songs.size.toString()), picture ?: songs?.firstOrNull()?.thumbnailUrl, 360.dp, Icons.Rounded.MusicNote) {
            if (!songs.isNullOrEmpty()) PlayBlocks(onPlay, onShuffle)
        }
    }
    itemsIndexed(songs.orEmpty(), key = { _, song -> song.videoId }) { i, song ->
        SongRow(song, { onSong(i) }, onLongPress = { onSongMenu(song) }, isCurrent = song.videoId == current?.videoId, isPlaying = isPlaying && song.videoId == current?.videoId, searchPlayingStyle = true)
    }
    if (waiting) item(key = "more") { Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(34.dp), LocalTint.current.accent, 4.dp) } }
    else if (songs.isNullOrEmpty()) item(key = "none") { MessageState(stringResource(Res.string.station_none), actionLabel = stringResource(Res.string.retry), onAction = onRetry) }
}
