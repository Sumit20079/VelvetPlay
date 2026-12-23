package com.music.bitchord.data.web

import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Web pages run in a process of their own. When that one dies (the phone is short of memory, or
 * the page broke it) Android closes the whole app, unless every page says it has dealt with it.
 * Every WebView the app opens uses this, or answers [onRenderProcessGone] itself.
 */
internal open class SafeWebViewClient(private val onGone: () -> Unit) : WebViewClient() {
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        onGone()
        return true
    }
}

/** How often a page that died is opened again before it is left closed. */
internal const val PAGE_LIVES = 3
