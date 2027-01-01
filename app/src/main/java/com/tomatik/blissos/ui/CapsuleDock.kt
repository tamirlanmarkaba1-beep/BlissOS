package com.tomatik.blissos.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.ThemeKind
import com.tomatik.blissos.theme.*

private val SYSTEM_KEYS = listOf("sys:BROWSER", "sys:FILES", "sys:GAMES", "sys:SETTINGS", "sys:TASKS")

/** Плавающая капсула: Пуск, поиск, закреплённые, открытые окна. Long press — закрепить приложение. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CapsuleDock(app: BlissApp, modifier: Modifier = Modifier) {
    val style = LocalBliss.current
    var picker by remember { mutableStateOf(false) }
    var pinnedMenu by remember { mutableStateOf<String?>(null) }
    // Координаты кнопок нужны чернильному слою
    val rects = remember { mutableStateMapOf<String, Rect>() }
    var own by remember { mutableStateOf(Rect.Zero) }
    val grow by animateFloatAsState(if (app.startOpen) 1f else 0f, style.motion(), label = "neck")

    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.BottomCenter) {
        val narrow = maxWidth < 560.dp
        Box(Modifier.widthIn(max = maxWidth - 16.dp)) {
            if (style.kind == ThemeKind.GOOEY) {
                GooeyLayer({
                    val pad = 24.dp.toPx()
                    val capsule = Rect(pad, pad, size.width - pad, size.height - pad)
                    val blobs = mutableListOf(Blob(capsule))
                    // Каждая кнопка — капля, выпирающая из капсулы; активные выше
                    rects.forEach { (key, r) ->
                        val lift = if (key == "start") grow * 30.dp.toPx() else if (key.startsWith("w") &&
                            app.wm.focused?.let { "w${it.id}" } == key) 9.dp.toPx() else 0f
                        if (lift > 0f) {
                            val local = r.translate(Offset(-own.left + pad, -own.top + pad))
                            blobs += Blob(Rect(Offset(local.center.x - 17.dp.toPx(), local.top - lift), Size(34.dp.toPx(), 34.dp.toPx())))
                        }
                    }
                    blobs
                }, Modifier.matchParentSize().layoutExpand(24), blurPx = 28f)
            }
            BlissPanel(
                Modifier
                    .onGloballyPositioned { own = it.boundsInRoot(); app.dockCenter = own.center }
                    .combinedClickable(interactionSource = null, indication = null, onClick = {}, onLongClick = { picker = true }),
                corner = 32.dp,
                inked = true,
            ) {
                Row(
                    Modifier.height(60.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DockButton(onClick = { app.startOpen = !app.startOpen }, onPlaced = { rects["start"] = it }) {
                        Icon(Icons.Filled.Apps, "Пуск", Modifier.size(28.dp))
                    }
                    Field(
                        app.query,
                        { app.query = it; app.startOpen = true },
                        "Поиск",
                        Modifier.width(if (narrow) 96.dp else 180.dp),
                    )
                    Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        app.library.pinned.forEach { key ->
                            DockButton(onClick = { openKey(app, key) }, onLongClick = { pinnedMenu = key }) { KeyIcon(app, key) }
                        }
                        val alive = app.wm.windows.map { "w${it.id}" }.toSet()
                        SideEffect { rects.keys.filter { it != "start" && it !in alive }.forEach { rects.remove(it) } }
                        app.wm.windows.forEach { w ->
                            key(w.id) {
                                DockButton(
                                    onClick = { app.wm.toggleFromTaskbar(w.id) },
                                    onPlaced = { rects["w${w.id}"] = it },
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Tile(systemIcon(if (w.kind.name == "EXE") "GAMES" else if (w.kind.name == "FOLDER") "FILES" else w.kind.name), 32.dp)
                                        Box(Modifier.padding(top = 3.dp).size(if (w.minimized) 5.dp else 16.dp, 3.dp).clip(CircleShape).background(LocalContentColor.current))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (picker) {
        val keys = SYSTEM_KEYS + app.library.games.map { "exe:${it.id}" } + app.apps.map { it.key }
        PickerDialog(app, "Закрепить на панели", keys.filter { it !in app.library.pinned }, { picker = false }) {
            app.library.pin(it)
            picker = false
        }
    }
    pinnedMenu?.let { key ->
        Dialog({ pinnedMenu = null }) {
            BlissPanel(Modifier.width(280.dp)) {
                Column(Modifier.padding(8.dp)) {
                    MenuRow(keyLabel(app, key), {}, { KeyIcon(app, key) })
                    MenuRow("Передвинуть левее", { app.library.movePinned(key, -1) })
                    MenuRow("Передвинуть правее", { app.library.movePinned(key, 1) })
                    MenuRow("Открепить", { app.library.unpin(key); pinnedMenu = null })
                }
            }
        }
    }
}

/** Чернильный слой шире капсулы, чтобы капли и размытие не обрезались. */
private fun Modifier.layoutExpand(extraDp: Int) = layout { measurable, constraints ->
    val extra = extraDp.dp.roundToPx()
    val w = constraints.maxWidth
    val h = constraints.maxHeight
    val placeable = measurable.measure(Constraints.fixed(w + extra * 2, h + extra * 2))
    layout(w, h) { placeable.place(-extra, -extra) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockButton(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPlaced: (Rect) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .82f else 1f, LocalBliss.current.motion(), label = "press")
    Box(
        Modifier.size(46.dp)
            .onGloballyPositioned { onPlaced(it.boundsInRoot()) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .combinedClickable(source, indication = null, onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun PickerDialog(app: BlissApp, title: String, keys: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var filter by remember { mutableStateOf("") }
    Dialog(onDismiss) {
        BlissPanel(Modifier.widthIn(max = 420.dp).heightIn(max = 460.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Field(filter, { filter = it }, "Найти", Modifier.fillMaxWidth().padding(vertical = 8.dp))
                LazyColumn {
                    items(keys.filter { keyLabel(app, it).contains(filter, true) }, key = { it }) { key ->
                        MenuRow(keyLabel(app, key), { onPick(key) }, { KeyIcon(app, key, 32.dp) })
                    }
                }
            }
        }
    }
}
