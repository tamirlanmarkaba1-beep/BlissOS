package com.tomatik.blissos.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import androidx.compose.runtime.mutableStateOf
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class ThemeKind(val title: String) { GOOEY("Чернила / Gooey"), MATERIAL("Материал Ю"), GLASS("Ликвид Гласс") }

enum class OrientationMode(val title: String, val flag: Int) {
    LANDSCAPE("Альбомный", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    PORTRAIT("Вертикальный", ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    AUTO("Автоповорот", ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR),
}

enum class ShellKind(val title: String) { BLISS("BlissOS"), ELEVEN("Оконный, в духе 11") }
enum class FillMode(val title: String) { FILL("Заполнение"), FIT("По размеру"), STRETCH("Растянуть"), TILE("Замостить"), CENTER("По центру") }
enum class ColorFilterMode(val title: String) { NONE("Нет"), GRAY("Оттенки серого"), INVERT("Инверсия") }

private class Pref<T : Any>(private val prefs: SharedPreferences, private val key: String, default: T) : ReadWriteProperty<Any?, T> {
    @Suppress("UNCHECKED_CAST")
    private val state = mutableStateOf((prefs.all[key] as? T) ?: default)
    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state.value = value
        prefs.edit().apply {
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Float -> putFloat(key, value)
                else -> putString(key, value.toString())
            }
        }.apply()
    }
}

private class EnumPref<T : Enum<T>>(private val prefs: SharedPreferences, private val key: String, values: List<T>, default: T) : ReadWriteProperty<Any?, T> {
    private val state = mutableStateOf(values.firstOrNull { it.name == prefs.getString(key, null) } ?: default)
    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state.value = value
        prefs.edit().putString(key, value.name).apply()
    }
}

/** Общие настройки обоих режимов. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private fun <T : Any> pref(key: String, default: T) = Pref(prefs, key, default)

    var shell by EnumPref(prefs, "shell", ShellKind.entries, ShellKind.BLISS)
    var theme by EnumPref(prefs, "theme", ThemeKind.entries, ThemeKind.GOOEY)
    var orientation by EnumPref(prefs, "orientation", OrientationMode.entries, OrientationMode.LANDSCAPE)
    var fill by EnumPref(prefs, "fill", FillMode.entries, FillMode.FILL)
    var colorFilter by EnumPref(prefs, "filter", ColorFilterMode.entries, ColorFilterMode.NONE)

    var darkMode by pref("dark", true)
    var blackMode by pref("black", false)
    /** 0 — авто (из обоев), иначе ARGB. */
    var accent by pref("accent", 0)
    var accentInk by pref("accentInk", false)
    var accentBars by pref("accentBars", false)
    var transparency by pref("transparency", true)

    /** "" — синие, "gradient", "color", "slideshow", "system" или content:// URI. */
    var wallpaper by pref("wallpaper", "")
    var solidColor by pref("solid", 0xFF1B4F9C.toInt())
    var slides by pref("slides", "")
    var slideMinutes by pref("slideMinutes", 5)
    var slideShuffle by pref("slideShuffle", false)
    var savedThemes by pref("savedThemes", "")

    var scale by pref("scale", 1f)
    var textScale by pref("textScale", 1f)

    var taskbarLeft by pref("taskbarLeft", false)
    var taskbarAutoHide by pref("taskbarAutoHide", false)
    var showSearch by pref("showSearch", true)
    var showTaskView by pref("showTaskView", true)
    var showWidgets by pref("showWidgets", true)
    var showRecent by pref("showRecent", true)
    var snap by pref("snap", true)

    var nightLight by pref("night", false)
    var nightStrength by pref("nightStrength", .5f)
    var nightSchedule by pref("nightSchedule", false)
    var nightFrom by pref("nightFrom", 21)
    var nightTo by pref("nightTo", 7)
    /** -1 — системная яркость. */
    var brightness by pref("brightness", -1f)

    /** Вшитые значки и в режиме BlissOS (в режиме 11 включены всегда). */
    var icons11 by pref("icons11", false)
    var userName by pref("userName", "Пользователь")
    var pin by pref("pin", "")
    var lockOnStart by pref("lockOnStart", false)
    var fpsCounter by pref("fps", false)
    var showHidden by pref("hidden", false)
    var showExtensions by pref("extensions", true)
    var gridFiles by pref("gridFiles", false)
    var clock24 by pref("clock24", true)
    /** Системные окна, открываемые при запуске: "FILES,BROWSER". */
    var startup by pref("startup", "")

    var containerId by pref("container", 1)
    var winlatorDrives by pref("drives", "")
}
