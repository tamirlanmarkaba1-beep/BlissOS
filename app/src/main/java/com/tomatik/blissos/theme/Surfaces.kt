package com.tomatik.blissos.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.data.ThemeKind
import kotlin.math.roundToInt

/** Стекло: размытые обои, выровненные по экрану, плюс тонировка и блик. */
@Composable
private fun Modifier.glass(tint: Color): Modifier {
    val style = LocalBliss.current
    val root = LocalView.current
    var position by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { position = it.positionInRoot() }
        .drawBehind {
            val image = style.blurred ?: return@drawBehind
            // Та же геометрия ContentScale.Crop, что и у обоев
            val scale = maxOf(root.width.toFloat() / image.width, root.height.toFloat() / image.height)
            val w = (image.width * scale).roundToInt()
            val h = (image.height * scale).roundToInt()
            drawImage(image, dstOffset = IntOffset(((root.width - w) / 2 - position.x).roundToInt(), ((root.height - h) / 2 - position.y).roundToInt()), dstSize = IntSize(w, h))
        }
        .drawBehind {
            drawRect(tint)
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent), endY = size.height * .45f))
        }
}

/** Единая панель: капсула, меню, окна. Внешний вид зависит от темы. */
@Composable
fun BlissPanel(
    modifier: Modifier = Modifier,
    corner: Dp = LocalBliss.current.corner.dp,
    inked: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = LocalBliss.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(corner)
    var fg = scheme.onSurface
    val look = when (style.kind) {
        ThemeKind.GOOEY -> if (inked) {
            fg = style.onInk
            Modifier // фон рисует GooeyLayer
        } else Modifier.shadow(10.dp, shape).clip(shape).drawBehind { drawRect(scheme.surface) }.border(2.dp, style.ink, shape)
        ThemeKind.MATERIAL -> Modifier.shadow(4.dp, shape).clip(shape).drawBehind { drawRect(scheme.surface) }
        ThemeKind.GLASS -> Modifier.shadow(14.dp, shape).clip(shape).glass(scheme.surface.copy(alpha = .42f))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .7f), Color.White.copy(alpha = .08f), Color.White.copy(alpha = .35f))), shape)
    }
    Box(modifier.then(look)) {
        CompositionLocalProvider(LocalContentColor provides fg) { content() }
    }
}
