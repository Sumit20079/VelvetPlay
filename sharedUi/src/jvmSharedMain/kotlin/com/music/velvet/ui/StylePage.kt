package com.music.velvet.ui

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import com.music.bitchord.sharedui.resources.look_print
import com.music.bitchord.sharedui.resources.look_quiet
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** How the app looks: the player, the letters, the colours, and the icon it is opened with. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylePage(
    /** Stands in the previews: what is playing, or what was last. */
    song: Song?,
    contentPadding: PaddingValues,
    movingCovers: Boolean,
    onMovingCovers: (Boolean) -> Unit,
    movingOnMobile: Boolean,
    onMovingOnMobile: (Boolean) -> Unit,
    onDark: () -> Unit,
    onLogo: () -> Unit,
    /** Null where the platform has no icons to choose from. */
    icons: (@Composable () -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.style))

        Section(Res.string.style_player)
        val art = song?.let { rememberRemoteArtworkUrl(it) }
        SideRow(contentPadding = PaddingValues(horizontal = PAGE_GUTTER), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(Look.entries) { look ->
                val on = look == Style.look
                Column(Modifier.width(132.dp).tap { haptics.play(Haptic.Select); Style.wear(look) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.fillMaxWidth().height(232.dp).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(tint.mid, tint.deep)))
                            .border(if (on) 3.dp else 1.dp, if (on) tint.accent else Color.White.copy(alpha = .12f), RoundedCornerShape(28.dp)),
                    ) { LookPreview(look, song ?: SAMPLE, art) }
                    Text(stringResource(look.label), Modifier.padding(top = 8.dp), if (on) tint.accent else Color.White, style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        if (Style.look == Look.FILM) SettingBlock(above = 18.dp) {
            SettingRow(stringResource(Res.string.film_video), Icons.Rounded.Movie, stringResource(Res.string.film_video_detail), checked = Style.filmVideo, onCheck = Style::filmVideo)
        }

        Section(Res.string.style_letters)
        FlowRow(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp), maxItemsInEachRow = 3) {
            for (letters in Lettering.entries) {
                val on = letters == Style.lettering
                val ink = if (on) tint.deep else Color.White
                Column(
                    Modifier.weight(1f).tap { haptics.play(Haptic.Select); Style.wear(letters) }.raised(RoundedCornerShape(24.dp), if (on) tint.accent else Color.White.copy(alpha = .08f)).height(88.dp),
                    Arrangement.Center,
                    Alignment.CenterHorizontally,
                ) {
                    // Each face stands at its own height; a box of one height keeps the row of names level.
                    Box(Modifier.height(44.dp), Alignment.Center) { Text("Aa", color = ink, style = MaterialTheme.typography.headlineLarge.copy(fontFamily = face(letters), fontWeight = FontWeight.W800, fontSize = (34 * letters.size).sp, lineHeight = 1.1.em, letterSpacing = 0.em)) }
                    Box(Modifier.height(22.dp).padding(horizontal = 6.dp), Alignment.Center) { FitText(stringResource(letters.label), color = ink.copy(alpha = .8f), style = MaterialTheme.typography.labelMedium.copy(fontFamily = face(letters), fontSize = (13 * letters.size).sp)) }
                }
            }
        }

        Section(Res.string.style_colours)
        Row(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(8.dp)) {
            Pill(stringResource(Res.string.style_colour_cover), Style.hue == null) { haptics.play(Haptic.Select); Style.paint(null) }
            Pill(stringResource(Res.string.style_colour_own), Style.hue != null, Icons.Rounded.Palette) { haptics.play(Haptic.Select); if (Style.hue == null) Style.paint(HUES[4]) }
        }
        FlowRow(Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 14.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp), maxItemsInEachRow = 6) {
            for (hue in HUES) {
                val swatch = tintOf(listOf(Color.hsl(hue.toFloat(), .62f, .5f)))
                val on = Style.hue == hue
                Row(
                    Modifier.weight(1f).tap { haptics.play(Haptic.Select); Style.paint(hue) }.height(52.dp).clip(RoundedCornerShape(18.dp))
                        .border(if (on) 3.dp else 0.dp, if (on) Color.White else Color.Transparent, RoundedCornerShape(18.dp)),
                ) {
                    Box(Modifier.weight(1f).fillMaxSize().background(swatch.mid))
                    Box(Modifier.weight(1f).fillMaxSize().background(swatch.accent))
                }
            }
        }

        SettingBlock(above = 28.dp) {
            SettingRow(stringResource(Res.string.dark_title), Icons.Rounded.DarkMode, value = stringResource(Style.shade.label), onClick = onDark)
            SettingRow(stringResource(Res.string.style_moving), Icons.Rounded.Animation, stringResource(Res.string.style_moving_detail), checked = movingCovers, onCheck = onMovingCovers)
            if (movingCovers || (Style.look == Look.FILM && Style.filmVideo)) SettingRow(stringResource(Res.string.style_moving_mobile), checked = movingOnMobile, onCheck = onMovingOnMobile)
        }

        if (icons != null) {
            Section(Res.string.style_icon)
            icons()
            SettingBlock { SettingRow(stringResource(Res.string.logo_title), Icons.Rounded.AddPhotoAlternate, stringResource(Res.string.logo_own), onClick = onLogo) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** One icon to open the app with: [picture] is the icon itself. */
@Composable
fun IconChoice(name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    val tint = LocalTint.current
    Column(modifier.tap(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(70.dp).border(if (on) 3.dp else 0.dp, if (on) tint.accent else Color.Transparent, RoundedCornerShape(23.dp)).padding(5.dp).clip(RoundedCornerShape(18.dp))) { picture(Modifier.fillMaxSize()) }
        Text(name, Modifier.padding(top = 6.dp), if (on) tint.accent else Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun Section(name: StringResource) =
    Text(stringResource(name), Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, top = 26.dp, bottom = 13.dp), Color.White, style = MaterialTheme.typography.headlineMedium)

/** The look in small: the real cover, record or tape, over stand-ins for what is under it. */
@Composable
private fun LookPreview(look: Look, song: Song, art: String?) {
    val tint = LocalTint.current
    if (look.clean) return CleanPreview(look, art)
    if (look == Look.FILM) return FilmPreview(art)
    Box(Modifier.fillMaxWidth().height(if (look == Look.LYRICS) 162.dp else 132.dp), Alignment.Center) {
        when (look) {
            Look.VELVET -> Cover(art, 400, Modifier.fillMaxSize().melt(.5f), RoundedCornerShape(0.dp))
            Look.LYRICS -> Column(Modifier.fillMaxSize().padding(14.dp), Arrangement.spacedBy(9.dp)) {
                Cover(art, 200, Modifier.size(26.dp), RoundedCornerShape(9.dp))
                for ((width, alpha) in listOf(.7f to .3f, .92f to .95f, .55f to .95f, .8f to .3f, .62f to .3f)) Bar(width, 11, Color.White.copy(alpha = alpha))
            }
            else -> Stage(look, song, art, false, { .3f }, Modifier.fillMaxSize().padding(if (look == Look.CASSETTE) 9.dp else 13.dp))
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.spacedBy(6.dp), if (look == Look.MINIMAL) Alignment.CenterHorizontally else Alignment.Start) {
        if (look != Look.LYRICS) Bar(.62f, 9, Color.White)
        if (look != Look.LYRICS) Bar(.4f, 6, tint.accent)
        Row(Modifier.fillMaxWidth().padding(top = 9.dp), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            val plain = look == Look.CLASSIC || look == Look.MINIMAL
            if (look != Look.MINIMAL) Box(Modifier.size(if (plain) 14.dp else 22.dp, if (plain) 14.dp else 26.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = if (plain) .5f else .14f)))
            Box((if (plain) Modifier.size(32.dp) else Modifier.weight(1f).height(26.dp)).clip(RoundedCornerShape(if (plain) 16.dp else 9.dp)).background(tint.accent))
            if (look != Look.MINIMAL) Box(Modifier.size(if (plain) 14.dp else 22.dp, if (plain) 14.dp else 26.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = if (plain) .5f else .14f)))
        }
    }
}

/**
 * The two bare looks, each laid out as its player is. Quiet: the cover in a
 * margin, the bar on one line with the buttons round one big one. Print: the
 * cover edge to edge with the bar under it, play beside the title, and the
 * words on a card coming up from below.
 */
@Composable
private fun CleanPreview(look: Look, art: String?) {
    val tint = LocalTint.current
    val light = lerp(tint.accent, Color.White, .4f)
    val faint = Color.White.copy(alpha = .5f)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tint.deep, Color.Black, Color.Black)))) {
        if (look == Look.QUIET) Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 11.dp), Arrangement.SpaceBetween) { Bar(.1f, 3, faint); Bar(.12f, 3, faint) }
            Cover(art, 400, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(11.dp))
            Spacer(Modifier.height(13.dp))
            Bar(.62f, 8, Color.White)
            Spacer(Modifier.height(5.dp))
            Bar(.36f, 5, faint)
            Spacer(Modifier.height(11.dp))
            Box(Modifier.fillMaxWidth(), Alignment.CenterStart) { Bar(1f, 3, Color.White.copy(alpha = .2f)); Bar(.34f, 3, light) }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Dot(7, faint); Dot(9, Color.White); Dot(34, light); Dot(9, Color.White); Dot(7, faint)
            }
        } else Column(Modifier.fillMaxSize()) {
            Cover(art, 400, Modifier.padding(start = 9.dp, end = 9.dp, top = 9.dp).fillMaxWidth().aspectRatio(1f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
            Box(Modifier.fillMaxWidth().padding(start = 9.dp, end = 9.dp, top = 6.dp), Alignment.CenterStart) { Bar(1f, 3, Color.White.copy(alpha = .2f)); Bar(.34f, 3, light) }
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) { Bar(.86f, 8, Color.White); Bar(.55f, 5, faint) }
                Dot(26, light)
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.padding(horizontal = 8.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(tint.mid).padding(horizontal = 11.dp, vertical = 11.dp), Arrangement.spacedBy(6.dp)) {
                Bar(.7f, 6, Color.White); Bar(.88f, 6, Color.White.copy(alpha = .38f)); Bar(.6f, 6, Color.White.copy(alpha = .38f))
            }
        }
    }
}

/** The cover to every edge, and all there is to press on top of it. */
@Composable
private fun FilmPreview(art: String?) = Box(Modifier.fillMaxSize()) {
    Cover(art, 400, Modifier.fillMaxSize(), RectangleShape)
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(.35f to Color.Transparent, 1f to Color.Black.copy(alpha = .85f))).padding(14.dp), Arrangement.Bottom) {
        Bar(.62f, 9, Color.White)
        Spacer(Modifier.height(6.dp))
        Bar(.4f, 6, LocalTint.current.accent)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(6.dp)) {
            val glass = Color.White.copy(alpha = .22f)
            Box(Modifier.size(22.dp, 26.dp).clip(RoundedCornerShape(8.dp)).background(glass))
            Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(9.dp)).background(LocalTint.current.accent))
            Box(Modifier.size(22.dp, 26.dp).clip(RoundedCornerShape(8.dp)).background(glass))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(5.dp)) { repeat(4) { Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = .16f))) } }
    }
}

@Composable
private fun Dot(size: Int, colour: Color) = Box(Modifier.size(size.dp).clip(CircleShape).background(colour))

@Composable
private fun Bar(width: Float, height: Int, colour: Color) = Box(Modifier.fillMaxWidth(width).height(height.dp).clip(RoundedCornerShape(4.dp)).background(colour))

private val SAMPLE = Song(videoId = "", title = "Velvet Play", artist = "", thumbnailUrl = null, durationText = null)

/** Round the wheel, evenly to the eye rather than by degrees. */
private val HUES = listOf(352, 14, 32, 48, 84, 140, 166, 190, 212, 236, 268, 312)

private val Look.label get() = when (this) {
    Look.VELVET -> Res.string.look_velvet
    Look.VINYL -> Res.string.look_vinyl
    Look.CASSETTE -> Res.string.look_cassette
    Look.LYRICS -> Res.string.look_lyrics
    Look.MINIMAL -> Res.string.look_minimal
    Look.CLASSIC -> Res.string.look_classic
    Look.QUIET -> Res.string.look_quiet
    Look.PRINT -> Res.string.look_print
    Look.FILM -> Res.string.look_film
}

private val Lettering.label get() = when (this) {
    Lettering.VELVET -> Res.string.letters_velvet
    Lettering.ROUND -> Res.string.letters_round
    Lettering.SHARP -> Res.string.letters_sharp
    Lettering.BOOK -> Res.string.letters_book
    Lettering.HAND -> Res.string.letters_hand
    Lettering.CLEAN -> Res.string.letters_clean
    Lettering.WIDE -> Res.string.letters_wide
    Lettering.POSTER -> Res.string.letters_poster
    Lettering.ELEGANT -> Res.string.letters_elegant
    Lettering.RETRO -> Res.string.letters_retro
    Lettering.BUBBLE -> Res.string.letters_bubble
    Lettering.SCRIPT -> Res.string.letters_script
    Lettering.TYPE -> Res.string.letters_type
    Lettering.PIXEL -> Res.string.letters_pixel
    Lettering.PHONE -> Res.string.letters_phone
}
