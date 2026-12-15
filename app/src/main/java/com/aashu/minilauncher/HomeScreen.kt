package com.aashu.minilauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.roundToInt

private fun toast(ctx: Context, s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

@Composable
private fun Badge(icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(24.dp).clip(CircleShape).background(Color(0xFF2B2D31)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
}

@Composable
private fun AppCell(
    app: AppItem, nothing: Boolean, style: Int, pack: String, packVer: Int, fs: Float, edit: Boolean, cell: Dp,
    onClick: () -> Unit, onLong: () -> Unit
) {
    val fg = LocalFg.current
    val iconSize = cell * 0.56f
    Column(
        (if (edit) Modifier.fillMaxSize() else Modifier.fillMaxSize().liquid(onClick, onLong)),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        val ctx = LocalContext.current
        val packIcon = if (pack.isNotEmpty()) remember(pack, packVer, app.pkg) { IconPacks.iconFor(ctx, pack, app.pkg) } else null
        if (packIcon != null) {
            Image(packIcon, contentDescription = null, modifier = Modifier.size(iconSize).clip(RoundedCornerShape(iconSize / 4)))
        } else if (nothing) NothingAppIcon(app, iconSize) else AppIcon(app, style, fg, iconSize)
        Spacer(Modifier.height(4.dp))
        Text(
            app.label, color = fg, fontSize = (12 * fs).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontFamily = LocalFont.current,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 6f))
        )
    }
}

/** One item on the grid. In edit mode it can be dragged anywhere; badges remove / configure it. */
@Composable
private fun GridCell(
    item: HomeItem, apps: List<AppItem>, cw: Float, ch: Float, cwDp: Dp, chDp: Dp, edit: Boolean,
    nothingPack: Boolean, iconStyle: Int, iconPack: String, packVer: Int, quote: String, goal: String, fs: Float,
    onMove: (String, Int, Int) -> Unit, onRemove: (HomeItem) -> Unit, onConfigure: (HomeItem) -> Unit,
    onEnterEdit: () -> Unit, onNote: () -> Unit
) {
    val ctx = LocalContext.current
    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val itemNow by rememberUpdatedState(item)
    val app = if (item.type == "app") apps.firstOrNull { it.pkg == item.pkg } else null
    if (item.type == "app" && app == null) return

    Box(
        Modifier
            .offset { IntOffset((item.c * cw + drag.x).roundToInt(), (item.r * ch + drag.y).roundToInt()) }
            .size(cwDp * item.w, chDp * item.h)
            .zIndex(if (dragging) 10f else 0f)
            .graphicsLayer { if (dragging) { scaleX = 1.06f; scaleY = 1.06f } }
            .padding(4.dp)
    ) {
        when (item.type) {
            "app" -> AppCell(
                app!!, nothingPack, iconStyle, iconPack, packVer, fs, edit, if (cwDp < chDp) cwDp else chDp,
                onClick = { launchPkg(ctx, app.pkg) }, onLong = onEnterEdit
            )
            "kw" -> {
                val cfg = remember(item.cfg) { kwFromJson(item.cfg) }
                val hasQuote = cfg.layers.any { it.src == "quote" }
                KwWidgetView(
                    cfg, quote, goal,
                    Modifier.fillMaxSize().then(if (!edit && hasQuote) Modifier.clickable { onNote() } else Modifier)
                )
            }
            "aw" -> HostedWidget(item.awId, cwDp * item.w - 8.dp, chDp * item.h - 8.dp, Modifier.fillMaxSize())
        }
        if (edit) {
            Box(
                Modifier.matchParentSize().pointerInput(item.id, cw, ch) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDrag = { c, d -> c.consume(); drag += d },
                        onDragEnd = {
                            val tc = ((itemNow.c * cw + drag.x) / cw).roundToInt()
                            val tr = ((itemNow.r * ch + drag.y) / ch).roundToInt()
                            dragging = false
                            drag = Offset.Zero
                            onMove(itemNow.id, tc, tr)
                        },
                        onDragCancel = { dragging = false; drag = Offset.Zero }
                    )
                }
            )
            Badge(Icons.Filled.Close, Modifier.align(Alignment.TopEnd)) { onRemove(item) }
            if (item.type != "app") Badge(Icons.Filled.Edit, Modifier.align(Alignment.TopStart)) { onConfigure(item) }
        }
    }
}

@Composable
private fun Panel(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier.padding(24.dp).clip(shape).background(Color(0xFF16171A)).border(1.dp, Color.White.copy(alpha = 0.15f), shape)
                .pointerInput(Unit) { detectTapGestures { } }.padding(14.dp)
                .heightIn(max = 560.dp).verticalScroll(rememberScrollState())
        ) { content() }
    }
}

@Composable
fun Home(
    apps: List<AppItem>, items: List<HomeItem>, setItems: (List<HomeItem>) -> Unit, fs: Float,
    wallVer: Int, nothingPack: Boolean, iconStyle: Int, iconPack: String, packVer: Int,
    swipeOn: Boolean, swipePkg: String, touchFx: Boolean, note: String, goal: String,
    presets: List<WPreset>, setNote: (String) -> Unit, pickWall: () -> Unit, nav: (String) -> Unit
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val itemsNow by rememberUpdatedState(items)
    val setItemsNow by rememberUpdatedState(setItems)
    val swipeNow by rememberUpdatedState(swipePkg)
    val swipeOnNow by rememberUpdatedState(swipeOn)
    val fxNow by rememberUpdatedState(touchFx)
    var editMode by remember { mutableStateOf(false) }
    val editNow by rememberUpdatedState(editMode)
    var showAdd by remember { mutableStateOf(false) }
    var showProviders by remember { mutableStateOf(false) }
    var editorId by remember { mutableStateOf<String?>(null) }
    var resizeId by remember { mutableStateOf<String?>(null) }
    var noteDlg by remember { mutableStateOf(false) }
    var pendingId by remember { mutableStateOf(-1) }
    var ripples by remember { mutableStateOf(listOf<Pair<Offset, Long>>()) }
    var clock by remember { mutableStateOf(0L) }

    val wall by produceState<ImageBitmap?>(initialValue = null, key1 = wallVer) {
        value = withContext(Dispatchers.IO) {
            val f = File(ctx.filesDir, "wall.jpg")
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
        }
    }
    val quote = if (note.isNotBlank()) note else quotes[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % quotes.size]
    val fg = if (wall != null) Color(0xFFF2F3F5) else LocalFg.current

    LaunchedEffect(ripples.isNotEmpty()) {
        while (ripples.isNotEmpty()) {
            withFrameMillis {
                val n = System.nanoTime() / 1_000_000L
                clock = n
                ripples = ripples.filter { r -> n - r.second < 900L }
            }
        }
    }

    BackHandler(editMode || showAdd || showProviders || editorId != null || resizeId != null) {
        when {
            editorId != null -> editorId = null
            showProviders -> showProviders = false
            showAdd -> showAdd = false
            resizeId != null -> resizeId = null
            else -> editMode = false
        }
    }

    // ----- grid operations -----
    val moveItem: (String, Int, Int) -> Unit = { id, tc, tr ->
        val cur = itemsNow.firstOrNull { it.id == id }
        if (cur != null) {
            val c = tc.coerceIn(0, COLS - cur.w)
            val r = tr.coerceIn(0, ROWS - cur.h)
            val spot = if (isFree(itemsNow, id, c, r, cur.w, cur.h)) c to r else nearestFree(itemsNow, id, c, r, cur.w, cur.h)
            if (spot != null) setItemsNow(itemsNow.map { if (it.id == id) it.copy(c = spot.first, r = spot.second) else it })
        }
    }
    val removeItem: (HomeItem) -> Unit = { it0 ->
        if (it0.type == "aw") try { AwHost.host.deleteAppWidgetId(it0.awId) } catch (_: Exception) {}
        setItemsNow(itemsNow.filter { x -> x.id != it0.id })
    }
    val addKw: (KwConfig, Int, Int, Boolean) -> Unit = { cfg, w, h, openEditor ->
        val spot = firstFree(itemsNow, w, h)
        if (spot == null) {
            toast(ctx, "Home screen is full")
        } else {
            val it0 = HomeItem(newId(), "kw", c = spot.first, r = spot.second, w = w, h = h, cfg = cfg.toJson())
            setItemsNow(itemsNow + it0)
            if (openEditor) editorId = it0.id
        }
    }

    // ----- Android widget (KWGT & system widgets) flow: bind -> configure -> place -----
    val placeAw: (Int) -> Unit = { id ->
        val info = try { AwHost.mgr.getAppWidgetInfo(id) } catch (_: Exception) { null }
        val d = density.density
        val w = (((info?.minWidth ?: 140) / d + 30) / 70).toInt().coerceIn(1, COLS)
        val h = (((info?.minHeight ?: 140) / d + 30) / 70).toInt().coerceIn(1, 5)
        val spot = firstFree(itemsNow, w, h)
        if (spot == null) {
            toast(ctx, "Home screen is full")
            try { AwHost.host.deleteAppWidgetId(id) } catch (_: Exception) {}
        } else {
            setItemsNow(itemsNow + HomeItem(newId(), "aw", c = spot.first, r = spot.second, w = w, h = h, awId = id))
        }
    }
    val configLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        if (id != -1) {
            if (res.resultCode == Activity.RESULT_OK) placeAw(id) else try { AwHost.host.deleteAppWidgetId(id) } catch (_: Exception) {}
            pendingId = -1
        }
    }
    val configureOrPlace: (Int) -> Unit = { id ->
        val comp = try { AwHost.mgr.getAppWidgetInfo(id)?.configure } catch (_: Exception) { null }
        if (comp != null) {
            pendingId = id
            configLauncher.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(comp)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            )
        } else {
            placeAw(id)
        }
    }
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        if (id != -1) {
            if (res.resultCode == Activity.RESULT_OK) configureOrPlace(id) else {
                try { AwHost.host.deleteAppWidgetId(id) } catch (_: Exception) {}
                pendingId = -1
            }
        }
    }
    val addAw: (AppWidgetProviderInfo) -> Unit = { p ->
        try {
            val id = AwHost.host.allocateAppWidgetId()
            if (AwHost.mgr.bindAppWidgetIdIfAllowed(id, p.provider)) {
                configureOrPlace(id)
            } else {
                pendingId = id
                bindLauncher.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, p.provider)
                )
            }
        } catch (_: Exception) {
            toast(ctx, "Could not add this widget")
        }
    }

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
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x55000000), Color(0xCC000000)))))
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

            BoxWithConstraints(
                Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 10.dp)
                    .pointerInput(editMode) {
                        if (!editMode) detectTapGestures(onDoubleTap = { lockScreen(ctx) }, onLongPress = { editMode = true })
                    }
                    .pointerInput(Unit) {
                        var dy = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dy = 0f },
                            onDragEnd = {
                                if (!editNow) {
                                    if (dy < -150 && swipeOnNow) {
                                        if (swipeNow.isEmpty()) openGemini(ctx) else launchPkg(ctx, swipeNow)
                                    } else if (dy > 150) expandNotifications(ctx)
                                }
                            }
                        ) { c, d -> if (!editNow) { c.consume(); dy += d } }
                    }
            ) {
                val cw = constraints.maxWidth / COLS.toFloat()
                val ch = constraints.maxHeight / ROWS.toFloat()
                val cwDp = with(density) { cw.toDp() }
                val chDp = with(density) { ch.toDp() }
                items.forEach { it0 ->
                    key(it0.id) {
                        GridCell(
                            it0, apps, cw, ch, cwDp, chDp, editMode, nothingPack, iconStyle, iconPack, packVer, quote, goal, fs,
                            onMove = moveItem, onRemove = removeItem,
                            onConfigure = { x -> if (x.type == "kw") editorId = x.id else resizeId = x.id },
                            onEnterEdit = { editMode = true }, onNote = { noteDlg = true }
                        )
                    }
                }
            }

            if (editMode) {
                Row(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)
                        .glass(RoundedCornerShape(28.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    T("+ Widget", 16, fs, Modifier.liquid({ showAdd = true }).padding(horizontal = 14.dp, vertical = 12.dp))
                    T("Wallpaper", 16, fs, Modifier.liquid({ pickWall() }).padding(horizontal = 14.dp, vertical = 12.dp))
                    T("Done", 16, fs, Modifier.liquid({ editMode = false }).padding(horizontal = 14.dp, vertical = 12.dp), w = FontWeight.Bold)
                }
            }

            if (showAdd) {
                Panel(onDismiss = { showAdd = false }) {
                    T("Add widget", 20, fs, Modifier.padding(8.dp), w = FontWeight.SemiBold)
                    GlassRow("Samsung clock (stacked)", 17, fs) { showAdd = false; addKw(KwPreset.samsungStacked(), 4, 3, false) }
                    GlassRow("Samsung clock (classic)", 17, fs) { showAdd = false; addKw(KwPreset.samsungClassic(), 4, 2, false) }
                    GlassRow("Weather", 17, fs) { showAdd = false; addKw(KwPreset.weather(), 2, 2, true) }
                    GlassRow("Quote / note", 17, fs) { showAdd = false; addKw(KwPreset.quote(), 4, 1, false) }
                    GlassRow("Custom widget (KWGT-style)", 17, fs) { showAdd = false; addKw(KwPreset.custom(), 2, 2, true) }
                    GlassRow("Android widgets (KWGT, system)", 17, fs) { showAdd = false; showProviders = true }
                    if (presets.isNotEmpty()) {
                        T("My widgets", 14, fs, Modifier.padding(start = 8.dp, top = 10.dp), 0.6f)
                        presets.forEach { pr ->
                            GlassRow(pr.name, 17, fs) { showAdd = false; addKw(kwFromJson(pr.cfg), pr.w, pr.h, false) }
                        }
                    }
                }
            }

            if (showProviders) {
                val pm = ctx.packageManager
                val providers = remember { AwHost.providers().sortedBy { (it.loadLabel(pm) ?: "").lowercase() } }
                Panel(onDismiss = { showProviders = false }) {
                    T("Android widgets", 20, fs, Modifier.padding(8.dp), w = FontWeight.SemiBold)
                    if (providers.isEmpty()) T("No widgets found", 15, fs, Modifier.padding(8.dp), 0.6f)
                    LazyColumn(Modifier.height(380.dp)) {
                        items(providers, key = { it.provider.flattenToString() }) { p ->
                            ListRow(p.loadLabel(pm) ?: p.provider.packageName, fs, trailing = p.provider.packageName.substringAfterLast('.').take(10)) {
                                showProviders = false
                                addAw(p)
                            }
                        }
                    }
                }
            }

            resizeId?.let { id ->
                items.firstOrNull { it.id == id }?.let { cur ->
                    Panel(onDismiss = { resizeId = null }) {
                        T("Resize widget", 20, fs, Modifier.padding(8.dp), w = FontWeight.SemiBold)
                        Step("Width (cells)", cur.w, 1, COLS, 1, fs) { nw ->
                            if (isFree(items, id, cur.c, cur.r, nw, cur.h)) setItems(items.map { x -> if (x.id == id) x.copy(w = nw) else x })
                        }
                        Step("Height (cells)", cur.h, 1, ROWS, 1, fs) { nh ->
                            if (isFree(items, id, cur.c, cur.r, cur.w, nh)) setItems(items.map { x -> if (x.id == id) x.copy(h = nh) else x })
                        }
                        GlassRow("Done", 17, fs) { resizeId = null }
                    }
                }
            }

            editorId?.let { id ->
                items.firstOrNull { it.id == id }?.let { cur ->
                    val cwDp = with(density) { ((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp - 20.dp) / COLS) }
                    WidgetEditor(
                        cur, quote, goal, fs, cwDp, cwDp * 1.1f,
                        canResize = { w, h -> isFree(items, id, cur.c, cur.r, w, h) },
                        onChange = { n -> setItems(items.map { x -> if (x.id == n.id) n else x }) },
                        onClose = { editorId = null }
                    )
                }
            }
        }
    }
    if (noteDlg) TextDialog("Note / Quote", note, "Leave empty = daily quote", { setNote(it) }, { noteDlg = false })
}
