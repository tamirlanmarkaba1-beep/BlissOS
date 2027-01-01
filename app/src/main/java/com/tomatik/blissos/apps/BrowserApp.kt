package com.tomatik.blissos.apps

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.ui.Field
import com.tomatik.blissos.ui.MenuRow
import com.tomatik.blissos.window.BlissWindow
import com.tomatik.blissos.window.WindowSession

private class Tab(val web: WebView) {
    var title by mutableStateOf("Новая вкладка")
    var url by mutableStateOf("")
}

private class BrowserSession(private val context: Activity, home: String) : WindowSession {
    val tabs = mutableStateListOf<Tab>()
    var current by mutableStateOf(0)

    init { newTab(home) }

    @SuppressLint("SetJavaScriptEnabled")
    fun newTab(url: String) {
        val web = WebView(context)
        val tab = Tab(web)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            builtInZoomControls = true
            displayZoomControls = false
            allowFileAccess = false
        }
        web.webViewClient = object : WebViewClient() {
            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) { tab.url = url }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView, title: String) { tab.title = title }
        }
        tab.url = url
        web.loadUrl(url)
        tabs.add(tab)
        current = tabs.lastIndex
    }

    fun closeTab(i: Int) {
        if (tabs.size == 1) return
        val tab = tabs.removeAt(i)
        (tab.web.parent as? ViewGroup)?.removeView(tab.web)
        tab.web.destroy()
        current = current.coerceAtMost(tabs.lastIndex)
    }

    override fun dispose() {
        tabs.forEach { (it.web.parent as? ViewGroup)?.removeView(it.web); it.web.destroy() }
        tabs.clear()
    }
}

private fun toUrl(input: String): String {
    val t = input.trim()
    return when {
        t.startsWith("http://") || t.startsWith("https://") -> t
        '.' in t && ' ' !in t -> "https://$t"
        else -> "https://duckduckgo.com/?q=${Uri.encode(t)}"
    }
}

@Composable
fun BrowserApp(app: BlissApp, activity: Activity, window: BlissWindow) {
    val session = remember(window.id) {
        window.session as? BrowserSession
            ?: BrowserSession(activity, app.library.bookmarks.firstOrNull() ?: "https://duckduckgo.com").also { window.session = it }
    }
    val tab = session.tabs.getOrNull(session.current) ?: return
    var address by remember(tab, tab.url) { mutableStateOf(tab.url) }
    var showBookmarks by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            session.tabs.forEachIndexed { i, t ->
                InputChip(
                    selected = i == session.current,
                    onClick = { session.current = i },
                    label = { Text(t.title.take(18), maxLines = 1) },
                    trailingIcon = { Icon(Icons.Filled.Close, "Закрыть вкладку", Modifier.size(16.dp).clickable { session.closeTab(i) }) },
                    modifier = Modifier.padding(horizontal = 3.dp),
                )
            }
            IconButton({ session.newTab("https://duckduckgo.com") }) { Icon(Icons.Filled.Add, "Новая вкладка") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ tab.web.goBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
            IconButton({ tab.web.goForward() }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Вперёд") }
            IconButton({ tab.web.reload() }) { Icon(Icons.Filled.Refresh, "Обновить") }
            Field(address, { address = it }, "Адрес или запрос", Modifier.weight(1f)) { tab.web.loadUrl(toUrl(address)) }
            IconButton({
                if (tab.url in app.library.bookmarks) app.library.bookmarks.remove(tab.url) else app.library.bookmarks.add(tab.url)
                app.library.save()
            }) { Icon(if (tab.url in app.library.bookmarks) Icons.Filled.Star else Icons.Filled.StarBorder, "В закладки") }
            IconButton({ showBookmarks = !showBookmarks }) { Icon(Icons.Filled.Bookmarks, "Закладки") }
        }
        if (showBookmarks) {
            app.library.bookmarks.forEach { url -> MenuRow(url, { tab.web.loadUrl(url); showBookmarks = false }) }
        }
        AndroidView(
            factory = { FrameLayout(it) },
            update = { host ->
                if (tab.web.parent !== host) {
                    (tab.web.parent as? ViewGroup)?.removeView(tab.web)
                    host.removeAllViews()
                    host.addView(tab.web, FrameLayout.LayoutParams(-1, -1))
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}
