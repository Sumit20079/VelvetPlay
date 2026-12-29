package com.music.velvet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.connector
import com.music.bitchord.sharedui.resources.connector_allow
import com.music.bitchord.sharedui.resources.connector_allow_detail
import com.music.bitchord.sharedui.resources.connector_ask_1
import com.music.bitchord.sharedui.resources.connector_ask_2
import com.music.bitchord.sharedui.resources.connector_ask_3
import com.music.bitchord.sharedui.resources.connector_asks
import com.music.bitchord.sharedui.resources.connector_connecting
import com.music.bitchord.sharedui.resources.connector_connecting_detail
import com.music.bitchord.sharedui.resources.connector_copied
import com.music.bitchord.sharedui.resources.connector_copy
import com.music.bitchord.sharedui.resources.connector_keep
import com.music.bitchord.sharedui.resources.connector_new
import com.music.bitchord.sharedui.resources.connector_new_detail
import com.music.bitchord.sharedui.resources.connector_new_sure
import com.music.bitchord.sharedui.resources.connector_off
import com.music.bitchord.sharedui.resources.connector_off_detail
import com.music.bitchord.sharedui.resources.connector_ready
import com.music.bitchord.sharedui.resources.connector_ready_detail
import com.music.bitchord.sharedui.resources.connector_setup
import com.music.bitchord.sharedui.resources.connector_step_1
import com.music.bitchord.sharedui.resources.connector_step_2
import com.music.bitchord.sharedui.resources.connector_step_3
import com.music.bitchord.sharedui.resources.connector_claude
import com.music.bitchord.sharedui.resources.connector_claude_how
import com.music.bitchord.sharedui.resources.connector_gemini
import com.music.bitchord.sharedui.resources.connector_gemini_how
import com.music.bitchord.sharedui.resources.connector_grok
import com.music.bitchord.sharedui.resources.connector_grok_how
import com.music.bitchord.sharedui.resources.connector_chatgpt
import com.music.bitchord.sharedui.resources.connector_chatgpt_how
import com.music.bitchord.sharedui.resources.connector_local
import com.music.bitchord.sharedui.resources.connector_local_how
import com.music.bitchord.sharedui.resources.connector_where
import com.music.bitchord.ui.components.PAGE_GUTTER
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Whether the assistant could reach this phone now. */
enum class Reach { OFF, CONNECTING, READY }

/** Letting an AI app play music here: whether it may, the link it needs, and what to do with it. */
@Composable
fun ConnectorPage(on: Boolean, reach: Reach, contentPadding: PaddingValues, onOn: (Boolean) -> Unit, onCopy: () -> Unit, onNew: () -> Unit) {
    val tint = LocalTint.current
    var copied by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(2_500); copied = false } }
    LaunchedEffect(sure) { if (sure) { delay(5_000); sure = false } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        PageName(stringResource(Res.string.connector))
        Column(Modifier.padding(horizontal = PAGE_GUTTER).fillMaxWidth().clip(RoundedCornerShape(34.dp)).background(Brush.linearGradient(listOf(tint.lift, tint.mid))).padding(22.dp)) {
            val (title, detail) = when (reach) {
                Reach.OFF -> Res.string.connector_off to Res.string.connector_off_detail
                Reach.CONNECTING -> Res.string.connector_connecting to Res.string.connector_connecting_detail
                Reach.READY -> Res.string.connector_ready to Res.string.connector_ready_detail
            }
            Text(stringResource(title), color = if (reach == Reach.READY) tint.accent else Color.White, style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(detail), Modifier.padding(top = 6.dp), Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodyLarge)
        }
        SettingBlock { SettingRow(stringResource(Res.string.connector_allow), detail = stringResource(Res.string.connector_allow_detail), checked = on, onCheck = onOn) }
        AnimatedVisibility(on) {
            Column {
                SettingBlock(stringResource(Res.string.connector_setup), stringResource(Res.string.connector_keep)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(16.dp)) {
                        Step(1, stringResource(Res.string.connector_step_1))
                        Row(Modifier.padding(start = 44.dp)) {
                            WordBlock(
                                if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, stringResource(if (copied) Res.string.connector_copied else Res.string.connector_copy),
                                Modifier.weight(1f), tint.accent, tint.deep,
                            ) { onCopy(); copied = true }
                        }
                        Step(2, stringResource(Res.string.connector_step_2))
                        Step(3, stringResource(Res.string.connector_step_3))
                    }
                }
                SettingBlock(stringResource(Res.string.connector_where)) {
                    SettingRow(stringResource(Res.string.connector_claude), detail = stringResource(Res.string.connector_claude_how))
                    SettingRow(stringResource(Res.string.connector_gemini), detail = stringResource(Res.string.connector_gemini_how))
                    SettingRow(stringResource(Res.string.connector_grok), detail = stringResource(Res.string.connector_grok_how))
                    SettingRow(stringResource(Res.string.connector_chatgpt), detail = stringResource(Res.string.connector_chatgpt_how))
                    SettingRow(stringResource(Res.string.connector_local), detail = stringResource(Res.string.connector_local_how))
                }
                SettingBlock(stringResource(Res.string.connector_asks)) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
                        listOf(Res.string.connector_ask_1, Res.string.connector_ask_2, Res.string.connector_ask_3).forEach {
                            Text(stringResource(it), color = tint.accent, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                SettingBlock {
                    SettingRow(stringResource(if (sure) Res.string.connector_new_sure else Res.string.connector_new), detail = stringResource(Res.string.connector_new_detail), onClick = { if (sure) { onNew(); sure = false } else sure = true })
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Step(number: Int, text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .12f)), Alignment.Center) { Text("$number", color = LocalTint.current.accent, style = MaterialTheme.typography.titleSmall) }
    Text(text, Modifier.weight(1f), Color.White, style = MaterialTheme.typography.bodyLarge)
}
