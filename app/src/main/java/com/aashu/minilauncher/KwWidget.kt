package com.aashu.minilauncher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** A text layer of a KWGT-style widget. Position (x, y) is the layer centre, 0..1 of the widget size. */
data class Layer(
    val src: String = "text",
    val text: String = "",
    val size: Float = 24f,
    val color: Int = -1,
    val font: Int = 0,
    val weight: Int = 1,
    val x: Float = 0.5f,
    val y: Float = 0.5f
)

data class KwConfig(
    val layers: List<Layer> = emptyList(),
    val bg: Int = -1,
    val bgAlpha: Float = 0f,
    val radius: Float = 24f,
    val shadow: Boolean = true,
    val h24: Boolean = false,
    val city: String = ""
)

val SOURCES = listOf(
    "time" to "Time", "time_sec" to "Time + seconds", "hour" to "Hour", "minute" to "Minute",
    "date" to "Date", "day" to "Weekday", "battery" to "Battery", "weather" to "Weather",
    "temp" to "Temperature", "ram" to "RAM usage", "storage" to "Storage usage",
    "quote" to "Quote / note", "goal" to "Daily goal", "text" to "Custom text"
)
fun srcName(s: String) = SOURCES.firstOrNull { it.first == s }?.second ?: s

val kwFonts = listOf(FontFamily.Default, FontFamily.SansSerif, FontFamily.Serif, FontFamily.Monospace, FontFamily.Cursive)
val kwFontNames = listOf("Default", "Sans", "Serif", "Mono", "Cursive")
val kwWeights = listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Bold, FontWeight.Black)
val kwWeightNames = listOf("Light", "Regular", "Bold", "Black")
val kwPalette = listOf(
    0xFFFFFFFFL, 0xFF000000L, 0xFFFF3B30L, 0xFFFF9500L, 0xFFFFCC00L,
    0xFF34C759L, 0xFF00C7BEL, 0xFF0A84FFL, 0xFF5E5CE6L, 0xFFFF2D92L
).map { it.toInt() }

fun KwConfig.toJson(): String {
    val a = JSONArray()
    layers.forEach { l ->
        a.put(
            JSONObject().put("s", l.src).put("t", l.text).put("z", l.size.toDouble()).put("c", l.color)
                .put("f", l.font).put("w", l.weight).put("x", l.x.toDouble()).put("y", l.y.toDouble())
        )
    }
    return JSONObject().put("layers", a).put("bg", bg).put("ba", bgAlpha.toDouble())
        .put("r", radius.toDouble()).put("sh", shadow).put("h24", h24).put("city", city).toString()
}

fun kwFromJson(s: String): KwConfig = try {
    val o = JSONObject(s)
    val a = o.getJSONArray("layers")
    KwConfig(
        layers = (0 until a.length()).map {
            val l = a.getJSONObject(it)
            Layer(
                l.getString("s"), l.optString("t"), l.optDouble("z", 24.0).toFloat(), l.optInt("c", -1),
                l.optInt("f", 0), l.optInt("w", 1), l.optDouble("x", 0.5).toFloat(), l.optDouble("y", 0.5).toFloat()
            )
        },
        bg = o.optInt("bg", -1), bgAlpha = o.optDouble("ba", 0.0).toFloat(), radius = o.optDouble("r", 24.0).toFloat(),
        shadow = o.optBoolean("sh", true), h24 = o.optBoolean("h24", false), city = o.optString("city")
    )
} catch (_: Exception) {
    KwConfig()
}

object KwPreset {
    /** Samsung One UI lock-screen look: hour over minute, thin digits, date on top, battery below. */
    fun samsungStacked() = KwConfig(
        listOf(
            Layer("date", size = 16f, y = 0.10f),
            Layer("hour", size = 76f, y = 0.35f, weight = 0),
            Layer("minute", size = 76f, y = 0.67f, weight = 0),
            Layer("battery", size = 14f, y = 0.92f)
        )
    )

    fun samsungClassic() = KwConfig(
        listOf(
            Layer("date", size = 16f, y = 0.22f),
            Layer("time", size = 80f, y = 0.55f, weight = 0),
            Layer("battery", size = 14f, y = 0.86f)
        )
    )

    fun weather() = KwConfig(
        listOf(
            Layer("temp", size = 52f, y = 0.35f, weight = 0),
            Layer("weather", size = 16f, y = 0.62f),
            Layer("date", size = 13f, y = 0.85f)
        ),
        bg = -1, bgAlpha = 0.10f
    )

    fun quote() = KwConfig(listOf(Layer("quote", size = 20f, y = 0.5f)))

    fun custom() = KwConfig(
        listOf(Layer("time", size = 40f, y = 0.4f), Layer("text", text = "Custom text", size = 18f, y = 0.75f)),
        bg = -1, bgAlpha = 0.10f
    )
}

data class SysInfo(val battery: Int, val charging: Boolean, val ram: Int, val storage: Int)

fun readSys(ctx: Context): SysInfo {
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val bat = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    val st = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    val ram = if (mi.totalMem > 0) (100 - mi.availMem * 100 / mi.totalMem).toInt() else 0
    val sf = StatFs(Environment.getDataDirectory().path)
    val sto = if (sf.totalBytes > 0) (100 - sf.availableBytes * 100 / sf.totalBytes).toInt() else 0
    return SysInfo(
        bat, st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL, ram, sto
    )
}

class WidgetData(
    val now: Date, val sys: SysInfo, val weather: Weather?, val quote: String, val goal: String
)

private fun fmt(p: String, d: Date) = SimpleDateFormat(p, Locale.ENGLISH).format(d)

fun resolve(l: Layer, d: WidgetData, h24: Boolean): String = when (l.src) {
    "time" -> fmt(if (h24) "HH:mm" else "h:mm", d.now)
    "time_sec" -> fmt(if (h24) "HH:mm:ss" else "h:mm:ss", d.now)
    "hour" -> fmt(if (h24) "HH" else "hh", d.now)
    "minute" -> fmt("mm", d.now)
    "date" -> fmt("EEE, d MMM", d.now)
    "day" -> fmt("EEEE", d.now)
    "battery" -> "${d.sys.battery}%" + if (d.sys.charging) " \u26A1" else ""
    "weather" -> d.weather?.let { "${it.temp}\u00B0 ${it.text}" } ?: "Weather"
    "temp" -> d.weather?.let { "${it.temp}\u00B0" } ?: "--\u00B0"
    "ram" -> "RAM ${d.sys.ram}%"
    "storage" -> "Storage ${d.sys.storage}%"
    "quote" -> d.quote
    "goal" -> d.goal.ifBlank { "Set a goal" }
    else -> l.text
}

@Composable
fun rememberWidgetData(cfg: KwConfig, quote: String, goal: String): WidgetData {
    val ctx = LocalContext.current
    val needSec = cfg.layers.any { it.src == "time_sec" }
    val needWeather = cfg.layers.any { it.src == "weather" || it.src == "temp" }
    val now by produceState(initialValue = Date(), needSec) {
        while (true) {
            value = Date()
            delay(if (needSec) 1000L else 60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    val sys by produceState(initialValue = SysInfo(0, false, 0, 0)) {
        while (true) { value = readSys(ctx); delay(30_000L) }
    }
    val weather by produceState<Weather?>(initialValue = null, cfg.city, needWeather) {
        while (needWeather) {
            value = WeatherRepo.get(ctx, cfg.city)
            delay(30 * 60_000L)
        }
    }
    return WidgetData(now, sys, weather, quote, goal)
}

@Composable
fun KwWidgetView(
    cfg: KwConfig, quote: String, goal: String, modifier: Modifier = Modifier,
    selected: Int = -1, onLayerMove: ((Int, Float, Float) -> Unit)? = null, onLayerTap: ((Int) -> Unit)? = null
) {
    val data = rememberWidgetData(cfg, quote, goal)
    val shape = RoundedCornerShape(cfg.radius.dp)
    BoxWithConstraints(modifier.clip(shape).background(Color(cfg.bg).copy(alpha = cfg.bgAlpha))) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        cfg.layers.forEachIndexed { i, l ->
            key(i) {
                var sz by remember { mutableStateOf(IntSize.Zero) }
                val moveNow by rememberUpdatedState(onLayerMove)
                val tapNow by rememberUpdatedState(onLayerTap)
                var m = Modifier
                    .offset { IntOffset((l.x * wPx - sz.width / 2f).roundToInt(), (l.y * hPx - sz.height / 2f).roundToInt()) }
                    .onSizeChanged { sz = it }
                if (onLayerMove != null) {
                    m = m.pointerInput(i) { detectDragGestures { c, d -> c.consume(); moveNow?.invoke(i, d.x / wPx, d.y / hPx) } }
                        .pointerInput(i) { detectTapGestures { tapNow?.invoke(i) } }
                }
                if (i == selected) m = m.border(1.dp, Color(0xFF0A84FF), RoundedCornerShape(6.dp))
                Text(
                    resolve(l, data, cfg.h24),
                    modifier = m,
                    color = Color(l.color),
                    fontSize = l.size.sp,
                    fontWeight = kwWeights[l.weight.coerceIn(0, 3)],
                    fontFamily = kwFonts[l.font.coerceIn(0, kwFonts.size - 1)],
                    maxLines = 1,
                    softWrap = false,
                    style = if (cfg.shadow) TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 3f), 8f)) else TextStyle.Default
                )
            }
        }
    }
}
