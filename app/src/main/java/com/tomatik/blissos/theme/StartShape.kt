package com.tomatik.blissos.theme

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path

/**
 * Контур из макета: панель «Пуск» + чернильная перемычка, обхватывающая кнопку.
 * menu и button — в одних координатах; r — скругление панели, pad — запас вокруг кнопки.
 */
fun startShape(menu: Rect, button: Rect, r: Float, pad: Float): Path {
    val left = maxOf(menu.left, button.left - pad)
    val right = button.right + pad
    val bottom = button.bottom + pad
    val gap = (button.top - menu.bottom).coerceAtLeast(pad)
    val waist = button.width * .07f
    val flare = button.width * 2.8f
    val foot = button.width * .35f
    return Path().apply {
        moveTo(menu.left, menu.top + r)
        quadraticTo(menu.left, menu.top, menu.left + r, menu.top)
        lineTo(menu.right - r, menu.top)
        quadraticTo(menu.right, menu.top, menu.right, menu.top + r)
        lineTo(menu.right, menu.bottom - r)
        quadraticTo(menu.right, menu.bottom, menu.right - r, menu.bottom)
        // Плавный наплыв справа от кнопки
        lineTo(minOf(right + flare, menu.right - r), menu.bottom)
        cubicTo(right + flare * .5f, menu.bottom + gap * .15f, right + waist, menu.bottom + gap * .05f, right - waist * .3f, menu.bottom + gap * .75f)
        cubicTo(right - waist, button.top, right, button.center.y, right, bottom - foot)
        quadraticTo(right, bottom, right - foot, bottom)
        lineTo(left + foot, bottom)
        quadraticTo(left, bottom, left, bottom - foot)
        // Левая сторона с «талией»
        cubicTo(left, button.center.y, left + waist * 2, button.top, left + waist, menu.bottom + gap * .6f)
        cubicTo(left, menu.bottom - r * .2f, menu.left, menu.bottom - r * .3f, menu.left, menu.bottom - r)
        close()
    }
}
