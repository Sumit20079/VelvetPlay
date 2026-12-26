package com.music.velvet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import org.jetbrains.compose.resources.stringResource

/** Which dark the page is drawn in. Each choice is shown in itself. */
@Composable
fun DarkPage(contentPadding: PaddingValues) {
    val haptics = rememberHaptics()
    val tint = LocalTint.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.dark_title))
        Column(Modifier.padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(9.dp)) {
            for (shade in Shade.entries) {
                val on = shade == Style.shade
                val page = HouseTint.under(shade, true)
                val shape = RoundedCornerShape(28.dp)
                Row(
                    Modifier.fillMaxWidth().semantics { selected = on }.tap { haptics.play(Haptic.Select); Style.wear(shade) }.clip(shape)
                        .background(if (shade == Shade.COVER) Brush.horizontalGradient(listOf(page.mid, page.deep)) else Brush.horizontalGradient(listOf(page.deep, page.deep)))
                        .border(if (on) 3.dp else 1.dp, if (on) tint.accent else Color.White.copy(alpha = .2f), shape).height(76.dp).padding(start = 10.dp, end = 18.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(19.dp)).background(Color.White.copy(alpha = .09f)), Alignment.Center) {
                        Text("Aa", color = tint.accent, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.W800))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(shade.label), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(shade.detail), color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (on) Icon(Icons.Rounded.Check, null, Modifier.size(28.dp), tint.accent)
                }
            }
        }
        SettingBlock(above = 20.dp) {
            // From the cover, the colour is the whole point.
            if (Style.shade != Shade.COVER || Style.blackAtNight) {
                SettingRow(stringResource(Res.string.dark_accent), detail = stringResource(Res.string.dark_accent_detail), checked = Style.coverAccent, onCheck = Style::coverAccent)
            }
            SettingRow(stringResource(Res.string.dark_covers), detail = stringResource(Res.string.dark_covers_detail), checked = Style.dimCovers, onCheck = Style::dimCovers)
            if (Style.shade != Shade.BLACK) {
                SettingRow(stringResource(Res.string.dark_night), detail = stringResource(Res.string.dark_night_detail), checked = Style.blackAtNight, onCheck = Style::blackAtNight)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

internal val Shade.label get() = when (this) {
    Shade.BLACK -> Res.string.shade_black
    Shade.MIDNIGHT -> Res.string.shade_midnight
    Shade.CHARCOAL -> Res.string.shade_charcoal
    Shade.DIM -> Res.string.shade_dim
    Shade.COVER -> Res.string.shade_cover
}

private val Shade.detail get() = when (this) {
    Shade.BLACK -> Res.string.shade_black_detail
    Shade.MIDNIGHT -> Res.string.shade_midnight_detail
    Shade.CHARCOAL -> Res.string.shade_charcoal_detail
    Shade.DIM -> Res.string.shade_dim_detail
    Shade.COVER -> Res.string.shade_cover_detail
}
