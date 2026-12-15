package com.aashu.minilauncher

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

const val COLS = 4
const val ROWS = 7

/** One thing placed on the Home grid: an app shortcut ("app"), a built-in widget ("kw") or an Android widget ("aw"). */
data class HomeItem(
    val id: String,
    val type: String,
    val pkg: String = "",
    val c: Int = 0,
    val r: Int = 0,
    val w: Int = 1,
    val h: Int = 1,
    val awId: Int = -1,
    val cfg: String = ""
)

fun newId(): String = java.util.UUID.randomUUID().toString().take(8)

fun itemsToJson(list: List<HomeItem>): String {
    val a = JSONArray()
    list.forEach {
        a.put(
            JSONObject().put("id", it.id).put("t", it.type).put("p", it.pkg).put("c", it.c).put("r", it.r)
                .put("w", it.w).put("h", it.h).put("aw", it.awId).put("cfg", it.cfg)
        )
    }
    return a.toString()
}

fun itemsFromJson(s: String): List<HomeItem> = try {
    val a = JSONArray(s)
    (0 until a.length()).map {
        val o = a.getJSONObject(it)
        HomeItem(
            o.getString("id"), o.getString("t"), o.optString("p"), o.optInt("c"), o.optInt("r"),
            o.optInt("w", 1), o.optInt("h", 1), o.optInt("aw", -1), o.optString("cfg")
        )
    }
} catch (_: Exception) {
    emptyList()
}

private fun overlaps(a: HomeItem, c: Int, r: Int, w: Int, h: Int) =
    a.c < c + w && c < a.c + a.w && a.r < r + h && r < a.r + a.h

fun isFree(items: List<HomeItem>, ignoreId: String?, c: Int, r: Int, w: Int, h: Int): Boolean =
    c >= 0 && r >= 0 && c + w <= COLS && r + h <= ROWS &&
        items.none { it.id != ignoreId && overlaps(it, c, r, w, h) }

/** Free spot closest to (c, r), or null when the grid is full. */
fun nearestFree(items: List<HomeItem>, ignoreId: String?, c: Int, r: Int, w: Int, h: Int): Pair<Int, Int>? {
    var best: Pair<Int, Int>? = null
    var bd = Int.MAX_VALUE
    for (rr in 0..ROWS - h) for (cc in 0..COLS - w) {
        if (isFree(items, ignoreId, cc, rr, w, h)) {
            val d = (cc - c) * (cc - c) + (rr - r) * (rr - r)
            if (d < bd) { bd = d; best = cc to rr }
        }
    }
    return best
}

/** First free spot reading the grid row by row. */
fun firstFree(items: List<HomeItem>, w: Int, h: Int): Pair<Int, Int>? {
    for (rr in 0..ROWS - h) for (cc in 0..COLS - w) if (isFree(items, null, cc, rr, w, h)) return cc to rr
    return null
}

fun legacyFavs(prefs: SharedPreferences): List<String> =
    prefs.getString("fav_order", null)?.split("|")?.filter { it.isNotEmpty() }
        ?: prefs.getStringSet("fav", emptySet())!!.toList()

fun defaultItems(apps: List<String>): List<HomeItem> {
    val l = mutableListOf(
        HomeItem(newId(), "kw", c = 0, r = 0, w = 4, h = 3, cfg = KwPreset.samsungStacked().toJson()),
        HomeItem(newId(), "kw", c = 0, r = 3, w = 4, h = 1, cfg = KwPreset.quote().toJson())
    )
    apps.take(12).forEach { p ->
        firstFree(l, 1, 1)?.let { (c, r) -> l += HomeItem(newId(), "app", p, c, r) }
    }
    return l
}

fun loadItems(prefs: SharedPreferences, legacy: List<String>): List<HomeItem> {
    val s = prefs.getString("home_items", null) ?: return defaultItems(legacy)
    return itemsFromJson(s)
}

fun saveItems(prefs: SharedPreferences, list: List<HomeItem>) {
    prefs.edit().putString("home_items", itemsToJson(list)).apply()
}
