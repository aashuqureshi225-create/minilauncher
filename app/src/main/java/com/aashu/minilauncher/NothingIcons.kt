package com.aashu.minilauncher

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

/** "Nothing OS" style monochrome icons: white glyph / dot-matrix on a near-black tile, generated on the fly. */
object NothingIcons {
    private val cache = HashMap<String, ImageBitmap>()

    fun dots(ctx: Context, pkg: String): ImageBitmap? {
        cache[pkg]?.let { return it }
        return try {
            val src = ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
            val n = 14
            val cell = src.width / n
            val px = IntArray(src.width * src.height)
            src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
            val lum = FloatArray(n * n)
            for (gy in 0 until n) for (gx in 0 until n) {
                var s = 0f
                for (y in 0 until cell) for (x in 0 until cell) {
                    val p = px[(gy * cell + y) * src.width + gx * cell + x]
                    val a = (p ushr 24) / 255f
                    val l = (0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)) / 255f
                    s += l * a
                }
                lum[gy * n + gx] = s / (cell * cell)
            }
            val mn = lum.min()
            val mx = lum.max()
            val out = Bitmap.createBitmap(168, 168, Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(out)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            val step = 168f / n
            for (gy in 0 until n) for (gx in 0 until n) {
                val v = if (mx - mn < 0.02f) 0.5f else (lum[gy * n + gx] - mn) / (mx - mn)
                cv.drawCircle((gx + 0.5f) * step, (gy + 0.5f) * step, step * 0.5f * (0.12f + 0.78f * v), paint)
            }
            val ib = out.asImageBitmap()
            cache[pkg] = ib
            ib
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun NothingAppIcon(a: AppItem, size: Dp) {
    val ctx = LocalContext.current
    val glyph = iconFor(a)
    val known = glyph != Icons.Outlined.Apps
    val shape = RoundedCornerShape(size / 3)
    Box(
        Modifier.size(size).clip(shape).background(Color(0xFF101010))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (known) {
            Icon(glyph, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
        } else {
            val d = remember(a.pkg) { NothingIcons.dots(ctx, a.pkg) }
            if (d != null) {
                Image(d, contentDescription = null, modifier = Modifier.fillMaxSize().padding(size / 8))
            } else {
                Icon(Icons.Outlined.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
            }
        }
    }
}
