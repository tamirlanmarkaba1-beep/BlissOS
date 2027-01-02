package com.tomatik.blissos.ui

import android.app.Activity
import android.content.Intent
import android.os.Environment
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.Flyout
import com.tomatik.blissos.R
import com.tomatik.blissos.data.Device
import com.tomatik.blissos.data.ThemeKind
import com.tomatik.blissos.theme.BlissPanel
import com.tomatik.blissos.theme.LocalBliss
import com.tomatik.blissos.theme.startShape
import com.tomatik.blissos.window.WindowKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** «Пуск» по макету: заголовок, сетка квадратов, снизу питание / настройки / файлы, перемычка к кнопке. */
@Composable
fun StartMenu(app: BlissApp, activity: Activity) {
    val style = LocalBliss.current
    val portrait = isPortrait()
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, style.motion()) }
    var power by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }

    val query = app.query.trim()
    val files by produceState(emptyList<File>(), query) {
        value = emptyList()
        if (query.length < 2 || !Device.hasAllFiles(activity)) return@produceState
        delay(300)
        value = withContext(Dispatchers.IO) {
            Environment.getExternalStorageDirectory().walkTopDown().maxDepth(5)
                .onEnter { it.name != "Android" && !it.name.startsWith(".") }
                .filter { it.isFile && it.name.contains(query, true) }
                .take(30).toList()
        }
    }
    val keys = (app.library.games.map { "exe:${it.id}" } + app.apps.map { it.key } + "sys:BROWSER" + "sys:GAMES")
        .filter { query.isEmpty() || keyLabel(app, it).contains(query, true) }

    var origin by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val button = app.startRect.translate(-origin)
        // Касание мимо меню закрывает его
        Box(Modifier.fillMaxSize().padding(bottom = if (portrait) 104.dp else 72.dp).clickable(interactionSource = null, indication = null) { app.startOpen = false })

        val side = 32.dp
        val width = if (portrait) maxWidth - side * 2 else minOf(maxWidth * .6f, 640.dp)
        val bottom = if (portrait) 112.dp else 88.dp
        val height = (maxHeight - bottom - if (portrait) maxHeight * .1f else 16.dp).coerceAtLeast(160.dp)
        // Прямоугольник меню считаем из разметки: измерение внутри анимируемого слоя дало бы искажённые координаты
        val menu = with(LocalDensity.current) {
            val lowest = (maxHeight - bottom).toPx()
            Rect(side.toPx(), lowest - height.toPx(), (side + width).toPx(), lowest)
        }
        val gooey = style.kind == ThemeKind.GOOEY

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                // Меню «вытекает» из кнопки
                val p = appear.value
                if (size.width > 0) transformOrigin = TransformOrigin(button.center.x / size.width, button.center.y / size.height)
                scaleX = .25f + .75f * p
                scaleY = .1f + .9f * p
                alpha = (p * 2).coerceIn(0f, 1f)
            }
        ) {
            if (gooey) Box(Modifier.fillMaxSize().drawBehind {
                if (!button.isEmpty) drawPath(startShape(menu, button, 30.dp.toPx(), 6.dp.toPx()), style.ink)
            })

            val place = Modifier.align(Alignment.BottomStart).padding(start = side, bottom = bottom).size(width, height)
            val body: @Composable () -> Unit = {
                Column(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) {}.padding(horizontal = 24.dp, vertical = 14.dp)) {
                    Text("пуск", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    if (searching) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(style.tile)) {
                        SearchInput(app, "поиск приложений", Modifier.weight(1f).padding(6.dp))
                    }
                    LazyVerticalGrid(
                        GridCells.Fixed(if (portrait) 3 else 8), Modifier.weight(1f).padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(keys, key = { it }) { key ->
                            Column(
                                Modifier.aspectRatio(1f).clip(RoundedCornerShape(22)).background(style.tile)
                                    .clickable { openKey(app, key); app.query = "" }.padding(4.dp),
                                Arrangement.Center, Alignment.CenterHorizontally,
                            ) {
                                KeyIcon(app, key, if (portrait) 46.dp else 30.dp)
                                Text(keyLabel(app, key), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize * .8f))
                            }
                        }
                        items(files, key = { it.path }, span = { GridItemSpan(maxLineSpan) }) { file ->
                            MenuRow(file.name, {
                                if (file.extension.equals("exe", true)) app.runExe(app.library.addExe(file.path).id)
                                else app.wm.open(WindowKind.FILES, "Файлы", file.parent)
                                app.startOpen = false
                            }, { Icon(Icons.Filled.Description, null) })
                        }
                    }
                    if (power) Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                        MenuRow("Перезапустить BlissOS", {
                            app.wm.closeAll()
                            app.startOpen = false
                            activity.startActivity(Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                        }, { Icon(Icons.Filled.RestartAlt, null) })
                        MenuRow("Сменить лаунчер", { app.startOpen = false; Device.requestDefaultLauncher(activity) }, { Icon(Icons.Filled.Home, null) })
                        MenuRow("Диспетчер задач", { app.openSystem("TASKS") }, { Icon(Icons.Filled.Memory, null) })
                        listOf(Flyout.QUICK to "Быстрые настройки", Flyout.CALENDAR to "Календарь", Flyout.WIDGETS to "Виджеты", Flyout.TASKS to "Рабочие столы").forEach { (f, title) ->
                            MenuRow(title, { app.startOpen = false; app.flyout = f }, { Icon(Icons.Filled.ChevronRight, null) })
                        }
                        MenuRow("Заблокировать", { app.startOpen = false; app.locked = true }, { Icon(Icons.Filled.Lock, null) })
                        MenuRow("Корзина", { app.openSystem("TRASH") }, { Icon(Icons.Filled.Delete, null) })
                    }
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CornerButton(Icons.Filled.PowerSettingsNew, "Питание") { power = !power }
                        CornerButton(Icons.Filled.Settings, "Настройки") { app.openSystem("SETTINGS") }
                        CornerButton(Icons.Filled.Folder, "Файлы") { app.openSystem("FILES") }
                        if (portrait) CornerButton(Icons.Filled.Search, "Поиск") { searching = !searching; app.query = "" }
                    }
                }
            }
            if (gooey) {
                Box(place) { CompositionLocalProvider(LocalContentColor provides style.onInk) { body() } }
                // Логотип поверх перемычки
                if (!button.isEmpty) with(LocalDensity.current) {
                    Image(
                        painterResource(R.drawable.logo), "Закрыть «Пуск»",
                        Modifier.offset(button.left.toDp(), button.top.toDp()).size(button.width.toDp(), button.height.toDp())
                            .clickable(interactionSource = null, indication = null) { app.startOpen = false },
                    )
                }
            } else {
                BlissPanel(place) { body() }
            }
        }
    }
}

@Composable
private fun CornerButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(LocalBliss.current.tile).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label) }
}
