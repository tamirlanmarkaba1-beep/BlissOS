package com.tomatik.blissos.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.tomatik.blissos.exe.ExeEntry
import com.tomatik.blissos.exe.ExeProfile
import com.tomatik.blissos.exe.WinlatorShortcut
import java.io.File

/** Коды диагностики BlissOS. */
object LaunchError {
    const val PREFLIGHT = -103
    const val NO_WINLATOR = -110
    const val NOT_ON_DRIVE = -111
    const val START_FAILED = -112
}

data class LaunchResult(val code: Int, val message: String)

/** Передаёт игру в установленный Winlator: там Wine, Box64, DXVK, X-сервер и тач-управление. */
object Winlator {
    const val RELEASES = "https://github.com/coffincolors/winlator/releases"
    private const val ACTIVITY = "com.winlator.cmod.XServerDisplayActivity"
    private val PACKAGES = listOf("com.winlator.cmod", "com.ludashi.benchmark")

    fun installed(context: Context): String? = PACKAGES.firstOrNull { pkg ->
        runCatching { context.packageManager.getActivityInfo(ComponentName(pkg, ACTIVITY), 0).exported }.getOrDefault(false)
    }

    fun launch(context: Context, game: ExeEntry, profile: ExeProfile, settings: SettingsStore): LaunchResult {
        val pkg = installed(context) ?: return LaunchResult(LaunchError.NO_WINLATOR,
            "Не установлен Winlator Cmod. Скачайте APK: $RELEASES, откройте его и создайте контейнер.")
        val windows = WinlatorShortcut.windowsPath(game.path, WinlatorShortcut.drives(settings.winlatorDrives))
            ?: return LaunchResult(LaunchError.NOT_ON_DRIVE,
                "Папка игры не видна Winlator. Перенесите игру в Download или добавьте диск в Настройки → Игры.")
        return runCatching {
            val dir = File(WinlatorShortcut.DOWNLOADS, "BlissOS").apply { mkdirs() }
            val file = File(dir, game.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "_") + ".desktop")
            file.writeText(WinlatorShortcut.content(game.name, windows, settings.containerId, profile))
            context.startActivity(
                Intent().setComponent(ComponentName(pkg, ACTIVITY))
                    .putExtra("shortcut_path", file.absolutePath)
                    .putExtra("container_id", settings.containerId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
            LaunchResult(0, "Передано в Winlator: $windows")
        }.getOrElse { LaunchResult(LaunchError.START_FAILED, "Не удалось запустить: ${it.message}") }
    }
}
