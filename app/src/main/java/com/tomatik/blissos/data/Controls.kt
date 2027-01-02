package com.tomatik.blissos.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.zip.ZipInputStream

/** Настоящие функции телефона, доступные обычному приложению. */
object Controls {
    /** Системная страница Android: Wi-Fi, звук и прочее обычное приложение переключить само не может. */
    fun android(context: Context, action: String, data: String? = null) {
        runCatching {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (data != null) intent.data = Uri.parse(data)
            context.startActivity(intent)
        }.onFailure {
            runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    private fun audio(context: Context) = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    fun volume(context: Context): Float = audio(context).let {
        it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }
    fun setVolume(context: Context, value: Float) {
        runCatching {
            val a = audio(context)
            a.setStreamVolume(AudioManager.STREAM_MUSIC, (value * a.getStreamMaxVolume(AudioManager.STREAM_MUSIC) + .5f).toInt(), 0)
        }
    }

    fun battery(context: Context): Pair<Int, Boolean> {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 0 to false
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        return level to (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
    }

    fun torch(context: Context, on: Boolean): Boolean = runCatching {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.first { manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        manager.setTorchMode(id, on)
    }.isSuccess

    /** Занято и всего, ГБ. */
    fun storage(): Pair<Float, Float> {
        val stat = StatFs(Environment.getDataDirectory().path)
        return (stat.totalBytes - stat.availableBytes) / 1e9f to stat.totalBytes / 1e9f
    }
}

/** Корзина: файл переносится в скрытую папку, рядом хранится прежний путь. */
object Trash {
    var full by mutableStateOf(false)
        private set

    private fun dir() = File(Environment.getExternalStorageDirectory(), ".bliss_trash").apply { mkdirs() }

    fun put(file: File): Boolean {
        val target = File(dir(), "${System.currentTimeMillis()}_${file.name}")
        if (!file.renameTo(target)) return false
        File(target.path + ".origin").writeText(file.absolutePath)
        full = true
        return true
    }

    fun list(): List<Pair<File, String>> = dir().listFiles().orEmpty()
        .filter { !it.name.endsWith(".origin") }
        .map { it to (File(it.path + ".origin").takeIf(File::exists)?.readText() ?: it.name) }
        .also { full = it.isNotEmpty() }

    fun restore(item: File, origin: String): Boolean {
        val target = File(origin)
        if (target.exists()) return false
        target.parentFile?.mkdirs()
        val ok = item.renameTo(target)
        if (ok) File(item.path + ".origin").delete()
        list()
        return ok
    }

    fun empty() {
        dir().listFiles()?.forEach { it.deleteRecursively() }
        full = false
    }
}

/** Пользовательский набор значков: PNG/ICO из ZIP-архива, выбранного на телефоне. */
class IconPack(private val context: Context, private val builtInEnabled: () -> Boolean) {
    /** Значки, вшитые в APK одним архивом assets/icons.zip; распаковываются при первом запуске. */
    private val base = File(context.filesDir, "builtin_icons")
    private val builtIn: List<String> = unpack()

    private fun unpack(): List<String> {
        runCatching {
            if (!base.exists()) {
                val temp = File(context.filesDir, "builtin_icons.tmp").apply { deleteRecursively(); mkdirs() }
                ZipInputStream(context.assets.open("icons.zip")).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory) File(temp, entry.name.substringAfterLast('/')).outputStream().use { zip.copyTo(it) }
                    }
                }
                temp.renameTo(base)
            }
        }
        return base.list().orEmpty().toList()
    }
    private val defaults = mapOf(
        "COMPUTER" to "Computer.png", "FILES" to "Folder.png", "BROWSER" to "Network.png", "SETTINGS" to "Settings.png",
        "GAMES" to "Folder Games.png", "TASKS" to "Tasks.png", "EXE" to "exe.png", "NOTE" to "Notes.png", "FOLDER" to "Folder.png",
    )
    private val dir = File(context.filesDir, "icons").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("icons", Context.MODE_PRIVATE)
    private val cache = HashMap<String, ImageBitmap?>()
    val names = mutableStateListOf<String>().apply { addAll(allNames()) }
    private val assigned = mutableStateListOf<Pair<String, String>>().apply {
        addAll(prefs.all.map { it.key to it.value.toString() })
    }

    private fun allNames() = (builtIn + dir.list().orEmpty()).distinct().sorted()

    /** Импортированный файл с тем же именем заменяет вшитый. */
    private fun decode(name: String): ImageBitmap? = runCatching {
        val file = File(dir, name).takeIf { it.exists() } ?: File(base, name)
        BitmapFactory.decodeFile(file.path)?.asImageBitmap()
    }.getOrNull()

    fun import(uri: Uri): Int {
        var count = 0
        context.contentResolver.openInputStream(uri)?.use { input ->
            val zip = ZipInputStream(input)
            while (count < 600) {
                val entry = zip.nextEntry ?: break
                // Берём только имя файла: пути из архива не используются
                val name = entry.name.substringAfterLast('/').replace(Regex("[^\\p{L}\\p{N} ._-]"), "_")
                if (entry.isDirectory || !(name.endsWith(".png", true) || name.endsWith(".ico", true))) continue
                val buffer = ByteArray(1_048_576)
                var size = 0
                while (size < buffer.size) {
                    val n = zip.read(buffer, size, buffer.size - size)
                    if (n < 0) break
                    size += n
                }
                if (size == buffer.size) continue
                File(dir, name).writeBytes(buffer.copyOf(size))
                count++
            }
        }
        cache.clear()
        names.clear()
        names.addAll(allNames())
        return count
    }

    fun bitmap(name: String): ImageBitmap? = cache.getOrPut(name) { decode(name) }

    /** Сначала выбранный пользователем, затем стандартный значок набора. */
    fun iconFor(ref: String): ImageBitmap? {
        assigned.firstOrNull { it.first == ref }?.let { return bitmap(it.second) }
        if (!builtInEnabled()) return null
        val name = if (ref == "TRASH") (if (Trash.full) "Trash Full.png" else "Trash Empty.png") else defaults[ref]
        return name?.let(::bitmap)
    }

    /** Значок набора по имени файла, если набор включён. */
    fun named(name: String): ImageBitmap? = if (builtInEnabled()) bitmap("$name.png") else null

    fun assign(ref: String, name: String?) {
        assigned.removeAll { it.first == ref }
        if (name != null) assigned.add(ref to name)
        prefs.edit().apply { if (name == null) remove(ref) else putString(ref, name) }.apply()
    }
}
