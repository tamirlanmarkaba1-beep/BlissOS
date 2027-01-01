package com.tomatik.blissos.theme

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.hypot

/** Капля чернил в пикселях слоя: прямоугольник со скруглением radius (круг, если radius = половине стороны). */
data class Blob(val rect: Rect, val radius: Float = rect.minDimension / 2)

/** blur + alpha threshold: размытые края соседних форм складываются и «слипаются». */
@RequiresApi(31)
private fun gooeyEffect(radius: Float): androidx.compose.ui.graphics.RenderEffect {
    val threshold = ColorMatrix(floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 28f, -28f * 127f,
    ))
    val blur = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL)
    return RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(threshold), blur).asComposeRenderEffect()
}

/** Перемычка между близкими каплями — для Android 8–11, где нет RenderEffect. */
private fun DrawScope.bridge(a: Blob, b: Blob, reach: Float, path: Path, ink: Color) {
    val ca = a.rect.center
    val cb = b.rect.center
    val d = hypot(cb.x - ca.x, cb.y - ca.y)
    val ra = a.rect.minDimension / 2
    val rb = b.rect.minDimension / 2
    if (d <= 1f || d - ra - rb > reach) return
    val stretch = (1f - ((d - ra - rb) / reach)).coerceIn(0f, 1f)
    val nx = -(cb.y - ca.y) / d
    val ny = (cb.x - ca.x) / d
    val wa = ra * .85f * stretch
    val wb = rb * .85f * stretch
    val mid = Offset((ca.x + cb.x) / 2, (ca.y + cb.y) / 2)
    val waist = minOf(wa, wb) * stretch * .6f
    path.reset()
    path.moveTo(ca.x + nx * wa, ca.y + ny * wa)
    path.quadraticTo(mid.x + nx * waist, mid.y + ny * waist, cb.x + nx * wb, cb.y + ny * wb)
    path.lineTo(cb.x - nx * wb, cb.y - ny * wb)
    path.quadraticTo(mid.x - nx * waist, mid.y - ny * waist, ca.x - nx * wa, ca.y - ny * wa)
    path.close()
    drawPath(path, ink)
}

/** Слой чернил рисуется под контентом, поэтому текст и значки остаются чёткими. */
@Composable
fun GooeyLayer(blobs: DrawScope.() -> List<Blob>, modifier: Modifier = Modifier, blurPx: Float = 24f) {
    val ink = LocalBliss.current.ink
    val native = Build.VERSION.SDK_INT >= 31
    Canvas(
        modifier.graphicsLayer {
            if (Build.VERSION.SDK_INT >= 31) {
                compositingStrategy = CompositingStrategy.Offscreen
                renderEffect = gooeyEffect(blurPx)
            }
        }
    ) {
        val shapes = blobs()
        shapes.forEach {
            drawRoundRect(ink, it.rect.topLeft, it.rect.size, CornerRadius(it.radius, it.radius))
        }
        if (!native) {
            val path = Path()
            for (i in shapes.indices) for (j in i + 1 until shapes.size) bridge(shapes[i], shapes[j], blurPx * 1.6f, path, ink)
        }
    }
}
