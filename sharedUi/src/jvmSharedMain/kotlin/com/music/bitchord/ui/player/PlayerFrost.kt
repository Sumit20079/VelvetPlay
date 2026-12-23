package com.music.bitchord.ui.player

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import com.music.velvet.ui.LocalTint

/** What stands over the player or a page is this colour: solid, and the song's own. */
val panelColor: Color @Composable get() = lerp(LocalTint.current.mid, LocalTint.current.deep, 0.3f)

@Composable
fun Modifier.panel(shape: Shape): Modifier = clip(shape).background(panelColor)
