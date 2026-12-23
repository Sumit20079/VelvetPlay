package com.music.velvet.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.velvet.ui.PageName
import com.music.velvet.ui.SettingBlock
import com.music.velvet.ui.SettingRow
import com.music.velvet.ui.tap

/** All of them to look at, each put on the home screen with a tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsPage(contentPadding: PaddingValues) {
    val context = LocalContext.current
    fun put(face: Face) {
        val manager = AppWidgetManager.getInstance(context)
        // Not every launcher lets an app offer one.
        val asked = manager.isRequestPinAppWidgetSupported && runCatching { manager.requestPinAppWidget(ComponentName(context, face.provider), null, null) }.getOrDefault(false)
        if (!asked) Toast.makeText(context, R.string.widgets_by_hand, Toast.LENGTH_LONG).show()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(R.string.widgets), stringResource(R.string.widgets_detail))
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER), Arrangement.spacedBy(14.dp), Arrangement.spacedBy(18.dp), maxItemsInEachRow = 4) {
            for (face in Face.entries) {
                val (picture, name) = LOOKS.getValue(face)
                // The wide ones have a line to themselves, the square share one, and the buttons are four across.
                Column(
                    when { face.w > 200 -> Modifier.fillMaxWidth(); face.w > 100 -> Modifier.fillMaxWidth(.48f); else -> Modifier.weight(1f) }.tap(stringResource(name)) { put(face) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(painterResource(picture), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    if (face.w > 100) Text(stringResource(name), Modifier.padding(top = 7.dp), Color.White, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                }
            }
        }
        SettingBlock(above = 28.dp) {
            SettingRow(stringResource(R.string.widgets_stuck), Icons.Rounded.BatteryFull, stringResource(R.string.widgets_stuck_detail), onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
            })
        }
        Spacer(Modifier.height(24.dp))
    }
}

private val LOOKS = mapOf(
    Face.VINYL to (R.drawable.widget_preview_vinyl to R.string.widget_vinyl_label), Face.CASSETTE to (R.drawable.widget_preview_cassette to R.string.widget_cassette_label),
    Face.COVER to (R.drawable.widget_preview_cover to R.string.widget_cover_label), Face.RECORD to (R.drawable.widget_preview_record to R.string.widget_record_label),
    Face.STRIP to (R.drawable.widget_preview_strip to R.string.widget_strip_label), Face.WORDS to (R.drawable.widget_preview_words to R.string.widget_words_label),
    Face.MOMENT to (R.drawable.widget_preview_moment to R.string.widget_moment_label), Face.FOCUS to (R.drawable.widget_preview_focus to R.string.widget_focus_label),
    Face.SHELF to (R.drawable.widget_preview_shelf to R.string.widget_shelf_label), Face.TODAY to (R.drawable.widget_preview_today to R.string.widget_today_label),
    Face.WEEK to (R.drawable.widget_preview_week to R.string.widget_week_label), Face.LOVED to (R.drawable.widget_preview_loved to R.string.widget_loved_label),
    Face.HEAR to (R.drawable.widget_preview_hear to R.string.widget_hear_label), Face.NOTE to (R.drawable.widget_preview_note to R.string.widget_note_label), Face.NIGHT to (R.drawable.widget_preview_night to R.string.widget_night_label),
)
