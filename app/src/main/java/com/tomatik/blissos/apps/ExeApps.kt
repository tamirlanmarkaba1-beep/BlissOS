package com.tomatik.blissos.apps

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.Device
import com.tomatik.blissos.exe.*
import com.tomatik.blissos.ui.Field
import com.tomatik.blissos.ui.MenuRow
import com.tomatik.blissos.ui.Tile
import com.tomatik.blissos.window.BlissWindow
import com.tomatik.blissos.window.WindowSession
import kotlinx.coroutines.*
import java.io.File
import kotlin.math.roundToInt

private enum class Phase { CHECKING, RUNNING, FINISHED, FAILED }

private class ExeSession(private val app: BlissApp, private val gameId: String) : WindowSession, InputSink {
    var phase by mutableStateOf(Phase.CHECKING)
    var code by mutableStateOf(0)
    var report by mutableStateOf<Preflight?>(null)
    val log = mutableStateListOf<String>()
    var editing by mutableStateOf(false)
    var moveOverlay by mutableStateOf(false)
    private var attempt = 0
    private var process: RunningProcess? = null
    private var generation = 0
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    init { start() }

    private fun line(text: String) {
        log.add(text)
        if (log.size > 300) log.removeAt(0)
    }

    fun start(override: ExeProfile? = null) {
        val game = app.library.games.firstOrNull { it.id == gameId } ?: return
        process?.stop()
        val run = ++generation
        log.clear()
        editing = false
        phase = Phase.CHECKING
        scope.launch {
            val manual = override ?: game.manual.takeUnless { game.autoConfigure }
            val result = withContext(Dispatchers.IO) {
                ExePreflightAnalyzer.analyze(File(game.path), Device.info(app), manual)
            }
            if (run != generation) return@launch
            report = result
            result.notes.forEach(::line)
            if (!result.canRun) {
                result.blockers.forEach(::line)
                finish(RuntimeError.PREFLIGHT)
                return@launch
            }
            phase = Phase.RUNNING
            process = app.runtime.start(
                RunRequest(File(game.path), result.profile, result.pe?.is64Bit == true),
                onLog = { text -> main.post { if (run == generation) line(text) } },
                onExit = { exit -> main.post { if (run == generation) finish(exit) } },
            )
        }
    }

    private fun finish(exit: Int) {
        code = exit
        phase = if (exit == 0) Phase.FINISHED else Phase.FAILED
        app.library.addLog("$gameId: код $exit\n" + log.takeLast(15).joinToString("\n"))
    }

    fun nextPreset() = report?.let { start(ExePreflightAnalyzer.fallback(it.profile, attempt++)) } ?: start()

    /** Заглушка ввода: сюда подключается X-сервер/uinput выбранного рантайма. */
    override fun send(key: String, pressed: Boolean) = line("input: $key ${if (pressed) "down" else "up"}")

    override fun dispose() {
        generation++
        process?.stop()
        scope.cancel()
    }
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
            Text("Драйвер")
            Choice(GpuDriver.entries, p.driver, { it.title }) { save(p.copy(driver = it)) }
            Text("Разрешение")
            Choice(Resolution.entries, p.resolution, { it.title }) { save(p.copy(resolution = it)) }
            Text("Потоки CPU")
            Choice(listOf(1, 2, 4, 6, 8), p.cpuThreads, { "$it" }) { save(p.copy(cpuThreads = it)) }
            Text("Управление")
            Choice(Controls.entries, p.controls, { it.title }) { save(p.copy(controls = it, overlay = defaultOverlay(it))) }
            Text("Переменные окружения (по одной KEY=VALUE в строке)")
            Field(p.env, { save(p.copy(env = it)) }, "DXVK_HUD=fps", Modifier.fillMaxWidth().heightIn(min = 90.dp), single = false)
            Text("Раскладку кнопок можно перетащить прямо в окне игры: «Оверлей».", style = MaterialTheme.typography.bodySmall)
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
    when (session.phase) {
        Phase.CHECKING -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Text("Проверяю файл и устройство…")
        }
        Phase.RUNNING -> RunningView(app, session, game)
        Phase.FINISHED, Phase.FAILED -> Column(Modifier.fillMaxSize().padding(12.dp)) {
            Text(
                if (session.phase == Phase.FAILED) "Не удалось запустить · код ${session.code}" else "Программа завершена",
                style = MaterialTheme.typography.titleMedium,
            )
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(session.log.toList()) { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ session.nextPreset() }) { Text("Другой пресет") }
                OutlinedButton({
                    // Ручные настройки стартуют от последнего подобранного профиля
                    session.report?.let { app.library.updateExe(game.copy(autoConfigure = false, manual = it.profile)) }
                        ?: app.library.updateExe(game.copy(autoConfigure = false))
                    session.editing = true
                }) { Text("Ручные настройки") }
            }
        }
    }
}

/** Экран процесса: место под surface рантайма, лог и тач-оверлей. */
@Composable
private fun RunningView(app: BlissApp, session: ExeSession, game: ExeEntry) {
    val profile = session.report?.profile ?: return
    val density = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val w = maxWidth.value
        val h = maxHeight.value
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Text("${profile.renderer.title} · ${profile.resolution.title} · ${profile.driver.title}", color = Color.White, style = MaterialTheme.typography.labelSmall)
            session.log.takeLast(6).forEach { Text(it, color = Color.Gray, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
        }
        var buttons by remember(profile) { mutableStateOf(if (game.autoConfigure) profile.overlay else game.manual.overlay) }
        buttons.forEachIndexed { i, b ->
            Box(
                Modifier.offset { IntOffset((b.x * w * density).roundToInt(), (b.y * h * density).roundToInt()) }
                    .size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = if (session.moveOverlay) .5f else .22f))
                    .pointerInput(session.moveOverlay, i, w, h) {
                        if (session.moveOverlay) detectDragGestures(onDragEnd = {
                            app.library.updateExe(game.copy(manual = game.manual.copy(overlay = buttons)))
                        }) { change, d ->
                            change.consume()
                            buttons = buttons.toMutableList().also {
                                val old = it[i]
                                it[i] = old.copy(x = (old.x + d.x / density / w).coerceIn(0f, .92f), y = (old.y + d.y / density / h).coerceIn(0f, .88f))
                            }
                        } else detectTapGestures(onPress = {
                            session.send(b.key, true)
                            tryAwaitRelease()
                            session.send(b.key, false)
                        })
                    },
                contentAlignment = Alignment.Center,
            ) { Text(b.label, color = Color.White, style = MaterialTheme.typography.labelSmall) }
        }
        if (!game.autoConfigure) {
            TextButton({ session.moveOverlay = !session.moveOverlay }, Modifier.align(Alignment.TopEnd)) {
                Text(if (session.moveOverlay) "Сохранить" else "Оверлей")
            }
        }
    }
}
