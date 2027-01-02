package com.tomatik.blissos.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.data.ColorFilterMode
import com.tomatik.blissos.theme.LocalBliss
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun timeText(date: Date, h24: Boolean, seconds: Boolean = false): String =
    SimpleDateFormat((if (h24) "HH:mm" else "h:mm") + (if (seconds) ":ss" else "") + (if (h24) "" else " a"), Locale.getDefault()).format(date)

@Composable
fun rememberNow(): Date {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    return now
}

/** Эффекты поверх всей оболочки: фильтры, блокировка, ночной свет, счётчик кадров. */
@Composable
fun SystemLayer(app: BlissApp, content: @Composable () -> Unit) {
    val s = app.settings
    val filter = when (s.colorFilter) {
        ColorFilterMode.NONE -> null
        ColorFilterMode.GRAY -> ColorMatrix().apply { setToSaturation(0f) }
        ColorFilterMode.INVERT -> ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))
    }
    Box(Modifier.fillMaxSize().drawWithContent {
        if (filter == null) drawContent() else drawIntoCanvas {
            it.saveLayer(Rect(Offset.Zero, size), Paint().apply { colorFilter = ColorFilter.colorMatrix(filter) })
            drawContent()
            it.restore()
        }
    }) {
        content()
        if (app.locked) LockScreen(app)
        if (s.fpsCounter) Fps(Modifier.align(Alignment.TopEnd))
        NightLight(app)
    }
}

@Composable
private fun NightLight(app: BlissApp) {
    val s = app.settings
    val now = rememberNow()
    val hour = Calendar.getInstance().apply { time = now }.get(Calendar.HOUR_OF_DAY)
    val scheduled = s.nightSchedule && if (s.nightFrom <= s.nightTo) hour in s.nightFrom until s.nightTo else hour >= s.nightFrom || hour < s.nightTo
    // Без pointerInput: касания проходят насквозь
    if (s.nightLight || scheduled) Box(Modifier.fillMaxSize().background(Color(0xFFFF8A00).copy(alpha = .05f + .3f * s.nightStrength)))
}

@Composable
private fun Fps(modifier: Modifier) {
    var fps by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        var frames = 0
        var start = 0L
        while (true) withFrameNanos { t ->
            if (start == 0L) start = t
            frames++
            if (t - start >= 1_000_000_000L) { fps = frames; frames = 0; start = t }
        }
    }
    Text("$fps FPS", modifier.safeDrawingPadding().background(Color.Black.copy(alpha = .6f)).padding(6.dp), color = Color.Green, style = MaterialTheme.typography.labelSmall)
}

/** Экран-заставка лаунчера. Это не защита телефона: блокировку Android он не заменяет. */
@Composable
private fun LockScreen(app: BlissApp) {
    val now = rememberNow()
    var entry by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        LocalBliss.current.wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = .7f) }
        Column(Modifier.align(Alignment.TopCenter).padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeText(now, app.settings.clock24), color = Color.White, style = MaterialTheme.typography.displayLarge)
            Text(SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now), color = Color.White)
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(app.settings.userName, color = Color.White)
            if (asking) {
                Text("•".repeat(entry.length).ifEmpty { "Введите PIN" }, color = Color.White)
                listOf("123", "456", "789", "⌫0").forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            FilledTonalButton({
                                entry = if (c == '⌫') entry.dropLast(1) else entry + c
                                if (entry == app.settings.pin) app.locked = false
                                else if (entry.length >= app.settings.pin.length) entry = ""
                            }) { Text("$c") }
                        }
                    }
                }
            } else Button({ if (app.settings.pin.isEmpty()) app.locked = false else asking = true }) { Text("Войти") }
        }
    }
}
