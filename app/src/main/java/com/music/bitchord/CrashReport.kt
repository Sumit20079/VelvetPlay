package com.music.bitchord

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.net.toUri
import java.io.File
import kotlin.system.exitProcess

/**
 * Shows the listener why the app died, with a Copy button. Nothing is sent anywhere.
 *
 * Kotlin crashes are shown as they happen. Native crashes and freezes kill the process
 * outright, so those are read back from Android on the next launch (Android 11 and up).
 */
object CrashReport {
    private const val EXTRA = "report"
    /** Always the newest release's file, whatever its number. */
    private const val NEWEST = "https://github.com/Sumit20079/VelvetPlay/releases/latest/download/VelvetPlay.apk"
    private const val MAX = 60_000 // Binder refuses an intent much over this

    /** True in the crash screen's own process, which must not start the rest of the app. */
    fun isCrashProcess(): Boolean =
        runCatching { File("/proc/self/cmdline").readText().trimEnd('\u0000') }.getOrDefault("").endsWith(":crash")

    /** Called before anything else in the app can fail. */
    fun install(app: Application) {
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { show(app, "Crash on ${thread.name}\n\n${error.stackTraceToString()}") }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    fun showLastNativeCrash(app: Application) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val prefs = app.getSharedPreferences("crash_report", Context.MODE_PRIVATE)
            val last = app.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(null, 0, 10)
                .firstOrNull { it.processName == app.packageName && it.reason in SILENT } ?: return
            if (last.timestamp <= prefs.getLong("seen", 0)) return
            prefs.edit().putLong("seen", last.timestamp).commit()
            val kind = if (last.reason == ApplicationExitInfo.REASON_ANR) "Froze" else "Native crash"
            val trace = last.traceInputStream?.use { it.readBytes() }?.let(::readable).orEmpty()
            show(app, "$kind (${last.reason}/${last.status}) ${last.description.orEmpty()}\n\n$trace")
        }
    }

    private val SILENT = setOf(
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_ANR,
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
    )

    /** Android hands back a native crash as binary; the names inside it are what matter. */
    internal fun readable(bytes: ByteArray): String =
        Regex("[\\x20-\\x7E\\n\\t]{4,}").findAll(String(bytes, Charsets.ISO_8859_1)).joinToString("\n") { it.value }

    private fun show(context: Context, details: String) {
        val report = "Velvet Play ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n$details"
        context.startActivity(
            Intent(context, CrashActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(EXTRA, report.take(MAX)),
        )
    }

    /** Plain Android views in a process of its own, so what broke the app cannot break this. */
    class CrashActivity : Activity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val report = intent.getStringExtra(EXTRA).orEmpty()
            val pad = (20 * resources.displayMetrics.density).toInt()
            setContentView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                fitsSystemWindows = true
                setBackgroundColor(0xFF0B2A25.toInt())
                addView(TextView(context).apply {
                    setPadding(pad, pad * 2, pad, pad)
                    textSize = 18f
                    setTextColor(0xFFF0E8D8.toInt())
                    text = "Velvet Play crashed. Your songs, playlists and settings are safe.\n\nIf it keeps happening, get the newest version, or put the look back to how it came."
                })
                addView(Button(context).apply {
                    text = "Copy report"
                    setOnClickListener {
                        getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("Velvet Play crash", report))
                        text = "Copied"
                    }
                })
                addView(Button(context).apply {
                    // By the browser, and not the app's own updater: whatever broke may be in it.
                    text = "Get the newest version"
                    setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, NEWEST.toUri())) } }
                })
                addView(Button(context).apply {
                    text = "Put the look back to how it came"
                    setOnClickListener {
                        // The app itself is not running, so nothing else has this file open.
                        getSharedPreferences("bitchord_settings", Context.MODE_PRIVATE).edit()
                            .remove("velvet_look").remove("velvet_lettering").remove("velvet_hue").putBoolean("animated_canvas", false).commit()
                        text = "Done. Open the app again"
                    }
                })
                addView(Button(context).apply {
                    text = "Open the app again"
                    setOnClickListener {
                        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
                        finish()
                    }
                })
                addView(ScrollView(context).apply {
                    addView(TextView(context).apply {
                        setPadding(pad, pad, pad, pad)
                        textSize = 11f
                        typeface = Typeface.MONOSPACE
                        setTextColor(0xFFF0E8D8.toInt())
                        setTextIsSelectable(true)
                        text = report
                    })
                })
            })
        }
    }
}
