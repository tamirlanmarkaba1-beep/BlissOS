package com.tomatik.blissos.window

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class WindowKind { BROWSER, FILES, SETTINGS, TASKS, GAMES, EXE, NOTE, FOLDER }

/** Все значения в dp рабочей области (без капсулы). */
data class Bounds(val x: Float, val y: Float, val w: Float, val h: Float)

/** Живое содержимое окна: переживает сворачивание и поворот, освобождается только при закрытии. */
interface WindowSession { fun dispose() }

class BlissWindow(val id: Long, val kind: WindowKind, val arg: String?, title: String, bounds: Bounds) {
    var title by mutableStateOf(title)
    /** Обычные (не развёрнутые) координаты — к ним окно возвращается. */
    var bounds by mutableStateOf(bounds)
    var minimized by mutableStateOf(false)
    var maximized by mutableStateOf(false)
    var z by mutableStateOf(0L)
    var session: WindowSession? = null
}

class WindowManagerState {
    private val list = mutableStateListOf<BlissWindow>()
    /** Порядок стабилен (порядок открытия); z-order задаётся полем z. */
    val windows: List<BlissWindow> get() = list
    private var nextId = 1L
    private var topZ = 0L
    var areaW by mutableStateOf(800f)
        private set
    var areaH by mutableStateOf(360f)
        private set

    val focused: BlissWindow? get() = list.filter { !it.minimized }.maxByOrNull { it.z }

    fun open(kind: WindowKind, title: String, arg: String? = null): BlissWindow {
        list.firstOrNull { it.kind == kind && it.arg == arg }?.let { restore(it.id); return it }
        val shift = (list.size % 6) * 24f
        val w = (areaW * .68f).coerceAtLeast(MIN_W)
        val h = (areaH * .82f).coerceAtLeast(MIN_H)
        val window = BlissWindow(nextId++, kind, arg, title, clamp(Bounds((areaW - w) / 2 + shift, 8f + shift, w, h)))
        // На узком вертикальном экране новое окно сразу разворачивается
        window.maximized = areaW < 560f
        window.z = ++topZ
        list.add(window)
        return window
    }

    private fun find(id: Long) = list.firstOrNull { it.id == id }

    fun focus(id: Long) {
        val w = find(id) ?: return
        if (w.z != topZ) w.z = ++topZ
    }

    fun minimize(id: Long) { find(id)?.minimized = true }

    fun restore(id: Long) {
        find(id)?.let { it.minimized = false; focus(id) }
    }

    /** Клик по окну в панели задач, как в Windows. */
    fun toggleFromTaskbar(id: Long) {
        val w = find(id) ?: return
        if (!w.minimized && focused?.id == id) minimize(id) else restore(id)
    }

    fun toggleMaximize(id: Long) {
        find(id)?.let { it.maximized = !it.maximized; focus(id) }
    }

    fun close(id: Long) {
        val w = find(id) ?: return
        w.session?.dispose()
        w.session = null
        list.remove(w)
    }

    fun closeAll() { list.map { it.id }.forEach(::close) }

    fun showDesktop() { list.forEach { it.minimized = true } }

    /** Фактический прямоугольник на экране. */
    fun visibleBounds(w: BlissWindow): Bounds =
        if (w.maximized) Bounds(0f, 0f, areaW, areaH) else clamp(w.bounds)

    fun moveBy(id: Long, dx: Float, dy: Float) {
        val w = find(id) ?: return
        if (w.maximized) return
        val b = clamp(w.bounds)
        w.bounds = clamp(b.copy(x = b.x + dx, y = b.y + dy))
    }

    /** left/top/right/bottom — какие края тянут; противоположные остаются на месте. */
    fun resize(id: Long, dx: Float, dy: Float, left: Boolean, top: Boolean, right: Boolean, bottom: Boolean) {
        val w = find(id) ?: return
        if (w.maximized) return
        val b = clamp(w.bounds)
        var x1 = b.x
        var y1 = b.y
        var x2 = b.x + b.w
        var y2 = b.y + b.h
        if (left) x1 = (x1 + dx).coerceIn(0f, maxOf(0f, x2 - MIN_W))
        if (top) y1 = (y1 + dy).coerceIn(0f, maxOf(0f, y2 - MIN_H))
        if (right) x2 = (x2 + dx).coerceIn(x1 + MIN_W, maxOf(x1 + MIN_W, areaW))
        if (bottom) y2 = (y2 + dy).coerceIn(y1 + MIN_H, maxOf(y1 + MIN_H, areaH))
        w.bounds = Bounds(x1, y1, x2 - x1, y2 - y1)
    }

    /** Поворот экрана: сохранённые координаты не портим, поджимаем только при отображении. */
    fun setArea(width: Float, height: Float) {
        if (width > 0 && height > 0) { areaW = width; areaH = height }
    }

    private fun clamp(b: Bounds): Bounds {
        val w = b.w.coerceIn(minOf(MIN_W, areaW), areaW)
        val h = b.h.coerceIn(minOf(MIN_H, areaH), areaH)
        return Bounds(b.x.coerceIn(0f, areaW - w), b.y.coerceIn(0f, areaH - h), w, h)
    }

    companion object {
        const val MIN_W = 260f
        const val MIN_H = 180f
    }
}
