package com.music.velvet.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.music.bitchord.R
import com.music.bitchord.ui.theme.BitChordTheme
import com.music.velvet.Smart
import com.music.velvet.ui.PageName
import com.music.velvet.ui.SettingRow
import com.music.velvet.ui.velvetPage
import kotlinx.coroutines.launch

/** Picks the playlist a "Your playlists" widget holds: from the launcher's own settings for it, or by pressing its name. */
class ShelfPicker : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widget == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        // Left without choosing, the widget is still put up, with what it would have held anyway.
        val answer = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
        setResult(Activity.RESULT_OK, answer)
        setContent {
            BitChordTheme {
                val now = remember { Shelves.held(widget)?.browseId ?: Smart.REPEAT.id }
                val all by produceState(Smart.entries.map { it.label to it.id }) { value = Shelves.choices(this@ShelfPicker) }
                Box(Modifier.fillMaxSize().velvetPage()) {
                    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding()) {
                        item { PageName(stringResource(R.string.widget_shelf_label), stringResource(R.string.widget_pick)) }
                        items(all, key = { it.second }) { (title, id) ->
                            SettingRow(title, if (id == now) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.QueueMusic, onClick = {
                                Shelves.hold(widget, id, title)
                                Widgets.scope.launch { Widgets.draw(applicationContext, Face.SHELF, widget) }
                                finish()
                            })
                        }
                    }
                }
            }
        }
    }

    companion object {
        internal fun intent(context: Context, widget: Int) = Intent(context, ShelfPicker::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
    }
}
