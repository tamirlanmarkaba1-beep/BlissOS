package com.tomatik.blissos

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.tomatik.blissos.data.Device
import com.tomatik.blissos.theme.BlissTheme
import com.tomatik.blissos.ui.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Главный экран (HOME). Ориентация применяется сразу; configChanges не даёт пересоздавать Activity. */
class LauncherActivity : ComponentActivity() {
    private val app get() = application as BlissApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = app.settings.orientation.flag
        enableEdgeToEdge()
        setContent {
            val orientation = app.settings.orientation
            LaunchedEffect(orientation) { requestedOrientation = orientation.flag }
            LaunchedEffect(app.settings.wallpaper) {
                if (app.settings.wallpaper == "system") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            }
            // Лаунчер не закрывается кнопкой «Назад»
            BackHandler {
                if (app.startOpen) app.startOpen = false
                else app.wm.focused?.let { app.wm.minimize(it.id) }
            }
            // Масштаб интерфейса из настроек
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density * app.settings.scale, base.fontScale)) {
                BlissTheme(app.settings, app.resumeTick) { Shell(app, this@LauncherActivity) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.visible = true
    }

    override fun onStop() {
        app.visible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        app.resumeTick++
        // Список приложений обновляется после установки/удаления
        kotlinx.coroutines.MainScope().launch {
            app.apps = withContext(Dispatchers.Default) { Device.apps(applicationContext) }
        }
    }

    /** Повторное нажатие «Домой»: закрыть меню, затем показать рабочий стол. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) && hasWindowFocus()) {
            if (app.startOpen) app.startOpen = false else app.wm.showDesktop()
        }
    }
}
