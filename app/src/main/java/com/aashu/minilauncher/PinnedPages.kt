package com.aashu.minilauncher

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

fun hideKb(v: View) {
    (v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
        .hideSoftInputFromWindow(v.windowToken, 0)
}

/**
 * Pager whose pages can be switched on/off from Settings. It is re-created when the page list changes
 * (and starts on the page the user was on), and it always drops focus + keyboard after a swipe.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PagerHost(
    pages: List<String>, curPage: String, navReq: Pair<String, Int>, handled: Int,
    onHandled: (Int) -> Unit, onPage: (String) -> Unit,
    content: @Composable (name: String, settled: Boolean, current: Boolean) -> Unit
) {
    val view = LocalView.current
    val focus = LocalFocusManager.current
    key(pages) {
        val pager = rememberPagerState(initialPage = pages.indexOf(curPage).coerceAtLeast(0)) { pages.size }
        LaunchedEffect(navReq) {
            if (navReq.second > handled) {
                val i = pages.indexOf(navReq.first)
                if (i >= 0 && i != pager.currentPage) pager.animateScrollToPage(i)
                onHandled(navReq.second)
            }
        }
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.collect { i ->
                onPage(pages[i.coerceIn(0, pages.size - 1)])
                focus.clearFocus()
                hideKb(view)
            }
        }
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
            content(pages[i], pager.settledPage == i, pager.currentPage == i)
        }
    }
}

/**
 * "Pinned app" page. Android cannot embed another app inside a launcher page, so this page shows the app
 * and (optionally) opens it as soon as you settle on the page. Press Home to come back.
 */
@Composable
fun PinnedAppPage(
    slot: Int, pkg: String, apps: List<AppItem>, autoOpen: Boolean, setAuto: (Boolean) -> Unit,
    settled: Boolean, fs: Float, onRemove: () -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    val app = apps.firstOrNull { it.pkg == pkg }
    LaunchedEffect(settled, pkg, autoOpen) {
        if (settled && app != null && autoOpen) {
            delay(450)
            launchPkg(ctx, pkg)
        }
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        T("Swipe right $slot", 14, fs, a = 0.5f)
        Spacer(Modifier.height(16.dp))
        if (app == null) {
            T(if (pkg.isEmpty()) "No app pinned" else "App not available", 22, fs, w = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            GlassRow("Choose app", 18, fs) { nav("pickpin$slot") }
        } else {
            Column(
                Modifier.width(220.dp).liquid({ launchPkg(ctx, pkg) }).glass(RoundedCornerShape(30.dp)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIcon(app, 0, LocalFg.current, 96.dp)
                Spacer(Modifier.height(12.dp))
                T(app.label, 22, fs, w = FontWeight.SemiBold)
                T("Tap to open", 13, fs, a = 0.55f)
            }
            Spacer(Modifier.height(20.dp))
            GlassRow("Auto open: ${if (autoOpen) "On" else "Off"}", 16, fs) { setAuto(!autoOpen) }
            GlassRow("Change app", 16, fs) { nav("pickpin$slot") }
            GlassRow("Remove app", 16, fs) { onRemove() }
        }
    }
}

@Composable
fun AppPickScreen(
    title: String, apps: List<AppItem>, current: String, fs: Float,
    onPick: (String) -> Unit, back: String, nav: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        GlassRow("\u2190  $title", 22, fs) { nav(back) }
        LazyColumn {
            item { ListRow("None (remove app)", fs, fav = current.isEmpty()) { onPick(""); nav(back) } }
            items(apps, key = { it.pkg }) { a ->
                ListRow(a.label, fs, fav = a.pkg == current) { onPick(a.pkg); nav(back) }
            }
        }
    }
}
