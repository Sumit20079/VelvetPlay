package com.music.velvet.ui

import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.cancel
import com.music.bitchord.sharedui.resources.lyrics_loading_lines
import com.music.bitchord.sharedui.resources.lyrics_not_available
import com.music.bitchord.sharedui.resources.share
import com.music.bitchord.sharedui.resources.words_letters
import com.music.bitchord.sharedui.resources.words_meaning
import com.music.bitchord.sharedui.resources.words_more
import com.music.bitchord.sharedui.resources.words_other
import com.music.bitchord.sharedui.resources.words_pick
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.KaraokeControl
import com.music.bitchord.ui.player.LyricsPanel
import com.music.bitchord.ui.player.LyricsShareRequest
import com.music.bitchord.ui.player.LyricsTranslationMotion
import com.music.bitchord.ui.player.PlayerBackHandler
import com.music.bitchord.ui.player.PlayerSettings
import com.music.bitchord.ui.player.adjustedLyricsSeekTarget
import com.music.bitchord.ui.player.lyricsShareAvailable
import com.music.bitchord.ui.player.rememberLyricPlayhead
import com.music.bitchord.ui.player.rememberLyricsPicker
import com.music.bitchord.ui.player.rememberLyricsTranslation
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * The words, as they were written and nothing else. What more can be had of
 * them (English letters, their meaning, a card to share, another version) waits
 * behind one button at the foot.
 */
@Composable
internal fun Words(
    song: Song,
    isPlaying: Boolean,
    position: PlaybackPosition,
    lyrics: List<LyricLine>?,
    source: LyricsSource?,
    unavailable: Boolean,
    onSeek: (Long) -> Unit,
    onOther: () -> Unit,
    onShare: (LyricsShareRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val tint = LocalTint.current
    val offset by PlayerSettings.lyricsOffsetMs.collectAsStateWithLifecycle()
    val waiting = stringArrayResource(Res.array.lyrics_loading_lines)
    val waitingLine = remember(song.videoId, waiting) { waiting.randomOrNull().orEmpty() }
    val extra = rememberLyricsTranslation(song.videoId, lyrics, source, unavailable, waitingLine, haptics)
    val picker = rememberLyricsPicker(song, lyrics, extra.subLines, rememberRemoteArtworkUrl(song), haptics, onShare)
    PlayerBackHandler(enabled = picker.picking, onBack = picker.cancel)
    var open by rememberSaveable { mutableStateOf(false) }

    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (lyrics.isNullOrEmpty()) {
                Text(
                    if (unavailable) stringResource(Res.string.lyrics_not_available) else waitingLine,
                    Modifier.align(Alignment.Center), Color.White.copy(alpha = .6f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                )
            } else {
                LyricsTranslationMotion(extra.transition, extra.reduceMotion, Modifier.fillMaxSize()) { particles ->
                    LyricsPanel(
                        lines = lyrics,
                        subLines = extra.subLines,
                        trackKey = song.videoId,
                        playhead = rememberLyricPlayhead(position),
                        looking = false,
                        isPlaying = isPlaying && position.advancing,
                        onSeekToLine = { onSeek(adjustedLyricsSeekTarget(it, offset)) },
                        controlsOpen = true,
                        onRevealControls = {},
                        onHideControls = {},
                        translationProgress = particles,
                        canPick = lyricsShareAvailable,
                        picking = picker.picking,
                        picked = picker.picks,
                        onPickLine = picker.pick,
                        onTogglePick = picker.toggle,
                        centerFocus = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        if (picker.picking) {
            Text(stringResource(Res.string.words_pick), Modifier.padding(vertical = 6.dp), tint.accent, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WordBlock(Icons.Rounded.Close, stringResource(Res.string.cancel), Modifier.weight(1f), onClick = picker.cancel)
                WordBlock(Icons.Rounded.Share, stringResource(Res.string.share), Modifier.weight(1f), tint.accent, tint.deep) { if (picker.picks.isNotEmpty()) picker.share() }
            }
            return@Column
        }
        val karaoke by PlayerSettings.karaokeFeature.collectAsStateWithLifecycle()
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f).align(Alignment.CenterVertically)) {
                if (!open) {
                    Text(extra.status, color = Color.White.copy(alpha = .5f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                androidx.compose.animation.AnimatedVisibility(open, enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End), exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                        if (!lyrics.isNullOrEmpty()) {
                            Pill(stringResource(Res.string.words_letters), extra.showingRomanization, onClick = extra.toggleRomanization)
                            Pill(stringResource(Res.string.words_meaning), extra.showingTranslation, onClick = extra.toggleTranslation)
                            if (lyricsShareAvailable) Pill(stringResource(Res.string.share), icon = Icons.Rounded.Share, onClick = picker.beginPicking)
                        }
                        Pill(stringResource(Res.string.words_other), icon = Icons.Rounded.Lyrics, onClick = onOther)
                    }
                }
            }
            if (karaoke && open) KaraokeControl()
            BlockButton(
                if (open) Icons.Rounded.Close else Icons.Rounded.Translate, stringResource(Res.string.words_more), { open = !open },
                Modifier.padding(start = 8.dp).size(44.dp), iconSize = 22.dp, shape = RoundedCornerShape(17.dp),
            )
        }
    }
}
