package com.music.velvet.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.UiState
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.explore
import com.music.bitchord.sharedui.resources.search
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.screens.ExploreSkeletonRows
import com.music.bitchord.ui.screens.MoodGenreRow
import org.jetbrains.compose.resources.stringResource

/** Search's name, over its field. [SearchScreen][com.music.bitchord.ui.screens.SearchScreen] does the rest. */
@Composable
fun SearchHeading() = Text(
    stringResource(Res.string.search), Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 14.dp), Color.White,
    style = MaterialTheme.typography.displayLarge, maxLines = 1,
)

/** Where to look before anything is searched for. Says nothing if it can't be loaded: the field above still works. */
fun LazyListScope.browse(state: UiState<List<MoodGenreSection>>, columns: Int, onClick: (MoodGenre) -> Unit) {
    if (state is UiState.Error) return
    item(key = "browse:title") {
        Spacer(Modifier.height(20.dp))
        RowTitle(stringResource(Res.string.explore))
    }
    if (state !is UiState.Success) return item(key = "browse:waiting") { ExploreSkeletonRows(columns) }
    val tiles = state.data.flatMap { it.items }.distinctBy { it.browseId to it.params }.chunked(columns)
    items(tiles, key = { "browse:${it.first().browseId}|${it.first().params}" }) { MoodGenreRow(it, columns, onClick) }
}

/** The two places a search can look, or anything else picked from a few. */
@Composable
fun Choices(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, label -> Pill(label, index == selected) { onSelect(index) } }
    }
}
