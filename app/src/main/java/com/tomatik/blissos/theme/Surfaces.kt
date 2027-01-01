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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.tomatik.blissos.data.ThemeKind

/** Что преломляет стекло; null в диалогах (это отдельные окна Android). */
val LocalBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** Единая панель. Жидкое стекло — библиотека Backdrop (github.com/Kyant0/AndroidLiquidGlass, Apache-2.0). */
@Composable
fun BlissPanel(
    modifier: Modifier = Modifier,
    corner: Dp = LocalBliss.current.corner.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = LocalBliss.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(corner)
    val backdrop = LocalBackdrop.current
    var fg = scheme.onSurface
    val look = when (style.kind) {
        ThemeKind.GOOEY -> {
            fg = style.onInk
            Modifier.shadow(8.dp, shape).clip(shape).drawBehind { drawRect(style.ink) }
        }
        ThemeKind.MATERIAL -> Modifier.shadow(4.dp, shape).clip(shape).drawBehind { drawRect(scheme.surface) }
        ThemeKind.GLASS -> if (backdrop != null) {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(6.dp.toPx())
                    lens(14.dp.toPx(), 28.dp.toPx())
                },
                // На Android 11 и ниже размытия нет, поэтому тонировка плотнее
                onDrawSurface = { drawRect(scheme.surface.copy(alpha = if (android.os.Build.VERSION.SDK_INT >= 31) .35f else .85f)) },
            )
        } else Modifier.clip(shape).drawBehind { drawRect(scheme.surface.copy(alpha = .88f)) }
            .border(1.dp, Color.White.copy(alpha = .35f), shape)
    }
    Box(modifier.then(look)) {
        CompositionLocalProvider(LocalContentColor provides fg) { content() }
    }
}
