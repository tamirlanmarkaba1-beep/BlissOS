package com.tomatik.blissos.exe

/**
 * Формат ярлыка Winlator Cmod (github.com/coffincolors/winlator, MIT):
 * ShortcutsFragment.java создаёт такие файлы, Shortcut.java их читает.
 */
object WinlatorShortcut {
    const val DOWNLOADS = "/storage/emulated/0/Download"
    private const val HOME = "/data/data/com.winlator.cmod/files/imagefs/home/xuser"

    /** extra — строки вида "F=/storage/emulated/0/Games". D: у Winlator по умолчанию — Download. */
    fun drives(extra: String): Map<Char, String> = buildMap {
        put('D', DOWNLOADS)
        extra.lineSequence().map { it.trim() }.filter { it.length > 3 && it[1] == '=' && it[0].isLetter() }
            .forEach { put(it[0].uppercaseChar(), it.substring(2).trimEnd('/')) }
    }

    /** Android-путь → путь внутри Wine или null, если папка не подключена диском. */
    fun windowsPath(path: String, drives: Map<Char, String>): String? {
        val real = path.replaceFirst("/sdcard/", "/storage/emulated/0/")
        val drive = drives.entries.filter { real.startsWith(it.value + "/") }.maxByOrNull { it.value.length } ?: return null
        return "${drive.key}:\\" + real.removePrefix(drive.value + "/").replace('/', '\\')
    }

    fun content(name: String, windowsPath: String, containerId: Int, profile: ExeProfile): String {
        // Winlator снимает экранирование в несколько проходов, поэтому разделитель — четыре обратные черты
        val escaped = windowsPath.replace("\\", "\\".repeat(4))
        val env = profile.env.lineSequence().map { it.trim() }
            .filter { !it.startsWith("#") && it.indexOf('=') > 0 && ' ' !in it }.joinToString(" ")
        return buildString {
            appendLine("[Desktop Entry]")
            appendLine("Name=$name")
            appendLine("Exec=env WINEPREFIX=\"$HOME/.wine\" wine $escaped")
            appendLine("Type=Application")
            appendLine()
            appendLine("[Extra Data]")
            appendLine("container_id=$containerId")
            appendLine("screenSize=${profile.resolution.w}x${profile.resolution.h}")
            appendLine("dxwrapper=${profile.renderer.wrapper}")
            appendLine("cpuList=" + (0 until profile.cpuThreads).joinToString(","))
            if (env.isNotEmpty()) appendLine("envVars=$env")
        }
    }
}
