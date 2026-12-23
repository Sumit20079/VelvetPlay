package com.music.velvet.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.util.LruCache
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.widget.MediaWidgetActions
import com.music.bitchord.widget.MediaWidgetSnapshot
import com.music.velvet.Focus
import com.music.velvet.Moments
import com.music.velvet.ui.readTint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** What has changed, for the widgets that show it. */
enum class News { PLAYING, WORDS, NOTES, FOCUS, SLOW }

/** Every widget there is. [w] and [h] are its size in dp for a launcher that doesn't say. */
internal enum class Face(val provider: Class<out VelvetWidget>, val w: Int, val h: Int, vararg val shows: News) {
    VINYL(com.music.bitchord.widget.MediaWidgetWide::class.java, 340, 160, News.PLAYING),
    CASSETTE(CassetteWidget::class.java, 340, 180, News.PLAYING),
    COVER(com.music.bitchord.widget.MediaWidgetSquare::class.java, 165, 165, News.PLAYING),
    RECORD(RecordWidget::class.java, 165, 165, News.PLAYING),
    STRIP(com.music.bitchord.widget.MediaWidgetPill::class.java, 340, 80, News.PLAYING),
    WORDS(WordsWidget::class.java, 340, 150, News.PLAYING, News.WORDS),
    MOMENT(MomentWidget::class.java, 165, 165, News.NOTES, News.SLOW),
    FOCUS(FocusWidget::class.java, 165, 165, News.FOCUS),
    SHELF(ShelfWidget::class.java, 340, 126, News.SLOW),
    TODAY(TodayWidget::class.java, 165, 165, News.SLOW),
    WEEK(WeekWidget::class.java, 165, 165, News.SLOW),
    LOVED(LovedButton::class.java, 80, 100),
    HEAR(HearButton::class.java, 80, 100),
    NOTE(NoteButton::class.java, 80, 100),
    NIGHT(NightButton::class.java, 80, 100),
}

/** The three oldest are at the addresses the app's first widgets had, so one already on someone's screen turns into its new self. */
abstract class VelvetWidget : AppWidgetProvider() {
    private val face get() = Face.entries.first { it.provider == javaClass }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, ids)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = draw(context, intArrayOf(id))
    override fun onDeleted(context: Context, ids: IntArray) { if (face == Face.SHELF) ids.forEach(Shelves::forget) }

    /** The broadcast is held open while it draws: covers may have to come off the network, and the process may go when it closes. */
    private fun draw(context: Context, ids: IntArray) {
        val pending = goAsync()
        Widgets.scope.launch {
            try { withTimeoutOrNull(8_000) { for (id in ids) Widgets.draw(context.applicationContext, face, id) } } finally { runCatching { pending.finish() } }
        }
    }
}

class CassetteWidget : VelvetWidget()
class RecordWidget : VelvetWidget()
class WordsWidget : VelvetWidget()
class MomentWidget : VelvetWidget()
class FocusWidget : VelvetWidget()
class ShelfWidget : VelvetWidget()
class TodayWidget : VelvetWidget()
class WeekWidget : VelvetWidget()
class LovedButton : VelvetWidget()
class HearButton : VelvetWidget()
class NoteButton : VelvetWidget()
class NightButton : VelvetWidget()

object Widgets {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val drawing = ConcurrentHashMap<Face, Job>()

    /** Redraws whatever shows any of [news]. Costs the caller nothing: it is called on the thread the music runs on. */
    fun refresh(context: Context, vararg news: News) {
        val app = context.applicationContext
        for (face in Face.entries) if (face.shows.any { it in news }) {
            // Only the last of several changes at once is worth drawing.
            val before = drawing[face]
            drawing[face] = scope.launch {
                before?.cancel()
                for (id in placed(app, face)) runCatching { draw(app, face, id) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            }
        }
    }

    private fun placed(context: Context, face: Face): IntArray =
        runCatching { AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, face.provider)) }.getOrNull() ?: IntArray(0)

    // ---- The words as they are sung ----

    private var sung: Sung? = null
    private var sungAt: Any? = null
    private var wordsPlaced = false
    private var wordsAsked = 0L

    /** Told twice a second where in [lines] the song is. Draws only when the line changes, and only where someone could see it. */
    fun follow(context: Context, lines: List<LyricLine>?, positionMs: Long) {
        val now = SystemClock.elapsedRealtime()
        if (now - wordsAsked > 10_000) { wordsAsked = now; scope.launch { wordsPlaced = placed(context, Face.WORDS).isNotEmpty() } }
        if (!wordsPlaced) return
        val timed = lines?.takeIf { all -> all.any { it.timeMs > 0 } }?.filter { it.text.isNotBlank() }?.takeIf { it.isNotEmpty() }
        // A little ahead: it takes a launcher that long to put it up.
        val at = timed?.indexOfLast { it.timeMs <= positionMs + 350 }?.coerceAtLeast(0) ?: -1
        val key = timed?.let { it[at] }
        if (key === sungAt) return
        if (context.getSystemService(PowerManager::class.java)?.isInteractive == false) return
        sungAt = key
        sung = timed?.let { Sung(it.getOrNull(at - 1)?.text.orEmpty(), it[at].text, it.getOrNull(at + 1)?.text.orEmpty()) }
        refresh(context, News.WORDS)
    }

    // ---- Drawing one ----

    internal suspend fun draw(context: Context, face: Face, id: Int) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val (w, h) = measure(context, manager, id, face)
        val density = context.resources.displayMetrics.density.coerceAtMost(3f)
        val (bitmap, zones) = picture(context, face, id, w, h, density)
        val views = RemoteViews(context.packageName, R.layout.widget_velvet)
        views.setImageViewBitmap(R.id.widget_picture, bitmap)
        val open = when (face) {
            Face.HEAR -> Doorway.HEAR
            Face.NOTE, Face.MOMENT -> Doorway.MOMENT
            Face.FOCUS -> Doorway.FOCUS
            Face.WEEK -> Doorway.REPLAY
            else -> Doorway.PLAYER
        }
        views.setOnClickPendingIntent(android.R.id.background, Doorway.to(context, open))
        val real = context.resources.displayMetrics.density
        // From the last to the first, as the first of them are on top.
        ZONES.forEachIndexed { i, (room, spot) ->
            val zone = zones.getOrNull(i)
            views.setViewVisibility(room, if (zone == null) View.GONE else View.VISIBLE)
            if (zone == null) return@forEachIndexed
            views.setViewPadding(
                room, (zone.at.left * real).roundToInt().coerceAtLeast(0), (zone.at.top * real).roundToInt().coerceAtLeast(0),
                ((w - zone.at.right) * real).roundToInt().coerceAtLeast(0), ((h - zone.at.bottom) * real).roundToInt().coerceAtLeast(0),
            )
            views.setContentDescription(spot, zone.label)
            views.setOnClickPendingIntent(spot, intent(context, zone.tap))
        }
        val end = Focus.end.value.takeIf { face == Face.FOCUS }
        views.setViewVisibility(R.id.widget_clock, if (end == null) View.GONE else View.VISIBLE)
        if (end != null) {
            views.setChronometerCountDown(R.id.widget_clock, true)
            views.setChronometer(R.id.widget_clock, end, null, true)
            views.setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_DIP, minOf(w, h) * .165f)
            views.setViewPadding(R.id.widget_clock, 0, 0, 0, (20 * real).roundToInt())
        }
        // A launcher that is gone, or that won't have the picture, is no reason to go down with it.
        runCatching { manager.updateAppWidget(id, views) }
    }

    private fun intent(context: Context, tap: Tap) = when (tap) {
        Tap.Toggle -> MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_TOGGLE)
        Tap.Next -> MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_NEXT)
        Tap.Previous -> MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_PREVIOUS)
        is Tap.Go -> Doorway.to(context, tap.place)
        is Tap.Do -> WidgetTaps.to(context, tap)
    }

    /** Portrait is as narrow as the launcher makes it and as tall; sideways is the other way about. */
    private fun measure(context: Context, manager: AppWidgetManager, id: Int, face: Face): Pair<Float, Float> {
        val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
        val sideways = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val w = options?.getInt(if (sideways) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: face.w
        val h = options?.getInt(if (sideways) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: face.h
        return w.coerceIn(40, 700).toFloat() to h.coerceIn(40, 500).toFloat()
    }

    internal suspend fun picture(context: Context, face: Face, id: Int, w: Float, h: Float, density: Float): Pair<Bitmap, List<Zone>> {
        // Found before any bitmap is made, so a change that comes meanwhile throws nothing large away.
        val scene = scene(context, face, id)
        val bitmap = Bitmap.createBitmap((w * density).roundToInt(), (h * density).roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { scale(density, density) }
        val pen = Pen(canvas, w, h, letters(context))
        pen.scene()
        return bitmap to pen.zones
    }

    private suspend fun scene(context: Context, face: Face, id: Int): Pen.() -> Unit {
        val says = says(context)
        val snapshot = MediaWidgetSnapshot.load(context)
        suspend fun now(px: Int) = Now(snapshot.title, snapshot.artist, cover(context, snapshot.artworkUrl, px), dye(context, snapshot.artworkUrl), snapshot.isPlaying, snapshot.hasPrevious, snapshot.hasNext, snapshot.hasTrack)
        return when (face) {
            Face.VINYL -> now(300).let { { vinyl(it, says) } }
            Face.CASSETTE -> now(96).let { { cassette(it, says) } }
            Face.COVER -> now(544).let { { cover(it, says) } }
            Face.RECORD -> now(400).let { { record(it, says) } }
            Face.STRIP -> now(240).let { { strip(it, says) } }
            Face.WORDS -> now(160).let { val line = sung.takeIf { _ -> snapshot.hasTrack }; { words(it, line, says) } }
            Face.MOMENT -> {
                val all = Moments.all.value
                // A different one each day, the newest on the day it was kept.
                val note = all.getOrNull(if (all.isEmpty() || System.currentTimeMillis() - all[0].time < DAY) 0 else ((System.currentTimeMillis() / DAY) % all.size).toInt())
                    ?.let { Pinned(it.text, it.title, DateTimeFormatter.ofPattern("d MMMM").format(Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault())), cover(context, it.art, 160), it.time) };
                { moment(note, says) }
            }
            Face.FOCUS -> {
                val left = Focus.end.value?.let { (it - SystemClock.elapsedRealtime()).toFloat() / (Focus.minutes * 60_000f) }
                dye(context, snapshot.artworkUrl).let { { focus(left, it, says) } }
            }
            Face.SHELF -> {
                val shelf = Shelves.of(context, id)
                val covers = coroutineScope { shelf.songs.take(10).map { song -> async { song.title to cover(context, song.thumbnailUrl, 240) } }.awaitAll() }
                val dye = dye(context, snapshot.artworkUrl);
                { shelf(Shelf(shelf.title, covers), id, dye, says) }
            }
            Face.TODAY -> {
                val song = SongOfTheDay.get(context)
                val art = cover(context, song?.thumbnailUrl, 544)
                val dye = dye(context, song?.thumbnailUrl);
                { today(song?.title, song?.artist.orEmpty(), art, dye, says) }
            }
            Face.WEEK -> {
                val week = ListeningStats.week()
                dye(context, snapshot.artworkUrl).let { { week(week.days, week.artist, it, says) } }
            }
            Face.LOVED -> { { button(Pen.HEART, context.getString(R.string.widget_loved), 0xFFF5B7C8.toInt(), 0xFF3A0F1C.toInt(), Tap.Do(WidgetTaps.LOVED)) } }
            Face.HEAR -> { { button(Pen.MIC, context.getString(R.string.whats_this_song), 0xFF8DF0FF.toInt(), 0xFF0B2A30.toInt(), Tap.Go(Doorway.HEAR)) } }
            Face.NOTE -> { { button(Pen.PENCIL, context.getString(R.string.moment_short), 0xFFFFF3C9.toInt(), 0xFF33260A.toInt(), Tap.Go(Doorway.MOMENT)) } }
            Face.NIGHT -> { { button(Pen.MOON, context.getString(R.string.widget_night), 0xFFC9BDF5.toInt(), 0xFF1B1238.toInt(), Tap.Do(WidgetTaps.NIGHT)) } }
        }
    }

    // ---- What they are made of ----

    private var letters: Letters? = null
    internal fun letters(context: Context): Letters = letters ?: run {
        fun face(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val hand = runCatching { Typeface.createFromAsset(context.assets, "composeResources/com.music.bitchord.sharedui.resources/font/hand_regular.ttf") }.getOrDefault(Typeface.SERIF)
        Letters(face(R.font.anek_medium), face(R.font.anek_semibold), face(R.font.anek_bold), face(R.font.anek_extrabold), hand)
    }.also { letters = it }

    private val covers = LruCache<String, Bitmap>(24)

    private suspend fun cover(context: Context, url: String?, px: Int): Bitmap? {
        val from = url.artworkAt(px) ?: return null
        covers["$px$from"]?.let { return it }
        val request = ImageRequest.Builder(context).data(from).size(px).scale(Scale.FILL).allowHardware(false).build()
        val got = withTimeoutOrNull(4_000) { runCatching { (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap() }.getOrNull() }
        return got?.also { covers.put("$px$from", it) }
    }

    private suspend fun dye(context: Context, url: String?): Dye = readTint(context, url).let { Dye(it.deep.toArgb(), it.mid.toArgb(), it.lift.toArgb(), it.accent.toArgb()) }

    private fun says(context: Context): Says = with(context) {
        Says(
            getString(R.string.widget_play), getString(R.string.widget_pause), getString(R.string.widget_next), getString(R.string.widget_previous), getString(R.string.widget_open_bitchord),
            getString(R.string.widget_nothing_played), getString(R.string.widget_no_words), getString(R.string.moment_short), getString(R.string.widget_moment_ask),
            getString(R.string.focus_channel), getString(R.string.widget_focus_start), getString(R.string.widget_play_all), getString(R.string.widget_pick), getString(R.string.widget_today),
            getString(R.string.widget_today_none), getString(R.string.widget_week), { getString(R.string.widget_mostly, it) }, getString(R.string.widget_week_none),
        )
    }

    private const val DAY = 86_400_000L
    /** Each a room as large as the widget, padded down to a spot in it: older phones let a widget move nothing else. */
    private val ZONES = listOf(
        R.id.widget_room_1 to R.id.widget_spot_1, R.id.widget_room_2 to R.id.widget_spot_2, R.id.widget_room_3 to R.id.widget_spot_3, R.id.widget_room_4 to R.id.widget_spot_4,
        R.id.widget_room_5 to R.id.widget_spot_5, R.id.widget_room_6 to R.id.widget_spot_6, R.id.widget_room_7 to R.id.widget_spot_7, R.id.widget_room_8 to R.id.widget_spot_8,
        R.id.widget_room_9 to R.id.widget_spot_9, R.id.widget_room_10 to R.id.widget_spot_10, R.id.widget_room_11 to R.id.widget_spot_11, R.id.widget_room_12 to R.id.widget_spot_12,
    )
}
