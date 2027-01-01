package com.tomatik.blissos.ui

import android.app.Activity
import android.content.Intent
import android.os.Environment
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.Device
import com.tomatik.blissos.theme.BlissPanel
import com.tomatik.blissos.theme.LocalBliss
import com.tomatik.blissos.window.WindowKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun StartMenu(app: BlissApp, activity: Activity, modifier: Modifier = Modifier) {
    val style = LocalBliss.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, style.motion()) }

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
    val keys = (listOf("sys:BROWSER", "sys:FILES", "sys:GAMES", "sys:SETTINGS", "sys:TASKS") +
        app.library.games.map { "exe:${it.id}" } + app.apps.map { it.key })
        .filter { query.isEmpty() || keyLabel(app, it).contains(query, true) }

    // Касание мимо меню закрывает его
    Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { app.startOpen = false })
    BlissPanel(
        modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 80.dp)
            .widthIn(max = 640.dp).fillMaxHeight(.92f)
            .graphicsLayer {
                transformOrigin = TransformOrigin(.5f, 1f)
                scaleX = .6f + .4f * appear.value
                scaleY = .3f + .7f * appear.value
                alpha = appear.value.coerceIn(0f, 1f)
            }
    ) {
        Column(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) {}.padding(14.dp)) {
            LazyVerticalGrid(GridCells.Adaptive(92.dp), Modifier.weight(1f)) {
                items(keys, key = { it }) { key ->
                    Column(
                        Modifier.clickable { openKey(app, key); app.query = "" }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        KeyIcon(app, key, 44.dp)
                        Text(keyLabel(app, key), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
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
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton({
                    app.wm.closeAll()
                    val intent = Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    app.startOpen = false
                    activity.startActivity(intent)
                }) { Icon(Icons.Filled.RestartAlt, null); Text(" Перезапуск") }
                TextButton({ Device.requestDefaultLauncher(activity); app.startOpen = false }) {
                    Icon(Icons.Filled.PowerSettingsNew, null); Text(" Сменить лаунчер")
                }
            }
        }
    }
}
