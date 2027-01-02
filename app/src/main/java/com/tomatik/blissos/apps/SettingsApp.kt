package com.tomatik.blissos.apps

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.*
import com.tomatik.blissos.theme.BlissPanel
import com.tomatik.blissos.theme.LocalBliss
import com.tomatik.blissos.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun <T> Choice(options: List<T>, selected: T, title: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onPick(it) }, { Text(title(it)) }) }
    }
}

@Composable
fun Toggle(text: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

private enum class Page(val title: String, val icon: ImageVector, val pack: String) {
    PERSONAL("Персонализация", Icons.Filled.Brush, "Personalization"),
    SYSTEM("Система", Icons.Filled.Computer, "Computer"),
    DEVICES("Bluetooth и устройства", Icons.Filled.Bluetooth, "Device"),
    NETWORK("Сеть и интернет", Icons.Filled.Wifi, "Network"),
    APPS("Приложения", Icons.Filled.Apps, "Programs"),
    ACCOUNTS("Учётные записи", Icons.Filled.Person, "User"),
    TIME("Время и язык", Icons.Filled.Schedule, "Region"),
    GAMES("Игры", Icons.Filled.SportsEsports, "Folder Games"),
    ACCESS("Спец. возможности", Icons.Filled.Accessibility, "Help"),
    PRIVACY("Конфиденциальность", Icons.Filled.Security, "Security"),
    UPDATE("Обновления", Icons.Filled.Update, "History"),
    EXPLORER("Проводник и стол", Icons.Filled.Folder, "Folder"),
}

/** Слева разделы, справа карточки. На узком окне — сначала список. */
@Composable
fun SettingsApp(app: BlissApp, activity: Activity) {
    var page by remember { mutableStateOf<Page?>(null) }
    var search by remember { mutableStateOf("") }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 500.dp
        val current = page ?: if (wide) Page.PERSONAL else null
        Row(Modifier.fillMaxSize()) {
            if (wide || current == null) {
                Column((if (wide) Modifier.width(200.dp) else Modifier.fillMaxWidth()).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp)) {
                    Field(search, { search = it }, "Найти раздел", Modifier.fillMaxWidth())
                    Page.entries.filter { it.title.contains(search, true) }.forEach { p ->
                        val selected = p == current
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .background(if (selected) LocalContentColor.current.copy(alpha = .1f) else Color.Transparent)
                                .clickable { page = p }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(3.dp, 16.dp).background(if (selected) LocalBliss.current.accent else Color.Transparent))
                            val custom = app.icons.named(p.pack)
                            if (custom != null) Image(custom, null, Modifier.padding(horizontal = 10.dp).size(20.dp))
                            else Icon(p.icon, null, Modifier.padding(horizontal = 10.dp).size(20.dp))
                            Text(p.title, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            if (current != null) {
                key(current) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!wide) IconButton({ page = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                            Text(current.title, style = MaterialTheme.typography.headlineSmall)
                        }
                        when (current) {
                            Page.PERSONAL -> PersonalPage(app, activity)
                            Page.SYSTEM -> SystemPage(app, activity)
                            Page.DEVICES -> DevicesPage(activity)
                            Page.NETWORK -> NetworkPage(activity)
                            Page.APPS -> AppsPage(app, activity)
                            Page.ACCOUNTS -> AccountsPage(app, activity)
                            Page.TIME -> TimePage(app, activity)
                            Page.GAMES -> GamesPage(app, activity)
                            Page.ACCESS -> AccessPage(app, activity)
                            Page.PRIVACY -> PrivacyPage(app, activity)
                            Page.UPDATE -> UpdatePage(app, activity)
                            Page.EXPLORER -> ExplorerPage(app)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingCard(icon: ImageVector, title: String, subtitle: String = "", onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit = {}) {
    val base = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(LocalContentColor.current.copy(alpha = .07f))
    Column((if (onClick != null) base.clickable(onClick = onClick) else base).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = .65f))
            }
            if (onClick != null) Icon(Icons.Filled.ChevronRight, null)
        }
        content()
    }
}

/** Карточка, ведущая на страницу Android: переключить это само приложение не может. */
@Composable
private fun LinkCard(activity: Activity, icon: ImageVector, title: String, action: String, data: String? = null) =
    SettingCard(icon, title, "Откроются настройки Android", onClick = { Controls.android(activity, action, data) })

@Composable
private fun PersonalPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    fun keep(uri: Uri) = runCatching { activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    val scope = rememberCoroutineScope()
    var iconFor by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { keep(uri); s.wallpaper = uri.toString() }
    }
    val many = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { keep(it) }
            s.slides = uris.joinToString("\n")
            s.wallpaper = "slideshow"
            app.slide = 0
        }
    }
    val zip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            status = "Импорт…"
            val count = withContext(Dispatchers.IO) { runCatching { app.icons.import(uri) }.getOrDefault(-1) }
            status = if (count < 0) "Не удалось прочитать архив" else "Добавлено значков: $count"
        }
    }

    SettingCard(Icons.Filled.Dashboard, "Оболочка системы", "Применяется после перезапуска") {
        Choice(ShellKind.entries, s.shell, { it.title }) { s.shell = it }
        if (s.shell != app.shell) Button({ restartShell(activity) }) { Text("Перезапустить сейчас") }
    }
    SettingCard(Icons.Filled.Wallpaper, "Фон", "Фото, видео, слайд-шоу или цвет") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ single.launch(arrayOf("image/*", "video/*")) }) { Text("Фото / видео") }
            Button({ many.launch(arrayOf("image/*")) }) { Text("Слайд-шоу") }
            OutlinedButton({ s.wallpaper = "" }) { Text("Синий") }
            OutlinedButton({ s.wallpaper = "gradient" }) { Text("Градиент") }
            OutlinedButton({ s.wallpaper = "color" }) { Text("Цвет") }
            OutlinedButton({ s.wallpaper = "system" }) { Text("Системные") }
        }
        if (s.wallpaper == "color") Choice(listOf(0xFF1B4F9C, 0xFF000000, 0xFF2D2D2D, 0xFF00695C, 0xFF6A1B9A, 0xFFB71C1C).map { it.toInt() }, s.solidColor, { "#%06X".format(it and 0xFFFFFF) }) { s.solidColor = it }
        if (s.wallpaper == "slideshow") {
            Text("Интервал, минут", style = MaterialTheme.typography.labelSmall)
            Choice(listOf(1, 5, 15, 30, 60), s.slideMinutes, { "$it" }) { s.slideMinutes = it }
            Toggle("Перемешивать", s.slideShuffle) { s.slideShuffle = it }
        }
        Text("Размещение", style = MaterialTheme.typography.labelSmall)
        Choice(FillMode.entries, s.fill, { it.title }) { s.fill = it }
    }
    SettingCard(Icons.Filled.Palette, "Цвета") {
        Toggle("Тёмный режим", s.darkMode) { s.darkMode = it }
        Toggle("Чёрный фон окон (AMOLED)", s.blackMode) { s.blackMode = it }
        Toggle("Акцент на заголовках окон", s.accentBars) { s.accentBars = it }
        Toggle("Эффекты прозрачности (режим 11)", s.transparency) { s.transparency = it }
        AccentPicker(s)
    }
    if (app.shell == ShellKind.BLISS) SettingCard(Icons.Filled.Style, "Тема BlissOS") {
        Choice(ThemeKind.entries, s.theme, { it.title }) { s.theme = it }
        Toggle("Красить чернила в акцент", s.accentInk) { s.accentInk = it }
    }
    SettingCard(Icons.Filled.Bookmarks, "Сохранённые темы", "Обои, цвета и режим одним набором") {
        val themes = s.savedThemes.lines().filter { it.isNotBlank() }
        themes.forEachIndexed { i, line ->
            val p = line.split('\t')
            if (p.size == 4) MenuRow("Тема ${i + 1}", {
                s.wallpaper = p[0]; s.accent = p[1].toIntOrNull() ?: 0; s.darkMode = p[2].toBoolean()
                s.theme = ThemeKind.entries.firstOrNull { it.name == p[3] } ?: s.theme
            }) { TextButton({ s.savedThemes = themes.filterIndexed { j, _ -> j != i }.joinToString("\n") }) { Text("Удалить") } }
        }
        OutlinedButton({ s.savedThemes = (themes + "${s.wallpaper}\t${s.accent}\t${s.darkMode}\t${s.theme.name}").joinToString("\n") }) { Text("Сохранить текущую") }
    }
    SettingCard(Icons.Filled.ViewCompact, "Панель задач и «Пуск»", "Для режима 11") {
        Toggle("Значки слева", s.taskbarLeft) { s.taskbarLeft = it }
        Toggle("Скрывать автоматически", s.taskbarAutoHide) { s.taskbarAutoHide = it }
        Toggle("Поиск", s.showSearch) { s.showSearch = it }
        Toggle("Представление задач", s.showTaskView) { s.showTaskView = it }
        Toggle("Виджеты", s.showWidgets) { s.showWidgets = it }
        Toggle("«Рекомендуем» в «Пуске»", s.showRecent) { s.showRecent = it }
    }
    SettingCard(Icons.Filled.Lock, "Экран блокировки") {
        Toggle("Показывать при запуске", s.lockOnStart) { s.lockOnStart = it }
        Button({ app.locked = true }) { Text("Заблокировать сейчас") }
    }
    SettingCard(Icons.Filled.Image, "Значки", "Набор 11 уже вшит; можно добавить свой ZIP") {
        Toggle("Значки набора и в режиме BlissOS", s.icons11) { s.icons11 = it }
        Button({ zip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }) { Text("Импортировать набор") }
        if (status.isNotEmpty()) Text(status)
        if (app.icons.names.isNotEmpty()) listOf("COMPUTER" to "Этот компьютер", "FILES" to "Проводник", "TRASH" to "Корзина",
            "BROWSER" to "Браузер", "SETTINGS" to "Параметры", "GAMES" to "Игры", "TASKS" to "Диспетчер задач").forEach { (ref, title) ->
            MenuRow(title, { iconFor = ref }, { SystemTile(app, ref, 32.dp) }) { TextButton({ app.icons.assign(ref, null) }) { Text("Сброс") } }
        }
    }
    iconFor?.let { ref ->
        var filter by remember { mutableStateOf("") }
        BlissDialog({ iconFor = null }) {
            BlissPanel(Modifier.width(320.dp).height(420.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Field(filter, { filter = it }, "Имя файла", Modifier.fillMaxWidth())
                    LazyVerticalGrid(GridCells.Adaptive(64.dp)) {
                        items(app.icons.names.filter { it.contains(filter, true) }, key = { it }) { name ->
                            Column(Modifier.clickable { app.icons.assign(ref, name); iconFor = null }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                app.icons.bitmap(name)?.let { Image(it, name, Modifier.size(44.dp)) }
                                Text(name.substringBeforeLast('.'), maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccentPicker(s: SettingsStore) {
    val current = Color(if (s.accent != 0) s.accent else LocalBliss.current.accent.toArgb())
    val rgb = current.toArgb() and 0xFFFFFF
    var hex by remember(rgb) { mutableStateOf("%06X".format(rgb)) }
    fun set(value: Int) { s.accent = 0xFF000000.toInt() or value }
    Text("Цвет акцента (RGB)")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(current))
        Text("#")
        Field(hex, {
            hex = it.uppercase().filter { c -> c in "0123456789ABCDEF" }.take(6)
            if (hex.length == 6) set(hex.toInt(16))
        }, "RRGGBB", Modifier.width(110.dp))
        FilterChip(s.accent == 0, { s.accent = 0 }, { Text("Авто") })
    }
    listOf("R" to 16, "G" to 8, "B" to 0).forEach { (name, shift) ->
        val value = rgb shr shift and 255
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.width(18.dp))
            Slider(value.toFloat(), { set(rgb and (255 shl shift).inv() or (it.roundToInt() shl shift)) }, Modifier.weight(1f), valueRange = 0f..255f)
            Text("$value", Modifier.width(38.dp), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SystemPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    var scale by remember(s.scale) { mutableStateOf(s.scale) }
    SettingCard(Icons.Filled.ZoomIn, "Масштаб", "${(scale * 100).roundToInt()}%") {
        // Применяется после отпускания, чтобы окно не прыгало под пальцем
        Slider(scale, { scale = (it * 20).roundToInt() / 20f }, valueRange = .75f..2.5f, onValueChangeFinished = { s.scale = scale })
        Choice(listOf(.75f, 1f, 1.25f, 1.5f, 2f), s.scale, { "${(it * 100).roundToInt()}%" }) { s.scale = it }
    }
    SettingCard(Icons.Filled.ScreenRotation, "Ориентация") { Choice(OrientationMode.entries, s.orientation, { it.title }) { s.orientation = it } }
    SettingCard(Icons.Filled.Nightlight, "Ночной свет", "Действует внутри BlissOS") {
        Toggle("Включён", s.nightLight) { s.nightLight = it }
        Slider(s.nightStrength, { s.nightStrength = it })
        Toggle("По расписанию", s.nightSchedule) { s.nightSchedule = it }
        if (s.nightSchedule) {
            Text("С"); Choice(listOf(18, 19, 20, 21, 22, 23), s.nightFrom, { "$it:00" }) { s.nightFrom = it }
            Text("До"); Choice(listOf(5, 6, 7, 8, 9), s.nightTo, { "$it:00" }) { s.nightTo = it }
        }
    }
    SettingCard(Icons.Filled.Splitscreen, "Многозадачность") {
        Toggle("Макеты привязки (удерживайте □)", s.snap) { s.snap = it }
        Button({ app.flyout = com.tomatik.blissos.Flyout.TASKS }) { Text("Рабочие столы") }
    }
    val (used, total) = remember { Controls.storage() }
    SettingCard(Icons.Filled.Storage, "Память", "%.1f из %.1f ГБ занято".format(used, total),
        onClick = { Controls.android(activity, Settings.ACTION_INTERNAL_STORAGE_SETTINGS) })
    LinkCard(activity, Icons.Filled.DisplaySettings, "Дисплей, частота, HDR", Settings.ACTION_DISPLAY_SETTINGS)
    LinkCard(activity, Icons.Filled.VolumeUp, "Звук", Settings.ACTION_SOUND_SETTINGS)
    LinkCard(activity, Icons.Filled.Notifications, "Уведомления и «Не беспокоить»", "android.settings.NOTIFICATION_SETTINGS")
    LinkCard(activity, Icons.Filled.BatteryFull, "Питание и батарея", Settings.ACTION_BATTERY_SAVER_SETTINGS)
    SettingCard(Icons.Filled.Info, "О системе", "BlissOS 0.3 · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}")
}

@Composable
private fun DevicesPage(activity: Activity) {
    LinkCard(activity, Icons.Filled.Bluetooth, "Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS)
    LinkCard(activity, Icons.Filled.Print, "Принтеры", Settings.ACTION_PRINT_SETTINGS)
    LinkCard(activity, Icons.Filled.Keyboard, "Клавиатура", Settings.ACTION_INPUT_METHOD_SETTINGS)
    LinkCard(activity, Icons.Filled.Mouse, "Физическая клавиатура и мышь", Settings.ACTION_HARD_KEYBOARD_SETTINGS)
    LinkCard(activity, Icons.Filled.Cast, "Трансляция экрана", Settings.ACTION_CAST_SETTINGS)
}

@Composable
private fun NetworkPage(activity: Activity) {
    LinkCard(activity, Icons.Filled.Wifi, "Wi-Fi", Settings.ACTION_WIFI_SETTINGS)
    LinkCard(activity, Icons.Filled.SignalCellularAlt, "Мобильная сеть", Settings.ACTION_DATA_ROAMING_SETTINGS)
    LinkCard(activity, Icons.Filled.VpnKey, "VPN", "android.settings.VPN_SETTINGS")
    LinkCard(activity, Icons.Filled.AirplanemodeActive, "Режим полёта", Settings.ACTION_AIRPLANE_MODE_SETTINGS)
    LinkCard(activity, Icons.Filled.WifiTethering, "Точка доступа и прокси", Settings.ACTION_WIRELESS_SETTINGS)
    LinkCard(activity, Icons.Filled.DataUsage, "Использование данных", Settings.ACTION_DATA_USAGE_SETTINGS)
}

@Composable
private fun AppsPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    var filter by remember { mutableStateOf("") }
    SettingCard(Icons.Filled.Home, "Главный экран по умолчанию", onClick = { Device.requestDefaultLauncher(activity) })
    LinkCard(activity, Icons.Filled.Check, "Приложения по умолчанию", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    SettingCard(Icons.Filled.PlayArrow, "Автозагрузка окон BlissOS") {
        val set = s.startup.split(',').filter { it.isNotBlank() }.toSet()
        listOf("FILES" to "Проводник", "BROWSER" to "Браузер", "GAMES" to "Игры", "TASKS" to "Диспетчер задач").forEach { (ref, title) ->
            Toggle(title, ref in set) { s.startup = (if (it) set + ref else set - ref).joinToString(",") }
        }
    }
    SettingCard(Icons.Filled.Apps, "Установленные приложения", "${app.apps.size}") {
        Field(filter, { filter = it }, "Поиск", Modifier.fillMaxWidth())
        app.apps.filter { it.label.contains(filter, true) }.forEach { info ->
            val pkg = info.key.substringBefore('/')
            MenuRow(info.label, { Controls.android(activity, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$pkg") }, { KeyIcon(app, info.key, 30.dp) }) {
                IconButton({ Controls.android(activity, Intent.ACTION_DELETE, "package:$pkg") }) { Icon(Icons.Filled.Delete, "Удалить") }
            }
        }
    }
}

@Composable
private fun AccountsPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    SettingCard(Icons.Filled.Person, "Имя профиля") { Field(s.userName, { s.userName = it }, "Имя", Modifier.fillMaxWidth()) }
    SettingCard(Icons.Filled.Password, "PIN экрана блокировки BlissOS", "Пусто — без PIN. Телефон он не защищает") {
        Field(s.pin, { s.pin = it.filter(Char::isDigit).take(8) }, "Цифры", Modifier.fillMaxWidth())
    }
    LinkCard(activity, Icons.Filled.Fingerprint, "Способы входа в телефон", Settings.ACTION_SECURITY_SETTINGS)
    LinkCard(activity, Icons.Filled.Sync, "Аккаунты и синхронизация", Settings.ACTION_SYNC_SETTINGS)
}

@Composable
private fun TimePage(app: BlissApp, activity: Activity) {
    SettingCard(Icons.Filled.Schedule, "Формат часов") { Toggle("24 часа", app.settings.clock24) { app.settings.clock24 = it } }
    LinkCard(activity, Icons.Filled.CalendarMonth, "Дата, время и часовой пояс", Settings.ACTION_DATE_SETTINGS)
    LinkCard(activity, Icons.Filled.Language, "Язык и регион", Settings.ACTION_LOCALE_SETTINGS)
}

@Composable
private fun GamesPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    val installed = remember(app.resumeTick) { Winlator.installed(activity) }
    SettingCard(Icons.Filled.Speed, "Счётчик FPS", "Кадры интерфейса BlissOS") { Toggle("Показывать", s.fpsCounter) { s.fpsCounter = it } }
    SettingCard(Icons.Filled.SportsEsports, "Winlator Cmod", installed?.let { "Установлен: $it" } ?: "Не установлен — нажмите, чтобы скачать",
        onClick = { Controls.android(activity, Intent.ACTION_VIEW, Winlator.RELEASES) })
    SettingCard(Icons.Filled.Inventory, "Номер контейнера") { Choice((1..6).toList(), s.containerId, { "$it" }) { s.containerId = it } }
    SettingCard(Icons.Filled.Storage, "Диски", "D: — Download. Остальные как в контейнере: F=/storage/emulated/0/Games") {
        Field(s.winlatorDrives, { s.winlatorDrives = it }, "F=/storage/emulated/0/Games", Modifier.fillMaxWidth().heightIn(min = 70.dp), single = false)
    }
    SettingCard(Icons.Filled.Tune, "Библиотека и пресеты", onClick = { app.openSystem("GAMES") })
}

@Composable
private fun AccessPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    SettingCard(Icons.Filled.FormatSize, "Размер текста", "${(s.textScale * 100).roundToInt()}%") {
        Choice(listOf(1f, 1.25f, 1.5f, 1.75f, 2.25f), s.textScale, { "${(it * 100).roundToInt()}%" }) { s.textScale = it }
    }
    SettingCard(Icons.Filled.FilterBAndW, "Цветовые фильтры") { Choice(ColorFilterMode.entries, s.colorFilter, { it.title }) { s.colorFilter = it } }
    LinkCard(activity, Icons.Filled.Accessibility, "Экранный диктор, лупа, звук, жесты", Settings.ACTION_ACCESSIBILITY_SETTINGS)
    LinkCard(activity, Icons.Filled.ClosedCaption, "Субтитры", Settings.ACTION_CAPTIONING_SETTINGS)
}

@Composable
private fun PrivacyPage(app: BlissApp, activity: Activity) {
    var log by remember { mutableStateOf(false) }
    LinkCard(activity, Icons.Filled.LocationOn, "Геолокация", Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    LinkCard(activity, Icons.Filled.PrivacyTip, "Разрешения и конфиденциальность", Settings.ACTION_PRIVACY_SETTINGS)
    SettingCard(Icons.Filled.FolderOpen, "Доступ BlissOS к файлам", onClick = { Device.requestAllFiles(activity) })
    SettingCard(Icons.Filled.Description, "Журнал диагностики", onClick = { log = !log }) {
        if (log) Text(app.library.log.ifEmpty { "Пусто" }, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun UpdatePage(app: BlissApp, activity: Activity) {
    SettingCard(Icons.Filled.Update, "BlissOS 0.3", "Новые сборки лежат в твоём репозитории, в Actions")
    SettingCard(Icons.Filled.OpenInNew, "Открыть сборки на GitHub", onClick = {
        Controls.android(activity, Intent.ACTION_VIEW, "https://github.com/tamirlanmarkaba1-beep/BlissOS/actions")
    })
    SettingCard(Icons.Filled.RestartAlt, "Перезапустить оболочку", onClick = { restartShell(activity) })
    LinkCard(activity, Icons.Filled.SystemUpdate, "Обновление Android", "android.settings.SYSTEM_UPDATE_SETTINGS")
    SettingCard(Icons.Filled.Code, "Открытые компоненты", "Backdrop (Apache-2.0), Winlator Cmod (MIT), Unbounded (OFL)")
}

@Composable
private fun ExplorerPage(app: BlissApp) {
    val s = app.settings
    SettingCard(Icons.Filled.Folder, "Проводник") {
        Toggle("Скрытые файлы", s.showHidden) { s.showHidden = it }
        Toggle("Расширения имён файлов", s.showExtensions) { s.showExtensions = it }
        Toggle("Значки вместо списка", s.gridFiles) { s.gridFiles = it }
    }
    SettingCard(Icons.Filled.Delete, "Корзина", onClick = { app.openSystem("TRASH") })
}
