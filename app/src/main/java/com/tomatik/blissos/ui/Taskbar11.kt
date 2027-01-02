package com.tomatik.blissos.ui

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.Flyout
import com.tomatik.blissos.R
import com.tomatik.blissos.data.Controls
import com.tomatik.blissos.data.Device
import com.tomatik.blissos.theme.BlissPanel
import com.tomatik.blissos.theme.LocalBliss
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

private fun toggle(app: BlissApp, f: Flyout) {
    app.startOpen = false
    app.flyout = if (app.flyout == f) Flyout.NONE else f
}

/** Панель задач во всю ширину: значки по центру или слева, трей справа. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Taskbar(app: BlissApp, activity: Activity, modifier: Modifier = Modifier) {
    val s = app.settings
    val portrait = isPortrait()
    var awake by remember { mutableStateOf(true) }
    var picker by remember { mutableStateOf(false) }
    var menuKey by remember { mutableStateOf<String?>(null) }
    val busy = app.startOpen || app.flyout != Flyout.NONE
    LaunchedEffect(s.taskbarAutoHide, awake, busy) {
        if (!s.taskbarAutoHide) awake = true else if (awake && !busy) { delay(3500); awake = false }
    }
    if (!awake) {
        Box(modifier.fillMaxWidth().height(14.dp).pointerInput(Unit) { detectTapGestures { awake = true } }) {
            Box(Modifier.align(Alignment.Center).size(80.dp, 4.dp).clip(CircleShape).background(LocalBliss.current.accent))
        }
        return
    }
    BlissPanel(modifier.fillMaxWidth().height(52.dp).onGloballyPositioned { app.dockCenter = it.boundsInRoot().center }
        .combinedClickable(interactionSource = null, indication = null, onClick = {}, onLongClick = { picker = true }), corner = 0.dp) {
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = if (s.taskbarLeft) Arrangement.Start else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarButton({ app.flyout = Flyout.NONE; app.query = ""; app.startOpen = !app.startOpen }) {
                    Image(painterResource(R.drawable.logo), "Пуск", Modifier.size(28.dp))
                }
                if (s.showSearch && !portrait) Row(
                    Modifier.padding(horizontal = 4.dp).size(170.dp, 36.dp).clip(CircleShape).background(LocalContentColor.current.copy(alpha = .1f)).padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, Modifier.size(18.dp))
                    SearchInput(app, "Поиск", Modifier.weight(1f))
                }
                if (s.showTaskView) BarIcon(Icons.Filled.ViewCarousel, "Представление задач") { toggle(app, Flyout.TASKS) }
                if (s.showWidgets) BarIcon(Icons.Filled.Widgets, "Виджеты") { toggle(app, Flyout.WIDGETS) }
                app.library.pinned.forEach { key ->
                    BarButton({ openKey(app, key) }, { menuKey = key }) { KeyIcon(app, key, 30.dp) }
                }
                app.wm.windows.filter { it.desktop == app.wm.current }.forEach { w ->
                    key(w.id) {
                        BarButton({ app.wm.toggleFromTaskbar(w.id) }) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                SystemTile(app, windowRef(w.kind.name), 28.dp)
                                Box(Modifier.padding(top = 2.dp).size(if (app.wm.focused?.id == w.id) 16.dp else 6.dp, 3.dp).clip(CircleShape).background(LocalBliss.current.accent))
                            }
                        }
                    }
                }
            }
            val now = rememberNow()
            val level = remember(now.time / 30_000) { Controls.battery(activity).first }
            Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable { toggle(app, Flyout.QUICK) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Wifi, "Быстрые настройки", Modifier.size(16.dp))
                Icon(Icons.Filled.VolumeUp, null, Modifier.size(16.dp))
                Text(" $level%", style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.clip(RoundedCornerShape(6.dp)).clickable { toggle(app, Flyout.CALENDAR) }.padding(4.dp), horizontalAlignment = Alignment.End) {
                Text(timeText(now, s.clock24), style = MaterialTheme.typography.labelSmall)
                Text(SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(now), style = MaterialTheme.typography.labelSmall)
            }
            // Узкая полоска «свернуть все»
            Box(Modifier.padding(start = 4.dp).width(6.dp).fillMaxHeight(.7f).background(LocalContentColor.current.copy(alpha = .25f)).clickable { app.wm.showDesktop() })
        }
    }
    if (picker) {
        val keys = app.library.games.map { "exe:${it.id}" } + app.apps.map { it.key } + listOf("sys:FILES", "sys:BROWSER", "sys:SETTINGS", "sys:GAMES")
        PickerDialog(app, "Закрепить на панели задач", keys.filter { it !in app.library.pinned }, { picker = false }) { app.library.pin(it); picker = false }
    }
    menuKey?.let { key ->
        BlissDialog({ menuKey = null }) {
            BlissPanel(Modifier.width(260.dp)) {
                Column(Modifier.padding(8.dp)) {
                    MenuRow("Левее", { app.library.movePinned(key, -1) })
                    MenuRow("Правее", { app.library.movePinned(key, 1) })
                    MenuRow("Открепить", { app.library.unpin(key); menuKey = null })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BarButton(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(6.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, onClick: () -> Unit) = BarButton(onClick) { Icon(icon, label) }

/** «Пуск»: поиск, закреплённые / все приложения, рекомендуемое, пользователь и питание. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartMenu11(app: BlissApp, activity: Activity) {
    var all by remember { mutableStateOf(false) }
    var power by remember { mutableStateOf(false) }
    val query = app.query.trim()
    val everything = app.apps.map { it.key } + app.library.games.map { "exe:${it.id}" } +
        listOf("sys:FILES", "sys:BROWSER", "sys:SETTINGS", "sys:GAMES", "sys:TASKS", "sys:TRASH")
    val shown = when {
        query.isNotEmpty() -> everything.filter { keyLabel(app, it).contains(query, true) }
        all -> everything.sortedBy { keyLabel(app, it).lowercase() }
        else -> (app.library.pinned.toList() + everything).distinct().take(18)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(bottom = 52.dp).clickable(interactionSource = null, indication = null) { app.startOpen = false })
        BlissPanel(
            Modifier.align(if (app.settings.taskbarLeft) Alignment.BottomStart else Alignment.BottomCenter)
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 60.dp).width(minOf(maxWidth, 520.dp)).fillMaxHeight(.9f),
        ) {
            Column(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) {}.padding(16.dp)) {
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(LocalContentColor.current.copy(alpha = .1f)).padding(start = 12.dp, top = 8.dp, bottom = 8.dp)) {
                    Icon(Icons.Filled.Search, null, Modifier.size(18.dp))
                    SearchInput(app, "Поиск приложений и игр", Modifier.weight(1f))
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (query.isNotEmpty()) "Результаты" else if (all) "Все приложения" else "Закреплённые", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    TextButton({ all = !all }) { Text(if (all) "‹ Назад" else "Все ›") }
                }
                LazyVerticalGrid(GridCells.Adaptive(76.dp), Modifier.weight(1f)) {
                    items(shown, key = { it }) { key ->
                        Column(
                            Modifier.clip(RoundedCornerShape(6.dp))
                                .combinedClickable(onClick = { openKey(app, key); app.query = "" }, onLongClick = {
                                    if (key in app.library.pinned) app.library.unpin(key) else app.library.pin(key)
                                }).padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            KeyIcon(app, key, 34.dp)
                            Text(keyLabel(app, key), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (query.isEmpty() && !all && app.settings.showRecent && app.library.recent.isNotEmpty() && this@BoxWithConstraints.maxHeight > 420.dp) {
                    Text("Рекомендуем", style = MaterialTheme.typography.titleSmall)
                    app.library.recent.take(4).chunked(2).forEach { pair ->
                        Row {
                            pair.forEach { key -> Box(Modifier.weight(1f)) { MenuRow(keyLabel(app, key), { openKey(app, key) }, { KeyIcon(app, key, 26.dp) }) } }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(LocalBliss.current.accent), contentAlignment = Alignment.Center) {
                        Text(app.settings.userName.take(1).uppercase())
                    }
                    Text(app.settings.userName, Modifier.weight(1f).padding(start = 8.dp), maxLines = 1)
                    IconButton({ app.openSystem("FILES") }) { Icon(Icons.Filled.Folder, "Проводник") }
                    IconButton({ app.openSystem("SETTINGS") }) { Icon(Icons.Filled.Settings, "Параметры") }
                    Box {
                        IconButton({ power = true }) { Icon(Icons.Filled.PowerSettingsNew, "Питание") }
                        DropdownMenu(power, { power = false }) {
                            DropdownMenuItem({ Text("Заблокировать") }, { power = false; app.startOpen = false; app.locked = true })
                            DropdownMenuItem({ Text("Перезапустить оболочку") }, { restartShell(activity) })
                            DropdownMenuItem({ Text("Сменить лаунчер") }, { power = false; Device.requestDefaultLauncher(activity) })
                        }
                    }
                }
            }
        }
    }
}

/** Полный перезапуск процесса: так применяется смена режима. */
fun restartShell(activity: Activity) {
    activity.startActivity(Intent.makeRestartActivityTask(activity.componentName))
    Runtime.getRuntime().exit(0)
}
