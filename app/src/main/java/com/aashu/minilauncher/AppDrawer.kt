package com.aashu.minilauncher

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- To-do ----------

data class Todo(val id: Long, val text: String, val done: Boolean, val day: Int)

private fun todayKey(): Int = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()).toInt()

fun loadTodos(p: SharedPreferences): List<Todo> = try {
    val a = JSONArray(p.getString("todos", "[]"))
    val today = todayKey()
    (0 until a.length()).map {
        val o = a.getJSONObject(it)
        Todo(o.getLong("id"), o.getString("t"), o.getBoolean("d"), o.getInt("day"))
    }.filter { !it.done || it.day == today }
} catch (_: Exception) {
    emptyList()
}

fun saveTodos(p: SharedPreferences, l: List<Todo>) {
    val a = JSONArray()
    l.forEach { a.put(JSONObject().put("id", it.id).put("t", it.text).put("d", it.done).put("day", it.day)) }
    p.edit().putString("todos", a.toString()).apply()
}

/** Glass "Today" card: quick tasks (add / check / delete) and a scratch note, stored in SharedPreferences. */
@Composable
fun TodoPanel(prefs: SharedPreferences, fs: Float) {
    val fg = LocalFg.current
    var todos by remember { mutableStateOf(loadTodos(prefs)) }
    var note by remember { mutableStateOf(prefs.getString("todo_note", "") ?: "") }
    var open by remember { mutableStateOf(prefs.getBoolean("todo_open", true)) }
    var input by remember { mutableStateOf("") }
    val save: (List<Todo>) -> Unit = { todos = it; saveTodos(prefs, it) }
    val add: () -> Unit = {
        if (input.isNotBlank()) {
            save(todos + Todo(System.currentTimeMillis(), input.trim(), false, todayKey()))
            input = ""
        }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).glass(RoundedCornerShape(24.dp)).padding(14.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open; prefs.edit().putBoolean("todo_open", open).apply() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            T("Today", 18, fs, Modifier.weight(1f), w = FontWeight.SemiBold)
            T("${todos.count { it.done }}/${todos.size}", 14, fs, Modifier.padding(end = 8.dp), 0.6f)
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = fg.copy(alpha = 0.7f))
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(fg.copy(alpha = 0.08f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (input.isEmpty()) T("Add a task...", 15, fs, a = 0.4f)
                    BasicTextField(
                        value = input, onValueChange = { input = it }, singleLine = true,
                        textStyle = TextStyle(color = fg, fontSize = (15 * fs).sp),
                        cursorBrush = SolidColor(fg),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { add() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(Icons.Filled.Add, "Add", tint = fg, modifier = Modifier.size(26.dp).clickable { add() })
            }
            todos.forEach { t ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (t.done) fg else Color.Transparent)
                            .border(2.dp, fg.copy(alpha = 0.6f), CircleShape)
                            .clickable { save(todos.map { if (it.id == t.id) it.copy(done = !it.done, day = todayKey()) else it }) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (t.done) Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        t.text, color = fg.copy(alpha = if (t.done) 0.45f else 0.95f), fontSize = (16 * fs).sp,
                        textDecoration = if (t.done) TextDecoration.LineThrough else null,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Filled.Close, "Delete", tint = fg.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp).clickable { save(todos.filter { it.id != t.id }) }.padding(4.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            T("Notes", 13, fs, a = 0.55f)
            Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                if (note.isEmpty()) T("Quick note...", 15, fs, a = 0.4f)
                BasicTextField(
                    value = note,
                    onValueChange = { note = it; prefs.edit().putString("todo_note", it).apply() },
                    textStyle = TextStyle(color = fg, fontSize = (15 * fs).sp),
                    cursorBrush = SolidColor(fg),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ---------- App usage helpers ----------

fun isUserApp(ctx: Context, pkg: String): Boolean = try {
    (ctx.packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM) == 0
} catch (_: Exception) {
    false
}

/** Launch counts: UsageStats events (30 days) when permitted, otherwise our own launch counter. */
fun launchCounts(ctx: Context): Map<String, Int> {
    val own: Map<String, Int> = ctx.getSharedPreferences("mini", Context.MODE_PRIVATE).all
        .filterKeys { it.startsWith("lc_") }
        .mapKeys { it.key.removePrefix("lc_") }
        .mapValues { (it.value as? Int) ?: 0 }
    if (!hasUsage(ctx)) return own
    val m = HashMap<String, Int>()
    try {
        val um = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val ev = um.queryEvents(now - 30L * 86_400_000L, now)
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) m[e.packageName] = (m[e.packageName] ?: 0) + 1
        }
    } catch (_: Exception) {
    }
    own.forEach { (k, v) -> if (m[k] == null) m[k] = v }
    return m
}

// ---------- Filters + context menu ----------

@Composable
fun Chip(label: String, on: Boolean, fs: Float, onClick: () -> Unit) {
    val fg = LocalFg.current
    val shape = RoundedCornerShape(20.dp)
    T(
        label, 14, fs,
        Modifier.padding(end = 8.dp).liquid(onClick)
            .then(if (on) Modifier.glass(shape) else Modifier.border(1.dp, fg.copy(alpha = 0.15f), shape))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        if (on) 1f else 0.6f
    )
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

/** Floating glass popup shown on long-press of an app in the drawer. */
@Composable
fun AppMenu(canUninstall: Boolean, onAdd: () -> Unit, onUninstall: () -> Unit, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Popup(
        alignment = Alignment.BottomStart, offset = IntOffset(48, 8),
        onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)
    ) {
        Column(
            Modifier.width(220.dp).clip(shape).background(Color(0xFF17181B))
                .border(1.dp, Color.White.copy(alpha = 0.18f), shape).padding(6.dp)
        ) {
            MenuRow(Icons.Filled.Add, "Add to Home") { onAdd(); onDismiss() }
            if (canUninstall) MenuRow(Icons.Filled.Delete, "Uninstall") { onUninstall(); onDismiss() }
        }
    }
}

// ---------- App list ----------

@Composable
fun Drawer(
    apps: List<AppItem>, homePkgs: Set<String>, prefs: SharedPreferences, fs: Float,
    onAddHome: (AppItem) -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    val fg = LocalFg.current
    val scope = rememberCoroutineScope()
    val tm = rememberTextMeasurer()
    val focus = LocalFocusManager.current
    val view = LocalView.current
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    val counts = remember(filter) { if (filter == 2) launchCounts(ctx) else emptyMap() }
    val list = remember(apps, q, filter, counts) {
        val base = apps.filter { it.label.contains(q, true) }
        when (filter) {
            1 -> base.sortedByDescending { it.installed }
            2 -> base.filter { (counts[it.pkg] ?: 0) > 0 }.sortedByDescending { counts[it.pkg] ?: 0 }.take(40)
            else -> base
        }
    }

    LaunchedEffect(q) {
        val m = apps.filter { it.label.contains(q, true) }
        if (q.isNotEmpty() && m.size == 1) {
            launchPkg(ctx, m[0].pkg)
            q = ""
            focus.clearFocus()
            hideKb(view)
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
    val showTodo = false
    val showStrip = filter == 0 && q.isEmpty()
    val header = if (showTodo) 1 else 0

    val onTouch: (Boolean, Float, Int) -> Unit = { t, y, i ->
        touching = t
        ty = y
        sel = i
        val idx = list.indexOfFirst { (it.label.firstOrNull()?.uppercaseChar() ?: 'A') >= alphabet[i] }
        val target = if (idx >= 0) idx else list.lastIndex
        if (target >= 0) {
            hl = target
            scope.launch { state.scrollToItem(target + header) }
        }
    }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T("All Applications", 28, fs, Modifier.weight(1f), w = FontWeight.SemiBold)
            Icon(Icons.Filled.Settings, "Settings", tint = fg, modifier = Modifier.clickable { nav("settings") })
        }
        Row(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
            Chip("All", filter == 0, fs) { filter = 0 }
            Chip("Newly Installed", filter == 1, fs) { filter = 1 }
            Chip("Most Used", filter == 2, fs) { filter = 2 }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(end = if (showStrip) 54.dp else 0.dp, top = 6.dp, bottom = 8.dp)
            ) {
                itemsIndexed(list, key = { _, a -> a.pkg }) { i, app ->
                    Box {
                        ListRow(
                            app.label, fs, fav = app.pkg in homePkgs,
                            trailing = when (filter) {
                                1 -> ago(app.installed)
                                2 -> "${counts[app.pkg] ?: 0}\u00D7"
                                else -> null
                            },
                            highlight = touching && i == hl,
                            onLong = { menuFor = app.pkg }
                        ) {
                            q = ""
                            focus.clearFocus()
                            hideKb(view)
                            launchPkg(ctx, app.pkg)
                        }
                        if (menuFor == app.pkg) {
                            AppMenu(
                                canUninstall = isUserApp(ctx, app.pkg),
                                onAdd = { onAddHome(app) },
                                onUninstall = { go(ctx, Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}"))) },
                                onDismiss = { menuFor = null }
                            )
                        }
                    }
                }
            }
            if (showStrip) {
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
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, "Search", tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) T("Search applications...", 18, fs, a = 0.45f)
                BasicTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = (18 * fs).sp, fontFamily = LocalFont.current),
                    cursorBrush = SolidColor(fg),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); hideKb(view) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (q.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close, "Clear", tint = fg.copy(alpha = 0.7f),
                    modifier = Modifier.size(24.dp).clickable { q = ""; focus.clearFocus(); hideKb(view) }
                )
                Spacer(Modifier.width(12.dp))
            }
            Icon(
                Icons.Outlined.Mic, "Voice", tint = fg.copy(alpha = 0.7f),
                modifier = Modifier.clickable { go(ctx, Intent(Intent.ACTION_VOICE_COMMAND)) }
            )
        }
    }
}
