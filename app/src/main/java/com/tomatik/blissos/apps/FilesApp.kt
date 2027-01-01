package com.tomatik.blissos.apps

import android.app.Activity
import android.os.Environment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.Device
import com.tomatik.blissos.data.DesktopItem
import com.tomatik.blissos.data.ItemType
import com.tomatik.blissos.ui.MenuRow
import com.tomatik.blissos.window.BlissWindow
import com.tomatik.blissos.window.WindowSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private class FilesSession(start: File) : WindowSession {
    var dir by mutableStateOf(start)
    var found by mutableStateOf<List<File>?>(null)
    var scanning by mutableStateOf(false)
    override fun dispose() = Unit
}

/** Все .exe в глубину; установщики и деинсталляторы — в конец списка. */
private fun findGames(root: File): List<File> = root.walkTopDown().maxDepth(6)
    .onEnter { it == root || (it.name != "Android" && !it.name.startsWith(".")) }
    .filter { it.isFile && it.extension.equals("exe", true) }
    .take(300)
    .sortedWith(compareBy<File> { f -> listOf("unins", "setup", "redist", "crash").any { f.name.lowercase().contains(it) } }.thenBy { it.name.lowercase() })
    .toList()

@Composable
fun FilesApp(app: BlissApp, activity: Activity, window: BlissWindow) {
    val root = Environment.getExternalStorageDirectory()
    val session = remember(window.id) {
        window.session as? FilesSession ?: FilesSession(window.arg?.let(::File) ?: root).also { window.session = it }
    }
    val granted = remember(app.resumeTick) { Device.hasAllFiles(activity) }
    if (!granted) {
        Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Чтобы видеть игры и файлы, нужен доступ к памяти.")
            Button({ Device.requestAllFiles(activity) }) { Text("Разрешить") }
        }
        return
    }
    val entries by produceState(emptyList<File>(), session.dir, app.resumeTick) {
        value = withContext(Dispatchers.IO) {
            session.dir.listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }) ?: emptyList()
        }
    }
    LaunchedEffect(session.scanning) {
        if (session.scanning) {
            session.found = withContext(Dispatchers.IO) { findGames(session.dir) }
            session.scanning = false
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({
                if (session.found != null) session.found = null
                else if (session.dir != root) session.dir = session.dir.parentFile ?: root
            }) { Icon(Icons.Filled.ArrowUpward, "Вверх") }
            Text(session.dir.path.let { if (it.length > 40) "…" + it.takeLast(40) else it }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            TextButton({ session.scanning = true }) { Text(if (session.scanning) "Ищу…" else "Найти .exe") }
        }
        val list = session.found ?: entries
        if (list.isEmpty()) Text("Здесь пусто", Modifier.padding(12.dp))
        LazyColumn {
            items(list, key = { it.path }) { file ->
                val exe = file.extension.equals("exe", true)
                val label = if (session.found != null) "${file.name}  ·  ${file.parentFile?.name}" else file.name
                MenuRow(
                    label,
                    {
                        if (file.isDirectory) session.dir = file
                        else if (exe) app.runExe(app.library.addExe(file.path).id)
                    },
                    { Icon(if (file.isDirectory) Icons.Filled.Folder else if (exe) Icons.Filled.SportsEsports else Icons.Filled.Description, null) },
                ) {
                    if (exe) TextButton({
                        val game = app.library.addExe(file.path)
                        if (app.library.desktop.none { it.type == ItemType.EXE && it.ref == game.id }) {
                            app.library.add(DesktopItem(type = ItemType.EXE, title = game.name, ref = game.id, col = 2, row = 0))
                        }
                    }) { Text("На стол") }
                }
            }
        }
    }
}
