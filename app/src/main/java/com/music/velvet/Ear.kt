package com.music.velvet

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.music.bitchord.data.Http
import com.music.velvet.ui.Hearing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.TimeZone
import java.util.UUID

/**
 * Names the song playing in the room. The sound becomes a [Fingerprint] on the
 * phone, and only that goes to Shazam's song finder, with no account and no
 * whereabouts. It is not an interface they offer to others, so it can stop
 * working at any time: every failure ends in a plain "try again".
 */
object Ear {
    /** Asked after this many seconds of listening. A clear song is known at the first. */
    private val ASK_AT = listOf(4, 8, 12)

    fun allowed(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Listens until the song is known or there is nothing more to try. Stop collecting to stop listening. */
    @SuppressLint("MissingPermission")
    fun listen(context: Context): Flow<Hearing> = channelFlow {
        if (!allowed(context)) { send(Hearing.Deaf); return@channelFlow }
        val rate = Fingerprint.RATE
        val room = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // Not plain MIC: phones clean that up for calls, which takes the music out as if it were noise.
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(room, rate * 4))
        if (mic.state != AudioRecord.STATE_INITIALIZED) { mic.release(); send(Hearing.Deaf); return@channelFlow }
        val sound = ShortArray(rate * ASK_AT.last())
        val have = MutableStateFlow(0)
        var offline = false
        try {
            mic.startRecording()
            send(Hearing.Listening)
            // Heard on its own, so that nothing is missed while a question is out: a gap in the middle makes a tune unknowable.
            val hearing = launch {
                while (isActive && have.value < sound.size) {
                    val got = mic.read(sound, have.value, minOf(rate / 10, sound.size - have.value))
                    if (got <= 0) { have.value = -1; break }
                    have.value += got
                }
            }
            for (seconds in ASK_AT) {
                val now = have.first { it < 0 || it >= seconds * rate }
                if (now < 0) { send(Hearing.Nothing); return@channelFlow }
                if (seconds == ASK_AT.last()) send(Hearing.Thinking)
                val print = Fingerprint(sound.copyOf(now))
                // A quiet room: nothing worth asking about yet.
                if (print.peaks.sumOf { it.size } < 12) continue
                try {
                    offline = false
                    ask(print)?.let { hearing.cancel(); send(it); return@channelFlow }
                } catch (e: IOException) {
                    offline = true
                }
            }
            send(if (offline) Hearing.Offline else Hearing.Nothing)
        } finally {
            runCatching { mic.stop() }
            mic.release()
        }
    }.flowOn(Dispatchers.IO)

    private fun ask(print: Fingerprint): Hearing.Found? {
        val now = System.currentTimeMillis()
        val body = JSONObject()
            // The same nowhere for everybody: the finder wants the field, not the truth.
            .put("geolocation", JSONObject().put("altitude", 0).put("latitude", 0).put("longitude", 0))
            .put("signature", JSONObject().put("samplems", print.millis).put("timestamp", now).put("uri", print.uri()))
            .put("timestamp", now)
            .put("timezone", TimeZone.getDefault().id)
        val request = Request.Builder()
            .url("https://amp.shazam.com/discovery/v5/en/US/android/-/tag/${UUID.randomUUID()}/${UUID.randomUUID()}?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3")
            .header("Content-Language", "en_US")
            .header("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 13)")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return read(response.body?.string().orEmpty())
        }
    }

    /** The song in the finder's answer, or null when it didn't know it. */
    internal fun read(answer: String): Hearing.Found? {
        val track = runCatching { JSONObject(answer) }.getOrNull()?.optJSONObject("track") ?: return null
        val title = track.optString("title").takeIf { it.isNotBlank() } ?: return null
        val art = track.optJSONObject("images")?.let { it.optString("coverarthq").ifBlank { it.optString("coverart") } }
        return Hearing.Found(title, track.optString("subtitle"), art?.takeIf { it.startsWith("https") })
    }
}
