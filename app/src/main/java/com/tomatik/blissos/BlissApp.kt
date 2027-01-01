package com.tomatik.blissos

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.tomatik.blissos.data.*
import com.tomatik.blissos.exe.ExternalWineRuntime
import com.tomatik.blissos.exe.WineRuntime
import com.tomatik.blissos.window.WindowKind
import com.tomatik.blissos.window.WindowManagerState
import java.io.File

/** Состояние живёт в процессе, а не в Activity: окна переживают поворот и пересоздание. */
class BlissApp : Application() {
    lateinit var settings: SettingsStore
    lateinit var library: Library
    lateinit var runtime: WineRuntime
    val wm = WindowManagerState()

    var apps by mutableStateOf<List<AppInfo>>(emptyList())
    var startOpen by mutableStateOf(false)
    var query by mutableStateOf("")
    var resumeTick by mutableStateOf(0)
    /** Куда летит капля при сворачивании (пиксели). */
    var dockCenter = Offset.Zero

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        library = Library(this)
        val runtimeDir = File(getExternalFilesDir(null) ?: filesDir, "runtime").apply { mkdirs() }
        runtime = ExternalWineRuntime(File(applicationInfo.nativeLibraryDir), runtimeDir)
    }

    fun openSystem(ref: String) {
        val kind = WindowKind.valueOf(ref)
        val title = when (kind) {
            WindowKind.BROWSER -> "Браузер"
            WindowKind.FILES -> "Файлы"
            WindowKind.SETTINGS -> "Настройки BlissOS"
            WindowKind.TASKS -> "Диспетчер задач"
            WindowKind.GAMES -> "Игры и .exe"
            else -> ref
        }
        wm.open(kind, title)
        startOpen = false
    }

    fun runExe(id: String) {
        val game = library.games.firstOrNull { it.id == id } ?: return
        wm.open(WindowKind.EXE, game.name, id)
        startOpen = false
    }

    fun launch(appKey: String) {
        startOpen = false
        if (!Device.launchApp(this, appKey)) library.addLog("Не удалось запустить $appKey")
    }

    fun open(item: DesktopItem) {
        when (item.type) {
            ItemType.APP -> launch(item.ref)
            ItemType.EXE -> runExe(item.ref)
            ItemType.FOLDER -> wm.open(WindowKind.FOLDER, item.title, item.id)
            ItemType.NOTE -> wm.open(WindowKind.NOTE, item.title, item.id)
            ItemType.SYSTEM -> openSystem(item.ref)
            ItemType.CLOCK -> Unit
        }
    }
}
