package com.music.bitchord.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.music.velvet.ui.press

/** Opened with a tap, its menu with a hold. Gives a little under the finger. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.longPressMenuClickable(onClick: () -> Unit, onLongClick: (() -> Unit)?, enabled: Boolean = true): Modifier {
    val source = remember { MutableInteractionSource() }
    return press(source, .97f).combinedClickable(source, null, enabled = enabled, onClick = onClick, onLongClick = onLongClick)
}
