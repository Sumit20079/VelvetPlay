package com.music.velvet

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import android.os.Handler
import android.os.Looper
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.PlayerDeepLink
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.velvet.ui.FloatingWords
import com.music.velvet.ui.LocalTint
import com.music.velvet.ui.raised
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The line being sung, floating: real glass over the app's own pages, frosted over everybody else's. */
object Floating {
    private const val INSIDE = "velvet_float"
    private const val OVER = "velvet_float_over"
    private const val HEIGHT = "velvet_float_at"
    private const val QUIET = 2_000L

    data class Line(val song: Song, val before: String, val now: String)

    private val _on = MutableStateFlow(false)
    /** Over the app's own pages. */
    val on: StateFlow<Boolean> = _on.asStateFlow()
    private val _over = MutableStateFlow(false)
    /** Over other apps as well. */
    val over: StateFlow<Boolean> = _over.asStateFlow()
    private val _line = MutableStateFlow<Line?>(null)
    val line: StateFlow<Line?> = _line.asStateFlow()
    private var playing = false
    /** Whether anything has been played since the app was opened: before that, words over the page are only in the way. */
    private var played = false
    private var pane: Pane? = null
    private val clock = Handler(Looper.getMainLooper())

    /** Where on the page it was last left. Null until it has been moved. */
    internal var place by mutableStateOf<Offset?>(null)

    fun open() {
        _on.value = AppSettings.note(INSIDE) == "yes"
        _over.value = AppSettings.note(OVER) == "yes"
    }

    fun set(on: Boolean) { _on.value = on; AppSettings.note(INSIDE, if (on) "yes" else null); if (!on) { _line.value = null; pane?.gone() } }
    fun setOver(on: Boolean) { _over.value = on; AppSettings.note(OVER, if (on) "yes" else null); if (!on) pane?.gone() }

    fun allowed(context: Context) = Settings.canDrawOverlays(context)
    fun askAllowance(context: Context) {
        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Told twice a second where in [lines] [song] is, on the main thread. */
    fun follow(context: Context, song: Song, lines: List<LyricLine>?, positionMs: Long) {
        if (!_on.value) return
        val timed = lines?.takeIf { all -> all.any { it.timeMs > 0 } }?.filter { it.text.isNotBlank() }
        val at = timed?.indexOfLast { it.timeMs <= positionMs + 250 } ?: -1
        // Nothing before the first word: an empty pane is only in the way.
        _line.value = if (!played || timed == null || at < 0) null else Line(song, timed.getOrNull(at - 1)?.text.orEmpty(), timed[at].text)
        show(context)
    }

    fun sounding(context: Context, playing: Boolean) {
        clock.removeCallbacksAndMessages(null)
        if (playing) { played = true; this.playing = true; show(context) }
        // Sound that only stops to load goes on again: taking a window down and putting it up each time flickers, and is work that a slow phone hasn't time for.
        else clock.postDelayed({ this.playing = false; show(context) }, QUIET)
    }

    /** Closed by hand is off, until it is turned on again: a new song is no reason to come back. */
    internal fun shut(context: Context) {
        set(false)
        if (AppSettings.note(TOLD) == null) {
            AppSettings.note(TOLD, "yes")
            Toast.makeText(context, R.string.float_off, Toast.LENGTH_LONG).show()
        }
    }
    private const val TOLD = "velvet_float_told"

    private fun show(context: Context) {
        val now = _line.value
        val here = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (!_on.value || !_over.value || !playing || here || now == null || (pane?.up != true && !allowed(context))) { pane?.gone(); return }
        // A phone that won't have the window is no reason to stop the music with it.
        runCatching { (pane ?: Pane(context.applicationContext).also { pane = it }).say(now) }.onFailure { pane = null }
    }

    /** A window of its own over whatever app is open. What is behind it is another app's, so it can be blurred but not bent. */
    private class Pane(private val context: Context) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private val density = context.resources.displayMetrics.density
        private fun px(dp: Number) = (dp.toFloat() * density).roundToInt()
        private val before = words(R.font.anek_medium, 14f, 1, .8f)
        private val now = words(R.font.anek_extrabold, 20f, 2, 1f)
        private val cover = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; round(this, 20f); setBackgroundColor(0x22FFFFFF) }
        private val body = GradientDrawable().apply { cornerRadius = px(34).toFloat(); setStroke(px(1), 0x3DFFFFFF) }
        private val dialog = Dialog(context, R.style.Theme_Velvet_Floating)
        private var art: String? = null
        private var loading: Job? = null

        private fun words(face: Int, size: Float, lines: Int, alpha: Float) = TextView(context).apply {
            typeface = runCatching { ResourcesCompat.getFont(context, face) }.getOrNull()
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); setTextColor(Color.WHITE); this.alpha = alpha
            maxLines = lines; ellipsize = TextUtils.TruncateAt.END; includeFontPadding = false
            setShadowLayer(6f, 0f, 2f, 0x66000000)
        }

        private fun round(view: View, dp: Float) {
            view.clipToOutline = true
            view.outlineProvider = object : ViewOutlineProvider() { override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, px(dp).toFloat()) }
        }

        init {
            val close = ImageView(context).apply {
                setImageResource(R.drawable.ic_float_close); scaleType = ImageView.ScaleType.CENTER; setBackgroundColor(0x29FFFFFF); round(this, 18f)
                contentDescription = context.getString(R.string.float_close); setOnClickListener { shut(context) }
            }
            val text = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(before); addView(now, LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(2) })
            }
            val row = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(px(13), px(11), px(11), px(11))
                addView(cover, LinearLayout.LayoutParams(px(54), px(54)))
                addView(text, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = px(13); marginEnd = px(10) })
                addView(close, LinearLayout.LayoutParams(px(44), px(44)))
            }
            dialog.setCancelable(false)
            dialog.setContentView(row, android.view.ViewGroup.LayoutParams(-1, -2))
            val window = dialog.window!!
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            window.setBackgroundDrawable(body)
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            window.attributes = window.attributes.apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                width = minOf(context.resources.displayMetrics.widthPixels - px(24), px(520)); height = WindowManager.LayoutParams.WRAP_CONTENT
                y = AppSettings.note(HEIGHT)?.toIntOrNull() ?: px(96)
                format = PixelFormat.TRANSLUCENT; windowAnimations = android.R.style.Animation_Toast
            }
            frost(window)
            drag(row, window)
        }

        /** Frosted where the phone blurs behind windows; a solid dark bar where it doesn't, or not for now to save its battery. */
        private fun frost(window: Window) {
            body.setColor(SOLID)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            val manager = context.getSystemService(WindowManager::class.java)
            fun wear(blurs: Boolean) { body.setColor(if (blurs) FROST else SOLID); window.setBackgroundBlurRadius(if (blurs) px(26) else 0) }
            wear(manager.isCrossWindowBlurEnabled)
            manager.addCrossWindowBlurEnabledListener(context.mainExecutor) { wear(it) }
        }

        private fun drag(row: View, window: Window) {
            val slop = ViewConfiguration.get(context).scaledTouchSlop
            var downY = 0f; var startY = 0; var moved = false
            row.setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downY = event.rawY; startY = window.attributes.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dy = event.rawY - downY
                        if (moved || abs(dy) > slop) {
                            moved = true
                            window.attributes = window.attributes.apply { y = (startY + dy.roundToInt()).coerceIn(px(28), context.resources.displayMetrics.heightPixels - view.height - px(20)) }
                        }
                    }
                    MotionEvent.ACTION_UP -> if (moved) AppSettings.note(HEIGHT, window.attributes.y.toString()) else {
                        view.performClick()
                        context.startActivity(Intent(context, MainActivity::class.java).putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    }
                }
                true
            }
        }

        fun say(line: Line) {
            if (now.text.toString() != line.now || before.text.toString() != line.before) {
                before.text = line.before
                before.visibility = if (line.before.isBlank()) View.GONE else View.VISIBLE
                now.text = line.now
                now.alpha = .3f; now.translationY = px(6).toFloat(); now.animate().alpha(1f).translationY(0f).setDuration(260).start()
            }
            if (art != line.song.thumbnailUrl) {
                art = line.song.thumbnailUrl
                cover.setImageDrawable(null)
                loading?.cancel()
                loading = scope.launch { picture(art)?.let(cover::setImageBitmap) }
            }
            if (!dialog.isShowing) dialog.show()
        }

        private suspend fun picture(url: String?): Bitmap? = runCatching {
            SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(url ?: return null).size(px(54)).scale(Scale.FILL).allowHardware(false).build()).image?.toBitmap()
        }.getOrNull()

        val up get() = dialog.isShowing
        fun gone() { if (dialog.isShowing) runCatching { dialog.dismiss() } }
    }

    private const val FROST = 0x8F0F2230.toInt()
    private const val SOLID = 0xF20F2230.toInt()
}

/** The floating line over the app's own pages, made of glass that bends what is under it. */
@Composable
fun FloatingHere(up: Boolean, onOpen: () -> Unit) {
    val on by Floating.on.collectAsStateWithLifecycle()
    val line by Floating.line.collectAsStateWithLifecycle()
    val now = line ?: return
    if (!on || !up) return
    val context = LocalContext.current
    val shape = RoundedCornerShape(38.dp)
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp)) {
        var size by remember { mutableStateOf(IntSize.Zero) }
        val room by rememberUpdatedState(IntSize(constraints.maxWidth, constraints.maxHeight))
        fun held(at: Offset) = Offset(at.x.coerceIn(0f, (room.width - size.width).coerceAtLeast(0).toFloat()), at.y.coerceIn(0f, (room.height - size.height).coerceAtLeast(0).toFloat()))
        val open by rememberUpdatedState(onOpen)
        val first = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.toPx() }
        Box(
            Modifier.offset { held(Floating.place ?: Offset(0f, first)).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }.onSizeChanged { size = it }
                .pointerInput(Unit) { detectDragGestures { change, by -> change.consume(); Floating.place = held((Floating.place ?: Offset(0f, first)) + by) } },
        ) {
            FloatingWords(
                now.before, now.now, PlayerPlatform.host.rememberRemoteArtworkUrl(now.song),
                Modifier.fillMaxWidth().then(if (isGlassSupported()) Modifier.liquidGlass(shape, androidx.compose.ui.graphics.Color.Black.copy(alpha = .16f)) else Modifier.raised(shape, LocalTint.current.mid)),
                { open() },
            ) { Floating.shut(context) }
        }
    }
}
