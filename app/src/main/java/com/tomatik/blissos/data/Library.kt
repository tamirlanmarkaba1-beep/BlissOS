package com.tomatik.blissos.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tomatik.blissos.exe.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ItemType { APP, EXE, FOLDER, NOTE, CLOCK, SYSTEM }

/** ref: пакет/класс приложения, id exe, текст заметки или имя системного окна. */
data class DesktopItem(
    val id: String = UUID.randomUUID().toString(),
    val type: ItemType,
    val title: String,
    val ref: String = "",
    val col: Int = 0,
    val row: Int = 0,
    val parent: String = "",
)

private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

class Library(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    val desktop = mutableStateListOf<DesktopItem>()
    val games = mutableStateListOf<ExeEntry>()
    val bookmarks = mutableStateListOf<String>()
    val pinned = mutableStateListOf<String>()
    var log by mutableStateOf("")
        private set

    init {
        runCatching { load() }.onFailure { addLog("Не удалось прочитать библиотеку: ${it.message}") }
        if (!prefs.contains("desktop")) {
            listOf("FILES" to "Файлы", "BROWSER" to "Браузер", "GAMES" to "Игры .exe", "SETTINGS" to "Настройки")
                .forEachIndexed { i, (ref, t) -> desktop.add(DesktopItem(type = ItemType.SYSTEM, title = t, ref = ref, col = 0, row = i)) }
            desktop.add(DesktopItem(type = ItemType.CLOCK, title = "Часы", col = 1, row = 0))
            bookmarks.add("https://duckduckgo.com")
            save()
        }
    }

    fun addLog(line: String) { log = (log + line + "\n").takeLast(20_000) }

    fun add(item: DesktopItem) { desktop.add(item); save() }

    fun update(item: DesktopItem) {
        val i = desktop.indexOfFirst { it.id == item.id }
        if (i >= 0) desktop[i] = item
        save()
    }

    fun remove(id: String) {
        // Содержимое удаляемой папки возвращается на рабочий стол
        desktop.indices.forEach { if (desktop[it].parent == id) desktop[it] = desktop[it].copy(parent = "") }
        desktop.removeAll { it.id == id }
        save()
    }

    fun addExe(path: String): ExeEntry {
        games.firstOrNull { it.path == path }?.let { return it }
        val name = path.substringAfterLast('/').removeSuffix(".exe").removeSuffix(".EXE")
        val entry = ExeEntry(UUID.randomUUID().toString(), name, path)
        games.add(entry)
        save()
        return entry
    }

    fun updateExe(entry: ExeEntry) {
        val i = games.indexOfFirst { it.id == entry.id }
        if (i >= 0) games[i] = entry
        save()
    }

    fun removeExe(id: String) {
        games.removeAll { it.id == id }
        desktop.removeAll { it.type == ItemType.EXE && it.ref == id }
        save()
    }

    fun pin(key: String) { if (key !in pinned) { pinned.add(key); save() } }
    fun unpin(key: String) { pinned.remove(key); save() }
    fun movePinned(key: String, delta: Int) {
        val from = pinned.indexOf(key)
        val to = from + delta
        if (from >= 0 && to in pinned.indices) { pinned.add(to, pinned.removeAt(from)); save() }
    }

    fun save() {
        val items = JSONArray(desktop.map {
            JSONObject().put("id", it.id).put("type", it.type.name).put("title", it.title).put("ref", it.ref)
                .put("col", it.col).put("row", it.row).put("parent", it.parent)
        })
        val exe = JSONArray(games.map {
            val p = it.manual
            JSONObject().put("id", it.id).put("name", it.name).put("path", it.path).put("auto", it.autoConfigure)
                .put("renderer", p.renderer.name).put("driver", p.driver.name).put("res", p.resolution.name)
                .put("threads", p.cpuThreads).put("controls", p.controls.name).put("env", p.env)
                .put("overlay", JSONArray(p.overlay.map { b ->
                    JSONObject().put("l", b.label).put("k", b.key).put("x", b.x.toDouble()).put("y", b.y.toDouble())
                }))
        })
        prefs.edit().putString("desktop", items.toString()).putString("games", exe.toString())
            .putString("bookmarks", JSONArray(bookmarks.toList()).toString())
            .putString("pinned", JSONArray(pinned.toList()).toString()).apply()
    }

    private fun load() {
        JSONArray(prefs.getString("desktop", "[]")).objects().forEach {
            desktop.add(DesktopItem(it.getString("id"), ItemType.valueOf(it.getString("type")), it.getString("title"),
                it.getString("ref"), it.getInt("col"), it.getInt("row"), it.getString("parent")))
        }
        JSONArray(prefs.getString("games", "[]")).objects().forEach { o ->
            val overlay = o.getJSONArray("overlay").objects().map {
                OverlayButton(it.getString("l"), it.getString("k"), it.getDouble("x").toFloat(), it.getDouble("y").toFloat())
            }
            val profile = ExeProfile(Renderer.valueOf(o.getString("renderer")), GpuDriver.valueOf(o.getString("driver")),
                Resolution.valueOf(o.getString("res")), o.getInt("threads"), Controls.valueOf(o.getString("controls")),
                o.getString("env"), overlay)
            games.add(ExeEntry(o.getString("id"), o.getString("name"), o.getString("path"), o.getBoolean("auto"), profile))
        }
        fun strings(key: String) = JSONArray(prefs.getString(key, "[]")).let { a -> (0 until a.length()).map(a::getString) }
        bookmarks.addAll(strings("bookmarks"))
        pinned.addAll(strings("pinned"))
    }
}
