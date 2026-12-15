package com.aashu.minilauncher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/** Hosts real Android widgets (KWGT, clocks, system widgets) inside the Home grid. */
object AwHost {
    private const val HOST_ID = 1024
    lateinit var host: AppWidgetHost
    lateinit var mgr: AppWidgetManager

    fun init(ctx: Context) {
        mgr = AppWidgetManager.getInstance(ctx)
        host = AppWidgetHost(ctx.applicationContext, HOST_ID)
    }

    fun providers(): List<AppWidgetProviderInfo> = try { mgr.installedProviders } catch (_: Exception) { emptyList() }
}

@Composable
fun HostedWidget(awId: Int, w: Dp, h: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val info = remember(awId) { try { AwHost.mgr.getAppWidgetInfo(awId) } catch (_: Exception) { null } }
    if (info == null) {
        Box(modifier.glass(), contentAlignment = Alignment.Center) {
            Text("Widget unavailable", color = LocalFg.current.copy(alpha = 0.6f), fontSize = 12.sp)
        }
        return
    }
    AndroidView(
        factory = { c -> AwHost.host.createView(c, awId, info) },
        modifier = modifier,
        update = { v -> v.updateAppWidgetSize(null, w.value.toInt(), h.value.toInt(), w.value.toInt(), h.value.toInt()) }
    )
}
