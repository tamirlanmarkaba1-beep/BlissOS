package com.tomatik.blissos

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.tomatik.blissos.data.*
import com.tomatik.blissos.window.WindowKind
import com.tomatik.blissos.window.WindowManagerState

/** Всплывающие панели, общие для обоих режимов. */
enum class Flyout { NONE, QUICK, CALENDAR, WIDGETS, TASKS }

/** Состояние живёт в процессе, а не в Activity: окна переживают поворот и пересоздание. */
class BlissApp : Application() {
    lateinit var settings: SettingsStore
    lateinit var library: Library
    val wm = WindowManagerState()
    lateinit var icons: IconPack
    /** Режим читается один раз: смена вступает в силу после перезапуска. */
    lateinit var shell: ShellKind
    var flyout by mutableStateOf(Flyout.NONE)
    var locked by mutableStateOf(false)
    var slide by mutableStateOf(0)
    var torch by mutableStateOf(false)

    var apps by mutableStateOf<List<AppInfo>>(emptyList())
    var startOpen by mutableStateOf(false)
    var query by mutableStateOf("")
    var resumeTick by mutableStateOf(0)
    /** false, пока лаунчер не виден: видео-обои ставятся на паузу. */
    var visible by mutableStateOf(true)
    /** Куда летит капля при сворачивании (пиксели). */
    var dockCenter = Offset.Zero
    /** Логотип «Пуск» в координатах корня. */
    var startRect by mutableStateOf(Rect.Zero)

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        library = Library(this)
        icons = IconPack(this) { shell == ShellKind.ELEVEN || settings.icons11 }
        Trash.list()
        shell = settings.shell
        locked = settings.lockOnStart
        if (shell == ShellKind.ELEVEN) {
            listOf("FILES" to "Этот компьютер", "TRASH" to "Корзина").forEach { (ref, title) ->
                if (library.desktop.none { it.type == ItemType.SYSTEM && it.title == title }) {
                    library.add(DesktopItem(type = ItemType.SYSTEM, title = title, ref = ref, col = 3, row = if (ref == "FILES") 0 else 1))
                }
            }
        }
        settings.startup.split(',').filter { it.isNotBlank() }.forEach(::openSystem)
    }

    fun openSystem(ref: String) {
        val kind = WindowKind.valueOf(ref)
        val title = when (kind) {
            WindowKind.BROWSER -> "Браузер"
            WindowKind.FILES -> "Файлы"
            WindowKind.SETTINGS -> "Настройки BlissOS"
            WindowKind.TASKS -> "Диспетчер задач"
            WindowKind.GAMES -> "Игры и .exe"
            WindowKind.TRASH -> "Корзина"
            else -> ref
        }
        wm.open(kind, title)
        startOpen = false
        flyout = Flyout.NONE
    }

    fun runExe(id: String) {
        val game = library.games.firstOrNull { it.id == id } ?: return
        wm.open(WindowKind.EXE, game.name, id)
        library.used("exe:$id")
        startOpen = false
    }

    fun launch(appKey: String) {
        startOpen = false
        library.used(appKey)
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
