package com.tomatik.blissos.theme

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tomatik.blissos.R
import com.tomatik.blissos.data.SettingsStore
import com.tomatik.blissos.data.ThemeKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val DefaultSeed = Color(0xFF256BED)

/** Unbounded — вариативный; глифы, которых в нём нет, Android сам берёт из системного шрифта. */
@OptIn(ExperimentalTextApi::class)
val Unbounded = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.unbounded, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    }
)

/** Unbounded широкий, поэтому кегли уменьшены относительно Material. */
private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.u() = copy(fontFamily = Unbounded, fontSize = fontSize * 0.84f, letterSpacing = 0.sp)
    return Typography(
        displayLarge = base.displayLarge.u(), displayMedium = base.displayMedium.u(), displaySmall = base.displaySmall.u(),
        headlineLarge = base.headlineLarge.u(), headlineMedium = base.headlineMedium.u(), headlineSmall = base.headlineSmall.u(),
        titleLarge = base.titleLarge.u(), titleMedium = base.titleMedium.u(), titleSmall = base.titleSmall.u(),
        bodyLarge = base.bodyLarge.u(), bodyMedium = base.bodyMedium.u(), bodySmall = base.bodySmall.u(),
        labelLarge = base.labelLarge.u(), labelMedium = base.labelMedium.u(), labelSmall = base.labelSmall.u(),
    )
}

data class BlissStyle(
    val kind: ThemeKind,
    val accent: Color,
    /** Цвет «чернил» — производный от акцента/обоев, не фиксированный чёрный. */
    val ink: Color,
    val onInk: Color,
    val corner: Int,
    val wallpaper: ImageBitmap?,
    val blurred: ImageBitmap?,
) {
    fun <T> motion(): AnimationSpec<T> = when (kind) {
        ThemeKind.GOOEY -> spring(dampingRatio = .55f, stiffness = Spring.StiffnessLow)
        ThemeKind.MATERIAL -> spring(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow)
        ThemeKind.GLASS -> spring(dampingRatio = .72f, stiffness = 260f)
    }
}

val LocalBliss = staticCompositionLocalOf<BlissStyle> { error("BlissTheme не подключена") }

fun dominantColor(bitmap: Bitmap): Color {
    val small = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
    val pixels = IntArray(48 * 48)
    small.getPixels(pixels, 0, 48, 0, 0, 48, 48)
    val weights = FloatArray(24)
    val sums = Array(24) { FloatArray(3) }
    val hsv = FloatArray(3)
    for (p in pixels) {
        android.graphics.Color.colorToHSV(p, hsv)
        val w = hsv[1] * hsv[2]
        if (w < .08f) continue
        val bin = (hsv[0] / 15f).toInt().coerceIn(0, 23)
        weights[bin] += w
        sums[bin][0] += android.graphics.Color.red(p) * w
        sums[bin][1] += android.graphics.Color.green(p) * w
        sums[bin][2] += android.graphics.Color.blue(p) * w
    }
    val best = weights.indices.maxByOrNull { weights[it] }!!
    if (weights[best] == 0f) return DefaultSeed
    val n = weights[best]
    return Color((sums[best][0] / n).toInt(), (sums[best][1] / n).toInt(), (sums[best][2] / n).toInt())
}

private fun tone(c: Color, saturation: Float, value: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * saturation).coerceIn(0f, 1f), value)))
}

fun builtInWallpaper(seed: Color, dark: Boolean): Bitmap {
    val w = 1280
    val h = 1280
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
        tone(seed, 1f, if (dark) .32f else .95f).toArgb(), tone(seed, .8f, if (dark) .08f else .7f).toArgb(), Shader.TileMode.CLAMP)
    canvas.drawPaint(paint)
    fun glow(x: Float, y: Float, r: Float, c: Color) {
        paint.shader = RadialGradient(x, y, r, c.toArgb(), c.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, r, paint)
    }
    glow(w * .25f, h * .3f, w * .5f, seed.copy(alpha = .75f))
    glow(w * .82f, h * .7f, w * .45f, tone(seed, .5f, 1f).copy(alpha = .45f))
    return bitmap
}

/** Размытие: уменьшаем и трижды проходим box blur — работает на любом API. */
fun blur(source: Bitmap): Bitmap {
    val w = 160
    val h = (160f * source.height / source.width).toInt().coerceAtLeast(1)
    val out = Bitmap.createScaledBitmap(source, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
    var src = IntArray(w * h)
    out.getPixels(src, 0, w, 0, 0, w, h)
    var dst = IntArray(w * h)
    val r = 5
    repeat(6) { pass ->
        val horizontal = pass % 2 == 0
        for (y in 0 until h) for (x in 0 until w) {
            var red = 0
            var green = 0
            var blue = 0
            for (d in -r..r) {
                val p = if (horizontal) src[y * w + (x + d).coerceIn(0, w - 1)] else src[(y + d).coerceIn(0, h - 1) * w + x]
                red += p shr 16 and 255
                green += p shr 8 and 255
                blue += p and 255
            }
            val n = 2 * r + 1
            dst[y * w + x] = (255 shl 24) or (red / n shl 16) or (green / n shl 8) or (blue / n)
        }
        val t = src; src = dst; dst = t
    }
    out.setPixels(src, 0, w, 0, 0, w, h)
    return out
}

private fun decodeWallpaper(context: Context, uri: String): Bitmap? = runCatching {
    val parsed = Uri.parse(uri)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, options) }
}.getOrNull()

private class Wallpaper(val image: ImageBitmap?, val blurred: ImageBitmap?, val seed: Color)

private fun systemSeed(context: Context): Color {
    if (Build.VERSION.SDK_INT >= 27) {
        val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        if (colors != null) return Color(colors.primaryColor.toArgb())
    }
    return DefaultSeed
}

private fun schemeFrom(seed: Color, dark: Boolean): ColorScheme =
    if (dark) darkColorScheme(
        primary = tone(seed, .55f, 1f), onPrimary = tone(seed, 1f, .18f),
        primaryContainer = tone(seed, .8f, .45f), onPrimaryContainer = tone(seed, .2f, 1f),
        secondaryContainer = tone(seed, .4f, .3f), onSecondaryContainer = tone(seed, .15f, .95f),
        background = tone(seed, .35f, .08f), surface = tone(seed, .3f, .11f),
        surfaceVariant = tone(seed, .3f, .2f), onSurface = Color(0xFFF1F0F7), onSurfaceVariant = tone(seed, .15f, .85f),
    ) else lightColorScheme(
        primary = tone(seed, 1f, .65f), onPrimary = Color.White,
        primaryContainer = tone(seed, .25f, 1f), onPrimaryContainer = tone(seed, 1f, .25f),
        secondaryContainer = tone(seed, .15f, .96f), onSecondaryContainer = tone(seed, .8f, .25f),
        background = tone(seed, .04f, .99f), surface = tone(seed, .05f, .98f),
        surfaceVariant = tone(seed, .1f, .93f), onSurface = Color(0xFF16161C), onSurfaceVariant = tone(seed, .4f, .35f),
    )

@Composable
fun BlissTheme(settings: SettingsStore, resumeTick: Int, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = settings.darkMode || isSystemInDarkTheme()
    val wallpaper by produceState(Wallpaper(null, null, DefaultSeed), settings.wallpaper, settings.accent, dark, resumeTick) {
        value = withContext(Dispatchers.Default) {
            if (settings.wallpaper == "system") {
                val seed = systemSeed(context)
                Wallpaper(null, blur(builtInWallpaper(seed, dark)).asImageBitmap(), seed)
            } else {
                val custom = settings.wallpaper.takeIf { it.isNotEmpty() }?.let { decodeWallpaper(context, it) }
                val bitmap = custom ?: builtInWallpaper(if (settings.accent != 0) Color(settings.accent) else DefaultSeed, dark)
                Wallpaper(bitmap.asImageBitmap(), blur(bitmap).asImageBitmap(), dominantColor(bitmap))
            }
        }
    }
    val accent = if (settings.accent != 0) Color(settings.accent) else wallpaper.seed
    var scheme = if (settings.theme == ThemeKind.MATERIAL && settings.accent == 0 && settings.wallpaper == "system" && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else schemeFrom(accent, dark)
    if (settings.blackMode && dark) scheme = scheme.copy(background = Color.Black, surface = Color(0xFF050506))

    val ink = if (dark) tone(accent, .85f, .28f) else lerp(accent, Color.Black, .15f)
    val style = BlissStyle(
        kind = settings.theme,
        accent = accent,
        ink = ink,
        onInk = if (ink.luminance() > .45f) Color.Black else Color.White,
        corner = when (settings.theme) { ThemeKind.GOOEY -> 24; ThemeKind.MATERIAL -> 20; ThemeKind.GLASS -> 26 },
        wallpaper = wallpaper.image,
        blurred = wallpaper.blurred,
    )
    CompositionLocalProvider(LocalBliss provides style) {
        MaterialTheme(colorScheme = scheme, typography = typography(), content = content)
    }
}
