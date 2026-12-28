package com.music.velvet.ui

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import com.music.bitchord.ui.player.topIsLight
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.pause
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.border
import coil3.PlatformContext
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.isYouTubeThumbnailHost
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.delay
import com.music.bitchord.data.model.Song
import coil3.compose.LocalPlatformContext
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.anek_bold
import com.music.bitchord.sharedui.resources.anek_extrabold
import com.music.bitchord.sharedui.resources.anek_medium
import com.music.bitchord.sharedui.resources.anek_regular
import com.music.bitchord.sharedui.resources.anek_semibold
import com.music.bitchord.sharedui.resources.hand_regular
import com.music.bitchord.sharedui.resources.book_extrabold
import com.music.bitchord.sharedui.resources.book_semibold
import com.music.bitchord.sharedui.resources.book_regular
import com.music.bitchord.sharedui.resources.sharp_extrabold
import com.music.bitchord.sharedui.resources.sharp_semibold
import com.music.bitchord.sharedui.resources.sharp_regular
import com.music.bitchord.sharedui.resources.round_extrabold
import com.music.bitchord.sharedui.resources.round_semibold
import com.music.bitchord.sharedui.resources.round_regular
import com.music.bitchord.sharedui.resources.clean_regular
import com.music.bitchord.sharedui.resources.clean_semibold
import com.music.bitchord.sharedui.resources.clean_extrabold
import com.music.bitchord.sharedui.resources.wide_regular
import com.music.bitchord.sharedui.resources.wide_semibold
import com.music.bitchord.sharedui.resources.wide_extrabold
import com.music.bitchord.sharedui.resources.poster_regular
import com.music.bitchord.sharedui.resources.poster_semibold
import com.music.bitchord.sharedui.resources.poster_extrabold
import com.music.bitchord.sharedui.resources.elegant_regular
import com.music.bitchord.sharedui.resources.elegant_semibold
import com.music.bitchord.sharedui.resources.elegant_extrabold
import com.music.bitchord.sharedui.resources.bubble_regular
import com.music.bitchord.sharedui.resources.bubble_semibold
import com.music.bitchord.sharedui.resources.bubble_extrabold
import com.music.bitchord.sharedui.resources.script_regular
import com.music.bitchord.sharedui.resources.script_semibold
import com.music.bitchord.sharedui.resources.script_extrabold
import com.music.bitchord.sharedui.resources.type_regular
import com.music.bitchord.sharedui.resources.type_semibold
import com.music.bitchord.sharedui.resources.type_extrabold
import com.music.bitchord.sharedui.resources.pixel_regular
import com.music.bitchord.sharedui.resources.pixel_semibold
import com.music.bitchord.sharedui.resources.pixel_extrabold
import com.music.bitchord.sharedui.resources.retro_regular
import com.music.bitchord.ui.player.artworkPalette
import com.music.bitchord.ui.player.cachedArtworkPalette
import org.jetbrains.compose.resources.Font
import kotlin.math.max
import kotlin.math.min

/**
 * The four colours the whole app wears, taken from the cover that is playing:
 * [deep] is the page, [mid] its light at the top, [lift] anything raised off
 * it, and [accent] what is switched on or can be pressed.
 */
@Immutable
data class Tint(val deep: Color, val mid: Color, val lift: Color, val accent: Color)

/** Midnight green and cream, for when nothing is playing. */
val HouseTint = Tint(Color(0xFF061512), Color(0xFF0F3B33), Color(0xFF1B5247), Color(0xFFF3E3C2))

val LocalTint = staticCompositionLocalOf { HouseTint }

/** The cover the app is dressed from: set by whoever knows what is playing, read by the theme above them. */
object NowCover {
    var url by mutableStateOf<String?>(null)
}

/**
 * [colors] come most-used first. The first with real colour in it leads: judged
 * by chroma, since a cream sun counts as fully saturated and would turn the page
 * under a red sky olive.
 */
internal fun tintOf(colors: List<Color>): Tint {
    val lead = colors.firstOrNull { it.chroma() > .27f } ?: colors.maxBy { it.chroma() }
    val (h, s) = lead.hueSaturation()
    // The light on the cover, a moon or a lamp, makes a better accent than the
    // same colour again. A cover without one gets its own colour, lit.
    val light = colors.firstOrNull { it.luminance() > .5f && it.chroma() > .12f } ?: lead
    val (ah, accentS) = light.hueSaturation()
    // A black and white cover stays black and white, a neon one is calmed down.
    val c = if (s < .1f) s else s.coerceIn(.34f, .68f)
    return Tint(
        deep = Color.hsl(h, c * .8f, .065f),
        mid = Color.hsl(h, c, .235f),
        lift = Color.hsl(h, c * .8f, .3f),
        accent = Color.hsl(ah, if (accentS < .1f) accentS else accentS.coerceIn(.6f, .86f), .82f),
    )
}

/** This tint in a [shade] of dark: the page gives up its colour, and the accent keeps it only if [colour] is wanted. */
fun Tint.under(shade: Shade, colour: Boolean): Tint {
    if (shade == Shade.COVER) return this
    val ink = if (colour) accent else Color(0xFFECECEC)
    return when (shade) {
        Shade.BLACK -> Tint(Color.Black, Color.Black, Color(0xFF202020), ink)
        Shade.MIDNIGHT -> Tint(Color(0xFF08090B), Color(0xFF0E1013), Color(0xFF24262B), ink)
        Shade.CHARCOAL -> Tint(Color(0xFF121315), Color(0xFF1B1D20), Color(0xFF303338), ink)
        else -> Tint(Color(0xFF1F2226), Color(0xFF2A2E34), Color(0xFF3D4249), ink)
    }
}

private fun Color.chroma(): Float = max(red, max(green, blue)) - min(red, min(green, blue))

private fun Color.hueSaturation(): Pair<Float, Float> {
    val hi = max(red, max(green, blue))
    val lo = min(red, min(green, blue))
    val d = hi - lo
    if (d < .001f) return 0f to 0f
    val h = when (hi) {
        red -> ((green - blue) / d + 6f) % 6f
        green -> (blue - red) / d + 2f
        else -> (red - green) / d + 4f
    } * 60f
    // Weighed down near black and white, where a "saturated" colour is only noise.
    return h to d / (1f - kotlin.math.abs(hi + lo - 1f)).coerceAtLeast(.25f)
}

/** The tint of the cover at [url]. Holds the last one until the next is read, so a skip never flashes. */
@Composable
fun rememberTint(url: String?, spare: String? = null): Tint {
    // One colour chosen for everything: no cover is read at all.
    Style.hue?.let { hue -> return remember(hue, Style.worn, Style.coverAccent) { tintOf(listOf(Color.hsl(hue.toFloat(), .62f, .5f))).under(Style.worn, Style.coverAccent) } }
    val context = LocalPlatformContext.current
    var own by remember { mutableStateOf(cachedArtworkPalette(url)?.let { tintOf(it.colors) }) }
    LaunchedEffect(url, spare) {
        own = url?.let { cachedArtworkPalette(it) }?.let { tintOf(it.colors) }
        for (turn in 0..COVER_TURNS) {
            if (own != null) break
            if (turn > 0) delay(coverWait(turn))
            own = coverAt(url, spare, turn)?.let { artworkPalette(context, it) }?.let { tintOf(it.colors) }
        }
    }
    // What is worn around this, until its own is read: the house colours at the top of the app.
    val tint = own ?: LocalTint.current
    return remember(tint, Style.worn, Style.coverAccent) { tint.under(Style.worn, Style.coverAccent) }
}

/** The same, for what is drawn outside of the app's own screens. */
suspend fun readTint(context: PlatformContext, url: String?): Tint {
    Style.hue?.let { return tintOf(listOf(Color.hsl(it.toFloat(), .62f, .5f))) }
    return url?.let { cachedArtworkPalette(it) ?: artworkPalette(context, it) }?.let { tintOf(it.colors) } ?: HouseTint
}

/** Material's colours in this tint, so every page of the app wears it, not only the ones drawn here. */
fun Tint.colorScheme(): ColorScheme {
    val (h, s) = mid.hueSaturation()
    // A page darker or lighter than a cover's own takes everything raised off it along.
    val floor = (max(deep.red, max(deep.green, deep.blue)) + min(deep.red, min(deep.green, deep.blue))) / 2f - .065f
    fun grey(light: Float, sat: Float = .3f) = Color.hsl(h, min(s, sat), if (light < .5f) (light + floor).coerceIn(0f, 1f) else light)
    return darkColorScheme(
        primary = accent,
        onPrimary = deep,
        primaryContainer = lift,
        onPrimaryContainer = accent,
        secondary = accent,
        onSecondary = deep,
        background = deep,
        onBackground = grey(.97f),
        surface = grey(.1f, .4f),
        onSurface = grey(.97f),
        surfaceVariant = grey(.17f, .4f),
        onSurfaceVariant = grey(.74f, .22f),
        surfaceContainer = grey(.13f, .4f),
        surfaceContainerHigh = grey(.16f, .4f),
        surfaceContainerHighest = grey(.19f, .4f),
        outline = grey(.24f, .3f),
        outlineVariant = grey(.2f, .3f),
    )
}

/** The chosen lettering. The first is Anek: Latin, Bengali and Devanagari drawn as one family, so mixed titles sit on one line. */
@Composable
fun face(lettering: Lettering = Style.lettering): FontFamily {
    val fonts = when (lettering) {
        Lettering.VELVET -> arrayOf(
            Font(Res.font.anek_regular, FontWeight.W400), Font(Res.font.anek_medium, FontWeight.W500), Font(Res.font.anek_semibold, FontWeight.W600),
            Font(Res.font.anek_bold, FontWeight.W700), Font(Res.font.anek_extrabold, FontWeight.W800),
        )
        Lettering.ROUND -> arrayOf(Font(Res.font.round_regular, FontWeight.W400), Font(Res.font.round_semibold, FontWeight.W600), Font(Res.font.round_extrabold, FontWeight.W800))
        Lettering.SHARP -> arrayOf(Font(Res.font.sharp_regular, FontWeight.W400), Font(Res.font.sharp_semibold, FontWeight.W600), Font(Res.font.sharp_extrabold, FontWeight.W800))
        Lettering.BOOK -> arrayOf(Font(Res.font.book_regular, FontWeight.W400), Font(Res.font.book_semibold, FontWeight.W600), Font(Res.font.book_extrabold, FontWeight.W800))
        Lettering.HAND -> arrayOf(Font(Res.font.hand_regular, FontWeight.W400))
        Lettering.CLEAN -> arrayOf(Font(Res.font.clean_regular, FontWeight.W400), Font(Res.font.clean_semibold, FontWeight.W600), Font(Res.font.clean_extrabold, FontWeight.W800))
        Lettering.WIDE -> arrayOf(Font(Res.font.wide_regular, FontWeight.W400), Font(Res.font.wide_semibold, FontWeight.W600), Font(Res.font.wide_extrabold, FontWeight.W800))
        Lettering.POSTER -> arrayOf(Font(Res.font.poster_regular, FontWeight.W400), Font(Res.font.poster_semibold, FontWeight.W600), Font(Res.font.poster_extrabold, FontWeight.W800))
        Lettering.ELEGANT -> arrayOf(Font(Res.font.elegant_regular, FontWeight.W400), Font(Res.font.elegant_semibold, FontWeight.W600), Font(Res.font.elegant_extrabold, FontWeight.W800))
        Lettering.BUBBLE -> arrayOf(Font(Res.font.bubble_regular, FontWeight.W400), Font(Res.font.bubble_semibold, FontWeight.W600), Font(Res.font.bubble_extrabold, FontWeight.W800))
        Lettering.SCRIPT -> arrayOf(Font(Res.font.script_regular, FontWeight.W400), Font(Res.font.script_semibold, FontWeight.W600), Font(Res.font.script_extrabold, FontWeight.W800))
        Lettering.TYPE -> arrayOf(Font(Res.font.type_regular, FontWeight.W400), Font(Res.font.type_semibold, FontWeight.W600), Font(Res.font.type_extrabold, FontWeight.W800))
        Lettering.PIXEL -> arrayOf(Font(Res.font.pixel_regular, FontWeight.W400), Font(Res.font.pixel_semibold, FontWeight.W600), Font(Res.font.pixel_extrabold, FontWeight.W800))
        // A face for signs. The small print is set in the plain one, or nobody could read it.
        Lettering.RETRO -> arrayOf(Font(Res.font.clean_regular, FontWeight.W400), Font(Res.font.clean_semibold, FontWeight.W600), Font(Res.font.retro_regular, FontWeight.W700), Font(Res.font.retro_regular, FontWeight.W800))
        Lettering.PHONE -> return FontFamily.Default
    }
    return remember(*fonts) { FontFamily(*fonts) }
}

/** Big and tight at the top, open at the bottom. */
fun velvetType(family: FontFamily, spaced: Boolean = true, scale: Float = 1f): Typography {
    fun style(weight: Int, size: Double, spacing: Double = 0.0, line: Double = 1.24) = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(weight),
        fontSize = (size * scale).sp,
        letterSpacing = if (spaced) spacing.em else 0.em,
        lineHeight = line.em,
    )
    return Typography(
        displayLarge = style(800, 50.0, -.022, 1.02),
        displayMedium = style(800, 42.0, -.02, 1.04),
        displaySmall = style(800, 36.0, -.018, 1.08),
        headlineLarge = style(800, 34.0, -.016, 1.1),
        headlineMedium = style(700, 27.0, -.012, 1.14),
        headlineSmall = style(700, 24.0, -.01, 1.16),
        titleLarge = style(700, 23.0, -.008, 1.18),
        titleMedium = style(600, 17.0),
        titleSmall = style(600, 15.0),
        bodyLarge = style(400, 17.0),
        bodyMedium = style(400, 14.5),
        bodySmall = style(400, 13.0),
        labelLarge = style(600, 15.0),
        labelMedium = style(600, 13.0),
        labelSmall = style(600, 12.0),
    )
}

/**
 * This style with room for [text]'s own script: big Latin titles are set tight,
 * and at that spacing two lines of Bengali or Hindi run into each other.
 */
fun TextStyle.roomFor(text: String): TextStyle =
    if (text.any { it.code in 0x0590..0x1FFF || it.code >= 0x2E80 }) copy(lineHeight = 1.46.em) else this

/**
 * The page: the song's colour at the top, sinking to near black, or only a
 * little way when [full]. Drawn, never recomposed, while it changes.
 */
@Composable
fun Modifier.velvetPage(tint: Tint = LocalTint.current, full: Boolean = false): Modifier {
    val mid = animateColorAsState(tint.mid, tween(700), label = "page top")
    val deep = animateColorAsState(tint.deep, tween(700), label = "page")
    return drawBehind {
        if (full) {
            drawRect(Brush.verticalGradient(.45f to mid.value, 1f to lerp(mid.value, deep.value, .62f)))
            return@drawBehind
        }
        drawRect(deep.value)
        drawRect(Brush.verticalGradient(listOf(mid.value, Color.Transparent), endY = size.height * .62f))
    }
}

/**
 * From this width a cover stands at the end of the page with its words beside it. Across the whole of
 * a tablet on its side, a square cover would be cut down to a strip of itself.
 */
internal val WIDE_PAGE = 840.dp

/** Fades the picture out from [from] of its height to its foot, into whatever is behind it; [beside] fades the edge its words are on too. */
fun Modifier.melt(from: Float = .45f, beside: Boolean = false): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(
                from to Color.Black,
                from + (1f - from) * .5f to Color.Black.copy(alpha = .55f),
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
        if (beside) {
            val fade = arrayOf(0f to Color.Transparent, .16f to Color.Black.copy(alpha = .14f), .4f to Color.Black.copy(alpha = .68f), .58f to Color.Black.copy(alpha = .94f), .72f to Color.Black)
            val rtl = layoutDirection == LayoutDirection.Rtl
            drawRect(Brush.horizontalGradient(*fade, startX = if (rtl) size.width else 0f, endX = if (rtl) 0f else size.width), blendMode = BlendMode.DstIn)
        }
    }

/** Covers turned down for a dark room. */
private val DUSK = ColorFilter.tint(Color(0xFF9A9A9A), BlendMode.Modulate)

/** How often a cover that would not load is asked for again. One lost on a bad connection used to stay lost. */
internal const val COVER_TURNS = 6

/** Longer each time: 1, 2, 4, 8, 16, 32 seconds. */
internal fun coverWait(turn: Int): Long = 1_000L shl (turn - 1).coerceIn(0, 5)

/** What to ask for on a given turn: the cover in the size wanted, then as it came, then the [spare], and round again. */
internal fun coverAt(url: String?, spare: String?, turn: Int, px: Int? = null): String? {
    val ways = listOfNotNull(if (px != null) url.artworkAt(px) else url, url, spare).distinct()
    return if (ways.isEmpty()) null else ways[turn % ways.size]
}

/** The picture YouTube has for anything on it, for a song that came without a cover or whose cover won't load. */
internal fun Song.still(): String? = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg".takeIf { YOUTUBE_ID.matches(videoId) }
private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")

/** YouTube's 4:3 pictures are a 16:9 one between two black bars. Cropped to what is between them. */
private object InsideBars : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val barred = srcSize.width / srcSize.height in 1.3f..1.37f
        val inside = if (barred) Size(srcSize.width, srcSize.width * 9 / 16) else srcSize
        return ContentScale.Crop.computeScaleFactor(inside, dstSize)
    }
}

/** A cover, with the app's own soft corners. */
@Composable
fun Cover(url: String?, px: Int, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(20.dp), spare: String? = null) {
    var turn by remember(url, spare) { mutableIntStateOf(0) }
    var failed by remember(url, spare) { mutableIntStateOf(-1) }
    if (failed == turn && turn < COVER_TURNS) LaunchedEffect(url, spare, turn) { delay(coverWait(turn + 1)); turn++ }
    // Keyed by the turn, so that asking for the same address again is a new request.
    key(turn) {
        AsyncImage(
            model = coverAt(url, spare, turn, px),
            onError = { failed = turn },
            contentDescription = null,
            contentScale = if (coverAt(url, spare, turn, px)?.let(::isYouTubeThumbnailHost) == true) InsideBars else ContentScale.Crop,
            colorFilter = if (Style.dimCovers) DUSK else null,
            modifier = modifier.clip(shape).background(LocalTint.current.lift.copy(alpha = .55f)),
        )
    }
}

/** Gives under the finger. Everything pressable here does. */
fun Modifier.press(source: MutableInteractionSource, to: Float = .93f): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (down) to else 1f,
        spring(if (down) 1f else .45f, if (down) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "press",
    )
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

@Composable
fun Modifier.tap(label: String? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return press(source).clickable(source, null, enabled, label, Role.Button, onClick)
}

/** What stands off the page: a [fill], or on a black page only its outline, so that the pixels in it stay off. */
@Composable
fun Modifier.raised(shape: Shape, fill: Color): Modifier =
    if (Style.worn == Shade.BLACK && fill.alpha < .3f) clip(shape).background(Color.Black.copy(alpha = .72f)).border(1.dp, Color.White.copy(alpha = .17f), shape)
    else clip(shape).background(fill)

/** An icon on a filled, soft-cornered block: the shape of every control in the app. */
@Composable
fun BlockButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(56.dp),
    fill: Color = Color.White.copy(alpha = .12f),
    ink: Color = Color.White,
    iconSize: Dp = 28.dp,
    shape: Shape = RoundedCornerShape(22.dp),
    enabled: Boolean = true,
) {
    Box(
        modifier
            .tap(enabled = enabled, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else .35f }
            .raised(shape, fill),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(iconSize), tint = ink) }
}

/** Plays what stands beside it: turning while its songs are fetched, and a pause while they play. */
@Composable
fun StartButton(starting: Boolean, playing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier.size(72.dp)) {
    val tint = LocalTint.current
    Box(modifier.tap(onClick = onClick).raised(RoundedCornerShape(28.dp), tint.accent), Alignment.Center) {
        if (starting) CircularProgressIndicator(Modifier.size(30.dp), tint.deep, 4.dp)
        else PlayGlyph(playing, stringResource(if (playing) Res.string.pause else Res.string.play), Modifier.size(38.dp), tint.deep)
    }
}

/** The covers that reach up under the phone's status bar, and whether its icons can still be read over them. */
object UnderBar {
    internal val bright = mutableStateMapOf<Any, Unit>()

    /** Set while the clock and the battery stand on something light, and have to be dark. */
    val light: Boolean get() = bright.isNotEmpty()
}

/** For a cover that starts at the very top of the screen. */
@Composable
fun Modifier.underBar(url: String?): Modifier {
    val context = LocalPlatformContext.current
    val key = remember { Any() }
    val light by produceState(false, url) { value = url != null && topIsLight(context, url) }
    var under by remember { mutableStateOf(false) }
    val bar = WindowInsets.statusBars.getTop(LocalDensity.current)
    LaunchedEffect(light, under) { if (light && under) UnderBar.bright[key] = Unit else UnderBar.bright.remove(key) }
    DisposableEffect(key) { onDispose { UnderBar.bright.remove(key) } }
    return onGloballyPositioned {
        val seen = it.boundsInWindow()
        under = seen.top <= bar / 2 && seen.bottom > bar && seen.width > it.size.width / 2
    }
}
