package com.aashu.minilauncher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private var screen by mutableStateOf("home")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        addOnNewIntentListener { screen = "home" }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Root(screen) { screen = it }
            }
        }
    }
}

data class AppItem(val label: String, val pkg: String)

val LocalFg = compositionLocalOf { Color.White }
val LocalFont = compositionLocalOf<FontFamily> { FontFamily.Default }
val themeBg = listOf(Color.Black, Color.White, Color.Black, Color.Black)
val themeFg = listOf(Color.White, Color.Black, Color(0xFFFFB000), Color(0xFF33FF77))
val themeNames = listOf("Black", "White", "Amber", "Green")
val fonts = listOf(FontFamily.Default, FontFamily.Serif, FontFamily.Monospace, FontFamily.Cursive)
val fontNames = listOf("Default", "Serif", "Mono", "Cursive")

fun setLockBg(ctx: Context, c: Color) {
    try {
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.eraseColor(c.toArgb())
        WallpaperManager.getInstance(ctx).setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK)
    } catch (_: Exception) {
    }
}

fun setMono(ctx: Context, on: Boolean): Boolean {
    return try {
        val r = ctx.contentResolver
        Settings.Secure.putInt(r, "accessibility_display_daltonizer", 0)
        Settings.Secure.putInt(r, "accessibility_display_daltonizer_enabled", if (on) 1 else 0)
        true
    } catch (e: SecurityException) {
        val cmd = "adb shell pm grant ${ctx.packageName} android.permission.WRITE_SECURE_SETTINGS"
        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("cmd", cmd))
        Toast.makeText(ctx, "Permission chahiye. Command copy ho gayi, Termux mein chalao", Toast.LENGTH_LONG).show()
        false
    }
}

fun loadApps(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

fun go(ctx: Context, i: Intent) {
    try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(ctx, "Nahi khul paya", Toast.LENGTH_SHORT).show()
    }
}

fun launchPkg(ctx: Context, pkg: String) {
    ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { go(ctx, it) }
}

fun lockScreen(ctx: Context) {
    val s = GuardService.inst
    if (s != null && Build.VERSION.SDK_INT >= 28) {
        s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    } else {
        Toast.makeText(ctx, "Settings > Focus & Blocking mein service chalu karo", Toast.LENGTH_LONG).show()
    }
}

fun expandNotifications(ctx: Context) {
    GuardService.inst?.let {
        it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        return
    }
    try {
        val s = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager")
            .getMethod("expandNotificationsPanel").invoke(s)
    } catch (_: Throwable) {
    }
}

@Composable
fun T(s: String, size: Int, fs: Float, m: Modifier = Modifier, a: Float = 1f) {
    Text(s, color = LocalFg.current.copy(alpha = a), fontSize = (size * fs).sp, fontFamily = LocalFont.current, modifier = m)
}

@Composable
fun Root(screen: String, setScreen: (String) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("mini", Context.MODE_PRIVATE) }
    var favs by remember { mutableStateOf(prefs.getStringSet("fav", emptySet())!!.toSet()) }
    var fs by remember { mutableStateOf(prefs.getFloat("fs", 1f)) }
    var theme by remember { mutableStateOf(prefs.getInt("theme", 0)) }
    var font by remember { mutableStateOf(prefs.getInt("font", 0)) }
    var apps by remember { mutableStateOf(loadApps(ctx)) }
    LaunchedEffect(screen) { if (screen == "home") apps = loadApps(ctx) }
    BackHandler(screen != "home") {
        setScreen(when (screen) { "picker" -> "guard"; "guard" -> "settings"; else -> "home" })
    }

    val view = LocalView.current
    SideEffect {
        val c = WindowCompat.getInsetsController((view.context as Activity).window, view)
        c.isAppearanceLightStatusBars = theme == 1
        c.isAppearanceLightNavigationBars = theme == 1
    }
    CompositionLocalProvider(LocalFg provides themeFg[theme], LocalFont provides fonts[font]) {
    Box(Modifier.fillMaxSize().background(themeBg[theme]).systemBarsPadding()) {
        when (screen) {
            "drawer" -> Drawer(apps, favs, fs, onFav = { pkg ->
                favs = if (pkg in favs) favs - pkg else favs + pkg
                prefs.edit().putStringSet("fav", favs).apply()
            }, setScreen = setScreen)
            "guard" -> GuardScreen(prefs, fs, setScreen)
            "picker" -> PickerScreen(apps, prefs, fs, setScreen)
            "settings" -> SettingsScreen(prefs, fs, theme, font, setFs = {
                fs = it
                prefs.edit().putFloat("fs", it).apply()
            }, setTheme = {
                theme = it
                prefs.edit().putInt("theme", it).apply()
                if (prefs.getBoolean("lockbg", false)) setLockBg(ctx, themeBg[it])
            }, setFont = {
                font = it
                prefs.edit().putInt("font", it).apply()
            }, setScreen = setScreen)
            else -> Home(apps, favs, fs, setScreen)
        }
    }
    }
}

@Composable
fun Home(apps: List<AppItem>, favs: Set<String>, fs: Float, setScreen: (String) -> Unit) {
    val ctx = LocalContext.current
    val fg = LocalFg.current
    val now by produceState(initialValue = Date()) {
        while (true) { value = Date(); delay(10_000) }
    }
    val cal = Calendar.getInstance().apply { time = now }
    val frac = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
    val favApps = apps.filter { it.pkg in favs }

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { lockScreen(ctx) }) }
            .pointerInput(Unit) {
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragEnd = {
                        if (abs(dy) > abs(dx)) {
                            if (dy < -150) setScreen("drawer")
                            else if (dy > 150) expandNotifications(ctx)
                        } else if (dx < -150) setScreen("settings")
                    }
                ) { change, d ->
                    change.consume()
                    dx += d.x
                    dy += d.y
                }
            }
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier.align(Alignment.CenterHorizontally).size(220.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(
                    color = fg,
                    startAngle = -90f,
                    sweepAngle = 360f * frac,
                    useCenter = false,
                    topLeft = Offset(6f, 6f),
                    size = Size(size.width - 12f, size.height - 12f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                T(time, 56, fs)
                T(date, 15, fs)
            }
        }
        Spacer(Modifier.weight(1f))
        if (favApps.isEmpty()) {
            T("Swipe up: apps. App par long-press: home par jodo", 14, fs, a = 0.5f)
        }
        favApps.forEach {
            T(it.label, 28, fs, Modifier.clickable { launchPkg(ctx, it.pkg) }.padding(vertical = 12.dp))
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            T("Phone", 20, fs, Modifier.clickable { go(ctx, Intent(Intent.ACTION_DIAL)) }.padding(8.dp))
            T("Camera", 20, fs, Modifier.clickable {
                go(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            }.padding(8.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Drawer(
    apps: List<AppItem>,
    favs: Set<String>,
    fs: Float,
    onFav: (String) -> Unit,
    setScreen: (String) -> Unit
) {
    val ctx = LocalContext.current
    val fg = LocalFg.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    val list = apps.filter { it.label.contains(q, true) }

    LaunchedEffect(q) {
        val m = apps.filter { it.label.contains(q, true) }
        if (q.isNotEmpty() && m.size == 1) {
            launchPkg(ctx, m[0].pkg)
            q = ""
        }
    }

    val state = rememberLazyListState()
    val letters = list.map { it.label.first().uppercaseChar() }.distinct()
    var h by remember { mutableStateOf(1) }
    val jump: (Float) -> Unit = { y ->
        if (letters.isNotEmpty()) {
            val i = ((y / h) * letters.size).toInt().coerceIn(0, letters.size - 1)
            val idx = list.indexOfFirst { it.label.first().uppercaseChar() == letters[i] }
            if (idx >= 0) scope.launch { state.scrollToItem(idx) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                BasicTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = (22 * fs).sp, fontFamily = LocalFont.current),
                    cursorBrush = SolidColor(fg),
                    modifier = Modifier.fillMaxWidth()
                )
                Box(Modifier.fillMaxWidth().height(2.dp).background(fg))
            }
            T("⚙", 28, fs, Modifier.clickable { setScreen("settings") }.padding(start = 16.dp))
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(state = state, contentPadding = PaddingValues(end = 40.dp)) {
                items(list, key = { it.pkg }) { app ->
                    val isFav = app.pkg in favs
                    T(
                        app.label + if (isFav) "  ★" else "", 26, fs,
                        Modifier.fillMaxWidth().combinedClickable(
                            onClick = { launchPkg(ctx, app.pkg) },
                            onLongClick = {
                                onFav(app.pkg)
                                Toast.makeText(
                                    ctx,
                                    if (isFav) "Home se hataya" else "Home par joda",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ).padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .onSizeChanged { h = it.height }
                    .pointerInput(letters) { detectTapGestures { jump(it.y) } }
                    .pointerInput(letters) { detectVerticalDragGestures { c, _ -> jump(c.position.y) } },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                letters.forEach { T(it.toString(), 12, fs) }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    prefs: SharedPreferences, fs: Float, theme: Int, font: Int,
    setFs: (Float) -> Unit, setTheme: (Int) -> Unit, setFont: (Int) -> Unit,
    setScreen: (String) -> Unit
) {
    val ctx = LocalContext.current
    var mono by remember { mutableStateOf(prefs.getBoolean("mono", false)) }
    var lockBg by remember { mutableStateOf(prefs.getBoolean("lockbg", false)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        T("\u2190  Settings", 26, fs, Modifier.clickable { setScreen("home") }.padding(vertical = 12.dp))
        T("Color theme: ${themeNames[theme]}", 22, fs,
            Modifier.clickable { setTheme((theme + 1) % themeNames.size) }.padding(vertical = 14.dp))
        T("Font: ${fontNames[font]}", 22, fs,
            Modifier.clickable { setFont((font + 1) % fontNames.size) }.padding(vertical = 14.dp))
        T("Font size", 22, fs, Modifier.padding(top = 10.dp))
        Slider(value = fs, onValueChange = setFs, valueRange = 0.8f..1.4f)
        Sw("Lock screen background match", lockBg, fs) {
            lockBg = it
            prefs.edit().putBoolean("lockbg", it).apply()
            if (it) setLockBg(ctx, themeBg[theme])
        }
        Sw("Monochrome mode", mono, fs) { on ->
            if (setMono(ctx, on)) {
                mono = on
                prefs.edit().putBoolean("mono", on).apply()
            }
        }
        T("Focus & Blocking", 22, fs, Modifier.clickable { setScreen("guard") }.padding(vertical = 16.dp))
        T("Default launcher chuno", 22, fs, Modifier.clickable {
            go(ctx, Intent(Settings.ACTION_HOME_SETTINGS))
        }.padding(vertical = 16.dp))
        T("Device settings", 22, fs, Modifier.clickable {
            go(ctx, Intent(Settings.ACTION_SETTINGS))
        }.padding(vertical = 16.dp))
    }
}

@Composable
fun Sw(label: String, on: Boolean, fs: Float, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 20, fs, Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
fun Step(label: String, v: Int, lo: Int, hi: Int, step: Int, fs: Float, set: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 18, fs, Modifier.weight(1f))
        T("\u2212", 28, fs, Modifier.clickable { if (v - step >= lo) set(v - step) }.padding(horizontal = 16.dp))
        T("$v", 20, fs)
        T("+", 28, fs, Modifier.clickable { if (v + step <= hi) set(v + step) }.padding(horizontal = 16.dp))
    }
}

@Composable
fun GuardScreen(prefs: SharedPreferences, fs: Float, setScreen: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick by produceState(initialValue = 0) { while (true) { delay(1000); value += 1 } }
    val active = remember(tick) { GuardService.inst != null }
    var shortOn by remember { mutableStateOf(prefs.getBoolean("short_on", false)) }
    var remOn by remember { mutableStateOf(prefs.getBoolean("rem_on", false)) }
    var remMin by remember { mutableStateOf(prefs.getInt("rem_min", 15)) }
    var schOn by remember { mutableStateOf(prefs.getBoolean("sch_on", false)) }
    var sStart by remember { mutableStateOf(prefs.getInt("sch_start", 22)) }
    var sEnd by remember { mutableStateOf(prefs.getInt("sch_end", 6)) }
    var until by remember { mutableStateOf(prefs.getLong("block_until", 0L)) }
    val nApps = prefs.getStringSet("bl_apps", emptySet())!!.size
    val left = until - System.currentTimeMillis() + tick * 0
    val setUntil = { min: Int ->
        until = if (min == 0) 0L else System.currentTimeMillis() + min * 60_000L
        prefs.edit().putLong("block_until", until).apply()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        T("\u2190  Focus & Blocking", 26, fs, Modifier.clickable { setScreen("settings") }.padding(vertical = 12.dp))
        T(
            if (active) "Service chalu hai \u2713" else "Service band hai. Tap karke Accessibility mein chalu karo",
            16, fs,
            Modifier.clickable { go(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }.padding(vertical = 12.dp),
            a = if (active) 0.6f else 1f
        )
        T("Distracting apps chuno ($nApps)", 22, fs, Modifier.clickable { setScreen("picker") }.padding(vertical = 14.dp))

        T(if (left > 0) "Block now: ${left / 60000 + 1} min baki" else "Block now", 22, fs, Modifier.padding(top = 14.dp))
        Row(Modifier.padding(vertical = 8.dp)) {
            listOf(30 to "30 min", 60 to "1 hr", 120 to "2 hr", 0 to "Off").forEach { (m, l) ->
                T(l, 18, fs, Modifier.clickable { setUntil(m) }.padding(end = 20.dp))
            }
        }

        Sw("Blocking schedule", schOn, fs) { schOn = it; prefs.edit().putBoolean("sch_on", it).apply() }
        Step("Shuru (ghanta)", sStart, 0, 23, 1, fs) { sStart = it; prefs.edit().putInt("sch_start", it).apply() }
        Step("Khatam (ghanta)", sEnd, 0, 23, 1, fs) { sEnd = it; prefs.edit().putInt("sch_end", it).apply() }

        Sw("Short videos block", shortOn, fs) { shortOn = it; prefs.edit().putBoolean("short_on", it).apply() }
        Sw("In-app time reminder", remOn, fs) { remOn = it; prefs.edit().putBoolean("rem_on", it).apply() }
        Step("Har kitne min baad", remMin, 5, 60, 5, fs) { remMin = it; prefs.edit().putInt("rem_min", it).apply() }

        var nfOn by remember { mutableStateOf(prefs.getBoolean("nf_on", false)) }
        var idOn by remember { mutableStateOf(prefs.getBoolean("idlog", false)) }
        Sw("Notification filter (distracting apps)", nfOn, fs) { nfOn = it; prefs.edit().putBoolean("nf_on", it).apply() }
        T("Notification access chalu karo", 16, fs, Modifier.clickable {
            go(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }.padding(vertical = 10.dp), a = 0.7f)
        Sw("ID finder (Facebook/Snapchat ke liye)", idOn, fs) { idOn = it; prefs.edit().putBoolean("idlog", it).apply() }
        T("Seen IDs copy karo", 16, fs, Modifier.clickable {
            val txt = GuardService.seen.keys.toList().takeLast(120).joinToString("\n")
            if (txt.isEmpty()) {
                Toast.makeText(ctx, "Abhi koi ID nahi mili", Toast.LENGTH_SHORT).show()
            } else {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("ids", txt))
                Toast.makeText(ctx, "IDs copy ho gaye", Toast.LENGTH_SHORT).show()
            }
        }.padding(vertical = 10.dp), a = 0.7f)
    }
}

@Composable
fun PickerScreen(apps: List<AppItem>, prefs: SharedPreferences, fs: Float, setScreen: (String) -> Unit) {
    var sel by remember { mutableStateOf(prefs.getStringSet("bl_apps", emptySet())!!.toSet()) }
    Column(Modifier.fillMaxSize()) {
        T("\u2190  Distracting apps", 26, fs, Modifier.clickable { setScreen("guard") }.padding(16.dp))
        LazyColumn {
            items(apps, key = { it.pkg }) { a ->
                val on = a.pkg in sel
                T(
                    (if (on) "\u2713  " else "     ") + a.label, 22, fs,
                    Modifier.fillMaxWidth().clickable {
                        sel = if (on) sel - a.pkg else sel + a.pkg
                        prefs.edit().putStringSet("bl_apps", sel).apply()
                    }.padding(horizontal = 16.dp, vertical = 12.dp),
                    a = if (on) 1f else 0.7f
                )
            }
        }
    }
}
