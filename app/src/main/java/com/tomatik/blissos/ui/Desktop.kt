package com.tomatik.blissos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.DesktopItem
import com.tomatik.blissos.data.ItemType
import com.tomatik.blissos.data.ThemeKind
import com.tomatik.blissos.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val CELL_W = 96f
private const val CELL_H = 88f

/** Раскладка под текущую ориентацию; сохранённые позиции не меняются, пока значок не передвинут. */
private fun layoutItems(items: List<DesktopItem>, cols: Int, rows: Int): Map<String, Pair<Int, Int>> {
    val used = mutableSetOf<Pair<Int, Int>>()
    val free = (0 until cols).asSequence().flatMap { c -> (0 until rows).asSequence().map { c to it } }
    return items.associate { item ->
        var cell = item.col to item.row
        if (item.col >= cols || item.row >= rows || cell in used) cell = free.firstOrNull { it !in used } ?: (0 to 0)
        used += cell
        item.id to cell
    }
}

@Composable
fun Desktop(app: BlissApp) {
    val library = app.library
    val style = LocalBliss.current
    var selected by remember { mutableStateOf(setOf<String>()) }
    var menuFor by remember { mutableStateOf<DesktopItem?>(null) }
    var backgroundMenu by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var dragId by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var marquee by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    var addApp by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current.density
        val cols = (maxWidth.value / CELL_W).toInt().coerceAtLeast(1)
        val rows = (maxHeight.value / CELL_H).toInt().coerceAtLeast(1)
        val cw = CELL_W * density
        val ch = CELL_H * density
        val items = library.desktop.filter { it.parent.isEmpty() }
        val cells by rememberUpdatedState(layoutItems(items, cols, rows))
        fun position(id: String): Offset {
            val (c, r) = cells[id] ?: (0 to 0)
            return Offset(c * cw, r * ch) + if (dragId != null && (id == dragId || id in selected && dragId in selected)) drag else Offset.Zero
        }

        // Пустое место: тап снимает выделение, долгое нажатие — меню, протяжка — рамка выделения
        Box(
            Modifier.fillMaxSize()
                .pointerInput(cols, rows) {
                    detectTapGestures(
                        onTap = { selected = emptySet(); app.startOpen = false },
                        onLongPress = { backgroundMenu = (it.x / cw).toInt() to (it.y / ch).toInt() },
                    )
                }
                .pointerInput(cols, rows) {
                    detectDragGestures(
                        onDragStart = { marquee = it to it },
                        onDragEnd = { marquee = null },
                        onDragCancel = { marquee = null },
                    ) { change, _ ->
                        val start = marquee?.first ?: return@detectDragGestures
                        marquee = start to change.position
                        val area = Rect(minOf(start.x, change.position.x), minOf(start.y, change.position.y), maxOf(start.x, change.position.x), maxOf(start.y, change.position.y))
                        selected = cells.filter { (_, cell) -> area.overlaps(Rect(Offset(cell.first * cw, cell.second * ch), Size(cw, ch))) }.keys
                    }
                }
        )

        // Перетаскиваемый значок слипается с соседями
        if (style.kind == ThemeKind.GOOEY && dragId != null) {
            GooeyLayer({
                items.map { item ->
                    val side = if (item.id == dragId) 64.dp.toPx() else 54.dp.toPx()
                    Blob(Rect(position(item.id) + Offset((cw - side) / 2, 2.dp.toPx()), Size(side, side)))
                }
            }, Modifier.fillMaxSize(), blurPx = 44f)
        }

        items.forEach { item ->
            key(item.id) {
                val slop = LocalViewConfiguration.current.touchSlop
                val longPress = LocalViewConfiguration.current.longPressTimeoutMillis
                Column(
                    Modifier
                        .offset { position(item.id).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
                        .size(CELL_W.dp, CELL_H.dp)
                        .padding(2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (item.id in selected) MaterialTheme.colorScheme.primary.copy(alpha = .35f) else Color.Transparent)
                        // Тап — открыть; удержание — выделить и тащить; удержание без движения — меню
                        .pointerInput(item, cols, rows) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                var moved = Offset.Zero
                                var released = false
                                val early = withTimeoutOrNull(longPress) {
                                    while (true) {
                                        val change = awaitPointerEvent().changes.first()
                                        moved += change.positionChange()
                                        if (!change.pressed) { released = true; break }
                                        if (moved.getDistance() > slop) break
                                    }
                                }
                                if (released) { app.open(item); return@awaitEachGesture }
                                if (early != null) return@awaitEachGesture
                                if (item.id !in selected) selected = setOf(item.id)
                                dragId = item.id
                                drag = Offset.Zero
                                while (true) {
                                    val change = awaitPointerEvent().changes.first()
                                    drag += change.positionChange()
                                    change.consume()
                                    if (!change.pressed) break
                                }
                                if (drag.getDistance() <= slop) menuFor = item
                                else drop(app, item, cells, selected, (drag.x / cw).roundToInt(), (drag.y / ch).roundToInt(), cols, rows)
                                dragId = null
                                drag = Offset.Zero
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (item.type == ItemType.CLOCK) ClockWidget() else {
                        ItemIcon(app, item, 48.dp)
                        Text(
                            item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(shadow = Shadow(Color.Black, blurRadius = 6f)),
                        )
                    }
                }
            }
        }

        marquee?.let { (a, b) ->
            Box(
                Modifier.offset { IntOffset(minOf(a.x, b.x).roundToInt(), minOf(a.y, b.y).roundToInt()) }
                    .size((kotlin.math.abs(a.x - b.x) / density).dp, (kotlin.math.abs(a.y - b.y) / density).dp)
                    .background(style.accent.copy(alpha = .25f)).border(1.dp, style.accent)
            )
        }
    }

    menuFor?.let { item ->
        var name by remember(item.id) { mutableStateOf(item.title) }
        BlissDialog({ menuFor = null }) {
            BlissPanel(Modifier.width(300.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Field(name, { name = it; library.update(item.copy(title = it)) }, "Название", Modifier.fillMaxWidth())
                    MenuRow("Открыть", { app.open(item); menuFor = null })
                    if (item.type == ItemType.APP) MenuRow("Закрепить на панели", { library.pin(item.ref); menuFor = null })
                    if (item.type == ItemType.EXE) MenuRow("Закрепить на панели", { library.pin("exe:${item.ref}"); menuFor = null })
                    MenuRow(if (selected.size > 1) "Убрать выбранные (${selected.size})" else "Убрать с рабочего стола", {
                        (if (item.id in selected) selected else setOf(item.id)).forEach(library::remove)
                        selected = emptySet()
                        menuFor = null
                    })
                }
            }
        }
    }

    backgroundMenu?.let { (c, r) ->
        BlissDialog({ backgroundMenu = null }) {
            BlissPanel(Modifier.width(300.dp)) {
                Column(Modifier.padding(10.dp)) {
                    fun create(type: ItemType, title: String) {
                        library.add(DesktopItem(type = type, title = title, col = c, row = r))
                        backgroundMenu = null
                    }
                    MenuRow("Добавить приложение", { addApp = c to r; backgroundMenu = null })
                    MenuRow("Новая папка", { create(ItemType.FOLDER, "Папка") })
                    MenuRow("Новая заметка", { create(ItemType.NOTE, "Заметка") })
                    MenuRow("Виджет часов", { create(ItemType.CLOCK, "Часы") })
                    MenuRow("Следующий слайд", { app.slide++; backgroundMenu = null })
                    MenuRow("Персонализация", { app.openSystem("SETTINGS"); backgroundMenu = null })
                }
            }
        }
    }

    addApp?.let { (c, r) ->
        PickerDialog(app, "Ярлык на рабочий стол", app.apps.map { it.key }, { addApp = null }) {
            library.add(DesktopItem(type = ItemType.APP, title = keyLabel(app, it), ref = it, col = c, row = r))
            addApp = null
        }
    }
}

private fun drop(
    app: BlissApp, item: DesktopItem, cells: Map<String, Pair<Int, Int>>, selected: Set<String>,
    dc: Int, dr: Int, cols: Int, rows: Int,
) {
    val group = if (item.id in selected) selected else setOf(item.id)
    val from = cells[item.id] ?: return
    val target = (from.first + dc).coerceIn(0, cols - 1) to (from.second + dr).coerceIn(0, rows - 1)
    val folder = app.library.desktop.firstOrNull { it.parent.isEmpty() && it.type == ItemType.FOLDER && it.id !in group && cells[it.id] == target }
    val occupied = cells.filterKeys { it !in group }.values.toMutableSet()
    app.library.desktop.filter { it.id in group }.forEach { entry ->
        if (folder != null) app.library.update(entry.copy(parent = folder.id))
        else {
            val start = cells[entry.id] ?: return@forEach
            var cell = (start.first + dc).coerceIn(0, cols - 1) to (start.second + dr).coerceIn(0, rows - 1)
            if (cell in occupied) cell = start
            occupied += cell
            app.library.update(entry.copy(col = cell.first, row = cell.second))
        }
    }
}

@Composable
private fun ClockWidget() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    BlissPanel(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), style = MaterialTheme.typography.titleMedium)
            Text(SimpleDateFormat("d MMM", Locale("ru")).format(now), style = MaterialTheme.typography.labelSmall)
        }
    }
}
