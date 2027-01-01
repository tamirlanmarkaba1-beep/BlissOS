package com.tomatik.blissos.apps

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.*
import com.tomatik.blissos.exe.*
import com.tomatik.blissos.ui.Field
import com.tomatik.blissos.ui.MenuRow
import com.tomatik.blissos.ui.Tile
import com.tomatik.blissos.window.BlissWindow
import com.tomatik.blissos.window.WindowSession
import kotlinx.coroutines.*
import java.io.File

private class ExeSession(private val app: BlissApp, private val gameId: String) : WindowSession {
    var checking by mutableStateOf(true)
    var result by mutableStateOf<LaunchResult?>(null)
    var report by mutableStateOf<Preflight?>(null)
    var editing by mutableStateOf(false)
    private var attempt = 0
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init { start() }

    fun start(override: ExeProfile? = null) {
        val game = app.library.games.firstOrNull { it.id == gameId } ?: return
        job?.cancel()
        editing = false
        checking = true
        job = scope.launch {
            val manual = override ?: game.manual.takeUnless { game.autoConfigure }
            val check = withContext(Dispatchers.IO) {
                ExePreflightAnalyzer.analyze(File(game.path), Device.info(app), manual)
            }
            report = check
            val outcome = if (!check.canRun) LaunchResult(LaunchError.PREFLIGHT, check.blockers.joinToString("\n"))
            else Winlator.launch(app, game, check.profile, app.settings)
            result = outcome
            checking = false
            app.library.addLog("${game.name}: код ${outcome.code}. ${outcome.message}")
        }
    }

    fun nextPreset() = report?.let { start(ExePreflightAnalyzer.fallback(it.profile, attempt++)) } ?: start()

    override fun dispose() = scope.cancel()
}

@Composable
fun GamesApp(app: BlissApp) {
    var edit by remember { mutableStateOf<String?>(null) }
    val editing = app.library.games.firstOrNull { it.id == edit }
    if (editing != null) {
        ProfileEditor(app, editing) { edit = null }
        return
    }
    if (app.library.games.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Библиотека пуста")
            Button({ app.openSystem("FILES") }) { Text("Найти .exe в файлах") }
        }
    } else LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
        items(app.library.games, key = { it.id }) { game ->
            MenuRow(game.name, { app.runExe(game.id) }, { Tile(Icons.Filled.SportsEsports, 36.dp) }) {
                TextButton({ edit = game.id }) { Text("Профиль") }
                TextButton({ app.library.removeExe(game.id) }) { Text("Удалить") }
            }
        }
    }
}

@Composable
private fun ProfileEditor(app: BlissApp, game: ExeEntry, onDone: () -> Unit) {
    val p = game.manual
    fun save(profile: ExeProfile) = app.library.updateExe(game.copy(manual = profile))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Field(game.name, { app.library.updateExe(game.copy(name = it)) }, "Название", Modifier.fillMaxWidth())
        Text(game.path, style = MaterialTheme.typography.bodySmall)
        Toggle("Автонастройка перед запуском", game.autoConfigure) { app.library.updateExe(game.copy(autoConfigure = it)) }
        if (!game.autoConfigure) {
            Text("Рендерер")
            Choice(Renderer.entries, p.renderer, { it.title }) { save(p.copy(renderer = it)) }
            Text("Разрешение")
            Choice(Resolution.entries, p.resolution, { it.title }) { save(p.copy(resolution = it)) }
            Text("Потоки CPU")
            Choice(listOf(1, 2, 4, 6, 8), p.cpuThreads, { "$it" }) { save(p.copy(cpuThreads = it)) }
            Text("Переменные окружения (по одной KEY=VALUE в строке)")
            Field(p.env, { save(p.copy(env = it)) }, "DXVK_HUD=fps", Modifier.fillMaxWidth().heightIn(min = 90.dp), single = false)
            Text("Тач-управление и геймпад настраиваются в боковом меню Winlator.", style = MaterialTheme.typography.bodySmall)
        }
        Button(onDone) { Text("Готово") }
    }
}

@Composable
fun ExeApp(app: BlissApp, window: BlissWindow) {
    val id = window.arg ?: return
    val session = remember(window.id) {
        window.session as? ExeSession ?: ExeSession(app, id).also { window.session = it }
    }
    val game = app.library.games.firstOrNull { it.id == id } ?: return
    if (session.editing) {
        ProfileEditor(app, game) { session.editing = false; session.start() }
        return
    }
    val result = session.result
    if (session.checking || result == null) {
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Text("Проверяю файл и устройство…")
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(
            if (result.code == 0) "Игра запущена в Winlator" else "Не удалось запустить · код ${result.code}",
            style = MaterialTheme.typography.titleMedium,
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(listOf(result.message) + session.report?.notes.orEmpty()) { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (result.code == LaunchError.NO_WINLATOR) {
                val context = LocalContext.current
                Button({
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Winlator.RELEASES))) }
                }) { Text("Скачать Winlator") }
            }
            Button({ session.start() }) { Text("Снова") }
            OutlinedButton({ session.nextPreset() }) { Text("Другой пресет") }
            OutlinedButton({
                // Ручные настройки стартуют от последнего подобранного профиля
                session.report?.let { app.library.updateExe(game.copy(autoConfigure = false, manual = it.profile)) }
                    ?: app.library.updateExe(game.copy(autoConfigure = false))
                session.editing = true
            }) { Text("Ручные настройки") }
        }
    }
}
