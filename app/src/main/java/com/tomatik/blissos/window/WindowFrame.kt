package com.tomatik.blissos.window

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tomatik.blissos.data.ThemeKind
import com.tomatik.blissos.theme.*
import kotlin.math.roundToInt

private const val BAR = 36

/** Все окна в рабочей области. Свёрнутые остаются в композиции, чтобы не терять WebView и процессы. */
@Composable
fun WindowHost(wm: WindowManagerState, dockCenter: () -> Offset, content: @Composable (BlissWindow) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        SideEffect { wm.setArea(w, h) }
        wm.windows.forEach { window ->
            key(window.id) { WindowFrame(wm, window, dockCenter, content) }
        }
    }
}

@Composable
private fun WindowFrame(wm: WindowManagerState, window: BlissWindow, dockCenter: () -> Offset, content: @Composable (BlissWindow) -> Unit) {
    val style = LocalBliss.current
    val density = LocalDensity.current
    val b = wm.visibleBounds(window)

    val away = !wm.isShown(window)
    val shown = remember { Animatable(0f) }
    LaunchedEffect(away) {
        shown.animateTo(if (away) 0f else 1f, if (away) tween(220) else style.motion())
    }
    val hidden = away && !shown.isRunning && shown.value == 0f
    var origin by remember { mutableStateOf(Offset.Zero) }

    Box(
        Modifier
            .zIndex(window.z.toFloat())
            // Свёрнутое окно уезжает за экран и не перехватывает касания
            .offset { IntOffset(if (hidden) 100_000 else b.x.dp.roundToPx(), b.y.dp.roundToPx()) }
            .size(b.w.dp, b.h.dp)
            .onGloballyPositioned { if (!away) origin = it.positionInRoot() }
            .graphicsLayer {
                val p = shown.value
                val rest = 1f - p
                val target = dockCenter()
                scaleX = .08f + .92f * p
                scaleY = .08f + .92f * p
                alpha = p.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin.Center
                translationX = (target.x - origin.x - size.width / 2) * rest
                translationY = (target.y - origin.y - size.height / 2) * rest
            }
            // Любое касание поднимает окно, не забирая событие у содержимого
            .pointerInput(window.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    wm.focus(window.id)
                }
            }
    ) {
        // Чернильная капля, отрывающаяся от окна при сворачивании
        if (style.kind == ThemeKind.GOOEY && shown.value < .98f) {
            GooeyLayer({
                val side = 90.dp.toPx()
                val cx = b.w * density.density / 2
                val cy = b.h * density.density / 2
                val drop = (1f - shown.value) * side
                listOf(
                    Blob(Rect(Offset(cx - side / 2, cy - side / 2), Size(side, side))),
                    Blob(Rect(Offset(cx - side / 4, cy + drop), Size(side / 2, side / 2))),
                )
            }, Modifier.fillMaxSize(), blurPx = 36f)
        }
        BlissPanel(Modifier.fillMaxSize(), corner = if (window.maximized) 0.dp else if (style.eleven) 8.dp else 18.dp) {
            Column(Modifier.fillMaxSize()) {
                TitleBar(wm, window)
                Box(Modifier.weight(1f).fillMaxWidth()) { content(window) }
            }
        }
        if (!window.maximized) ResizeHandles(wm, window.id)
    }
}

@Composable
private fun TitleBar(wm: WindowManagerState, window: BlissWindow) {
    val style = LocalBliss.current
    val density = LocalDensity.current.density
    val active = wm.focused?.id == window.id
    val background = when {
        style.accentBars && active -> style.accent
        style.kind == ThemeKind.GOOEY -> style.ink.copy(alpha = if (active) 1f else .7f)
        style.kind == ThemeKind.GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = if (active) .35f else .15f)
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        style.accentBars && active -> androidx.compose.ui.graphics.Color.White
        style.kind == ThemeKind.GOOEY -> style.onInk
        style.kind == ThemeKind.MATERIAL && active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth().height(BAR.dp)
            .background(background)
            .pointerInput(window.id) { detectTapGestures(onDoubleTap = { wm.toggleMaximize(window.id) }) }
            .pointerInput(window.id) {
                detectDragGestures { change, drag ->
                    change.consume()
                    wm.moveBy(window.id, drag.x / density, drag.y / density)
                }
            }
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(window.title, Modifier.weight(1f), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        WindowButton("—", fg) { wm.minimize(window.id) }
        // Удержание кнопки «развернуть» открывает макеты прикрепления
        var layouts by remember { mutableStateOf(false) }
        Box {
            WindowButton(if (window.maximized || window.snap != null) "⧉" else "□", fg, { if (style.snap) layouts = true }) { wm.toggleMaximize(window.id) }
            DropdownMenu(layouts, { layouts = false }) {
                Snap.entries.forEach { s -> DropdownMenuItem({ Text(s.title) }, { wm.snap(window.id, s); layouts = false }) }
                if (wm.desktops > 1) DropdownMenuItem({ Text("На следующий стол") }, { wm.moveToNextDesktop(window.id); layouts = false })
            }
        }
        WindowButton("×", fg) { wm.close(window.id) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WindowButton(glyph: String, color: androidx.compose.ui.graphics.Color, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Box(Modifier.size(40.dp, 32.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick), contentAlignment = Alignment.Center) {
        Text(glyph, color = color, style = MaterialTheme.typography.titleMedium)
    }
}

/** Края и нижние углы; верх оставлен узким, чтобы не мешать заголовку. */
@Composable
private fun BoxScope.ResizeHandles(wm: WindowManagerState, id: Long) {
    val edge = 12.dp
    val corner = 26.dp
    ResizeHandle(wm, id, Modifier.align(Alignment.CenterStart).width(edge).fillMaxHeight(.7f), left = true)
    ResizeHandle(wm, id, Modifier.align(Alignment.CenterEnd).width(edge).fillMaxHeight(.7f), right = true)
    ResizeHandle(wm, id, Modifier.align(Alignment.TopCenter).height(6.dp).fillMaxWidth(.4f), top = true)
    ResizeHandle(wm, id, Modifier.align(Alignment.BottomCenter).height(edge).fillMaxWidth(.7f), bottom = true)
    ResizeHandle(wm, id, Modifier.align(Alignment.BottomStart).size(corner), left = true, bottom = true)
    ResizeHandle(wm, id, Modifier.align(Alignment.BottomEnd).size(corner), right = true, bottom = true)
}

@Composable
private fun ResizeHandle(
    wm: WindowManagerState, id: Long, modifier: Modifier,
    left: Boolean = false, top: Boolean = false, right: Boolean = false, bottom: Boolean = false,
) {
    val density = LocalDensity.current.density
    Box(modifier.pointerInput(id, density) {
        detectDragGestures { change, d ->
            change.consume()
            wm.resize(id, d.x / density, d.y / density, left, top, right, bottom)
        }
    })
}
