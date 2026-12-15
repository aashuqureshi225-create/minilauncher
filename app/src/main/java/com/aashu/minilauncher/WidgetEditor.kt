package com.aashu.minilauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
private fun Swatches(current: Int, onPick: (Int) -> Unit) {
    val fg = LocalFg.current
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
        kwPalette.forEach { c ->
            Box(
                Modifier.padding(end = 10.dp).size(34.dp).clip(CircleShape).background(Color(c))
                    .border(2.dp, if (c == current) fg else fg.copy(alpha = 0.2f), CircleShape)
                    .clickable { onPick(c) }
            )
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, fs: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        T("$label: ${value.toInt()}", 15, fs, a = 0.8f)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

/** KWGT-style editor: drag layers on the preview, then tune data, font, size and colour below. */
@Composable
fun WidgetEditor(
    item: HomeItem, quote: String, goal: String, fs: Float, cellW: Dp, cellH: Dp,
    canResize: (Int, Int) -> Boolean, onChange: (HomeItem) -> Unit, onClose: () -> Unit
) {
    val fg = LocalFg.current
    val ctx = LocalContext.current
    val cfg = remember(item.cfg) { kwFromJson(item.cfg) }
    var sel by remember { mutableStateOf(0) }
    if (sel >= cfg.layers.size) sel = (cfg.layers.size - 1).coerceAtLeast(0)
    val apply: (KwConfig) -> Unit = { onChange(item.copy(cfg = it.toJson())) }
    val setLayer: (Layer) -> Unit = { nl ->
        apply(cfg.copy(layers = cfg.layers.mapIndexed { j, l -> if (j == sel) nl else l }))
    }
    val layer = cfg.layers.getOrNull(sel)

    Box(Modifier.fillMaxSize().background(Color(0xF2000000)).pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Widget editor", 22, fs, Modifier.weight(1f), w = FontWeight.Medium)
                T("Done", 17, fs, Modifier.clickable { onClose() }.padding(8.dp))
            }
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                KwWidgetView(
                    cfg, quote, goal,
                    Modifier.size(cellW * item.w, cellH * item.h).border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(cfg.radius.dp)),
                    selected = sel,
                    onLayerMove = { i, dx, dy ->
                        apply(cfg.copy(layers = cfg.layers.mapIndexed { j, l ->
                            if (j == i) l.copy(x = (l.x + dx).coerceIn(0f, 1f), y = (l.y + dy).coerceIn(0f, 1f)) else l
                        }))
                    },
                    onLayerTap = { sel = it }
                )
            }
            T("Drag a layer on the preview to move it", 12, fs, Modifier.padding(horizontal = 16.dp), 0.5f)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    cfg.layers.forEachIndexed { i, l -> Chip(srcName(l.src), i == sel, fs) { sel = i } }
                    Chip("+ Layer", false, fs) {
                        apply(cfg.copy(layers = cfg.layers + Layer("time", size = 28f)))
                        sel = cfg.layers.size
                    }
                }
                if (layer != null) {
                    GlassRow("Data: ${srcName(layer.src)}", 17, fs) {
                        val i = SOURCES.indexOfFirst { it.first == layer.src }
                        setLayer(layer.copy(src = SOURCES[(i + 1) % SOURCES.size].first))
                    }
                    if (layer.src == "text") {
                        OutlinedTextField(
                            value = layer.text, onValueChange = { setLayer(layer.copy(text = it)) },
                            label = { Text("Text") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GlassRow("Font: ${kwFontNames[layer.font.coerceIn(0, kwFonts.size - 1)]}", 17, fs) {
                        setLayer(layer.copy(font = (layer.font + 1) % kwFonts.size))
                    }
                    GlassRow("Weight: ${kwWeightNames[layer.weight.coerceIn(0, 3)]}", 17, fs) {
                        setLayer(layer.copy(weight = (layer.weight + 1) % kwWeights.size))
                    }
                    LabeledSlider("Size", layer.size, 8f..140f, fs) { setLayer(layer.copy(size = it)) }
                    T("Color", 15, fs, a = 0.8f)
                    Swatches(layer.color) { setLayer(layer.copy(color = it)) }
                    if (cfg.layers.size > 1) {
                        GlassRow("Delete this layer", 17, fs) {
                            apply(cfg.copy(layers = cfg.layers.filterIndexed { j, _ -> j != sel }))
                            sel = 0
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                T("Widget", 18, fs, Modifier.padding(vertical = 6.dp), w = FontWeight.SemiBold)
                T("Background", 15, fs, a = 0.8f)
                Swatches(cfg.bg) { apply(cfg.copy(bg = it)) }
                LabeledSlider("Background opacity %", cfg.bgAlpha * 100f, 0f..100f, fs) { apply(cfg.copy(bgAlpha = it / 100f)) }
                LabeledSlider("Corner radius", cfg.radius, 0f..48f, fs) { apply(cfg.copy(radius = it)) }
                Sw("Drop shadow", cfg.shadow, fs) { apply(cfg.copy(shadow = it)) }
                Sw("24-hour time", cfg.h24, fs) { apply(cfg.copy(h24 = it)) }
                if (cfg.layers.any { it.src == "weather" || it.src == "temp" }) {
                    OutlinedTextField(
                        value = cfg.city, onValueChange = { apply(cfg.copy(city = it)) },
                        label = { Text("Weather city (e.g. Delhi)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                Step("Width (cells)", item.w, 1, COLS, 1, fs) { if (canResize(it, item.h)) onChange(item.copy(w = it)) }
                Step("Height (cells)", item.h, 1, ROWS, 1, fs) { if (canResize(item.w, it)) onChange(item.copy(h = it)) }
                GlassRow("Export widget (copy JSON)", 17, fs) { exportWidget(ctx, item) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
