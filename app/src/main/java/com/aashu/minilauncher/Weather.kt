package com.aashu.minilauncher

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Weather(val temp: Int, val text: String)

/** Tiny weather client (Open-Meteo, no API key). The city is typed once in the widget editor. */
object WeatherRepo {
    private fun http(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        return try {
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun codeText(c: Int) = when (c) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..67 -> "Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        in 95..99 -> "Thunderstorm"
        else -> "-"
    }

    private fun parse(s: String): Weather? = try {
        val o = JSONObject(s)
        Weather(o.getInt("t"), codeText(o.getInt("c")))
    } catch (_: Exception) {
        null
    }

    suspend fun get(ctx: Context, city: String): Weather? = withContext(Dispatchers.IO) {
        if (city.isBlank()) return@withContext null
        val p = ctx.getSharedPreferences("mini", Context.MODE_PRIVATE)
        val key = "wx_" + city.trim().lowercase()
        val cached = p.getString(key, null)
        val fresh = System.currentTimeMillis() - p.getLong(key + "_ts", 0L) < 30 * 60_000L
        if (cached != null && fresh) return@withContext parse(cached)
        try {
            val g = JSONObject(http("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + URLEncoder.encode(city.trim(), "UTF-8")))
            val r0 = g.getJSONArray("results").getJSONObject(0)
            val lat = r0.getDouble("latitude")
            val lon = r0.getDouble("longitude")
            val w = JSONObject(
                http("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto")
            ).getJSONObject("current")
            val res = JSONObject().put("t", Math.round(w.getDouble("temperature_2m")).toInt())
                .put("c", w.getInt("weather_code")).toString()
            p.edit().putString(key, res).putLong(key + "_ts", System.currentTimeMillis()).apply()
            parse(res)
        } catch (_: Exception) {
            cached?.let { parse(it) }
        }
    }
}
