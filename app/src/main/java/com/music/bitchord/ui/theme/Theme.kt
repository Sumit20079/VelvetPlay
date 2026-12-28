package com.music.bitchord.ui.theme

import androidx.compose.ui.platform.LocalContext
import com.music.velvet.DataMeter
import androidx.compose.runtime.LaunchedEffect
import com.music.velvet.ui.Style
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.music.bitchord.R
import com.music.velvet.ui.LocalTint
import com.music.velvet.ui.NowCover
import com.music.velvet.ui.face
import com.music.velvet.ui.colorScheme
import com.music.velvet.ui.rememberTint
import com.music.velvet.ui.velvetType

// A signature red, kept for the spots (Replay's rank badge) that want that
// specific red whatever is playing.
val AccentRed = Color(0xFFFA2D48)

/** Vazirmatn for Persian UI, whose script [anek] has no letters for. */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.W400),
    Font(R.font.vazirmatn_medium, FontWeight.W500),
    Font(R.font.vazirmatn_semibold, FontWeight.W600),
    Font(R.font.vazirmatn_bold, FontWeight.W700),
    Font(R.font.vazirmatn_extrabold, FontWeight.W800),
)

/** The app in the colours of the cover that is playing. Always dark: a light page would leave the covers nothing to glow against. */
@Composable
fun BitChordTheme(content: @Composable () -> Unit) {
    val isPersian = LocalConfiguration.current.locales.get(0)?.language == "fa"
    val context = LocalContext.current
    LaunchedEffect(Unit) { while (true) { Style.clock(java.time.LocalTime.now().hour); DataMeter.sample(context); delay(20_000) } }
    val tint = rememberTint(NowCover.url)
    CompositionLocalProvider(LocalTint provides tint) {
        MaterialTheme(
            colorScheme = tint.colorScheme(),
            // Persian letters join, so nothing may be set tight or open.
            typography = if (isPersian) velvetType(Vazirmatn, spaced = false) else velvetType(face(), scale = Style.lettering.size),
            content = content,
        )
    }
}

/**
 * Draws the status and navigation bar glyphs dark or light.
 *
 * `enableEdgeToEdge()` decides this from the *system* dark-mode setting, which
 * is the wrong input the moment the in-app theme disagrees with it: Light theme
 * on a phone in dark mode left white icons on a white bar, invisible. The bars
 * have to follow the content the app is actually painting. The player supplies
 * its own stable light-icon value and paints contrast behind it; every other
 * surface follows the theme. Hence a parameter rather than reading it here.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

