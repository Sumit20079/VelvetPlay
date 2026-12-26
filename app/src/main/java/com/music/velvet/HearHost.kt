package com.music.velvet

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.hum_missing
import com.music.velvet.ui.HearBy
import com.music.velvet.ui.HearPage
import com.music.velvet.ui.Hearing
import com.music.velvet.ui.Sung
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HearHost(host: OwnHost, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var by by rememberSaveable { mutableStateOf(HearBy.PLAY) }
    var heard by remember { mutableStateOf<Hearing>(Hearing.Idle) }
    var sung by remember { mutableStateOf<Sung>(Sung.Idle) }
    var tongue by remember { mutableStateOf(Singing.tongue) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun find(words: String) {
        job?.cancel()
        sung = Sung.Heard(words, null)
        job = scope.launch {
            // Their search knows a song by its words as well as by its name.
            val songs = YtMusicRepository.search(words, SearchFilter.SONGS).getOrNull().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song }
            sung = Sung.Heard(words, songs.distinctBy { it.videoId }.take(8))
        }
    }
    fun listen() {
        job?.cancel()
        // Or it would only hear itself.
        host.pause()
        job = scope.launch {
            delay(250)
            if (by == HearBy.PLAY) Ear.listen(context).collect { heard = it }
            else Singing.listen(context, tongue).collect { if (it is Sung.Heard) find(it.words) else sung = it }
        }
    }
    fun rest() { job?.cancel(); heard = Hearing.Idle; if (sung !is Sung.Heard) sung = Sung.Idle }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { given ->
        if (given) listen() else { heard = Hearing.Deaf; sung = Sung.Deaf }
    }
    fun start() = if (Ear.allowed(context)) listen() else ask.launch(Manifest.permission.RECORD_AUDIO)

    // It was opened to listen.
    LaunchedEffect(Unit) { if (Ear.allowed(context)) listen() }
    val missing = stringResource(Res.string.hum_missing)
    HearPage(
        by, onBy = { rest(); by = it; if (it == HearBy.SING && sung !is Sung.Heard) start() },
        heard, ::start, ::rest, onPlay = { host.playFound("${it.title} ${it.artist}") },
        sung, tongue, onTongue = { tongue = it; Singing.tongue = it; start() }, onSing = ::start, onWords = ::find, onPlaySong = host.play,
        onHum = {
            host.pause()
            if (!Singing.hum(context)) Toast.makeText(context, missing, Toast.LENGTH_LONG).show()
        },
        contentPadding,
    )
}

/** Turns a sung line into words, with whatever the phone types speech with. */
internal object Singing {
    private const val TONGUE = "velvet_sing_in"

    /** The one chosen here, or else the first of those they said they listen in. */
    var tongue: Tongue
        get() = AppSettings.note(TONGUE)?.let { name -> Tongue.entries.firstOrNull { it.name == name } }
            ?: Taste.said.value.tongues.entries.firstOrNull { it.value > 0 }?.key ?: Tongue.ENGLISH
        set(value) = AppSettings.note(TONGUE, value.name)

    fun listen(context: Context, tongue: Tongue): Flow<Sung> = callbackFlow {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { send(Sung.Cannot); close(); return@callbackFlow }
        val ear = SpeechRecognizer.createSpeechRecognizer(context)
        // What it had made out by the time it gave up: held notes and a tune often end in "no match" with every word already heard.
        var words = ""
        fun done() { trySend(if (words.isBlank()) Sung.Nothing else Sung.Heard(words, null)); close() }
        ear.setRecognitionListener(object : RecognitionListener {
            private fun Bundle?.said() = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
            override fun onReadyForSpeech(params: Bundle?) { trySend(Sung.Listening("")) }
            override fun onPartialResults(partial: Bundle?) { partial.said()?.let { words = it; trySend(Sung.Listening(it)) } }
            override fun onResults(results: Bundle?) { results.said()?.let { words = it }; done() }
            override fun onError(error: Int) = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { trySend(Sung.Deaf); close(); Unit }
                else -> done()
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        ear.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tongue.tag).putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tongue.tag)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                // A breath between two lines is not the end of the song.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 8_000L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3_000L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3_000L),
        )
        awaitClose { runCatching { ear.destroy() } }
    }

    /** Google's own page for finding a song by its tune. False if it wouldn't open. */
    fun hum(context: Context): Boolean = try {
        context.startActivity(Intent("com.google.android.googlequicksearchbox.MUSIC_SEARCH").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) { false } catch (e: SecurityException) { false }
}
