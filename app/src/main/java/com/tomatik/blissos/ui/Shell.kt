package com.tomatik.blissos.ui

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.apps.WindowContent
import com.tomatik.blissos.theme.LocalBliss
import com.tomatik.blissos.window.WindowHost

/** Обои → рабочий стол → окна → меню «Пуск» → капсула. */
@Composable
fun Shell(app: BlissApp, activity: Activity) {
    val style = LocalBliss.current
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize()) {
            if (app.settings.wallpaper != "system") {
                style.wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                // Рабочая область заканчивается над капсулой
                Box(Modifier.fillMaxSize().padding(bottom = 76.dp)) {
                    Desktop(app)
                    WindowHost(app.wm, { app.dockCenter }) { window -> WindowContent(app, activity, window) }
                }
                if (app.startOpen) StartMenu(app, activity, Modifier.align(Alignment.BottomCenter))
                CapsuleDock(app, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}
