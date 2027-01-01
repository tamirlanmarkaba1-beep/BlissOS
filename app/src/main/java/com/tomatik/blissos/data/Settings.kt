package com.tomatik.blissos.data

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeKind(val title: String) { GOOEY("Чернила / Gooey"), MATERIAL("Материал Ю"), GLASS("Ликвид Гласс") }

enum class OrientationMode(val title: String, val flag: Int) {
    LANDSCAPE("Альбомный", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    PORTRAIT("Вертикальный", ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    AUTO("Автоповорот", ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR),
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private var _theme by mutableStateOf(enum(KEY_THEME, ThemeKind.GOOEY))
    private var _orientation by mutableStateOf(enum(KEY_ORIENTATION, OrientationMode.LANDSCAPE))
    private var _black by mutableStateOf(prefs.getBoolean("black", false))
    private var _dark by mutableStateOf(prefs.getBoolean("dark", true))
    private var _accent by mutableStateOf(prefs.getInt("accent", 0))
    private var _wallpaper by mutableStateOf(prefs.getString("wallpaper", "") ?: "")

    private var _scale by mutableStateOf(prefs.getFloat("scale", 1f))
    private var _accentInk by mutableStateOf(prefs.getBoolean("accentInk", false))
    private var _container by mutableStateOf(prefs.getInt("container", 1))
    private var _drives by mutableStateOf(prefs.getString("drives", "") ?: "")

    var scale: Float
        get() = _scale
        set(v) { _scale = v.coerceIn(.7f, 1.5f); prefs.edit().putFloat("scale", _scale).apply() }
    /** false — серые чернила, как на макете; true — из акцента. */
    var accentInk: Boolean
        get() = _accentInk
        set(v) { _accentInk = v; prefs.edit().putBoolean("accentInk", v).apply() }
    var containerId: Int
        get() = _container
        set(v) { _container = v.coerceAtLeast(1); prefs.edit().putInt("container", _container).apply() }
    var winlatorDrives: String
        get() = _drives
        set(v) { _drives = v; prefs.edit().putString("drives", v).apply() }

    var theme: ThemeKind
        get() = _theme
        set(v) { _theme = v; prefs.edit().putString(KEY_THEME, v.name).apply() }
    var orientation: OrientationMode
        get() = _orientation
        set(v) { _orientation = v; prefs.edit().putString(KEY_ORIENTATION, v.name).apply() }
    var blackMode: Boolean
        get() = _black
        set(v) { _black = v; prefs.edit().putBoolean("black", v).apply() }
    var darkMode: Boolean
        get() = _dark
        set(v) { _dark = v; prefs.edit().putBoolean("dark", v).apply() }
    /** 0 — авто (из обоев), иначе ARGB. */
    var accent: Int
        get() = _accent
        set(v) { _accent = v; prefs.edit().putInt("accent", v).apply() }
    /** "" — синие как на макете, "gradient" — градиент, "system" — системные, иначе content:// URI. */
    var wallpaper: String
        get() = _wallpaper
        set(v) { _wallpaper = v; prefs.edit().putString("wallpaper", v).apply() }

    private inline fun <reified T : Enum<T>> enum(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_ORIENTATION = "orientation"
    }
}
