package com.aashu.minilauncher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

/** A saved widget design (name, size in cells, KwConfig JSON). Packs are plain JSON files. */
data class WPreset(val name: String, val w: Int, val h: Int, val cfg: String)

fun loadPresets(p: SharedPreferences): List<WPreset> = try {
    val a = JSONArray(p.getString("widget_presets", "[]"))
    (0 until a.length()).map {
        val o = a.getJSONObject(it)
        WPreset(o.getString("name"), o.getInt("w"), o.getInt("h"), o.getString("cfg"))
    }
} catch (_: Exception) {
    emptyList()
}

fun savePresets(p: SharedPreferences, l: List<WPreset>) {
    val a = JSONArray()
    l.forEach { a.put(JSONObject().put("name", it.name).put("w", it.w).put("h", it.h).put("cfg", it.cfg)) }
    p.edit().putString("widget_presets", a.toString()).apply()
}

/** Accepts an array, {"widgets":[...]} or a single widget object. "cfg" may be an object or a string. */
fun parsePresets(text: String): List<WPreset> = try {
    val t = text.trim()
    val arr: JSONArray = if (t.startsWith("[")) JSONArray(t) else {
        val o = JSONObject(t)
        if (o.has("widgets")) o.getJSONArray("widgets") else JSONArray().put(o)
    }
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val raw = o.opt("cfg") ?: o.opt("config")
        if (raw == null) null else {
            val cfg = raw.toString()
            if (kwFromJson(cfg).layers.isEmpty()) null
            else WPreset(o.optString("name", "Widget ${i + 1}"), o.optInt("w", 2).coerceIn(1, COLS), o.optInt("h", 2).coerceIn(1, 5), cfg)
        }
    }
} catch (_: Exception) {
    emptyList()
}

private fun clip(ctx: Context): ClipboardManager = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

fun exportWidget(ctx: Context, item: HomeItem) {
    val o = JSONObject().put("name", "My widget").put("w", item.w).put("h", item.h).put("cfg", JSONObject(item.cfg))
    clip(ctx).setPrimaryClip(ClipData.newPlainText("widget", o.toString(2)))
    Toast.makeText(ctx, "Widget JSON copy ho gaya. Kisi ko bhejo ya file mein save karo", Toast.LENGTH_LONG).show()
}

@Composable
fun WidgetPackScreen(
    presets: List<WPreset>, setPresets: (List<WPreset>) -> Unit, fs: Float, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    val add: (String) -> Unit = { text ->
        val l = parsePresets(text)
        if (l.isEmpty()) {
            Toast.makeText(ctx, "Valid widget pack nahi mila", Toast.LENGTH_LONG).show()
        } else {
            setPresets(presets + l)
            Toast.makeText(ctx, "${l.size} widget add hue", Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val text = try {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(1_000_000) } ?: ""
            } catch (_: Exception) {
                ""
            }
            add(text)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassRow("\u2190  Widget packs", 22, fs) { nav("settings") }
        GlassRow("Download widget packs (Play Store)", 17, fs) { openStoreSearch(ctx, "kwgt widget pack") }
        GlassRow("Get KWGT app (Play Store)", 17, fs) {
            try {
                ctx.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("market://details?id=org.kustom.widget"))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                go(ctx, android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=org.kustom.widget")))
            }
        }
        GlassRow("Import widget pack from file (.json)", 17, fs) { importer.launch("*/*") }
        GlassRow("Import from clipboard", 17, fs) {
            add(clip(ctx).primaryClip?.getItemAt(0)?.text?.toString() ?: "")
        }
        T("My widgets", 14, fs, Modifier.padding(start = 10.dp, top = 14.dp, bottom = 4.dp), 0.6f)
        if (presets.isEmpty()) {
            T("Abhi koi imported widget nahi. Home > Add widget > My widgets mein yahi dikhenge.", 13, fs, Modifier.padding(10.dp), 0.55f)
        }
        presets.forEachIndexed { i, p ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                T(p.name, 18, fs, Modifier.weight(1f))
                T("${p.w}\u00D7${p.h}", 13, fs, Modifier.padding(end = 10.dp), 0.5f)
                Icon(
                    Icons.Filled.Close, "Delete", tint = LocalFg.current.copy(alpha = 0.7f),
                    modifier = Modifier.size(32.dp).clickable { setPresets(presets.filterIndexed { j, _ -> j != i }) }.padding(6.dp)
                )
            }
        }
        T(
            ".kwgt files sirf KWGT app mein import hoti hain. Import ke baad Home > Add widget > Android widgets (KWGT) se lagao.",
            12, fs, Modifier.padding(10.dp), 0.5f
        )
    }
}
