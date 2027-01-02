package com.tomatik.blissos.ui

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.tomatik.blissos.BlissApp
import com.tomatik.blissos.apps.WindowContent
import com.tomatik.blissos.data.ShellKind
import com.tomatik.blissos.theme.LocalBackdrop
import com.tomatik.blissos.window.WindowHost

@Composable
fun isPortrait(): Boolean = LocalConfiguration.current.let { it.screenHeightDp > it.screenWidthDp }

/**
 * Два слоя для стекла: окна преломляют обои, а капсула и «Пуск» — обои вместе с окнами.
 * Панель никогда не находится внутри слоя, который преломляет.
 */
@Composable
fun Shell(app: BlissApp, activity: Activity) {
    val wallpaperLayer = rememberLayerBackdrop()
    val screenLayer = rememberLayerBackdrop()
    val eleven = app.shell == ShellKind.ELEVEN
    val dockSpace = if (eleven) (if (app.settings.taskbarAutoHide) 14.dp else 52.dp) else if (isPortrait()) 108.dp else 76.dp
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(screenLayer)) {
                Box(Modifier.fillMaxSize().layerBackdrop(wallpaperLayer)) { WallpaperView(app) }
                CompositionLocalProvider(LocalBackdrop provides wallpaperLayer) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = dockSpace)) {
                        Desktop(app)
                        WindowHost(app.wm, { app.dockCenter }) { window -> WindowContent(app, activity, window) }
                    }
                }
            }
            CompositionLocalProvider(LocalBackdrop provides screenLayer) {
                Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                    if (eleven) {
                        Taskbar(app, activity, Modifier.align(Alignment.BottomCenter))
                        if (app.startOpen) StartMenu11(app, activity)
                    } else {
                        CapsuleDock(app, Modifier.align(Alignment.BottomCenter))
                        // Поверх капсулы: перемычка «Пуска» стекает на кнопку
                        if (app.startOpen) StartMenu(app, activity)
                    }
                    Flyouts(app, activity, dockSpace)
                }
            }
        }
    }
}
