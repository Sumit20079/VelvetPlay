package com.music.velvet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.mixes_none
import com.music.bitchord.sharedui.resources.mixes_yours
import com.music.bitchord.sharedui.resources.retry
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.screens.groupMixes
import org.jetbrains.compose.resources.stringResource

/** The stations YouTube makes for the listener: the named ones to hand, their own as posters, then a row for each mood. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Radio(
    title: String,
    state: UiState<List<KeyedMix>>,
    signedIn: Boolean,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
) {
    val mixes = remember(state) { (state as? UiState.Success)?.data?.let(::groupMixes) }
    PullToRefresh(refreshing, onRefresh, pullState) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = (maxWidth / 190.dp).toInt().coerceIn(2, 4)
            LazyColumn(Modifier.fillMaxSize(), listState, contentPadding) {
                item(key = "title") { PageName(title) }
                // They are made from an account's listening: signed out there is only the way in.
                if (!signedIn) return@LazyColumn item(key = "sign-in") { SignInTile(onSignIn) }
                when (state) {
                    is UiState.Loading -> items(3) { ShelfWaiting() }
                    is UiState.Error -> item(key = "error") { MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry) }
                    is UiState.Success -> {
                        if (mixes == null || mixes.isEmpty) return@LazyColumn item(key = "empty") { MessageState(stringResource(Res.string.mixes_none)) }
                        items(mixes.stations.chunked(columns), key = { "station:" + it.first().title }) { line ->
                            Row(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                                line.forEach { Station(it, Modifier.weight(1f), { onItemClick(it) }) { onItemLongPress(it) } }
                                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        if (mixes.yours.isNotEmpty()) item(key = "yours") {
                            Posters(HomeShelf(stringResource(Res.string.mixes_yours), mixes.yours), onItemClick, onItemLongPress, { false })
                        }
                        items(mixes.moods, key = { "mood:" + it.key }) { mood ->
                            Cards(HomeShelf(mood.name, mood.items), onItemClick, onItemLongPress, { false }, { false }, width = 172.dp, ratio = 1f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Station(item: ShelfItem, modifier: Modifier, onClick: () -> Unit, onLongPress: () -> Unit) = Row(
    modifier.longPressMenuClickable(onClick, onLongPress).clip(RoundedCornerShape(26.dp)).background(LocalTint.current.lift.copy(alpha = .6f)).height(80.dp).padding(9.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Cover(item.thumbnailUrl, 240, Modifier.size(62.dp), RoundedCornerShape(19.dp))
    Column(Modifier.fillMaxWidth().padding(start = 11.dp, end = 4.dp)) {
        Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
