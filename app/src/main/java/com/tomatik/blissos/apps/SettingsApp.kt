package com.tomatik.blissos.apps

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import com.tomatik.blissos.theme.LocalBliss
import com.tomatik.blissos.ui.Field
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

private enum class Page(val title: String, val icon: ImageVector) {
    SYSTEM("Система", Icons.Filled.Computer),
    PERSONAL("Персонализация", Icons.Filled.Brush),
    GAMES("Игры", Icons.Filled.SportsEsports),
    APPS("Приложения", Icons.Filled.Apps),
    ABOUT("О системе", Icons.Filled.Info),
}

/** Как в Параметрах Windows: слева разделы, справа карточки. На узком окне — сначала список. */
@Composable
fun SettingsApp(app: BlissApp, activity: Activity) {
    var page by remember { mutableStateOf<Page?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 500.dp
        val current = page ?: if (wide) Page.SYSTEM else null
        Row(Modifier.fillMaxSize()) {
            if (wide || current == null) {
                Column((if (wide) Modifier.width(190.dp) else Modifier.fillMaxWidth()).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp)) {
                    Page.entries.forEach { p ->
                        val selected = p == current
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .background(if (selected) LocalContentColor.current.copy(alpha = .1f) else Color.Transparent)
                                .clickable { page = p }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Синяя метка выбранного раздела
                            Box(Modifier.size(3.dp, 16.dp).background(if (selected) LocalBliss.current.accent else Color.Transparent))
                            Icon(p.icon, null, Modifier.padding(horizontal = 10.dp).size(20.dp))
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
                            Page.SYSTEM -> SystemPage(app, activity)
                            Page.PERSONAL -> PersonalPage(app, activity)
                            Page.GAMES -> GamesPage(app, activity)
                            Page.APPS -> AppsPage(app, activity)
                            Page.ABOUT -> AboutPage(app)
                        }
                    }
                }
            }
        }
    }
}

/** Карточка настройки в стиле Windows 11. */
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

@Composable
private fun SystemPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    // Применяем после отпускания, чтобы окно не прыгало под пальцем
    var scale by remember(s.scale) { mutableStateOf(s.scale) }
    SettingCard(Icons.Filled.ZoomIn, "Масштаб", "${(scale * 100).roundToInt()}%") {
        Slider(scale, { scale = (it * 20).roundToInt() / 20f }, valueRange = .7f..1.5f, onValueChangeFinished = { s.scale = scale })
        Choice(listOf(.75f, .85f, 1f, 1.15f, 1.3f), s.scale, { "${(it * 100).roundToInt()}%" }) { s.scale = it }
    }
    SettingCard(Icons.Filled.ScreenRotation, "Ориентация экрана") {
        Choice(OrientationMode.entries, s.orientation, { it.title }) { s.orientation = it }
    }
}

@Composable
private fun PersonalPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            s.wallpaper = uri.toString()
        }
    }
    SettingCard(Icons.Filled.Wallpaper, "Фон", "Фото или видео (видео играет без звука)") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ picker.launch(arrayOf("image/*", "video/*")) }) { Text("Фото / видео") }
            OutlinedButton({ s.wallpaper = "" }) { Text("Синий") }
            OutlinedButton({ s.wallpaper = "gradient" }) { Text("Градиент") }
            OutlinedButton({ s.wallpaper = "system" }) { Text("Системные") }
        }
    }
    SettingCard(Icons.Filled.Palette, "Тема") {
        Choice(ThemeKind.entries, s.theme, { it.title }) { s.theme = it }
        Toggle("Тёмный режим", s.darkMode) { s.darkMode = it }
        Toggle("Чёрный фон окон (AMOLED)", s.blackMode) { s.blackMode = it }
        Toggle("Красить чернила в акцент", s.accentInk) { s.accentInk = it }
    }
    SettingCard(Icons.Filled.ColorLens, "Цвет акцента", "RGB или авто по обоям") { AccentPicker(s) }
}

@Composable
private fun AccentPicker(s: SettingsStore) {
    val current = Color(if (s.accent != 0) s.accent else LocalBliss.current.accent.toArgb())
    val rgb = current.toArgb() and 0xFFFFFF
    var hex by remember(rgb) { mutableStateOf("%06X".format(rgb)) }
    fun set(value: Int) { s.accent = 0xFF000000.toInt() or value }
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
private fun GamesPage(app: BlissApp, activity: Activity) {
    val s = app.settings
    val installed = remember(app.resumeTick) { Winlator.installed(activity) }
    SettingCard(
        Icons.Filled.SportsEsports, "Winlator Cmod",
        installed?.let { "Установлен: $it" } ?: "Не установлен — нажмите, чтобы скачать с GitHub",
        onClick = { runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Winlator.RELEASES))) } },
    )
    SettingCard(Icons.Filled.Inventory, "Номер контейнера", "Контейнер, созданный в Winlator") {
        Choice((1..6).toList(), s.containerId, { "$it" }) { s.containerId = it }
    }
    SettingCard(Icons.Filled.Storage, "Диски", "D: — это Download. Другие добавьте так же, как в контейнере: F=/storage/emulated/0/Games") {
        Field(s.winlatorDrives, { s.winlatorDrives = it }, "F=/storage/emulated/0/Games", Modifier.fillMaxWidth().heightIn(min = 70.dp), single = false)
    }
    SettingCard(Icons.Filled.Tune, "Библиотека и пресеты", onClick = { app.openSystem("GAMES") })
}

@Composable
private fun AppsPage(app: BlissApp, activity: Activity) {
    SettingCard(Icons.Filled.Home, "Главный экран по умолчанию", "Сделать BlissOS лаунчером", onClick = { Device.requestDefaultLauncher(activity) })
    SettingCard(Icons.Filled.FolderOpen, "Доступ к файлам", onClick = { Device.requestAllFiles(activity) })
}

@Composable
private fun AboutPage(app: BlissApp) {
    var log by remember { mutableStateOf(false) }
    SettingCard(Icons.Filled.Info, "BlissOS 0.2", "Android ${Build.VERSION.RELEASE} · ${Build.MODEL}")
    SettingCard(Icons.Filled.Code, "Открытые компоненты", "Backdrop (Apache-2.0), Winlator Cmod (MIT), Unbounded (OFL)")
    SettingCard(Icons.Filled.Description, "Журнал", onClick = { log = !log }) {
        if (log) Text(app.library.log.ifEmpty { "Пусто" }, style = MaterialTheme.typography.labelSmall)
    }
}
