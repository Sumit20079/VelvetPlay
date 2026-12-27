package com.music.velvet.ui

import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.sharedui.resources.own_playlists
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.import_spotify
import com.music.bitchord.sharedui.resources.library
import com.music.bitchord.sharedui.resources.new_playlist
import com.music.bitchord.sharedui.resources.on_device
import com.music.bitchord.sharedui.resources.retry
import com.music.bitchord.ui.AppUi
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.screens.LibraryLink
import com.music.bitchord.ui.screens.localizeShelfTitle
import com.music.bitchord.ui.screens.pinnedFirst
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** How far a page's own title is lifted, to stand level with the account picture rather than under it. */
internal val TITLE_LIFT = 62.dp

/**
 * The library: places to go as tiles, then everything saved as one wall of
 * covers with a filter over it, rather than a shelf for each kind.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Library(
    signedIn: Boolean,
    state: UiState<LibraryPage>,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportPlaylist: () -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    /** The places: what is on this phone, what was played. */
    links: List<LibraryLink>,
    onLinkClick: (ShelfItem) -> Unit,
    /** Albums and playlists kept on this phone whole. */
    deviceItems: List<ShelfItem>,
    /** Playlists that fill themselves. */
    ownItems: List<ShelfItem> = emptyList(),
) {
    val pinned by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val onDevice = stringResource(Res.string.on_device)
    val own = stringResource(Res.string.own_playlists)
    val shelves = remember(state, pinned, deviceItems, ownItems, onDevice) {
        val saved = (state as? UiState.Success)?.data?.shelves.orEmpty()
            .map { if (it.title == PLAYLISTS) it.pinnedFirst(pinned) else it }
        val device = HomeShelf(onDevice, deviceItems)
        (listOf(HomeShelf(own, ownItems)) + saved + device).filter { it.items.isNotEmpty() }
    }
    // By name, so a shelf that arrives or goes while the page is open doesn't move the choice.
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = filter?.takeIf { name -> shelves.any { it.title == name } }
    val wall = remember(shelves, chosen) {
        shelves.filter { chosen == null || it.title == chosen }
            .flatMap { shelf -> shelf.items.map { Hung(it, round = shelf.title == ARTISTS, pinned = it.browseId in pinned) } }
            .distinctBy { it.item.browseId ?: it.item.title }
    }
    Arrives(ready = wall.isNotEmpty()) { PullToRefresh(refreshing, onRefresh, pullState) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = (maxWidth / 190.dp).toInt().coerceIn(2, 5)
            LazyColumn(
                Modifier.fillMaxSize(),
                listState,
                PaddingValues(
                    top = (contentPadding.calculateTopPadding() - TITLE_LIFT).coerceAtLeast(12.dp),
                    bottom = contentPadding.calculateBottomPadding() + 12.dp,
                ),
            ) {
                item(key = "title") {
                    Text(
                        stringResource(Res.string.library), Modifier.padding(horizontal = PAGE_GUTTER), Color.White,
                        style = MaterialTheme.typography.displayLarge, maxLines = 1,
                    )
                }
                item(key = "places") {
                    Column(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 18.dp), Arrangement.spacedBy(8.dp)) {
                        links.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { link -> Place(link, Modifier.weight(1f)) { onLinkClick(link.item) } }
                                // An odd one out runs the whole width instead of leaving a hole.
                            }
                        }
                    }
                }
                item(key = "make") {
                    Row(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp), Arrangement.spacedBy(8.dp)) {
                        Make(Icons.Rounded.Add, stringResource(Res.string.new_playlist), Modifier.weight(1f), onNewPlaylist)
                        Make(Icons.Rounded.SaveAlt, stringResource(Res.string.import_spotify), Modifier.weight(1f), onImportPlaylist)
                    }
                }
                if (!signedIn) item(key = "sign-in") { SignInTile(onSignIn) }
                if (shelves.size > 1) {
                    item(key = "filter") {
                        Sideways {
                            Row(
                                Modifier.padding(top = 24.dp).horizontalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER),
                                Arrangement.spacedBy(8.dp),
                            ) {
                                // No "All": tapping the lit one again puts everything back.
                                shelves.forEach { shelf ->
                                    val on = shelf.title == chosen
                                    Pill(localizeShelfTitle(shelf.title), on) { filter = shelf.title.takeUnless { on } }
                                }
                            }
                        }
                    }
                }
                itemsIndexed(wall.chunked(columns), key = { index, _ -> "wall:$index" }) { index, line ->
                    Row(
                        Modifier.arrives(index).fillMaxWidth().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 18.dp).animateContentSize(),
                        Arrangement.spacedBy(12.dp),
                    ) {
                        line.forEach { Saved(it, Modifier.weight(1f), { onItemClick(it.item) }) { onItemLongPress(it.item) } }
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (signedIn) when (state) {
                    is UiState.Loading -> item { ShelfWaiting() }
                    is UiState.Error -> item { MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry) }
                    is UiState.Success -> Unit
                }
            }
        }
    } }
}

/** YouTube's own names for these two shelves, which is what they are told apart by whatever language is up. */
private const val PLAYLISTS = "Playlists"
private const val ARTISTS = "Artists"

private class Hung(val item: ShelfItem, val round: Boolean, val pinned: Boolean)

@Composable
private fun Place(link: LibraryLink, modifier: Modifier, onClick: () -> Unit) {
    val tint = LocalTint.current
    Row(
        modifier.tap(onClick = onClick).raised(RoundedCornerShape(26.dp), if (Style.worn == Shade.BLACK) Color.Transparent else tint.lift.copy(alpha = .6f)).height(74.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .12f)), Alignment.Center) {
            val logo = link.logo
            if (logo != null) Icon(painterResource(logo), null, Modifier.size(25.dp), tint.accent) else Icon(link.icon, null, Modifier.size(26.dp), tint.accent)
        }
        Text(
            link.item.title, Modifier.padding(start = 11.dp), Color.White,
            style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Make(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val tint = LocalTint.current
    Row(
        modifier.tap(onClick = onClick).raised(RoundedCornerShape(22.dp), Color.White.copy(alpha = .1f)).height(52.dp).padding(horizontal = 12.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint.accent)
        Text(label, Modifier.padding(start = 7.dp), Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Saved(hung: Hung, modifier: Modifier, onClick: () -> Unit, onLongPress: () -> Unit) {
    val item = hung.item
    val spot = remember { Spot() }
    Column(modifier.opens(item.browseId, spot, 30.dp, item.thumbnailUrl.artworkAt(544)).longPressMenuClickable(onClick, onLongPress)) {
        Box(Modifier.spot(spot)) {
            val shape = if (hung.round) CircleShape else RoundedCornerShape(30.dp)
            if (item.thumbnailUrl == null) {
                Scene(item.title, Modifier.fillMaxWidth().aspectRatio(1f).clip(shape))
            } else {
                Cover(item.thumbnailUrl, 544, Modifier.fillMaxWidth().aspectRatio(1f), shape)
            }
            if (hung.pinned) {
                Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(30.dp).clip(RoundedCornerShape(11.dp)).background(LocalTint.current.accent), Alignment.Center) {
                    Icon(Icons.Rounded.PushPin, null, Modifier.size(17.dp), LocalTint.current.deep)
                }
            }
        }
        Text(item.title, Modifier.padding(start = 4.dp, top = 9.dp), Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (item.subtitle.isNotBlank()) {
            Text(item.subtitle, Modifier.padding(start = 4.dp), Color.White.copy(alpha = .64f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
