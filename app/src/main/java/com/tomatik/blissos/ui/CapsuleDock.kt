package com.tomatik.blissos.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.Flyout
import com.tomatik.blissos.R
import com.tomatik.blissos.data.ThemeKind
import com.tomatik.blissos.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SYSTEM_KEYS = listOf("sys:BROWSER", "sys:FILES", "sys:GAMES", "sys:SETTINGS", "sys:TASKS")

/**
 * Капсула по макету. Альбом: логотип, поиск, закреплённые, часы.
 * Портрет: логотип и закреплённые с полосой прокрутки. Long press по капсуле — закрепить.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CapsuleDock(app: BlissApp, modifier: Modifier = Modifier) {
    val style = LocalBliss.current
    val portrait = isPortrait()
    val scroll = rememberScrollState()
    var picker by remember { mutableStateOf(false) }
    var pinnedMenu by remember { mutableStateOf<String?>(null) }
    val height = if (portrait) 92.dp else 60.dp
    val press = Modifier
        .onGloballyPositioned { app.dockCenter = it.boundsInRoot().center }
        .combinedClickable(interactionSource = null, indication = null, onClick = {}, onLongClick = { picker = true })

    val body: @Composable () -> Unit = {
        Row(Modifier.fillMaxSize().padding(horizontal = if (portrait) 14.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
            StartButton(app, if (portrait) 60.dp else 46.dp)
            if (!portrait) {
                Row(
                    Modifier.padding(horizontal = 8.dp).width(190.dp).height(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .28f))
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, Modifier.size(20.dp))
                    SearchInput(app, "поиск приложений", Modifier.weight(1f))
                }
            }
            Column(Modifier.weight(1f)) {
                DockItems(app, scroll, if (portrait) 60.dp else 46.dp) { pinnedMenu = it }
                if (portrait) ScrollBar(scroll, style.accent)
            }
            if (!portrait) Box(Modifier.clickable { app.flyout = if (app.flyout == Flyout.QUICK) Flyout.NONE else Flyout.QUICK }) { Clock() }
        }
    }

    val frame = modifier.fillMaxWidth().padding(horizontal = if (portrait) 16.dp else 32.dp, vertical = 6.dp).height(height).then(press)
    if (style.kind == ThemeKind.GOOEY) {
        Box(frame.drawBehind { drawRoundRect(style.capsule, cornerRadius = CornerRadius(size.height / 2)) }) {
            CompositionLocalProvider(LocalContentColor provides Color.White) { body() }
        }
    } else {
        BlissPanel(frame, corner = height / 2) { body() }
    }

    if (picker) {
        val keys = SYSTEM_KEYS + app.library.games.map { "exe:${it.id}" } + app.apps.map { it.key }
        PickerDialog(app, "Закрепить на панели", keys.filter { it !in app.library.pinned }, { picker = false }) {
            app.library.pin(it)
            picker = false
        }
    }
    pinnedMenu?.let { key ->
        BlissDialog({ pinnedMenu = null }) {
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

/** Координаты кнопки нужны меню «Пуск», чтобы дотянуть до неё перемычку. */
@Composable
private fun StartButton(app: BlissApp, size: androidx.compose.ui.unit.Dp) {
    // Измеряем снаружи кнопки, чтобы анимация нажатия не искажала координаты
    Box(Modifier.onGloballyPositioned { val r = it.boundsInRoot(); app.startRect = r.deflate(r.width * .09f) }) {
        DockButton(size, onClick = { app.query = ""; app.startOpen = !app.startOpen }) {
            Image(painterResource(R.drawable.logo), "Пуск", Modifier.size(size * .82f))
        }
    }
}

@Composable
private fun DockItems(app: BlissApp, scroll: ScrollState, size: androidx.compose.ui.unit.Dp, onPinnedMenu: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        app.library.pinned.forEach { key ->
            DockButton(size, onClick = { openKey(app, key) }, onLongClick = { onPinnedMenu(key) }) { KeyIcon(app, key, size * .8f) }
        }
        app.wm.windows.filter { it.desktop == app.wm.current }.forEach { w ->
            key(w.id) {
                DockButton(size, onClick = { app.wm.toggleFromTaskbar(w.id) }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SystemTile(app, windowRef(w.kind.name), size * .68f)
                        Box(Modifier.padding(top = 3.dp).size(if (w.minimized) 5.dp else 16.dp, 3.dp).clip(CircleShape).background(LocalContentColor.current))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollBar(scroll: ScrollState, color: Color) {
    Box(
        Modifier.padding(top = 4.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.Black.copy(alpha = .35f)).drawBehind {
            val content = size.width + scroll.maxValue
            val thumb = size.width * (size.width / content).coerceAtLeast(.25f)
            val at = if (scroll.maxValue == 0) 0f else (size.width - thumb) * scroll.value / scroll.maxValue
            drawRoundRect(color, Offset(at, 0f), Size(thumb, size.height), CornerRadius(size.height / 2))
        }
    )
}

@Composable
private fun Clock() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    Text(
        SimpleDateFormat("HH:mm:ss\ndd/MM/yyyy", Locale.getDefault()).format(now),
        Modifier.padding(start = 8.dp, end = 10.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockButton(
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .82f else 1f, LocalBliss.current.motion(), label = "press")
    Box(
        Modifier.size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(size / 4))
            .combinedClickable(source, indication = null, onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun PickerDialog(app: BlissApp, title: String, keys: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var filter by remember { mutableStateOf("") }
    BlissDialog(onDismiss) {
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
