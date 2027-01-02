package com.tomatik.blissos.apps

import android.app.Activity
import android.os.Environment
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.*
import com.tomatik.blissos.theme.BlissPanel
import com.tomatik.blissos.ui.BlissDialog
import com.tomatik.blissos.ui.Field
import com.tomatik.blissos.ui.MenuRow
import com.tomatik.blissos.window.BlissWindow
import com.tomatik.blissos.window.WindowSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class FilesSession(start: File) : WindowSession {
    val tabs = mutableStateListOf(start)
    var tab by mutableStateOf(0)
    var dir: File
        get() = tabs[tab]
        set(value) { tabs[tab] = value; found = null }
    var found by mutableStateOf<List<File>?>(null)
    var scanning by mutableStateOf(false)
    var version by mutableStateOf(0)
    var clip by mutableStateOf<Pair<File, Boolean>?>(null)
    override fun dispose() = Unit
}

/** Все .exe в глубину; установщики и деинсталляторы — в конец списка. */
private fun findGames(root: File): List<File> = root.walkTopDown().maxDepth(6)
    .onEnter { it == root || (it.name != "Android" && !it.name.startsWith(".")) }
    .filter { it.isFile && it.extension.equals("exe", true) }
    .take(300)
    .sortedWith(compareBy<File> { f -> listOf("unins", "setup", "redist", "crash").any { f.name.lowercase().contains(it) } }.thenBy { it.name.lowercase() })
    .toList()

/** Имя вшитого значка для файла или папки. */
private fun packName(file: File): String = if (file.isDirectory) when (file.name) {
    "Download" -> "Folder Downloads"; "Documents" -> "Folder Documents"; "Pictures", "DCIM" -> "Folder Pictures"
    "Music" -> "Folder Music"; "Movies" -> "Folder Videos"; "Games" -> "Folder Games"; else -> "Folder"
} else when (file.extension.lowercase()) {
    "exe" -> "exe"; "dll" -> "dll"; "ini", "cfg", "json", "xml" -> "config"; "txt", "log", "md" -> "Notes"
    "zip", "rar", "7z" -> "Zip"; "mp3", "wav", "ogg", "flac", "m4a" -> "Music file"
    "jpg", "jpeg", "png", "webp", "gif", "bmp" -> "Pictures file"; "mp4", "mkv", "avi", "webm", "mov" -> "Videos file"
    else -> "Blank"
}

@Composable
private fun FileIcon(app: BlissApp, file: File, size: Dp = 24.dp) {
    val custom = app.icons.named(packName(file))
    if (custom != null) Image(custom, null, Modifier.size(size)) else Icon(icon(file), null, Modifier.size(size))
}

private fun icon(file: File) = when {
    file.isDirectory -> Icons.Filled.Folder
    file.extension.equals("exe", true) -> Icons.Filled.SportsEsports
    else -> Icons.Filled.Description
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesApp(app: BlissApp, activity: Activity, window: BlissWindow) {
    val root = Environment.getExternalStorageDirectory()
    val s = app.settings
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
    val entries by produceState(emptyList<File>(), session.dir, session.version, s.showHidden, app.resumeTick) {
        value = withContext(Dispatchers.IO) {
            session.dir.listFiles()?.filter { s.showHidden || !it.name.startsWith(".") }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }) ?: emptyList()
        }
    }
    LaunchedEffect(session.scanning) {
        if (session.scanning) {
            session.found = withContext(Dispatchers.IO) { findGames(session.dir) }
            session.scanning = false
        }
    }
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<File?>(null) }
    var newFolder by remember { mutableStateOf(false) }

    fun label(f: File) = if (s.showExtensions || f.isDirectory) f.name else f.nameWithoutExtension
    fun open(f: File) {
        if (f.isDirectory) session.dir = f
        else if (f.extension.equals("exe", true)) app.runExe(app.library.addExe(f.path).id)
        else menu = f
    }
    fun paste() {
        val (source, cut) = session.clip ?: return
        val target = File(session.dir, source.name)
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                // Не перезаписываем и не копируем папку в саму себя
                if (target.exists() || target.path.startsWith(source.path + "/")) false
                else if (cut) source.renameTo(target)
                else runCatching { source.copyRecursively(target) }.getOrDefault(false)
            }
            if (ok) session.clip = null else app.library.addLog("Не удалось вставить ${source.name}")
            session.version++
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            session.tabs.forEachIndexed { i, dir ->
                InputChip(i == session.tab, { session.tab = i; session.found = null }, { Text(dir.name.ifEmpty { "Память" }) }, trailingIcon = {
                    if (session.tabs.size > 1) Text("×", Modifier.combinedClickable(onClick = {
                        val active = if (i < session.tab || session.tab == session.tabs.lastIndex) session.tab - 1 else session.tab
                        session.tab = 0
                        session.tabs.removeAt(i)
                        session.tab = active.coerceIn(0, session.tabs.lastIndex)
                    }))
                }, modifier = Modifier.padding(end = 4.dp))
            }
            IconButton({ session.tabs.add(root); session.tab = session.tabs.lastIndex }) { Icon(Icons.Filled.Add, "Новая вкладка") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({
                if (session.found != null) session.found = null
                else if (session.dir != root) session.dir = session.dir.parentFile ?: root
            }) { Icon(Icons.Filled.ArrowUpward, "Вверх") }
            Text(session.dir.path.let { if (it.length > 40) "…" + it.takeLast(40) else it }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            if (session.clip != null) IconButton(::paste) { Icon(Icons.Filled.ContentPaste, "Вставить") }
            IconButton({ newFolder = true }) { Icon(Icons.Filled.CreateNewFolder, "Новая папка") }
            IconButton({ s.gridFiles = !s.gridFiles }) { Icon(Icons.Filled.GridView, "Вид") }
            TextButton({ session.scanning = true }) { Text(if (session.scanning) "Ищу…" else ".exe") }
        }
        val list = session.found ?: entries
        if (list.isEmpty()) Text("Здесь пусто", Modifier.padding(12.dp))
        if (s.gridFiles) LazyVerticalGrid(GridCells.Adaptive(84.dp)) {
            items(list, key = { it.path }) { file ->
                Column(Modifier.combinedClickable(onClick = { open(file) }, onLongClick = { menu = file }).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FileIcon(app, file, 40.dp)
                    Text(label(file), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                }
            }
        } else LazyColumn {
            items(list, key = { it.path }) { file ->
                MenuRow(
                    if (session.found != null) "${label(file)}  ·  ${file.parentFile?.name}" else label(file),
                    { open(file) },
                    { FileIcon(app, file) },
                ) { IconButton({ menu = file }) { Icon(Icons.Filled.MoreVert, "Действия") } }
            }
        }
    }

    menu?.let { file ->
        var name by remember(file) { mutableStateOf(file.name) }
        BlissDialog({ menu = null }) {
            BlissPanel(Modifier.width(300.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Field(name, { name = it }, "Имя", Modifier.fillMaxWidth())
                    MenuRow("Переименовать", {
                        val target = File(file.parentFile, name)
                        if (name.isNotBlank() && '/' !in name && !target.exists()) file.renameTo(target)
                        session.version++; menu = null
                    })
                    MenuRow("Копировать", { session.clip = file to false; menu = null })
                    MenuRow("Вырезать", { session.clip = file to true; menu = null })
                    if (file.extension.equals("exe", true)) MenuRow("Ярлык на рабочий стол", {
                        val game = app.library.addExe(file.path)
                        if (app.library.desktop.none { it.type == ItemType.EXE && it.ref == game.id }) {
                            app.library.add(DesktopItem(type = ItemType.EXE, title = game.name, ref = game.id, col = 3, row = 0))
                        }
                        menu = null
                    })
                    MenuRow("Удалить в корзину", {
                        if (!Trash.put(file)) app.library.addLog("Не удалось удалить ${file.name}")
                        session.found = session.found?.minus(file)
                        session.version++; menu = null
                    })
                }
            }
        }
    }
    if (newFolder) {
        var name by remember { mutableStateOf("Новая папка") }
        BlissDialog({ newFolder = false }) {
            BlissPanel(Modifier.width(300.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Field(name, { name = it }, "Имя", Modifier.fillMaxWidth())
                    MenuRow("Создать", {
                        if (name.isNotBlank() && '/' !in name) File(session.dir, name).mkdir()
                        session.version++; newFolder = false
                    })
                }
            }
        }
    }
}

@Composable
fun TrashApp(app: BlissApp) {
    var version by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val items = remember(version, app.resumeTick) { Trash.list() }
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        if (items.isEmpty()) Text("Корзина пуста", Modifier.padding(12.dp))
        else TextButton({ if (confirm) { Trash.empty(); version++ }; confirm = !confirm }) {
            Text(if (confirm) "Точно удалить навсегда?" else "Очистить корзину")
        }
        LazyColumn {
            items(items, key = { it.first.path }) { (file, origin) ->
                MenuRow(origin.substringAfterLast('/'), {}, { FileIcon(app, file) }) {
                    TextButton({ if (Trash.restore(file, origin)) version++ }) { Text("Восстановить") }
                }
            }
        }
    }
}
