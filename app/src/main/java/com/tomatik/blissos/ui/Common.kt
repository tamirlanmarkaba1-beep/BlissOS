package com.tomatik.blissos.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import com.tomatik.blissos.theme.LocalBackdrop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.DesktopItem
import com.tomatik.blissos.data.ItemType

fun systemIcon(ref: String): ImageVector = when (ref) {
    "COMPUTER" -> Icons.Filled.Computer
    "EXE" -> Icons.Filled.SportsEsports
    "FOLDER" -> Icons.Filled.Folder
    "BROWSER" -> Icons.Filled.Language
    "FILES" -> Icons.Filled.Folder
    "GAMES" -> Icons.Filled.SportsEsports
    "TASKS" -> Icons.Filled.Memory
    "TRASH" -> Icons.Filled.Delete
    else -> Icons.Filled.Settings
}

@Composable
fun Tile(icon: ImageVector, size: Dp = 44.dp, color: Color = MaterialTheme.colorScheme.primaryContainer) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 3)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * .58f), tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

fun windowRef(kind: String) = when (kind) { "EXE" -> "GAMES"; "FOLDER", "NOTE" -> "FILES"; else -> kind }

/** Системный значок: из пользовательского набора, если назначен. */
@Composable
fun SystemTile(app: BlissApp, ref: String, size: Dp = 44.dp) {
    val custom = app.icons.iconFor(ref)
    if (custom != null) Image(custom, ref, Modifier.size(size)) else Tile(systemIcon(ref), size)
}

/** key: "package/class" | "exe:<id>" | "sys:<REF>" */
@Composable
fun KeyIcon(app: BlissApp, key: String, size: Dp = 36.dp) {
    when {
        key.startsWith("exe:") -> SystemTile(app, "EXE", size)
        key.startsWith("sys:") -> SystemTile(app, key.removePrefix("sys:"), size)
        else -> app.apps.firstOrNull { it.key == key }?.let { Image(it.icon, it.label, Modifier.size(size)) }
            ?: Tile(Icons.Filled.Android, size)
    }
}

fun keyLabel(app: BlissApp, key: String): String = when {
    key.startsWith("exe:") -> app.library.games.firstOrNull { it.id == key.removePrefix("exe:") }?.name ?: "exe"
    key.startsWith("sys:") -> when (key.removePrefix("sys:")) {
        "BROWSER" -> "Браузер"; "FILES" -> "Файлы"; "GAMES" -> "Игры"; "TASKS" -> "Задачи"; "TRASH" -> "Корзина"; else -> "Настройки"
    }
    else -> app.apps.firstOrNull { it.key == key }?.label ?: key.substringBefore('/')
}

fun openKey(app: BlissApp, key: String) = when {
    key.startsWith("exe:") -> app.runExe(key.removePrefix("exe:"))
    key.startsWith("sys:") -> app.openSystem(key.removePrefix("sys:"))
    else -> app.launch(key)
}

@Composable
fun ItemIcon(app: BlissApp, item: DesktopItem, size: Dp = 44.dp) {
    when (item.type) {
        ItemType.APP -> KeyIcon(app, item.ref, size)
        ItemType.SYSTEM -> SystemTile(app, if (item.title == "Этот компьютер") "COMPUTER" else item.ref, size)
        ItemType.EXE -> SystemTile(app, "EXE", size)
        ItemType.FOLDER -> SystemTile(app, "FOLDER", size)
        ItemType.NOTE -> app.icons.iconFor("NOTE")?.let { Image(it, null, Modifier.size(size)) }
            ?: Tile(Icons.Filled.StickyNote2, size, Color(0xFFFFE082))
        ItemType.CLOCK -> Tile(Icons.Filled.Schedule, size)
    }
}

@Composable
fun MenuRow(text: String, onClick: () -> Unit, icon: @Composable () -> Unit = {}, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        trailing()
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, single: Boolean = true, onSubmit: () -> Unit = {}) {
    val color = LocalContentColor.current
    BasicTextField(
        value, onChange,
        modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = .1f)).padding(horizontal = 12.dp, vertical = 9.dp),
        singleLine = single,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = color),
        cursorBrush = SolidColor(color),
        keyboardOptions = if (single) KeyboardOptions(imeAction = ImeAction.Go) else KeyboardOptions.Default,
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, color = color.copy(alpha = .55f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                inner()
            }
        },
    )
}

/** Диалог — отдельное окно Android: заново задаём масштаб и отключаем преломление. */
@Composable
fun BlissDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    Dialog(onDismiss) {
        CompositionLocalProvider(LocalDensity provides density, LocalBackdrop provides null, content = content)
    }
}

/** Поле поиска без собственной подложки. */
@Composable
fun SearchInput(app: BlissApp, hint: String, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    BasicTextField(
        app.query, { app.query = it; app.startOpen = true },
        modifier.padding(horizontal = 8.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium.copy(color = color),
        cursorBrush = SolidColor(color),
        decorationBox = { inner ->
            Box {
                if (app.query.isEmpty()) Text(hint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                inner()
            }
        },
    )
}
