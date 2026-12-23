package com.music.bitchord.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.music.velvet.ui.Flip

/** The app's switch under the name the older pages call it by. */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Flip(checked, onCheckedChange, modifier, enabled)
