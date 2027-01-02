package com.tomatik.blissos.apps

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.ui.*
import com.tomatik.blissos.window.BlissWindow
import com.tomatik.blissos.window.WindowKind

@Composable
fun WindowContent(app: BlissApp, activity: Activity, window: BlissWindow) {
    when (window.kind) {
        WindowKind.BROWSER -> BrowserApp(app, activity, window)
        WindowKind.FILES -> FilesApp(app, activity, window)
        WindowKind.SETTINGS -> SettingsApp(app, activity)
        WindowKind.TASKS -> TaskManagerApp(app)
        WindowKind.GAMES -> GamesApp(app)
        WindowKind.EXE -> ExeApp(app, window)
        WindowKind.NOTE -> NoteApp(app, window)
        WindowKind.FOLDER -> FolderApp(app, window)
        WindowKind.TRASH -> TrashApp(app)
    }
}

@Composable
private fun NoteApp(app: BlissApp, window: BlissWindow) {
    val item = app.library.desktop.firstOrNull { it.id == window.arg } ?: return
    Field(item.ref, { app.library.update(item.copy(ref = it)) }, "Текст заметки…", Modifier.fillMaxSize().padding(10.dp), single = false)
}

@Composable
private fun FolderApp(app: BlissApp, window: BlissWindow) {
    val children = app.library.desktop.filter { it.parent == window.arg }
    if (children.isEmpty()) Text("Перетащите значки на папку на рабочем столе.", Modifier.padding(16.dp))
    LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
        items(children, key = { it.id }) { item ->
            MenuRow(item.title, { app.open(item) }, { ItemIcon(app, item, 34.dp) }) {
                TextButton({ app.library.update(item.copy(parent = "")) }) { Text("На стол") }
            }
        }
    }
}

@Composable
private fun TaskManagerApp(app: BlissApp) {
    LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
        item {
            Row {
                TextButton({ app.wm.showDesktop() }) { Text("Свернуть все") }
                TextButton({ app.wm.closeAll() }) { Text("Закрыть все") }
            }
        }
        items(app.wm.windows, key = { it.id }) { w ->
            val state = when { w.minimized -> "свёрнуто"; w.maximized -> "развёрнуто"; else -> "окно" }
            MenuRow("${w.title} · $state", { app.wm.restore(w.id) }) {
                TextButton({ app.wm.close(w.id) }) { Text("Завершить") }
            }
        }
    }
}
