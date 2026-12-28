package com.music.velvet.ui

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import com.music.velvet.source
import com.music.bitchord.sharedui.resources.recap
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.AutoAwesome
import com.music.bitchord.sharedui.resources.mini
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import com.music.bitchord.data.model.artworkAt
import com.music.velvet.Smart
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.HomeChip
import com.music.bitchord.data.model.HomeLayout
import com.music.bitchord.data.model.HomeSectionPref
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.arrange
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.find_your_mood
import com.music.bitchord.sharedui.resources.home_chip_empty
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.retry
import com.music.bitchord.sharedui.resources.show_all
import com.music.bitchord.sharedui.resources.sign_in_with_google
import com.music.bitchord.sharedui.resources.sign_in_youtube_music
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.RowMoreButton
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.screens.ReplayYearBadge
import com.music.bitchord.ui.screens.cardText
import com.music.bitchord.ui.screens.localizeShelfTitle
import com.music.bitchord.ui.screens.playingItemMatcher
import com.music.bitchord.ui.screens.titleRes
import org.jetbrains.compose.resources.stringResource

private const val RECENTS = "Recents"

/** Room for a cover's name under it, where it stands apart from the page. */
private val HERO_WORDS = 176.dp

/** Space between one row of Home and the next. */
private val ROW_GAP = 34.dp

/**
 * Home. Opens on one thing to play, as big as the phone allows, and every row
 * under it has a shape of its own, so the page is told apart by looking and
 * not by reading its headings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    /** The tapped item, and the name of the row it was in. */
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onLoadMore: () -> Unit,
    loadingMore: Boolean,
    currentSong: Song?,
    isPlaying: Boolean,
    /** Null while they are being worked out, or when they are switched off. */
    topPicks: List<TopPick>?,
    listenerName: String?,
    /** A card's cover was tapped: its page. The words are its title and the line under it. */
    onTopPickClick: (TopPick, String, String) -> Unit,
    onTopPickLongPress: (TopPick) -> Unit,
    /** Null leaves the moods out. */
    onMoodClick: ((TopPickMood, String) -> Unit)?,
    onMoodsShowAll: () -> Unit,
    /** The heading of the row of songs never played before, which gets a tile of its own. */
    newToYou: String,
    radioLabel: String,
    onRadio: () -> Unit,
    replayYear: ReplayYearBadge? = null,
    chips: List<HomeChip> = emptyList(),
    selectedChip: HomeChip? = null,
    /** Null leaves the chips out. */
    onChipSelect: ((HomeChip?) -> Unit)? = null,
    layout: HomeLayout = HomeLayout.Default,
    /** Set while nothing played is being remembered. */
    onPrivateOff: (() -> Unit)? = null,
    /** Songs for the weather, which lead the page while they fit it. */
    sky: SkyCard? = null,
    onSky: (SkyCard) -> Unit = {},
    /** The month that can be looked back on, if one is ready. */
    month: String? = null,
    onMonth: () -> Unit = {},
    /** A card's play button. Pressed while its own music plays, it pauses it. */
    onTopPickPlay: (TopPick, String, String) -> Unit = onTopPickClick,
    onItemPlay: (ShelfItem, String) -> Unit = onItemClick,
    onSkyPlay: (SkyCard) -> Unit = onSky,
    /** The [source] of the card whose music is on its way. */
    starting: String? = null,
) {
    val chipFeed = selectedChip != null
    val shelves = (state as? UiState.Success)?.data.orEmpty()
    Arrives(ready = state is UiState.Success) { PullToRefresh(refreshing, onRefresh, pullState) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = if (chipFeed) contentPadding.calculateTopPadding() else 0.dp,
                bottom = contentPadding.calculateBottomPadding() + 12.dp,
            ),
        ) {
            if (!chipFeed) {
                item(key = "hero") {
                    val picks = topPicks.takeIf { layout.isVisible(HomeLayout.TOP_PICKS) }
                    Box {
                        Hero(
                            cards = listOfNotNull(sky?.takeIf { it.songs.isNotEmpty() }?.let { card -> HeroCard(null, card.now(), card.title(), card.songs.map { it.artist.substringBefore(",") }.distinct().take(3).joinToString(", "), card.songs.mapNotNull { it.thumbnailUrl }.distinct().take(3), SKY, { onSky(card) }, {}, { onSkyPlay(card) }) }) +
                                heroCards(picks, shelves, listenerName, onTopPickClick, onTopPickLongPress, onItemClick, onItemLongPress, onTopPickPlay, onItemPlay),
                            starting = starting,
                            current = currentSong,
                            isPlaying = isPlaying,
                            waiting = state is UiState.Loading || topPicks == null,
                        )
                        if (onPrivateOff != null) PrivateStrip(Modifier.padding(start = 12.dp, end = 12.dp, top = contentPadding.calculateTopPadding()), onPrivateOff)
                    }
                }
            }
            item(key = "ways") {
                Sideways {
                    Row(
                        Modifier.padding(top = 18.dp).horizontalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER),
                        Arrangement.spacedBy(8.dp),
                        Alignment.CenterVertically,
                    ) {
                        if (!chipFeed) Pill(radioLabel, icon = Icons.Rounded.Radio, onClick = onRadio)
                        if (month != null && !chipFeed) Pill(stringResource(Res.string.mini, month), true, Icons.Rounded.AutoAwesome, onMonth)
                        replayYear?.takeUnless { chipFeed }?.let { Pill(stringResource(Res.string.recap, (it.year % 100).toString().padStart(2, '0')), icon = Icons.Rounded.BarChart, onClick = it.onOpen) }
                        if (onChipSelect != null) chips.forEach { chip ->
                            val on = chip == selectedChip
                            Pill(chip.title, on = on) { onChipSelect(chip.takeUnless { on }) }
                        }
                    }
                }
            }
            // Before the rest, where its button is clear of the bar at the foot of the page.
            if (state is UiState.Error) item(key = "trouble") {
                MessageState(state.message, Modifier.padding(top = 18.dp), stringResource(Res.string.retry), onRetry, gap = 0.dp)
            }
            if (!signedIn && !chipFeed) item(key = "sign-in") { SignInTile(onSignIn) }
            when (state) {
                is UiState.Loading -> items(3) { ShelfWaiting() }
                is UiState.Error -> Unit
                is UiState.Success -> {
                    if (chipFeed && shelves.isEmpty()) item { MessageState(stringResource(Res.string.home_chip_empty)) }
                    rows(
                        shelves, if (chipFeed) HomeLayout.Default else layout, newToYou, currentSong, isPlaying,
                        onItemClick, onItemLongPress, onMoodClick.takeUnless { chipFeed }, onMoodsShowAll,
                    )
                    if (loadingMore) item(key = "more") { ShelfWaiting() }
                }
            }
        }
    } }
    if (state is UiState.Success) {
        val loadMore by rememberUpdatedState(onLoadMore)
        // Asked again whenever a page lands, as one that adds a single row can leave the end still in view.
        LaunchedEffect(listState, loadingMore) {
            snapshotFlow { listState.layoutInfo.let { (it.visibleItemsInfo.lastOrNull()?.index ?: -1) to it.totalItemsCount } }
                .collect { (last, total) -> if (!loadingMore && total > 0 && last >= total - 3) loadMore() }
        }
    }
}

/** The rows in the listener's own order. A row the layout has never seen goes last, where the feed had it. */
private fun LazyListScope.rows(
    shelves: List<HomeShelf>,
    layout: HomeLayout,
    newToYou: String,
    currentSong: Song?,
    isPlaying: Boolean,
    onItemClick: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onMoodClick: ((TopPickMood, String) -> Unit)?,
    onMoodsShowAll: () -> Unit,
) {
    fun key(shelf: HomeShelf) = HomeLayout.keyForShelf(shelf.title, RECENTS)
    val byKey = shelves.filter { it.items.isNotEmpty() }.distinctBy(::key).associateBy(::key)
    val moods = HomeSectionPref(HomeLayout.FIND_YOUR_MOOD, "")
    val natural = byKey.map { (key, shelf) -> HomeSectionPref(key, shelf.title) }.toMutableList()
    if (onMoodClick != null) natural.add(minOf(2, natural.size), moods)
    var cards = 0
    layout.arrange(natural).forEachIndexed { order, section ->
        if (section.key == HomeLayout.FIND_YOUR_MOOD) {
            if (onMoodClick != null) item(key = section.key) { Box(Modifier.arrives(order)) { Moods(onMoodClick, onMoodsShowAll) } }
            return@forEachIndexed
        }
        val shelf = byKey[section.key] ?: return@forEachIndexed
        // Every other row of covers is posters, so two of them never look like one.
        val posters = shelf.layout == ShelfLayout.CARDS && cards++ % 2 == 1
        item(key = section.key) { Box(Modifier.arrives(order)) {
            val current = shelf.items.playingItemMatcher(currentSong)
            val open: (ShelfItem) -> Unit = { onItemClick(it, shelf.title) }
            val playing: (ShelfItem) -> Boolean = { isPlaying && current(it) }
            // Only the playlists that fill themselves have a page behind their row.
            val more = shelf.moreBrowseId?.takeIf { Smart.ofId(it) != null }?.let { id -> { onItemClick(ShelfItem(shelf.title, "", null, null, id), shelf.title) } }
            when {
                shelf.title == newToYou -> NewToYou(shelf, open, onItemLongPress)
                shelf.title.equals(RECENTS, ignoreCase = true) -> Mosaic(shelf, open, onItemLongPress, current, playing)
                shelf.layout == ShelfLayout.LIST -> Stacks(shelf, open, onItemLongPress, current, playing)
                shelf.layout == ShelfLayout.VIDEO -> Cards(shelf, open, onItemLongPress, current, playing, width = 284.dp, ratio = 16f / 9f)
                posters -> Posters(shelf, open, onItemLongPress, playing, more)
                else -> Cards(shelf, open, onItemLongPress, current, playing, width = 172.dp, ratio = 1f, more)
            }
        } }
    }
}

// ---- The top of the page ----

private class HeroCard(
    val opens: String?,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val images: List<String>,
    /** What the music it starts is marked as coming from. */
    val source: String?,
    val onClick: () -> Unit,
    val onLongPress: () -> Unit,
    val onPlay: () -> Unit,
)

/** What songs for the weather are marked as coming from. */
const val SKY = "velvet:sky"

/** What there is to lead with: the picks made for this listener, or the feed's first row before there are any. */
@Composable
private fun heroCards(
    picks: List<TopPick>?,
    shelves: List<HomeShelf>,
    listenerName: String?,
    onPick: (TopPick, String, String) -> Unit,
    onPickLongPress: (TopPick) -> Unit,
    onItem: (ShelfItem, String) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onPickPlay: (TopPick, String, String) -> Unit,
    onItemPlay: (ShelfItem, String) -> Unit,
): List<HeroCard> {
    if (!picks.isNullOrEmpty()) {
        return picks.map { pick ->
            val text = cardText(pick, listenerName)
            HeroCard(null, text.eyebrow, text.title, text.subtitle, pick.images, pick.source, { onPick(pick, text.title, text.subtitle.ifBlank { text.eyebrow }) }, { onPickLongPress(pick) }, { onPickPlay(pick, text.title, text.subtitle.ifBlank { text.eyebrow }) })
        }
    }
    val first = shelves.firstOrNull { it.items.isNotEmpty() } ?: return emptyList()
    val name = localizeShelfTitle(first.title)
    return first.items.take(5).map { item ->
        HeroCard(item.browseId, name, item.title, item.subtitle, listOfNotNull(item.thumbnailUrl), item.browseId ?: item.videoId, { onItem(item, first.title) }, { onItemLongPress(item) }, { onItemPlay(item, first.title) })
    }
}

@Composable
private fun Hero(cards: List<HeroCard>, waiting: Boolean, starting: String?, current: Song?, isPlaying: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_PAGE
        val height = if (wide) 400.dp else (maxWidth * 1.3f).coerceAtMost(560.dp)
        if (cards.isEmpty()) {
            Scene("velvet", Modifier.fillMaxWidth().height(if (waiting) height else 150.dp).melt())
            return@BoxWithConstraints
        }
        val pager = rememberPagerState { cards.size }
        Sideways { HorizontalPager(pager, Modifier.height(height), key = { it }) { page ->
            val card = cards[page]
            HeroPage(card, wide, card.source != null && card.source == starting, isPlaying && card.source != null && (card.source == current?.playbackSourceId || card.source == current?.videoId))
        } }
        if (cards.size > 1) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(horizontal = PAGE_GUTTER).height(4.dp),
                Arrangement.spacedBy(5.dp),
            ) {
                repeat(cards.size) { index ->
                    val on = pager.currentPage == index
                    Spacer(
                        Modifier.size(if (on) 26.dp else 8.dp, 4.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (on) LocalTint.current.accent else Color.White.copy(alpha = .28f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPage(card: HeroCard, wide: Boolean, starting: Boolean, playing: Boolean) {
    val tint = LocalTint.current
    val art = card.images.firstOrNull()
    val spot = remember { Spot() }
    // On a black page there is no colour for the cover to melt into: it stands on it as a card.
    val apart = Style.worn == Shade.BLACK
    val shape = if (apart) RoundedCornerShape(40.dp) else RectangleShape
    Box(Modifier.fillMaxSize().spot(spot).opens(card.opens, spot, 0.dp, art.artworkAt(1080)).longPressMenuClickable(card.onClick, card.onLongPress)) {
        val place = if (wide) Modifier.align(Alignment.TopEnd).fillMaxHeight().aspectRatio(1.5f).underBar(art).melt(.55f, beside = true) else if (apart) Modifier.fillMaxSize().statusBarsPadding().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 8.dp, bottom = HERO_WORDS) else Modifier.fillMaxSize().underBar(art).melt(.4f)
        if (art == null) Scene(card.title, place.clip(shape)) else Cover(art, 1080, place, if (wide) RectangleShape else shape)
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 24.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                if (card.images.size > 1) {
                    Row(Modifier.padding(bottom = 12.dp)) {
                        card.images.drop(1).take(2).forEachIndexed { index, image ->
                            Cover(
                                image, 160,
                                Modifier.offset(x = (-10 * index).dp).size(52.dp)
                                    .border(3.dp, tint.deep, RoundedCornerShape(19.dp)).padding(3.dp),
                                RoundedCornerShape(16.dp),
                            )
                        }
                    }
                }
                Text(card.eyebrow, color = tint.accent, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    card.title,
                    Modifier.padding(top = 3.dp),
                    Color.White,
                    style = MaterialTheme.typography.displayMedium.roomFor(card.title),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.subtitle.isNotBlank()) {
                    Text(
                        card.subtitle,
                        Modifier.padding(top = 5.dp),
                        Color.White.copy(alpha = .76f),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            StartButton(starting, playing, card.onPlay)
        }
    }
}

/** Something to look at where there is no picture: a sun or a moon over hills, peaks or the sea. Which, and when, [seed] decides. */
@Composable
fun Scene(seed: String, modifier: Modifier = Modifier) {
    Spacer(modifier.drawWithCache {
        val dice = Random(seed.hashCode())
        val hue = dice.nextInt(360)
        fun shade(turn: Int, strength: Float, light: Float) = Color.hsl(((hue + turn + 360) % 360).toFloat(), strength, light)
        val (w, h) = size
        val land = dice.nextInt(3)
        val sun = Offset(w * (.3f + dice.nextFloat() * .4f), h * .36f)
        val radius = size.minDimension * (.2f + dice.nextFloat() * .06f)
        val sky = Brush.verticalGradient(listOf(shade(-14, .46f, .17f), shade(16, .5f, .44f)), endY = h * .62f)
        val glowing = shade(34, .78f, .8f)
        // From the far one, palest, to the near one, darkest.
        val ridges = List(if (land == SEA) 1 else 4) { row ->
            val base = h * (.5f + row * .13f)
            val tall = h * (.075f - row * .006f)
            val waves = 1.3f + dice.nextFloat() + row * .35f
            val from = dice.nextFloat() * 6f
            Path().apply {
                moveTo(0f, h)
                for (step in 0..RIDGE_STEPS) {
                    val x = step.toFloat() / RIDGE_STEPS
                    val at = from + x * waves * 6.283f
                    val rise = when (land) {
                        SEA -> 0f
                        PEAKS -> 1.5f * (1f - abs((at / 3.1416f) % 2f - 1f)) + .4f * abs(sin(at * 2.7f)) - .5f
                        else -> sin(at) + .45f * sin(at * 2.3f + row)
                    }
                    lineTo(w * x, base - tall * rise)
                }
                lineTo(w, h)
                close()
            } to if (land == SEA) shade(-6, .48f, .2f) else shade(-row * 5, .42f, .34f - row * .075f)
        }
        val glints = List(if (land == SEA) 9 else 0) { row ->
            val wide = radius * (1.9f - row * .16f) * (.55f + dice.nextFloat() * .45f)
            Offset(sun.x + (dice.nextFloat() - .5f) * radius * .5f, h * (.53f + row * .05f)) to wide
        }
        onDrawBehind {
            drawRect(sky)
            drawCircle(glowing, radius, sun)
            for ((path, colour) in ridges) drawPath(path, colour)
            for ((at, wide) in glints) drawLine(glowing.copy(alpha = .55f), at - Offset(wide / 2, 0f), at + Offset(wide / 2, 0f), h * .008f, StrokeCap.Round)
        }
    })
}

private const val PEAKS = 1
private const val SEA = 2
private const val RIDGE_STEPS = 72

@Composable
fun Pill(label: String, on: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    val tint = LocalTint.current
    val ink = if (on) tint.deep else Color.White
    Row(
        Modifier.tap(onClick = onClick).raised(RoundedCornerShape(18.dp), if (on) tint.accent else Color.White.copy(alpha = .11f))
            .height(44.dp).padding(horizontal = 17.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), if (on) ink else tint.accent)
        Text(label, color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

@Composable
internal fun SignInTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = LocalTint.current
    Row(
        modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 18.dp).fillMaxWidth().tap(onClick = onClick)
            .clip(RoundedCornerShape(28.dp)).background(tint.accent).padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.sign_in_youtube_music), color = tint.deep, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(Res.string.sign_in_with_google), color = tint.deep.copy(alpha = .72f), style = MaterialTheme.typography.titleSmall)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(30.dp), tint.deep)
    }
}

// ---- The rows ----

@Composable
fun RowTitle(title: String, onShowAll: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onShowAll == null) Modifier else Modifier.tap(stringResource(Res.string.show_all), onClick = onShowAll))
            .padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            localizeShelfTitle(title), Modifier.weight(1f, fill = false), Color.White,
            style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (onShowAll != null) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(Res.string.show_all), Modifier.padding(start = 8.dp).size(23.dp), LocalTint.current.accent)
        }
    }
}

/** Songs the listener hasn't met: the first one put forward whole, the rest standing behind it. */
@Composable
private fun NewToYou(shelf: HomeShelf, onClick: (ShelfItem) -> Unit, onLongPress: (ShelfItem) -> Unit) {
    val tint = LocalTint.current
    val lead = shelf.items.first()
    Column(
        Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = ROW_GAP).fillMaxWidth()
            .clip(RoundedCornerShape(34.dp)).background(tint.lift.copy(alpha = .62f)).padding(vertical = 18.dp),
    ) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Text(shelf.title, color = Color.White, style = MaterialTheme.typography.headlineMedium)
            if (shelf.subtitle.isNotBlank()) {
                Text(shelf.subtitle, color = Color.White.copy(alpha = .74f), style = MaterialTheme.typography.bodyMedium)
            }
            Row(
                Modifier.padding(top = 15.dp).fillMaxWidth().longPressMenuClickable({ onClick(lead) }, { onLongPress(lead) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(lead.thumbnailUrl, 320, Modifier.size(92.dp), RoundedCornerShape(26.dp))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(lead.title, color = Color.White, style = MaterialTheme.typography.titleLarge.roomFor(lead.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(lead.subtitle, color = tint.accent, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BlockButton(Icons.Rounded.PlayArrow, stringResource(Res.string.play), { onClick(lead) }, Modifier.size(54.dp), tint.accent, tint.deep, 32.dp)
            }
        }
        if (shelf.items.size > 1) {
            SideRow(
                Modifier.padding(top = 14.dp),
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                items(shelf.items.drop(1)) { item ->
                    Cover(item.thumbnailUrl, 240, Modifier.size(66.dp).longPressMenuClickable({ onClick(item) }, { onLongPress(item) }), RoundedCornerShape(20.dp))
                }
            }
        }
    }
}

/** What was played last, as one picture: the latest large, the ones before it round it. */
@Composable
private fun Mosaic(
    shelf: HomeShelf,
    onClick: (ShelfItem) -> Unit,
    onLongPress: (ShelfItem) -> Unit,
    current: (ShelfItem) -> Boolean,
    playing: (ShelfItem) -> Boolean,
) {
    Column(Modifier.padding(top = ROW_GAP)) {
        RowTitle(shelf.title)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 8.dp
            val width = (maxWidth - PAGE_GUTTER * 2).coerceAtMost(520.dp)
            val small = (width - gap * 2) / 3
            val pages = remember(shelf.items) { shelf.items.chunked(6) }
            Sideways {
                HorizontalPager(
                    rememberPagerState { pages.size },
                    contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                    pageSize = PageSize.Fixed(width),
                    pageSpacing = gap,
                    verticalAlignment = Alignment.Top,
                ) { page ->
                    val items = pages[page]
                    @Composable
                    fun Tile(index: Int, size: Dp) {
                        val item = items.getOrNull(index)
                        if (item == null) Spacer(Modifier.size(size)) else MosaicTile(item, size, onClick, onLongPress, current(item), playing(item))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            Tile(0, small * 2 + gap)
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) { Tile(1, small); Tile(2, small) }
                        }
                        if (items.size > 3) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { for (i in 3..5) Tile(i, small) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MosaicTile(item: ShelfItem, size: Dp, onClick: (ShelfItem) -> Unit, onLongPress: (ShelfItem) -> Unit, current: Boolean, playing: Boolean) {
    val large = size > 160.dp
    val shape = RoundedCornerShape(if (large) 30.dp else 22.dp)
    val spot = remember { Spot() }
    Box(
        Modifier.size(size).spot(spot).opens(item.browseId, spot, if (large) 30.dp else 22.dp, item.thumbnailUrl.artworkAt(if (large) 720 else 320))
            .longPressMenuClickable({ onClick(item) }, { onLongPress(item) }).clip(shape)
            .then(if (current) Modifier.border(3.dp, LocalTint.current.accent, shape) else Modifier),
    ) {
        Cover(item.thumbnailUrl, if (large) 720 else 320, Modifier.fillMaxSize(), RectangleShape)
        Shade()
        Text(
            item.title,
            Modifier.align(Alignment.BottomStart).padding(horizontal = if (large) 16.dp else 10.dp, vertical = if (large) 13.dp else 8.dp),
            Color.White,
            style = if (large) MaterialTheme.typography.headlineSmall.roomFor(item.title) else MaterialTheme.typography.labelLarge,
            maxLines = if (large) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (playing) SearchPlayingBars(Modifier.align(Alignment.TopEnd).padding(12.dp))
    }
}

/** Dark at the foot of a cover, for the name written on it. */
@Composable
private fun Shade() = Spacer(
    Modifier.fillMaxSize().background(Brush.verticalGradient(.42f to Color.Transparent, 1f to Color.Black.copy(alpha = .78f))),
)

/** Songs to pick from by name, three to a column, each on a block of its own. */
@Composable
private fun Stacks(
    shelf: HomeShelf,
    onClick: (ShelfItem) -> Unit,
    onLongPress: (ShelfItem) -> Unit,
    current: (ShelfItem) -> Boolean,
    playing: (ShelfItem) -> Boolean,
) {
    Column(Modifier.padding(top = ROW_GAP)) {
        RowTitle(shelf.title)
        BoxWithConstraints {
            val width = ((maxWidth - PAGE_GUTTER * 2) * .9f).coerceAtMost(380.dp)
            SideRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shelf.items.chunked(3)) { column ->
                    Column(Modifier.width(width), Arrangement.spacedBy(8.dp)) {
                        column.forEach { item -> SongBlock(item, current(item), playing(item), { onClick(item) }, { onLongPress(item) }) }
                    }
                }
            }
        }
    }
}

@Composable
fun SongBlock(item: ShelfItem, current: Boolean, playing: Boolean, onClick: () -> Unit, onLongPress: () -> Unit) {
    val tint = LocalTint.current
    Row(
        Modifier.fillMaxWidth().longPressMenuClickable(onClick, onLongPress).clip(RoundedCornerShape(24.dp))
            .background(if (current) tint.accent.copy(alpha = .2f) else Color.White.copy(alpha = .07f))
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Cover(item.thumbnailUrl, 200, Modifier.size(56.dp), RoundedCornerShape(17.dp))
            if (playing) SearchPlayingBars()
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.title, color = if (current) tint.accent else Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle, color = Color.White.copy(alpha = .66f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        RowMoreButton(onLongPress, tint = Color.White.copy(alpha = .66f))
    }
}

@Composable
internal fun Cards(
    shelf: HomeShelf,
    onClick: (ShelfItem) -> Unit,
    onLongPress: (ShelfItem) -> Unit,
    current: (ShelfItem) -> Boolean,
    playing: (ShelfItem) -> Boolean,
    width: Dp,
    ratio: Float,
    onShowAll: (() -> Unit)? = null,
) {
    Column(Modifier.padding(top = ROW_GAP)) {
        RowTitle(shelf.title, onShowAll)
        SideRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shelf.items) { item -> CoverCard(item, Modifier.width(width), ratio, current(item), playing(item), { onClick(item) }) { onLongPress(item) } }
        }
    }
}

/** A cover with its name under it. */
@Composable
fun CoverCard(
    item: ShelfItem,
    modifier: Modifier,
    ratio: Float = 1f,
    current: Boolean = false,
    playing: Boolean = false,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val spot = remember { Spot() }
    Column(modifier.opens(item.browseId, spot, 28.dp, item.thumbnailUrl.artworkAt(544)).longPressMenuClickable(onClick, onLongPress)) {
        Box(contentAlignment = Alignment.Center) {
            Cover(item.thumbnailUrl, 544, Modifier.spot(spot).fillMaxWidth().aspectRatio(ratio), RoundedCornerShape(28.dp))
            if (playing) SearchPlayingBars()
        }
        Text(
            item.title, Modifier.padding(start = 4.dp, top = 9.dp), if (current) LocalTint.current.accent else Color.White,
            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
            Text(item.subtitle, Modifier.padding(start = 4.dp), Color.White.copy(alpha = .64f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun Posters(shelf: HomeShelf, onClick: (ShelfItem) -> Unit, onLongPress: (ShelfItem) -> Unit, playing: (ShelfItem) -> Boolean, onShowAll: (() -> Unit)? = null) {
    Column(Modifier.padding(top = ROW_GAP)) {
        RowTitle(shelf.title, onShowAll)
        SideRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shelf.items) { item ->
                val spot = remember { Spot() }
                Box(Modifier.size(214.dp, 272.dp).spot(spot).opens(item.browseId, spot, 34.dp, item.thumbnailUrl.artworkAt(720)).longPressMenuClickable({ onClick(item) }, { onLongPress(item) }).clip(RoundedCornerShape(34.dp))) {
                    Cover(item.thumbnailUrl, 720, Modifier.fillMaxSize(), RectangleShape)
                    Shade()
                    Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Text(item.title, color = Color.White, style = MaterialTheme.typography.headlineSmall.roomFor(item.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (item.subtitle.isNotBlank()) {
                            Text(item.subtitle, color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (playing(item)) SearchPlayingBars(Modifier.align(Alignment.TopEnd).padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Moods(onClick: (TopPickMood, String) -> Unit, onShowAll: () -> Unit) {
    Column(Modifier.padding(top = ROW_GAP)) {
        RowTitle(stringResource(Res.string.find_your_mood), onShowAll)
        Sideways {
            Column(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = PAGE_GUTTER),
                Arrangement.spacedBy(8.dp),
            ) {
                TopPickMood.entries.partition { it.ordinal % 2 == 0 }.toList().forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { mood ->
                            val name = stringResource(mood.titleRes())
                            Box(
                                Modifier.tap { onClick(mood, name) }.clip(RoundedCornerShape(22.dp))
                                    .background(Color.hsl(mood.ordinal * 137.5f % 360f, .42f, .36f)).height(56.dp).padding(horizontal = 20.dp),
                                Alignment.Center,
                            ) { Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}

/** Holds a row's place until it is here. Still: a page that shimmers all over is busier than the wait is long. */
@Composable
internal fun ShelfWaiting() {
    val fill = Color.White.copy(alpha = .06f)
    Column(Modifier.padding(start = PAGE_GUTTER, top = ROW_GAP)) {
        Spacer(Modifier.size(168.dp, 24.dp).clip(RoundedCornerShape(12.dp)).background(fill))
        Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(12.dp)) {
            repeat(2) { Spacer(Modifier.size(172.dp).clip(RoundedCornerShape(28.dp)).background(fill)) }
            Spacer(Modifier.weight(1f).height(172.dp).clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)).background(fill))
        }
    }
}
