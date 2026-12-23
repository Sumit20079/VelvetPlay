package com.music.velvet

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.music.bitchord.data.model.Song
import com.music.bitchord.download.Downloads
import com.music.velvet.ui.Tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Cuts a piece out of a song on the phone and sets it as one of the phone's own sounds. */
object ToneCutter {

    /** The song's file, if it is on the phone. Only that can be cut: a stream is gone once it is heard. */
    suspend fun fileOf(context: Context, song: Song): Uri? = song.localUri?.toUri() ?: Downloads.savedUri(context, song.videoId)

    /** Changing the phone's sounds is a permission given on a page of its own. */
    fun allowed(context: Context): Boolean = Settings.System.canWrite(context)

    fun askAllowance(context: Context) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:${context.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    suspend fun set(context: Context, song: Song, from: Uri, startMs: Long, seconds: Int, tone: Tone) {
        val cut = File(context.cacheDir, "tone.m4a").apply { delete() }
        try {
            cut(context, from, startMs, startMs + seconds * 1000L, cut)
            val uri = withContext(Dispatchers.IO) { store(context, song, cut, tone) }
            RingtoneManager.setActualDefaultRingtoneUri(context, tone.kind, uri)
        } finally {
            cut.delete()
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun cut(context: Context, from: Uri, startMs: Long, endMs: Long, into: File) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { next ->
            // Written as AAC whatever it was: the phone's own player can't be counted on for Opus.
            val transformer = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC).addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, result: ExportResult) { if (next.isActive) next.resume(Unit) }
                override fun onError(composition: Composition, result: ExportResult, error: ExportException) { if (next.isActive) next.resumeWithException(error) }
            }).build()
            val piece = MediaItem.Builder().setUri(from).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build(),
            ).build()
            transformer.start(EditedMediaItem.Builder(piece).setRemoveVideo(true).build(), into.path)
            next.invokeOnCancellation { transformer.cancel() }
        }
    }

    private fun store(context: Context, song: Song, cut: File, tone: Tone): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "Velvet Play ${song.title.filter { it.isLetterOrDigit() || it == ' ' }.trim().take(40)} ${System.currentTimeMillis() % 100_000}.m4a")
            put(MediaStore.MediaColumns.TITLE, song.title)
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.ARTIST, song.artist)
            put(MediaStore.Audio.Media.IS_MUSIC, false)
            put(MediaStore.Audio.Media.IS_RINGTONE, tone == Tone.RING)
            put(MediaStore.Audio.Media.IS_NOTIFICATION, tone == Tone.NOTIFY)
            put(MediaStore.Audio.Media.IS_ALARM, tone == Tone.ALARM)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, tone.folder)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val folder = Environment.getExternalStoragePublicDirectory(tone.folder).apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.MediaColumns.DATA, File(folder, getAsString(MediaStore.MediaColumns.DISPLAY_NAME)).path)
            }
        }
        val resolver = context.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)) { "No room made for the sound" }
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { out -> cut.inputStream().use { it.copyTo(out) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    private val Tone.kind get() = when (this) { Tone.RING -> RingtoneManager.TYPE_RINGTONE; Tone.NOTIFY -> RingtoneManager.TYPE_NOTIFICATION; Tone.ALARM -> RingtoneManager.TYPE_ALARM }
    private val Tone.folder get() = when (this) { Tone.RING -> Environment.DIRECTORY_RINGTONES; Tone.NOTIFY -> Environment.DIRECTORY_NOTIFICATIONS; Tone.ALARM -> Environment.DIRECTORY_ALARMS }
}
