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
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.net.Uri
import android.os.Process
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalDensity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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
val themeFg = listOf(Color(0xFFF2F3F5), Color(0xFF111111), Color(0xFFFFB000), Color(0xFF33FF77))
val themeNames = listOf("Dark grey", "White", "Amber", "Green")
val themeBlobs = listOf(
    listOf(Color(0xFF6A4CFF), Color(0xFF00B7FF), Color(0xFFFF4DA6)),
    listOf(Color(0xFF6A4CFF), Color(0xFF00B7FF), Color(0xFFFF4DA6)),
    listOf(Color(0xFFFFB000), Color(0xFFFF6A00), Color(0xFFFFD866)),
    listOf(Color(0xFF33FF77), Color(0xFF00C2A8), Color(0xFF7CFF00))
)
val fonts = listOf(FontFamily.Default, FontFamily.Monospace, FontFamily.Serif, FontFamily.Cursive)
val fontNames = listOf("Default", "Mono", "Serif", "Cursive")
val layoutNames = listOf("List", "Grid", "Minimal")
val iconStyleNames = listOf("Color", "Black & white", "Outline")
val NothingRed = Color(0xFFD71921)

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

fun adminComp(ctx: Context) = ComponentName(ctx, LockAdmin::class.java)

fun lockScreen(ctx: Context) {
    val s = GuardService.inst
    val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    if (s != null && Build.VERSION.SDK_INT >= 28) {
        s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    } else if (dpm.isAdminActive(adminComp(ctx))) {
        dpm.lockNow()
    } else {
        Toast.makeText(ctx, "Lock ke liye Accessibility ya Device admin chalu karo", Toast.LENGTH_LONG).show()
        go(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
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
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp)): Modifier {
    val fg = LocalFg.current
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(fg.copy(alpha = 0.14f), fg.copy(alpha = 0.04f))))
        .border(
            1.dp,
            Brush.linearGradient(listOf(fg.copy(alpha = 0.5f), fg.copy(alpha = 0.04f), fg.copy(alpha = 0.25f))),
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
                Brush.radialGradient(listOf(c.copy(alpha = 0.2f), Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r,
                center = Offset(cx, cy)
            )
        }
        blob(cols[0], w * (0.1f + 0.7f * a), h * (0.15f + 0.25f * b), w * 0.6f)
        blob(cols[1], w * (0.9f - 0.7f * a), h * (0.55f + 0.2f * a), w * 0.65f)
        blob(cols[2], w * (0.2f + 0.6f * b), h * (0.9f - 0.2f * b), w * 0.55f)
    }
}

@Composable
fun T(s: String, size: Int, fs: Float, m: Modifier = Modifier, a: Float = 1f, w: FontWeight = FontWeight.Normal) {
    Text(
        s, color = LocalFg.current.copy(alpha = a), fontSize = (size * fs).sp,
        fontWeight = w, fontFamily = LocalFont.current, modifier = m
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

// ---------- Nothing-style helpers ----------

fun openGemini(ctx: Context) {
    val i = ctx.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app"))
    go(ctx, i)
}

fun hasUsage(ctx: Context): Boolean {
    val ao = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= 29)
        ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
    else
        @Suppress("DEPRECATION")
        ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
    return mode == AppOpsManager.MODE_ALLOWED
}

fun recentApps(ctx: Context, apps: List<AppItem>): List<Pair<AppItem, Long>> {
    val um = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val now = System.currentTimeMillis()
    val st = um.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 3 * 86_400_000L, now)
        ?: return emptyList()
    val map = apps.associateBy { it.pkg }
    return st.filter { it.lastTimeUsed > 0 && it.packageName in map }
        .sortedByDescending { it.lastTimeUsed }
        .distinctBy { it.packageName }
        .take(15)
        .map { map[it.packageName]!! to it.lastTimeUsed }
}

fun ago(t: Long): String {
    val m = (System.currentTimeMillis() - t) / 60000
    return if (m < 1) "now" else if (m < 60) "${m}m" else if (m < 1440) "${m / 60}h" else "${m / 1440}d"
}

val glyphs = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    ':' to listOf("0", "0", "1", "0", "1", "0", "0")
)

@Composable
fun DotClock(text: String, modifier: Modifier = Modifier) {
    val fg = LocalFg.current
    val cols = text.sumOf { (glyphs[it]?.first()?.length ?: 0) + 1 } - 1
    Canvas(modifier.fillMaxWidth().aspectRatio(cols / 7f)) {
        val cell = size.width / cols
        var x = 0
        text.forEach { ch ->
            val g = glyphs[ch] ?: return@forEach
            for (r in 0 until 7) {
                for (c in g[r].indices) {
                    val on = g[r][c] == '1'
                    drawCircle(
                        if (on) fg else fg.copy(alpha = 0.09f),
                        radius = cell * 0.36f,
                        center = Offset((x + c + 0.5f) * cell, (r + 0.5f) * cell)
                    )
                }
            }
            x += g[0].length + 1
        }
    }
}

@Composable
fun DotBar(hour: Int) {
    val fg = LocalFg.current
    Canvas(Modifier.fillMaxWidth().height(10.dp)) {
        val step = size.width / 24f
        for (i in 0 until 24) {
            val c = when {
                i == hour -> NothingRed
                i < hour -> fg
                else -> fg.copy(alpha = 0.15f)
            }
            drawCircle(c, radius = step * 0.22f, center = Offset((i + 0.5f) * step, size.height / 2))
        }
    }
}

val quotes = listOf(
    "Stay focused.", "Small steps, every day.", "Discipline beats motivation.", "Do the work.",
    "One thing at a time.", "Start before you feel ready.", "Progress, not perfection.",
    "Your future is built today.", "Less scrolling, more doing.", "Be where your feet are.",
    "Make it simple. Make it count.", "Consistency wins.", "Focus on what you can control.",
    "Energy flows where attention goes.", "Today counts.", "Quiet mind, clear goals.",
    "Show up anyway.", "Build slowly, build strong.", "Finish what you start.", "Eyes on the goal.",
    "Every hour matters.", "Choose the hard thing today.", "Be patient, keep working.",
    "Don't break the chain.", "Turn plans into action.", "Rest, then rise again.",
    "Create more than you consume.", "Mind your time, mind your life.", "Win the morning.",
    "Done is better than perfect.", "Keep going."
)

fun iconFor(a: AppItem): ImageVector {
    val s = (a.label + " " + a.pkg).lowercase()
    return when {
        "phone" in s || "dialer" in s -> Icons.Outlined.Call
        "message" in s || "sms" in s || "mms" in s || "whatsapp" in s -> Icons.Outlined.ChatBubbleOutline
        "camera" in s -> Icons.Outlined.CameraAlt
        "note" in s -> Icons.Outlined.Description
        "calendar" in s -> Icons.Outlined.CalendarMonth
        "chrome" in s || "browser" in s -> Icons.Outlined.Language
        "youtube" in s -> Icons.Outlined.PlayCircleOutline
        "photo" in s || "gallery" in s -> Icons.Outlined.Photo
        "contact" in s -> Icons.Outlined.Person
        "clock" in s -> Icons.Outlined.Schedule
        else -> Icons.Outlined.Apps
    }
}

val iconCache = HashMap<String, ImageBitmap>()

fun appIcon(ctx: Context, pkg: String): ImageBitmap? {
    iconCache[pkg]?.let { return it }
    return try {
        val b = ctx.packageManager.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap()
        iconCache[pkg] = b
        b
    } catch (_: Exception) {
        null
    }
}

@Composable
fun AppIcon(a: AppItem, style: Int, tint: Color, size: Dp) {
    val ctx = LocalContext.current
    val bmp = if (style != 2) remember(a.pkg) { appIcon(ctx, a.pkg) } else null
    if (bmp != null) {
        Image(
            bmp, contentDescription = null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size / 4)),
            colorFilter = if (style == 1) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
        )
    } else {
        Icon(iconFor(a), contentDescription = null, tint = tint, modifier = Modifier.size(size))
    }
}

fun saveWall(ctx: Context, uri: Uri): Boolean = try {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
    var sample = 1
    while (o.outWidth / sample > 1600) sample *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
    if (bmp == null) false else {
        File(ctx.filesDir, "wall.jpg").outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        true
    }
} catch (_: Exception) {
    false
}

fun dur(ms: Long): String {
    val m = ms / 60000
    return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}

fun todayUsage(ctx: Context, apps: List<AppItem>): List<Pair<AppItem, Long>> {
    val um = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val st = um.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis())
        ?: return emptyList()
    val map = apps.associateBy { it.pkg }
    return st.filter { it.packageName in map && it.totalTimeInForeground > 0 }
        .groupBy { it.packageName }
        .map { (p, l) -> map[p]!! to l.sumOf { it.totalTimeInForeground } }
        .sortedByDescending { it.second }
        .take(10)
}

fun backupPrefs(ctx: Context, prefs: SharedPreferences) {
    val j = org.json.JSONObject()
    for ((k, v) in prefs.all) {
        val o = org.json.JSONObject()
        when (v) {
            is Boolean -> { o.put("t", "b"); o.put("v", v) }
            is Int -> { o.put("t", "i"); o.put("v", v) }
            is Long -> { o.put("t", "l"); o.put("v", v) }
            is Float -> { o.put("t", "f"); o.put("v", v.toDouble()) }
            is String -> { o.put("t", "s"); o.put("v", v) }
            is Set<*> -> { o.put("t", "set"); o.put("v", org.json.JSONArray(v.map { it.toString() })) }
            else -> continue
        }
        j.put(k, o)
    }
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText("launcher backup", j.toString()))
}

fun restorePrefs(ctx: Context, prefs: SharedPreferences): Boolean = try {
    val txt = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .primaryClip?.getItemAt(0)?.text?.toString() ?: ""
    val j = org.json.JSONObject(txt)
    val e = prefs.edit()
    j.keys().forEach { k ->
        val o = j.getJSONObject(k)
        when (o.getString("t")) {
            "b" -> e.putBoolean(k, o.getBoolean("v"))
            "i" -> e.putInt(k, o.getInt("v"))
            "l" -> e.putLong(k, o.getLong("v"))
            "f" -> e.putFloat(k, o.getDouble("v").toFloat())
            "s" -> e.putString(k, o.getString("v"))
            "set" -> {
                val a = o.getJSONArray("v")
                e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
            }
        }
    }
    e.apply()
    true
} catch (_: Exception) {
    false
}

@Composable
fun Page(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().systemBarsPadding()) { content() }
}

@Composable
fun TextDialog(title: String, initial: String, hint: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = v, onValueChange = { v = it }, placeholder = { Text(hint) }) },
        confirmButton = { TextButton(onClick = { onSave(v.trim()); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ListRow(
    label: String, fs: Float, fav: Boolean = false, trailing: String? = null, highlight: Boolean = false,
    onLong: (() -> Unit)? = null, onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .liquid(onClick, onLong)
            .then(if (highlight) Modifier.glass(RoundedCornerShape(18.dp)) else Modifier)
            .padding(vertical = 13.dp, horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (fav) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(LocalFg.current.copy(alpha = 0.7f)))
            Spacer(Modifier.width(10.dp))
        }
        T(label, 22, fs, Modifier.weight(1f), w = FontWeight.Medium)
        if (trailing != null) T(trailing, 14, fs, a = 0.5f)
    }
}

@Composable
fun AlphaStrip(
    letters: List<Char>, sel: Int, fs: Float,
    onTouch: (Boolean, Float, Int) -> Unit, modifier: Modifier
) {
    val n = letters.size
    var h by remember { mutableStateOf(1) }
    val fg = LocalFg.current
    val touchNow by rememberUpdatedState(onTouch)
    Box(
        modifier
            .onSizeChanged { h = it.height }
            .pointerInput(n) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var y = down.position.y
                    touchNow(true, y, ((y / h) * n).toInt().coerceIn(0, n - 1))
                    var go = true
                    while (go) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.first()
                        if (c.pressed) {
                            y = c.position.y
                            touchNow(true, y, ((y / h) * n).toInt().coerceIn(0, n - 1))
                            c.consume()
                        } else go = false
                    }
                    touchNow(false, y, ((y / h) * n).toInt().coerceIn(0, n - 1))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxHeight().width(28.dp).clip(RoundedCornerShape(16.dp))
                .background(fg.copy(alpha = 0.07f)).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEachIndexed { i, ch ->
                Text(
                    ch.toString(),
                    color = if (i == sel) fg else fg.copy(alpha = 0.6f),
                    fontWeight = if (i == sel) FontWeight.Bold else FontWeight.Normal,
                    fontSize = (11 * fs).sp, fontFamily = LocalFont.current
                )
            }
        }
    }
}

@Composable
fun RecentCard(app: AppItem, t: Long, fs: Float, onDismiss: () -> Unit, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val fg = LocalFg.current
    val thumb by produceState<ImageBitmap?>(initialValue = null, app.pkg, t) {
        value = withContext(Dispatchers.IO) {
            val f = File(File(ctx.filesDir, "thumbs"), app.pkg + ".jpg")
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
        }
    }
    val shape = RoundedCornerShape(24.dp)
    val opened = ago(t).let { if (it == "now") "Opened now" else "Opened $it ago" }
    Column(
        Modifier.width(150.dp).pointerInput(Unit) {
            var dy = 0f
            detectVerticalDragGestures(
                onDragStart = { dy = 0f },
                onDragEnd = { if (dy < -120f) onDismiss() }
            ) { _, d -> dy += d }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, 0, fg, 32.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                T(app.label, 14, fs, w = FontWeight.Medium)
                T(opened, 11, fs, a = 0.55f)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().aspectRatio(9f / 19f).liquid(onClick)
                .clip(shape).background(Color.Black).border(2.dp, fg.copy(alpha = 0.28f), shape),
            contentAlignment = Alignment.Center
        ) {
            val tb = thumb
            if (tb != null) {
                Image(
                    tb, contentDescription = null, modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter
                )
            } else {
                AppIcon(app, 0, fg, 56.dp)
            }
        }
    }
}

@Composable
fun RecentsScreen(
    apps: List<AppItem>, active: Boolean, fs: Float, cleared: Long,
    onClear: () -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    val data by produceState(initialValue = Pair(true, emptyList<Pair<AppItem, Long>>()), apps, active) {
        while (true) {
            if (active) {
                val ok = hasUsage(ctx)
                value = Pair(ok, if (ok) recentApps(ctx, apps) else emptyList())
            }
            delay(2500)
        }
    }
    val dismissed = remember { mutableStateListOf<String>() }
    val shown = data.second.filter { it.second > cleared && it.first.pkg !in dismissed }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            T("Recent Apps", 28, fs, Modifier.weight(1f), w = FontWeight.Medium)
            T(
                "Clear all", 15, fs,
                Modifier.liquid({ dismissed.clear(); onClear() }).glass(RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (!data.first) {
            Box(Modifier.padding(24.dp)) {
                GlassRow("Usage access chalu karo (recent apps ke liye)", 16, fs) {
                    go(ctx, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
            }
        } else if (shown.isEmpty()) {
            T("Koi recent app nahi", 16, fs, Modifier.align(Alignment.CenterHorizontally), 0.5f)
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                items(shown, key = { it.first.pkg }) { pr ->
                    RecentCard(pr.first, pr.second, fs, onDismiss = { dismissed.add(pr.first.pkg) }) {
                        launchPkg(ctx, pr.first.pkg)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        T(
            "Close all", 18, fs,
            Modifier.align(Alignment.CenterHorizontally).liquid({ dismissed.clear(); onClear() })
                .glass(RoundedCornerShape(28.dp)).padding(horizontal = 36.dp, vertical = 14.dp)
        )
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.Center) {
            IconBtn(Icons.Outlined.GridView, "Apps") { nav("drawer") }
            Spacer(Modifier.width(20.dp))
            IconBtn(Icons.Outlined.Cancel, "Close") { nav("home") }
        }
    }
}

// ---------- Root ----------

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun Root(homeTick: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("mini", Context.MODE_PRIVATE) }
    var favList by remember {
        mutableStateOf(
            prefs.getString("fav_order", null)?.split("|")?.filter { it.isNotEmpty() }
                ?: prefs.getStringSet("fav", emptySet())!!.toList()
        )
    }
    val favs = favList.toSet()
    var fs by remember { mutableStateOf(prefs.getFloat("fs", 1f)) }
    var theme by remember { mutableStateOf(prefs.getInt("theme", 0)) }
    var font by remember { mutableStateOf(prefs.getInt("font", 0)) }
    var liquid by remember { mutableStateOf(prefs.getBoolean("liquid", false)) }
    var iconStyle by remember { mutableStateOf(prefs.getInt("iconstyle", 0)) }
    var touchFx by remember { mutableStateOf(prefs.getBoolean("touchfx", true)) }
    var swipePkg by remember { mutableStateOf(prefs.getString("swipe_pkg", "") ?: "") }
    var focus by remember { mutableStateOf(prefs.getBoolean("focus_on", false)) }
    var layout by remember { mutableStateOf(prefs.getInt("layout", 0)) }
    var note by remember { mutableStateOf(prefs.getString("note", "") ?: "") }
    var goal by remember { mutableStateOf(prefs.getString("goal", "") ?: "") }
    var wallVer by remember { mutableStateOf(prefs.getInt("wallv", 0)) }
    var cleared by remember { mutableStateOf(prefs.getLong("rc_clear", 0L)) }
    var allApps by remember { mutableStateOf(loadApps(ctx)) }
    var sub by remember { mutableStateOf("") }
    val pager = rememberPagerState(initialPage = 1) { 4 }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { saveWall(ctx, uri) }
            if (ok) {
                wallVer += 1
                prefs.edit().putInt("wallv", wallVer).apply()
            } else {
                Toast.makeText(ctx, "Image load nahi hui", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val pickWall: () -> Unit = { picker.launch("image/*") }
    val clearWall: () -> Unit = {
        File(ctx.filesDir, "wall.jpg").delete()
        wallVer += 1
        prefs.edit().putInt("wallv", wallVer).apply()
    }

    val setOrder: (List<String>) -> Unit = {
        favList = it
        prefs.edit().putString("fav_order", it.joinToString("|")).putStringSet("fav", it.toSet()).apply()
    }
    val blocked = prefs.getStringSet("bl_apps", emptySet()) ?: emptySet()
    val apps = if (focus) allApps.filter { it.pkg !in blocked } else allApps

    LaunchedEffect(homeTick) {
        sub = ""
        allApps = loadApps(ctx)
        if (pager.currentPage != 1) pager.animateScrollToPage(1)
    }

    val nav: (String) -> Unit = { t ->
        when (t) {
            "recents" -> { sub = ""; scope.launch { pager.animateScrollToPage(0) } }
            "home" -> { sub = ""; scope.launch { pager.animateScrollToPage(1) } }
            "drawer" -> { sub = ""; scope.launch { pager.animateScrollToPage(2) } }
            "settings" -> { sub = ""; scope.launch { pager.animateScrollToPage(3) } }
            else -> sub = t
        }
    }

    BackHandler(sub != "" || pager.currentPage != 1) {
        if (sub != "") sub = ""
        else scope.launch { pager.animateScrollToPage(if (pager.currentPage == 0) 1 else pager.currentPage - 1) }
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
            when (sub) {
                "guard" -> Page { GuardScreen(prefs, fs, nav) }
                "picker" -> Page { PickerScreen(allApps, prefs, fs, nav) }
                "insight" -> Page { InsightScreen(allApps, fs, nav) }
                "backup" -> Page { BackupScreen(prefs, fs, nav) }
                "reorder" -> Page { ReorderScreen(allApps, favList, fs, setOrder, nav) }
                "swipeapp" -> Page {
                    SwipePickerScreen(allApps, swipePkg, fs, onPick = {
                        swipePkg = it
                        prefs.edit().putString("swipe_pkg", it).apply()
                    }, nav = nav)
                }
                "appearance" -> Page {
                    AppearanceScreen(prefs, fs, theme, font, liquid,
                        setFs = { fs = it; prefs.edit().putFloat("fs", it).apply() },
                        setTheme = {
                            theme = it
                            prefs.edit().putInt("theme", it).apply()
                            if (prefs.getBoolean("lockbg", false)) setLockBg(ctx, themeBg[it])
                        },
                        setFont = { font = it; prefs.edit().putInt("font", it).apply() },
                        setLiquid = { liquid = it; prefs.edit().putBoolean("liquid", it).apply() },
                        iconStyle = iconStyle,
                        setIconStyle = { iconStyle = it; prefs.edit().putInt("iconstyle", it).apply() },
                        touchFx = touchFx,
                        setTouchFx = { touchFx = it; prefs.edit().putBoolean("touchfx", it).apply() },
                        pickWall = pickWall, clearWall = clearWall, nav = nav
                    )
                }
                else -> HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    when (page) {
                        0 -> Page {
                            RecentsScreen(apps, pager.currentPage == 0, fs, cleared, onClear = {
                                cleared = System.currentTimeMillis()
                                prefs.edit().putLong("rc_clear", cleared).apply()
                                File(ctx.filesDir, "thumbs").deleteRecursively()
                            }, nav = nav)
                        }
                        1 -> Home(apps, favList, fs, layout, note, goal, wallVer, iconStyle, swipePkg, touchFx,
                            setNote = { note = it; prefs.edit().putString("note", it).apply() },
                            pickWall = pickWall, nav = nav)
                        2 -> Page {
                            Drawer(apps, favs, fs, onFav = { pkg ->
                                setOrder(if (pkg in favList) favList - pkg else favList + pkg)
                            }, nav = nav)
                        }
                        else -> Page {
                            SettingsScreen(prefs, fs, focus,
                                setFocus = { focus = it; prefs.edit().putBoolean("focus_on", it).apply() },
                                layout = layout,
                                setLayout = { layout = it; prefs.edit().putInt("layout", it).apply() },
                                goal = goal,
                                setGoal = { goal = it; prefs.edit().putString("goal", it).apply() },
                                swipeLabel = if (swipePkg.isEmpty()) "Google Gemini"
                                else (allApps.firstOrNull { it.pkg == swipePkg }?.label ?: "Gemini"),
                                nav = nav)
                        }
                    }
                }
            }
        }
    }
}

// ---------- Home ----------

@Composable
fun Home(
    apps: List<AppItem>, favOrder: List<String>, fs: Float, layout: Int, note: String, goal: String,
    wallVer: Int, iconStyle: Int, swipePkg: String, touchFx: Boolean,
    setNote: (String) -> Unit, pickWall: () -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    val now by produceState(initialValue = Date()) {
        while (true) { value = Date(); delay(10_000) }
    }
    val time = SimpleDateFormat("h:mm", Locale.ENGLISH).format(now)
    val date = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now)
    val wall by produceState<ImageBitmap?>(initialValue = null, key1 = wallVer) {
        value = withContext(Dispatchers.IO) {
            val f = File(ctx.filesDir, "wall.jpg")
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
        }
    }
    var editing by remember { mutableStateOf(false) }
    var ripples by remember { mutableStateOf(listOf<Pair<Offset, Long>>()) }
    var clock by remember { mutableStateOf(0L) }
    val fxNow by rememberUpdatedState(touchFx)
    val swipeNow by rememberUpdatedState(swipePkg)
    LaunchedEffect(ripples.isNotEmpty()) {
        while (ripples.isNotEmpty()) {
            withFrameMillis {
                val n = System.nanoTime() / 1_000_000L
                clock = n
                ripples = ripples.filter { r -> n - r.second < 900L }
            }
        }
    }
    val quote = if (note.isNotBlank()) note else quotes[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % quotes.size]
    val fg = if (wall != null) Color(0xFFF2F3F5) else LocalFg.current
    val favApps = favOrder.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }
    val shown = if (favApps.isNotEmpty()) favApps else apps.filter { a ->
        listOf("phone", "message", "camera", "note", "calendar").any { it in a.label.lowercase() }
    }.take(5)

    CompositionLocalProvider(LocalFg provides fg) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false)
                    if (fxNow) ripples = (ripples + (d.position to System.nanoTime() / 1_000_000L)).takeLast(4)
                }
            }
        ) {
            wall?.let {
                Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0x55000000), Color(0xCC000000))))
                )
            }
            Canvas(Modifier.fillMaxSize()) {
                ripples.forEach { r ->
                    val p = ((clock - r.second) / 900f).coerceIn(0f, 1f)
                    val e = 1f - (1f - p) * (1f - p) * (1f - p)
                    val rad = 36.dp.toPx() + 170.dp.toPx() * e
                    val al = (1f - p) * 0.38f
                    drawCircle(
                        Brush.radialGradient(listOf(fg.copy(alpha = al * 0.45f), Color.Transparent), center = r.first, radius = rad),
                        radius = rad, center = r.first
                    )
                    drawCircle(fg.copy(alpha = al), radius = rad, center = r.first, style = Stroke(width = 5.dp.toPx() * (1f - p) + 1f))
                    drawCircle(fg.copy(alpha = al * 0.6f), radius = rad * 0.62f, center = r.first, style = Stroke(width = 2.dp.toPx() * (1f - p) + 1f))
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { lockScreen(ctx) }, onLongPress = { pickWall() })
                    }
                    .pointerInput(Unit) {
                        var dy = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dy = 0f },
                            onDragEnd = {
                                if (dy < -150) {
                                    if (swipeNow.isEmpty()) openGemini(ctx) else launchPkg(ctx, swipeNow)
                                } else if (dy > 150) expandNotifications(ctx)
                            }
                        ) { change, d ->
                            change.consume()
                            dy += d
                        }
                    }
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(Modifier.height(48.dp))
                T(time, 88, fs, Modifier.align(Alignment.CenterHorizontally), w = FontWeight.Light)
                T(date, 20, fs, Modifier.align(Alignment.CenterHorizontally), 0.8f)
                Spacer(Modifier.height(44.dp))
                Column(
                    Modifier.align(Alignment.CenterHorizontally).clickable { editing = true }.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        quote, color = fg, fontSize = (22 * fs).sp, fontFamily = LocalFont.current,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.width(30.dp).height(2.dp).background(fg))
                    if (goal.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        T("Today: $goal", 14, fs, a = 0.65f)
                    }
                }
                Spacer(Modifier.weight(1f))
                when (layout) {
                    0 -> shown.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().liquid({ launchPkg(ctx, a.pkg) }, { nav("reorder") })
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(a, iconStyle, fg.copy(alpha = 0.9f), 32.dp)
                            Spacer(Modifier.width(18.dp))
                            T(a.label, 20, fs)
                        }
                    }
                    1 -> shown.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { a ->
                                Row(
                                    Modifier.weight(1f).liquid({ launchPkg(ctx, a.pkg) }, { nav("reorder") }).glass().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIcon(a, iconStyle, fg, 28.dp)
                                    Spacer(Modifier.width(10.dp))
                                    T(a.label, 15, fs)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    else -> {}
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().liquid({ nav("drawer") }).glass(RoundedCornerShape(28.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search", tint = fg)
                    Spacer(Modifier.width(12.dp))
                    T("Search apps...", 17, fs, Modifier.weight(1f), 0.55f)
                    Icon(
                        Icons.Outlined.Mic, contentDescription = "Voice", tint = fg,
                        modifier = Modifier.clickable { go(ctx, Intent(Intent.ACTION_VOICE_COMMAND)) }
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    if (editing) {
        TextDialog("Note / Quote", note, "Khali chhodo = daily quote", { setNote(it) }, { editing = false })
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
    val tm = rememberTextMeasurer()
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
    val alphabet = remember { ('A'..'Z').toList() }
    var touching by remember { mutableStateOf(false) }
    var ty by remember { mutableStateOf(0f) }
    var sel by remember { mutableStateOf(0) }
    var hl by remember { mutableStateOf(-1) }
    val act by animateFloatAsState(if (touching) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 300f), label = "bub")
    val ay by animateFloatAsState(ty, spring(stiffness = 700f), label = "bubY")

    val onTouch: (Boolean, Float, Int) -> Unit = { t, y, i ->
        touching = t
        ty = y
        sel = i
        val idx = list.indexOfFirst { (it.label.firstOrNull()?.uppercaseChar() ?: 'A') >= alphabet[i] }
        val target = if (idx >= 0) idx else list.lastIndex
        if (target >= 0) {
            hl = target
            scope.launch { state.scrollToItem(target) }
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T("All Applications", 28, fs, Modifier.weight(1f), w = FontWeight.SemiBold)
            Icon(
                Icons.Filled.Settings, contentDescription = "Settings", tint = fg,
                modifier = Modifier.clickable { nav("settings") }
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(state = state, contentPadding = PaddingValues(end = 54.dp, bottom = 8.dp)) {
                itemsIndexed(list, key = { _, a -> a.pkg }) { i, app ->
                    val isFav = app.pkg in favs
                    ListRow(
                        app.label, fs, fav = isFav, highlight = touching && i == hl,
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
            AlphaStrip(
                alphabet, if (touching) sel else -1, fs, onTouch,
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(44.dp)
            )
            Canvas(Modifier.matchParentSize()) {
                if (act > 0.01f) {
                    val r = 34.dp.toPx() * act
                    val d = 80.dp.toPx() * act
                    val x0 = size.width - 36.dp.toPx()
                    val cx = x0 - d
                    val cy = ay.coerceIn(r, size.height - r)
                    val path = Path().apply {
                        moveTo(x0 + 2f, cy - 2.6f * r)
                        cubicTo(x0 - 0.1f * d, cy - 1.5f * r, cx + 0.6f * d, cy - r, cx, cy - r)
                        lineTo(cx, cy + r)
                        cubicTo(cx + 0.6f * d, cy + r, x0 - 0.1f * d, cy + 1.5f * r, x0 + 2f, cy + 2.6f * r)
                        close()
                    }
                    val brush = Brush.linearGradient(
                        listOf(Color(0xFF3A3D42), Color(0xFF17181B)),
                        start = Offset(cx - r, cy - r), end = Offset(x0, cy + r)
                    )
                    drawPath(path, brush)
                    drawCircle(brush, radius = r, center = Offset(cx, cy))
                    drawCircle(fg.copy(alpha = 0.45f), radius = r, center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                    val lay = tm.measure(
                        alphabet[sel.coerceIn(0, 25)].toString(),
                        TextStyle(fontSize = (36 * fs).sp, fontWeight = FontWeight.Bold, color = fg)
                    )
                    drawText(lay, topLeft = Offset(cx - lay.size.width / 2f, cy - lay.size.height / 2f))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = "Search", tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) T("Search applications...", 18, fs, a = 0.45f)
                BasicTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = (18 * fs).sp, fontFamily = LocalFont.current),
                    cursorBrush = SolidColor(fg),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Icon(
                Icons.Outlined.Mic, contentDescription = "Voice", tint = fg.copy(alpha = 0.7f),
                modifier = Modifier.clickable { go(ctx, Intent(Intent.ACTION_VOICE_COMMAND)) }
            )
        }
    }
}

// ---------- Settings ----------

@Composable
fun ReorderScreen(
    apps: List<AppItem>, order: List<String>, fs: Float,
    setOrder: (List<String>) -> Unit, nav: (String) -> Unit
) {
    val fg = LocalFg.current
    val items = order.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }
    val pk = items.map { it.pkg }
    val rest = order.filter { it !in pk }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        GlassRow("\u2190  Home apps", 22, fs) { nav("settings") }
        if (items.isEmpty()) {
            T(
                "Home par koi app nahi hai. App list mein kisi app par long-press karke jodo.",
                15, fs, Modifier.padding(12.dp), 0.6f
            )
        }
        LazyColumn {
            itemsIndexed(items, key = { _, a -> a.pkg }) { i, a ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(a, 0, fg, 30.dp)
                    Spacer(Modifier.width(12.dp))
                    T(a.label, 18, fs, Modifier.weight(1f))
                    Icon(
                        Icons.Filled.KeyboardArrowUp, contentDescription = "Up", tint = fg.copy(alpha = if (i > 0) 0.9f else 0.25f),
                        modifier = Modifier.size(44.dp).clickable(enabled = i > 0) {
                            val l = pk.toMutableList(); l.add(i - 1, l.removeAt(i)); setOrder(l + rest)
                        }.padding(8.dp)
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowDown, contentDescription = "Down",
                        tint = fg.copy(alpha = if (i < pk.lastIndex) 0.9f else 0.25f),
                        modifier = Modifier.size(44.dp).clickable(enabled = i < pk.lastIndex) {
                            val l = pk.toMutableList(); l.add(i + 1, l.removeAt(i)); setOrder(l + rest)
                        }.padding(8.dp)
                    )
                    Icon(
                        Icons.Outlined.Close, contentDescription = "Remove", tint = fg.copy(alpha = 0.7f),
                        modifier = Modifier.size(44.dp).clickable { setOrder((pk - a.pkg) + rest) }.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SwipePickerScreen(
    apps: List<AppItem>, current: String, fs: Float, onPick: (String) -> Unit, nav: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        GlassRow("\u2190  Swipe-up app", 22, fs) { nav("settings") }
        LazyColumn {
            item {
                ListRow("Google Gemini (default)", fs, fav = current.isEmpty()) { onPick(""); nav("settings") }
            }
            items(apps, key = { it.pkg }) { a ->
                ListRow(a.label, fs, fav = a.pkg == current) { onPick(a.pkg); nav("settings") }
            }
        }
    }
}

@Composable
fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).glass(RoundedCornerShape(22.dp)), content = content)
}

@Composable
fun Div() {
    Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(1.dp).background(LocalFg.current.copy(alpha = 0.06f)))
}

@Composable
fun SRow(
    icon: ImageVector, title: String, sub: String, fs: Float,
    trailing: @Composable () -> Unit = {
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = LocalFg.current.copy(alpha = 0.6f))
    },
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = LocalFg.current.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            T(title, 17, fs, w = FontWeight.Medium)
            T(sub, 13, fs, a = 0.6f)
        }
        trailing()
    }
}

@Composable
fun SettingsScreen(
    prefs: SharedPreferences, fs: Float, focus: Boolean, setFocus: (Boolean) -> Unit,
    layout: Int, setLayout: (Int) -> Unit, goal: String, setGoal: (String) -> Unit,
    swipeLabel: String, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    var goalDlg by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.KeyboardArrowLeft, contentDescription = "Back", tint = LocalFg.current,
                modifier = Modifier.clickable { nav("drawer") }
            )
            Spacer(Modifier.width(12.dp))
            T("Launcher Settings", 24, fs, w = FontWeight.Medium)
        }
        SettingCard {
            SRow(Icons.Outlined.GpsFixed, "Focus Mode", "Hide distracting apps & reduce usage", fs,
                onClick = { setFocus(!focus) },
                trailing = { Switch(checked = focus, onCheckedChange = setFocus) })
        }
        SettingCard {
            SRow(Icons.Outlined.HourglassEmpty, "App Limits", "Reminders, schedule & short video block", fs) { nav("guard") }
            Div()
            SRow(Icons.Outlined.Block, "Blocked Apps", "Hide or restrict apps", fs) { nav("picker") }
        }
        SettingCard {
            SRow(Icons.Outlined.GridView, "Home Layout", "List / Grid / Minimal  \u2022  ${layoutNames[layout]}", fs) {
                setLayout((layout + 1) % layoutNames.size)
            }
            Div()
            SRow(Icons.Outlined.Edit, "Home apps", "Rearrange or remove apps on home", fs) { nav("reorder") }
            Div()
            SRow(Icons.Outlined.TouchApp, "Swipe-up app", swipeLabel, fs) { nav("swipeapp") }
            Div()
            SRow(Icons.Outlined.Palette, "Appearance", "Theme, wallpaper, icons, font", fs) { nav("appearance") }
        }
        T("Extras", 15, fs, Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp), 0.6f)
        SettingCard {
            SRow(Icons.Outlined.Flag, "Daily Goal", goal.ifBlank { "Set a focus goal (e.g. Study, Workout)" }, fs) { goalDlg = true }
            Div()
            SRow(Icons.Outlined.BarChart, "Usage Insight", "See time spent & reduce scrolling", fs) { nav("insight") }
            Div()
            SRow(Icons.Outlined.CloudQueue, "Backup & Restore", "Save or restore launcher settings", fs) { nav("backup") }
        }
        SettingCard {
            SRow(Icons.Outlined.Home, "Default launcher", "Mini Launcher ko home app banao", fs) {
                go(ctx, Intent(Settings.ACTION_HOME_SETTINGS))
            }
            Div()
            SRow(Icons.Filled.Settings, "Device settings", "Android system settings", fs) {
                go(ctx, Intent(Settings.ACTION_SETTINGS))
            }
        }
    }
    if (goalDlg) {
        TextDialog("Daily Goal", goal, "e.g. Study, Workout", { setGoal(it) }, { goalDlg = false })
    }
}

@Composable
fun AppearanceScreen(
    prefs: SharedPreferences, fs: Float, theme: Int, font: Int, liquid: Boolean,
    setFs: (Float) -> Unit, setTheme: (Int) -> Unit, setFont: (Int) -> Unit,
    setLiquid: (Boolean) -> Unit, iconStyle: Int, setIconStyle: (Int) -> Unit,
    touchFx: Boolean, setTouchFx: (Boolean) -> Unit,
    pickWall: () -> Unit, clearWall: () -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    var mono by remember { mutableStateOf(prefs.getBoolean("mono", false)) }
    var lockBg by remember { mutableStateOf(prefs.getBoolean("lockbg", false)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassRow("\u2190  Appearance", 22, fs) { nav("settings") }
        GlassRow("Color theme: ${themeNames[theme]}", 20, fs) { setTheme((theme + 1) % themeNames.size) }
        GlassRow("Font: ${fontNames[font]}", 20, fs) { setFont((font + 1) % fontNames.size) }
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 18.dp, vertical = 10.dp)) {
            T("Font size", 20, fs)
            Slider(value = fs, onValueChange = setFs, valueRange = 0.8f..1.4f)
        }
        GlassRow("Wallpaper chuno (home screen)", 20, fs) { pickWall() }
        GlassRow("Wallpaper hatao", 20, fs) { clearWall() }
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
        GlassRow("Icon style: ${iconStyleNames[iconStyle]}", 20, fs) { setIconStyle((iconStyle + 1) % iconStyleNames.size) }
        Sw("Touch liquid effect (tap par)", touchFx, fs, setTouchFx)
        Sw("Liquid background (hamesha)", liquid, fs, setLiquid)
    }
}

@Composable
fun InsightScreen(apps: List<AppItem>, fs: Float, nav: (String) -> Unit) {
    val ctx = LocalContext.current
    val data by produceState(initialValue = Pair(true, emptyList<Pair<AppItem, Long>>())) {
        while (true) {
            val ok = hasUsage(ctx)
            value = Pair(ok, if (ok) withContext(Dispatchers.IO) { todayUsage(ctx, apps) } else emptyList())
            delay(3000)
        }
    }
    val total = data.second.sumOf { it.second }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        GlassRow("\u2190  Usage Insight", 22, fs) { nav("settings") }
        if (!data.first) {
            GlassRow("Usage access chalu karo", 16, fs) { go(ctx, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        } else {
            T("Aaj ka screen time", 14, fs, Modifier.padding(start = 10.dp, top = 18.dp), 0.6f)
            T(dur(total), 40, fs, Modifier.padding(start = 10.dp, bottom = 8.dp), w = FontWeight.Light)
            LazyColumn {
                items(data.second, key = { it.first.pkg }) { pr ->
                    ListRow(pr.first.label, fs, trailing = dur(pr.second)) {}
                }
            }
        }
    }
}

@Composable
fun BackupScreen(prefs: SharedPreferences, fs: Float, nav: (String) -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        GlassRow("\u2190  Backup & Restore", 22, fs) { nav("settings") }
        GlassRow("Backup: settings clipboard mein copy karo", 17, fs) {
            backupPrefs(ctx, prefs)
            Toast.makeText(ctx, "Backup copy ho gaya. Kahin paste karke save kar lo", Toast.LENGTH_LONG).show()
        }
        GlassRow("Restore: clipboard se settings wapas lao", 17, fs) {
            if (restorePrefs(ctx, prefs)) {
                Toast.makeText(ctx, "Restore ho gaya", Toast.LENGTH_SHORT).show()
                (ctx as? Activity)?.recreate()
            } else {
                Toast.makeText(ctx, "Clipboard mein valid backup nahi mila", Toast.LENGTH_SHORT).show()
            }
        }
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
    var thumbsOn by remember { mutableStateOf(prefs.getBoolean("thumbs_on", true)) }
    val adminOn = remember(tick) {
        (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).isAdminActive(adminComp(ctx))
    }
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
        GlassRow(
            if (adminOn) "Double-tap lock: Device admin chalu hai \u2713" else "Double-tap lock ka backup: Device admin chalu karo",
            16, fs, a = if (adminOn) 0.7f else 1f
        ) {
            if (!adminOn) {
                go(
                    ctx,
                    Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp(ctx))
                        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Double-tap se screen lock karne ke liye")
                )
            }
        }
        Sw("Recent previews (app screenshot)", thumbsOn, fs) { thumbsOn = it; prefs.edit().putBoolean("thumbs_on", it).apply() }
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
        GlassRow("\u2190  Blocked Apps", 22, fs) { nav("settings") }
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
