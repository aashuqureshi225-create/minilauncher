package com.aashu.minilauncher

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream

fun openStoreSearch(ctx: Context, q: String) {
    val enc = Uri.encode(q)
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$enc&c=apps")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        go(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$enc&c=apps")))
    }
}

/**
 * Icon packs: installed ADW/Nova-style packs (appfilter.xml) and an imported ZIP pack
 * (PNG files named <package>.png, optionally with an appfilter.xml).
 */
object IconPacks {
    private val actions = listOf(
        "org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.anddoes.launcher.THEME", "com.gau.go.launcherex.theme"
    )
    private val maps = HashMap<String, Map<String, String>>()
    private val bmps = HashMap<String, ImageBitmap?>()

    fun installed(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val out = LinkedHashMap<String, AppItem>()
        for (a in actions) {
            try {
                pm.queryIntentActivities(Intent(a), 0).forEach { ri ->
                    val p = ri.activityInfo.packageName
                    out[p] = AppItem(ri.loadLabel(pm).toString(), p)
                }
            } catch (_: Exception) {
            }
        }
        return out.values.sortedBy { it.label.lowercase() }
    }

    fun clearCache() {
        maps.clear()
        bmps.clear()
    }

    private fun normalize(c: String): String? {
        val s = c.removePrefix("ComponentInfo{").removeSuffix("}")
        val i = s.indexOf('/')
        if (i < 0) return null
        val pkg = s.substring(0, i)
        var cls = s.substring(i + 1)
        if (cls.startsWith(".")) cls = pkg + cls
        return "$pkg/$cls"
    }

    private fun parseFilter(p: XmlPullParser): Map<String, String> {
        val m = HashMap<String, String>()
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name == "item") {
                val comp = p.getAttributeValue(null, "component")
                val dr = p.getAttributeValue(null, "drawable")
                if (comp != null && dr != null) normalize(comp)?.let { m[it] = dr }
            }
            ev = p.next()
        }
        return m
    }

    private fun packMap(ctx: Context, pack: String): Map<String, String> = maps.getOrPut(pack) {
        try {
            if (pack == "zip") {
                val f = File(File(ctx.filesDir, "iconpack"), "appfilter.xml")
                if (f.exists()) {
                    val p = XmlPullParserFactory.newInstance().newPullParser()
                    p.setInput(FileInputStream(f), null)
                    parseFilter(p)
                } else emptyMap()
            } else {
                val res = ctx.packageManager.getResourcesForApplication(pack)
                val id = res.getIdentifier("appfilter", "xml", pack)
                if (id != 0) {
                    parseFilter(res.getXml(id))
                } else {
                    val p = XmlPullParserFactory.newInstance().newPullParser()
                    p.setInput(res.assets.open("appfilter.xml"), null)
                    parseFilter(p)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun load(ctx: Context, pack: String, pkg: String): ImageBitmap? {
        val comp = ctx.packageManager.getLaunchIntentForPackage(pkg)?.component ?: return null
        val key = comp.packageName + "/" + comp.className
        if (pack == "zip") {
            val dir = File(ctx.filesDir, "iconpack")
            val name = packMap(ctx, "zip")[key]
            val f = listOfNotNull(name?.let { File(dir, "$it.png") }, File(dir, "$pkg.png"), File(dir, "$key.png"))
                .firstOrNull { it.exists() }
            return f?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
        }
        val dn = packMap(ctx, pack)[key] ?: return null
        val res = ctx.packageManager.getResourcesForApplication(pack)
        var id = res.getIdentifier(dn, "drawable", pack)
        if (id == 0) id = res.getIdentifier(dn, "mipmap", pack)
        if (id == 0) return null
        return ResourcesCompat.getDrawable(res, id, null)?.toBitmap(128, 128)?.asImageBitmap()
    }

    fun iconFor(ctx: Context, pack: String, pkg: String): ImageBitmap? {
        val k = "$pack|$pkg"
        if (bmps.containsKey(k)) return bmps[k]
        val r = try { load(ctx, pack, pkg) } catch (_: Exception) { null }
        bmps[k] = r
        return r
    }

    /** Copies the PNGs (and appfilter.xml) of a ZIP into app storage. Returns how many icons were found. */
    fun importZip(ctx: Context, uri: Uri): Int {
        val dir = File(ctx.filesDir, "iconpack")
        dir.deleteRecursively()
        dir.mkdirs()
        var n = 0
        try {
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                ZipInputStream(ins).use { z ->
                    var e = z.nextEntry
                    while (e != null) {
                        val nm = e.name.substringAfterLast('/')
                        val isImg = nm.endsWith(".png", true) || nm.endsWith(".webp", true)
                        if (!e.isDirectory && (isImg || nm.equals("appfilter.xml", true))) {
                            val out = File(dir, if (isImg) nm.substringBeforeLast('.') + ".png" else "appfilter.xml")
                            out.outputStream().use { o -> z.copyTo(o) }
                            if (isImg) n++
                        }
                        z.closeEntry()
                        e = z.nextEntry
                    }
                }
            }
        } catch (_: Exception) {
        }
        clearCache()
        return n
    }

    fun zipCount(ctx: Context): Int =
        File(ctx.filesDir, "iconpack").listFiles()?.count { it.name.endsWith(".png") } ?: 0
}

@Composable
fun IconPackScreen(current: String, setPack: (String) -> Unit, fs: Float, nav: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val packs = remember { IconPacks.installed(ctx) }
    var zipN by remember { mutableStateOf(IconPacks.zipCount(ctx)) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val n = withContext(Dispatchers.IO) { IconPacks.importZip(ctx, uri) }
            zipN = n
            if (n > 0) {
                setPack("zip")
                Toast.makeText(ctx, "$n icons imported", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "Is file mein koi PNG icon nahi mila", Toast.LENGTH_LONG).show()
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassRow("\u2190  Icon packs", 22, fs) { nav("settings") }
        GlassRow("Download icon packs (Play Store)", 17, fs) { openStoreSearch(ctx, "icon pack") }
        GlassRow("Import icon pack from file (ZIP)", 17, fs) { importer.launch("*/*") }
        T("Choose pack", 14, fs, Modifier.padding(start = 10.dp, top = 14.dp, bottom = 4.dp), 0.6f)
        ListRow("None (original / Nothing style)", fs, fav = current.isEmpty()) { setPack("") }
        if (zipN > 0) ListRow("Imported ZIP pack ($zipN icons)", fs, fav = current == "zip") { setPack("zip") }
        packs.forEach { p -> ListRow(p.label, fs, fav = current == p.pkg) { setPack(p.pkg) } }
        if (packs.isEmpty()) {
            T(
                "Koi installed icon pack nahi mila. Play Store se download karke install karo, phir yahan dikhega. " +
                    "ZIP mein icons ke naam package name ke hisaab se hone chahiye (jaise com.whatsapp.png).",
                13, fs, Modifier.padding(10.dp), 0.55f
            )
        }
    }
}
