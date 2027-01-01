package com.tomatik.blissos.apps

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.*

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

@Composable
private fun Header(text: String) = Text(text, Modifier.padding(top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium)

@Composable
fun SettingsApp(app: BlissApp, activity: Activity) {
    val s = app.settings
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            s.wallpaper = uri.toString()
        }
    }
    var showLog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Header("Тема")
        Choice(ThemeKind.entries, s.theme, { it.title }) { s.theme = it }
        Toggle("Тёмный режим", s.darkMode) { s.darkMode = it }
        Toggle("Чёрный фон (AMOLED)", s.blackMode) { s.blackMode = it }
        Text("Акцент и цвет чернил")
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(s.accent == 0, { s.accent = 0 }, { Text("Авто") })
            listOf(0xFF256BED, 0xFF00BFA5, 0xFFE5484D, 0xFF8E4EC6, 0xFFF5A524).forEach { value ->
                val argb = value.toInt()
                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(argb))
                    .border(if (s.accent == argb) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    .clickable { s.accent = argb })
            }
        }
        Header("Обои")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ picker.launch(arrayOf("image/*")) }) { Text("Выбрать") }
            OutlinedButton({ s.wallpaper = "" }) { Text("Встроенные") }
            OutlinedButton({ s.wallpaper = "system" }) { Text("Системные") }
        }
        Header("Ориентация экрана")
        Choice(OrientationMode.entries, s.orientation, { it.title }) { s.orientation = it }
        Header("Система")
        Button({ Device.requestDefaultLauncher(activity) }) { Text("Сделать BlissOS главным экраном") }
        OutlinedButton({ Device.requestAllFiles(activity) }) { Text("Доступ к файлам") }
        Header("Пресеты .exe")
        Text("Настройки каждой игры — в окне «Игры и .exe».")
        OutlinedButton({ app.openSystem("GAMES") }) { Text("Открыть библиотеку") }
        Header("Рантайм")
        val missing = app.runtime.missing(true)
        Text(missing?.second ?: "Box64 и Wine найдены", style = MaterialTheme.typography.bodySmall)
        Header("Логи")
        Row {
            TextButton({ showLog = !showLog }) { Text(if (showLog) "Скрыть" else "Показать") }
        }
        if (showLog) Text(app.library.log.ifEmpty { "Пусто" }, style = MaterialTheme.typography.bodySmall)
    }
}
