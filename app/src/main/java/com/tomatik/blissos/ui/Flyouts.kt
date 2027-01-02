package com.tomatik.blissos.ui

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.Flyout
import com.tomatik.blissos.data.Controls
import com.tomatik.blissos.theme.BlissPanel
import com.tomatik.blissos.theme.LocalBliss
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Быстрые настройки, календарь, виджеты и представление задач. */
@Composable
fun Flyouts(app: BlissApp, activity: Activity, bottom: androidx.compose.ui.unit.Dp) {
    if (app.flyout == Flyout.NONE) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { app.flyout = Flyout.NONE })
        val align = when (app.flyout) {
            Flyout.WIDGETS -> Alignment.BottomStart
            Flyout.TASKS -> Alignment.BottomCenter
            else -> Alignment.BottomEnd
        }
        val width = if (app.flyout == Flyout.TASKS) maxWidth else minOf(maxWidth, 360.dp)
        BlissPanel(Modifier.align(align).padding(start = 8.dp, end = 8.dp, bottom = bottom, top = 8.dp).width(width).heightIn(max = maxHeight - bottom - 8.dp)) {
            Column(
                Modifier.clickable(interactionSource = null, indication = null) {}.verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (app.flyout) {
                    Flyout.QUICK -> Quick(app, activity)
                    Flyout.CALENDAR -> CalendarPane(app)
                    Flyout.WIDGETS -> Widgets(app, activity)
                    Flyout.TASKS -> TaskView(app)
                    Flyout.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(96.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp, 46.dp).clip(RoundedCornerShape(8.dp))
                .background(if (on) LocalBliss.current.accent else LocalContentColor.current.copy(alpha = .1f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label) }
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Quick(app: BlissApp, activity: Activity) {
    val s = app.settings
    val wifi = if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickTile(Icons.Filled.Wifi, "Wi-Fi", false) { Controls.android(activity, wifi) }
        QuickTile(Icons.Filled.Bluetooth, "Bluetooth", false) { Controls.android(activity, Settings.ACTION_BLUETOOTH_SETTINGS) }
        QuickTile(Icons.Filled.AirplanemodeActive, "В самолёте", false) { Controls.android(activity, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }
        QuickTile(Icons.Filled.Nightlight, "Ночной свет", s.nightLight) { s.nightLight = !s.nightLight }
        QuickTile(Icons.Filled.FlashlightOn, "Фонарик", app.torch) { if (Controls.torch(activity, !app.torch)) app.torch = !app.torch }
        QuickTile(Icons.Filled.DarkMode, "Тёмный режим", s.darkMode) { s.darkMode = !s.darkMode }
    }
    var volume by remember { mutableStateOf(Controls.volume(activity)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.BrightnessMedium, "Яркость")
        Slider(if (s.brightness < 0) .5f else s.brightness, { s.brightness = it }, Modifier.weight(1f).padding(horizontal = 8.dp), valueRange = .02f..1f)
        TextButton({ s.brightness = -1f }) { Text("Авто") }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.VolumeUp, "Громкость")
        Slider(volume, { volume = it; Controls.setVolume(activity, it) }, Modifier.weight(1f).padding(horizontal = 8.dp))
    }
    val (level, charging) = Controls.battery(activity)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.BatteryFull, null)
        Text(" $level%" + if (charging) " · заряжается" else "", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        IconButton({ app.flyout = Flyout.CALENDAR }) { Icon(Icons.Filled.CalendarMonth, "Календарь") }
        IconButton({ app.openSystem("SETTINGS") }) { Icon(Icons.Filled.Settings, "Настройки") }
    }
}

@Composable
private fun CalendarPane(app: BlissApp) {
    var shift by remember { mutableStateOf(0) }
    val today = rememberNow()
    val month = Calendar.getInstance().apply { time = today; set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, shift) }
    val offset = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val now = Calendar.getInstance().apply { time = today }
    Text(timeText(today, app.settings.clock24, true), style = MaterialTheme.typography.headlineSmall)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(SimpleDateFormat("LLLL yyyy", Locale("ru")).format(month.time), Modifier.weight(1f))
        IconButton({ shift-- }) { Icon(Icons.Filled.KeyboardArrowUp, "Раньше") }
        IconButton({ shift++ }) { Icon(Icons.Filled.KeyboardArrowDown, "Позже") }
    }
    val cells = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс") + List(offset) { "" } + (1..days).map { "$it" }
    cells.chunked(7).forEach { week ->
        Row {
            repeat(7) { i ->
                val text = week.getOrElse(i) { "" }
                val isToday = shift == 0 && text == "${now.get(Calendar.DAY_OF_MONTH)}"
                Box(
                    Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (isToday) LocalBliss.current.accent else androidx.compose.ui.graphics.Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { Text(text, style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
    TextButton({ Controls.android(app, Settings.ACTION_DATE_SETTINGS) }) { Text("Дата и время Android") }
}

@Composable
private fun Widgets(app: BlissApp, activity: Activity) {
    val now = rememberNow()
    val memory = remember {
        ActivityManager.MemoryInfo().also { (activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
    }
    val (used, total) = remember { Controls.storage() }
    val (level, _) = Controls.battery(activity)
    @Composable
    fun widget(title: String, value: String, progress: Float) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(LocalContentColor.current.copy(alpha = .08f)).padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge)
            LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
        }
    }
    Text("Виджеты", style = MaterialTheme.typography.titleMedium)
    widget("Время", timeText(now, app.settings.clock24, true), now.seconds / 60f)
    widget("Память ОЗУ", "${(memory.totalMem - memory.availMem) / 1_048_576} / ${memory.totalMem / 1_048_576} МБ", 1f - memory.availMem.toFloat() / memory.totalMem)
    widget("Хранилище", "%.1f / %.1f ГБ".format(used, total), used / total)
    widget("Батарея", "$level%", level / 100f)
    app.library.desktop.filter { it.type == com.tomatik.blissos.data.ItemType.NOTE }.forEach { note ->
        MenuRow(note.ref.ifBlank { note.title }, { app.open(note) }, { Icon(Icons.Filled.StickyNote2, null) })
    }
    TextButton({ runCatching { activity.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)) } }) { Text("Открыть календарь") }
}

@Composable
private fun TaskView(app: BlissApp) {
    val wm = app.wm
    Text("Представление задач", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        wm.windows.filter { it.desktop == wm.current }.forEach { w ->
            Column(Modifier.size(160.dp, 100.dp).clip(RoundedCornerShape(8.dp)).background(LocalContentColor.current.copy(alpha = .1f))
                .clickable { wm.restore(w.id); app.flyout = Flyout.NONE }.padding(8.dp)) {
                Row { Text(w.title, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    Text("×", Modifier.clickable { wm.close(w.id) }.padding(horizontal = 6.dp)) }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SystemTile(app, windowRef(w.kind.name), 40.dp) }
            }
        }
        if (wm.windows.none { it.desktop == wm.current }) Text("На этом столе нет окон")
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(wm.desktops) { i ->
            InputChip(i == wm.current, { wm.switchDesktop(i) }, { Text("Стол ${i + 1}") }, trailingIcon = {
                if (wm.desktops > 1) Icon(Icons.Filled.Close, "Удалить стол", Modifier.size(16.dp).clickable { wm.removeDesktop(i) })
            })
        }
        AssistChip({ wm.addDesktop() }, { Text("+ Новый стол") })
    }
}
