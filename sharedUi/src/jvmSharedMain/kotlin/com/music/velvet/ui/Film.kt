package com.music.velvet.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.music.bitchord.data.model.Song

/**
 * [Look.FILM]: a picture that fills the phone, under everything else. The cover
 * is always there, so whatever moves on top of it can take its time to load.
 */
@Composable
internal fun FilmPicture(song: Song, art: String?, moving: (@Composable (Modifier) -> Unit)?, open: Boolean, modifier: Modifier = Modifier) {
    // Under the words and the queue it is only a colour in the dark.
    val shade by animateFloatAsState(if (open) 0f else .8f, tween(320), label = "film shade")
    Box(modifier.background(Color.Black)) {
        Crossfade(art to song.still(), animationSpec = tween(500), label = "film cover") { (cover, still) ->
            // A file with no picture in it gets one of our own, rather than an empty phone.
            if (cover == null && still == null) Scene(song.title, Modifier.fillMaxSize()) else Cover(cover, 1080, Modifier.fillMaxSize(), RectangleShape, still)
        }
        moving?.invoke(Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = .5f), .15f to Color.Transparent, .34f to Color.Transparent, .52f to Color.Black.copy(alpha = .4f), .74f to Color.Black.copy(alpha = .68f), 1f to Color.Black.copy(alpha = .9f)))
                if (shade > 0f) drawRect(Color.Black, alpha = shade)
            },
        )
    }
}
