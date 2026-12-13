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

fun expandNotifications(ctx: Context) {
    try {
        val s = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager")
            .getMethod("expandNotificationsPanel").invoke(s)
    } catch (_: Throwable) {
    }
}

@Composable
fun T(s: String, size: Int, fs: Float, m: Modifier = Modifier, a: Float = 1f) {
    Text(s, color = Color.White.copy(alpha = a), fontSize = (size * fs).sp, modifier = m)
}

@Composable
fun Root(screen: String, setScreen: (String) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("mini", Context.MODE_PRIVATE) }
    var favs by remember { mutableStateOf(prefs.getStringSet("fav", emptySet())!!.toSet()) }
    var fs by remember { mutableStateOf(prefs.getFloat("fs", 1f)) }
    var apps by remember { mutableStateOf(loadApps(ctx)) }
    LaunchedEffect(screen) { if (screen == "home") apps = loadApps(ctx) }
    BackHandler(screen != "home") { setScreen("home") }

    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        when (screen) {
            "drawer" -> Drawer(apps, favs, fs, onFav = { pkg ->
                favs = if (pkg in favs) favs - pkg else favs + pkg
                prefs.edit().putStringSet("fav", favs).apply()
            }, setScreen = setScreen)
            "settings" -> SettingsScreen(fs, setFs = {
                fs = it
                prefs.edit().putFloat("fs", it).apply()
            }, setScreen = setScreen)
            else -> Home(apps, favs, fs, setScreen)
        }
    }
}

@Composable
fun Home(apps: List<AppItem>, favs: Set<String>, fs: Float, setScreen: (String) -> Unit) {
    val ctx = LocalContext.current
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
                    color = Color.White,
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
                    textStyle = TextStyle(color = Color.White, fontSize = (22 * fs).sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
                Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White))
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
fun SettingsScreen(fs: Float, setFs: (Float) -> Unit, setScreen: (String) -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        T("←  Settings", 26, fs, Modifier.clickable { setScreen("home") }.padding(vertical = 12.dp))
        T("Font size", 22, fs, Modifier.padding(top = 24.dp))
        Slider(value = fs, onValueChange = setFs, valueRange = 0.8f..1.4f)
        T("Default launcher chuno", 22, fs, Modifier.clickable {
            go(ctx, Intent(Settings.ACTION_HOME_SETTINGS))
        }.padding(vertical = 16.dp))
        T("Device settings", 22, fs, Modifier.clickable {
            go(ctx, Intent(Settings.ACTION_SETTINGS))
        }.padding(vertical = 16.dp))
    }
}
