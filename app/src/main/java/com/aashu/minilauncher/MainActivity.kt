package com.aashu.minilauncher

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var homeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        addOnNewIntentListener { homeTick++ }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { Root(homeTick) }
        }
    }
}

data class AppItem(val label: String, val pkg: String)

val LocalFg = compositionLocalOf { Color.White }
val LocalFont = compositionLocalOf<FontFamily> { FontFamily.Default }
val themeBg = listOf(Color.Black, Color.White, Color.Black, Color.Black)
val themeFg = listOf(Color.White, Color.Black, Color(0xFFFFB000), Color(0xFF33FF77))
val themeNames = listOf("Black", "White", "Amber", "Green")
val themeBlobs = listOf(
    listOf(Color(0xFF6A4CFF), Color(0xFF00B7FF), Color(0xFFFF4DA6)),
    listOf(Color(0xFF6A4CFF), Color(0xFF00B7FF), Color(0xFFFF4DA6)),
    listOf(Color(0xFFFFB000), Color(0xFFFF6A00), Color(0xFFFFD866)),
    listOf(Color(0xFF33FF77), Color(0xFF00C2A8), Color(0xFF7CFF00))
)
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

// ---------- Liquid glass helpers ----------

@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp)): Modifier {
    val fg = LocalFg.current
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(fg.copy(alpha = 0.16f), fg.copy(alpha = 0.05f))))
        .border(
            1.dp,
            Brush.linearGradient(listOf(fg.copy(alpha = 0.55f), fg.copy(alpha = 0.05f), fg.copy(alpha = 0.3f))),
            shape
        )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.liquid(onClick: () -> Unit, onLong: (() -> Unit)? = null): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = 0.35f, stiffness = 400f),
        label = "press"
    )
    return this
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong)
}

@Composable
fun LiquidBg(cols: List<Color>) {
    val t = rememberInfiniteTransition(label = "liquid")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(15000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(1f, 0f, infiniteRepeatable(tween(21000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        fun blob(c: Color, cx: Float, cy: Float, r: Float) {
            drawCircle(
                Brush.radialGradient(listOf(c.copy(alpha = 0.32f), Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r,
                center = Offset(cx, cy)
            )
        }
        blob(cols[0], w * (0.1f + 0.7f * a), h * (0.15f + 0.25f * b), w * 0.75f)
        blob(cols[1], w * (0.9f - 0.7f * a), h * (0.55f + 0.2f * a), w * 0.8f)
        blob(cols[2], w * (0.2f + 0.6f * b), h * (0.9f - 0.2f * b), w * 0.7f)
    }
}

@Composable
fun T(s: String, size: Int, fs: Float, m: Modifier = Modifier, a: Float = 1f) {
    Text(
        s, color = LocalFg.current.copy(alpha = a), fontSize = (size * fs).sp,
        fontFamily = LocalFont.current, modifier = m
    )
}

@Composable
fun GlassRow(s: String, size: Int, fs: Float, a: Float = 1f, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    T(
        s, size, fs,
        Modifier.fillMaxWidth().padding(vertical = 4.dp).liquid(onClick, onLong).glass()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        a
    )
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(60.dp).liquid(onClick).glass(CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = LocalFg.current, modifier = Modifier.size(28.dp))
    }
}

// ---------- Root ----------

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun Root(homeTick: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("mini", Context.MODE_PRIVATE) }
    var favs by remember { mutableStateOf(prefs.getStringSet("fav", emptySet())!!.toSet()) }
    var fs by remember { mutableStateOf(prefs.getFloat("fs", 1f)) }
    var theme by remember { mutableStateOf(prefs.getInt("theme", 0)) }
    var font by remember { mutableStateOf(prefs.getInt("font", 0)) }
    var liquid by remember { mutableStateOf(prefs.getBoolean("liquid", true)) }
    var apps by remember { mutableStateOf(loadApps(ctx)) }
    var sub by remember { mutableStateOf("") }
    val pager = rememberPagerState { 3 }

    LaunchedEffect(homeTick) {
        sub = ""
        apps = loadApps(ctx)
        if (pager.currentPage != 0) pager.animateScrollToPage(0)
    }

    val nav: (String) -> Unit = { t ->
        when (t) {
            "home" -> { sub = ""; scope.launch { pager.animateScrollToPage(0) } }
            "drawer" -> { sub = ""; scope.launch { pager.animateScrollToPage(1) } }
            "settings" -> { sub = ""; scope.launch { pager.animateScrollToPage(2) } }
            else -> sub = t
        }
    }

    BackHandler(sub != "" || pager.currentPage != 0) {
        when {
            sub == "picker" -> sub = "guard"
            sub == "guard" -> sub = ""
            else -> scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
        }
    }

    val view = LocalView.current
    SideEffect {
        val c = WindowCompat.getInsetsController((view.context as Activity).window, view)
        c.isAppearanceLightStatusBars = theme == 1
        c.isAppearanceLightNavigationBars = theme == 1
    }

    CompositionLocalProvider(LocalFg provides themeFg[theme], LocalFont provides fonts[font]) {
        Box(Modifier.fillMaxSize().background(themeBg[theme])) {
            if (liquid) LiquidBg(themeBlobs[theme])
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                when (sub) {
                    "guard" -> GuardScreen(prefs, fs, nav)
                    "picker" -> PickerScreen(apps, prefs, fs, nav)
                    else -> HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                        when (page) {
                            0 -> Home(apps, favs, fs, nav)
                            1 -> Drawer(apps, favs, fs, onFav = { pkg ->
                                favs = if (pkg in favs) favs - pkg else favs + pkg
                                prefs.edit().putStringSet("fav", favs).apply()
                            }, nav = nav)
                            else -> SettingsScreen(prefs, fs, theme, font, liquid,
                                setFs = {
                                    fs = it
                                    prefs.edit().putFloat("fs", it).apply()
                                },
                                setTheme = {
                                    theme = it
                                    prefs.edit().putInt("theme", it).apply()
                                    if (prefs.getBoolean("lockbg", false)) setLockBg(ctx, themeBg[it])
                                },
                                setFont = {
                                    font = it
                                    prefs.edit().putInt("font", it).apply()
                                },
                                setLiquid = {
                                    liquid = it
                                    prefs.edit().putBoolean("liquid", it).apply()
                                },
                                nav = nav
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- Home ----------

@Composable
fun Home(apps: List<AppItem>, favs: Set<String>, fs: Float, nav: (String) -> Unit) {
    val ctx = LocalContext.current
    val fg = LocalFg.current
    val now by produceState(initialValue = Date()) {
        while (true) { value = Date(); delay(10_000) }
    }
    val cal = Calendar.getInstance().apply { time = now }
    val frac = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f
    val time = SimpleDateFormat("h:mm", Locale.ENGLISH).format(now)
    val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase()
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH).format(now)
    val favApps = apps.filter { it.pkg in favs }

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { lockScreen(ctx) }) }
            .pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(
                    onDragStart = { dy = 0f },
                    onDragEnd = {
                        if (dy < -150) nav("drawer") else if (dy > 150) expandNotifications(ctx)
                    }
                ) { change, d ->
                    change.consume()
                    dy += d.y
                }
            }
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        Box(
            Modifier.align(Alignment.CenterHorizontally).size(230.dp).glass(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(
                    color = fg,
                    startAngle = -90f,
                    sweepAngle = 360f * frac,
                    useCenter = false,
                    topLeft = Offset(10f, 10f),
                    size = Size(size.width - 20f, size.height - 20f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                T(time, 56, fs)
                T(ampm, 16, fs, a = 0.8f)
                T(date, 14, fs, a = 0.8f)
            }
        }
        Spacer(Modifier.weight(1f))
        if (favApps.isEmpty()) {
            T("Swipe left: apps. App par long-press: home par jodo", 14, fs, a = 0.5f)
        }
        favApps.forEach { GlassRow(it.label, 26, fs) { launchPkg(ctx, it.pkg) } }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconBtn(Icons.Filled.Phone, "Phone") { go(ctx, Intent(Intent.ACTION_DIAL)) }
            IconBtn(Icons.Filled.CameraAlt, "Camera") {
                go(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            }
        }
    }
}

// ---------- App list ----------

@Composable
fun Drawer(
    apps: List<AppItem>,
    favs: Set<String>,
    fs: Float,
    onFav: (String) -> Unit,
    nav: (String) -> Unit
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
    val jumpNow by rememberUpdatedState(jump)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp).glass(RoundedCornerShape(30.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) T("Search apps", 20, fs, a = 0.4f)
                BasicTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = (20 * fs).sp, fontFamily = LocalFont.current),
                    cursorBrush = SolidColor(fg),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Icon(Icons.Filled.Search, "Search", tint = fg)
            Spacer(Modifier.width(14.dp))
            Icon(
                Icons.Filled.Settings, "Settings", tint = fg,
                modifier = Modifier.clickable { nav("settings") }
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(start = 12.dp, end = 48.dp, bottom = 12.dp)
            ) {
                items(list, key = { it.pkg }) { app ->
                    val isFav = app.pkg in favs
                    GlassRow(
                        app.label + if (isFav) "  \u2605" else "", 24, fs,
                        onLong = {
                            onFav(app.pkg)
                            Toast.makeText(
                                ctx,
                                if (isFav) "Home se hataya" else "Home par joda",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) { launchPkg(ctx, app.pkg) }
                }
            }
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(40.dp)
                    .onSizeChanged { h = it.height }
                    .pointerInput(Unit) { detectTapGestures { jumpNow(it.y) } }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { jumpNow(it.y) }
                        ) { c, _ -> jumpNow(c.position.y) }
                    }
            ) {
                Column(
                    Modifier.fillMaxSize().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    letters.forEach { T(it.toString(), 12, fs) }
                }
            }
        }
    }
}

// ---------- Settings ----------

@Composable
fun SettingsScreen(
    prefs: SharedPreferences, fs: Float, theme: Int, font: Int, liquid: Boolean,
    setFs: (Float) -> Unit, setTheme: (Int) -> Unit, setFont: (Int) -> Unit,
    setLiquid: (Boolean) -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    var mono by remember { mutableStateOf(prefs.getBoolean("mono", false)) }
    var lockBg by remember { mutableStateOf(prefs.getBoolean("lockbg", false)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        T("Settings", 28, fs, Modifier.padding(vertical = 12.dp))
        GlassRow("Color theme: ${themeNames[theme]}", 20, fs) { setTheme((theme + 1) % themeNames.size) }
        GlassRow("Font: ${fontNames[font]}", 20, fs) { setFont((font + 1) % fontNames.size) }
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 18.dp, vertical = 10.dp)) {
            T("Font size", 20, fs)
            Slider(value = fs, onValueChange = setFs, valueRange = 0.8f..1.4f)
        }
        Sw("Liquid background", liquid, fs, setLiquid)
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
        GlassRow("Focus & Blocking", 20, fs) { nav("guard") }
        GlassRow("Default launcher chuno", 20, fs) { go(ctx, Intent(Settings.ACTION_HOME_SETTINGS)) }
        GlassRow("Device settings", 20, fs) { go(ctx, Intent(Settings.ACTION_SETTINGS)) }
    }
}

@Composable
fun Sw(label: String, on: Boolean, fs: Float, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).glass()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T(label, 18, fs, Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
fun Step(label: String, v: Int, lo: Int, hi: Int, step: Int, fs: Float, set: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).glass()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T(label, 18, fs, Modifier.weight(1f))
        T("\u2212", 28, fs, Modifier.clickable { if (v - step >= lo) set(v - step) }.padding(horizontal = 14.dp))
        T("$v", 20, fs)
        T("+", 28, fs, Modifier.clickable { if (v + step <= hi) set(v + step) }.padding(horizontal = 14.dp))
    }
}

@Composable
fun GuardScreen(prefs: SharedPreferences, fs: Float, nav: (String) -> Unit) {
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
    var nfOn by remember { mutableStateOf(prefs.getBoolean("nf_on", false)) }
    var idOn by remember { mutableStateOf(prefs.getBoolean("idlog", false)) }
    val nApps = prefs.getStringSet("bl_apps", emptySet())!!.size
    val left = until - System.currentTimeMillis() + tick * 0
    val setUntil = { min: Int ->
        until = if (min == 0) 0L else System.currentTimeMillis() + min * 60_000L
        prefs.edit().putLong("block_until", until).apply()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassRow("\u2190  Focus & Blocking", 22, fs) { nav("settings") }
        GlassRow(
            if (active) "Service chalu hai \u2713" else "Service band hai. Tap karke chalu karo",
            16, fs, a = if (active) 0.7f else 1f
        ) { go(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        GlassRow("Distracting apps chuno ($nApps)", 20, fs) { nav("picker") }

        T(if (left > 0) "Block now: ${left / 60000 + 1} min baki" else "Block now", 20, fs, Modifier.padding(top = 14.dp, bottom = 6.dp))
        Row {
            listOf(30 to "30 min", 60 to "1 hr", 120 to "2 hr", 0 to "Off").forEach { (m, l) ->
                T(
                    l, 16, fs,
                    Modifier.padding(end = 8.dp).liquid({ setUntil(m) })
                        .glass(RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Sw("Blocking schedule", schOn, fs) { schOn = it; prefs.edit().putBoolean("sch_on", it).apply() }
        Step("Shuru (ghanta)", sStart, 0, 23, 1, fs) { sStart = it; prefs.edit().putInt("sch_start", it).apply() }
        Step("Khatam (ghanta)", sEnd, 0, 23, 1, fs) { sEnd = it; prefs.edit().putInt("sch_end", it).apply() }
        Sw("Short videos block", shortOn, fs) { shortOn = it; prefs.edit().putBoolean("short_on", it).apply() }
        Sw("In-app time reminder", remOn, fs) { remOn = it; prefs.edit().putBoolean("rem_on", it).apply() }
        Step("Har kitne min baad", remMin, 5, 60, 5, fs) { remMin = it; prefs.edit().putInt("rem_min", it).apply() }
        Sw("Notification filter (distracting apps)", nfOn, fs) { nfOn = it; prefs.edit().putBoolean("nf_on", it).apply() }
        GlassRow("Notification access chalu karo", 16, fs, a = 0.8f) {
            go(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        Sw("ID finder (Facebook/Snapchat ke liye)", idOn, fs) { idOn = it; prefs.edit().putBoolean("idlog", it).apply() }
        GlassRow("Seen IDs copy karo", 16, fs, a = 0.8f) {
            val txt = GuardService.seen.keys.toList().takeLast(120).joinToString("\n")
            if (txt.isEmpty()) {
                Toast.makeText(ctx, "Abhi koi ID nahi mili", Toast.LENGTH_SHORT).show()
            } else {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("ids", txt))
                Toast.makeText(ctx, "IDs copy ho gaye", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
fun PickerScreen(apps: List<AppItem>, prefs: SharedPreferences, fs: Float, nav: (String) -> Unit) {
    var sel by remember { mutableStateOf(prefs.getStringSet("bl_apps", emptySet())!!.toSet()) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        GlassRow("\u2190  Distracting apps", 22, fs) { nav("guard") }
        LazyColumn {
            items(apps, key = { it.pkg }) { a ->
                val on = a.pkg in sel
                GlassRow((if (on) "\u2713  " else "     ") + a.label, 20, fs, a = if (on) 1f else 0.65f) {
                    sel = if (on) sel - a.pkg else sel + a.pkg
                    prefs.edit().putStringSet("bl_apps", sel).apply()
                }
            }
        }
    }
}
