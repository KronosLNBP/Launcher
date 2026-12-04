package com.kronos.iconlauncher.icons

import android.graphics.CornerPathEffect
import android.graphics.Path
import android.graphics.PathEffect
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Formas (máscaras) que se pueden aplicar a los iconos. */
enum class IconShape(val label: String) {
    ORIGINAL("Original"),
    CIRCLE("Círculo"),
    SQUIRCLE("Squircle"),
    ROUNDED_SQUARE("Redondeado"),
    SQUARE("Cuadrado"),
    TEARDROP("Lágrima"),
    ARCH("Arco"),
    HEXAGON("Hexágono");

    /** Contorno de la forma dentro de un cuadrado de [size] x [size]. */
    fun path(size: Float): Path {
        val p = Path()
        val half = size / 2f
        when (this) {
            ORIGINAL, SQUARE -> p.addRect(0f, 0f, size, size, Path.Direction.CW)
            CIRCLE -> p.addCircle(half, half, half, Path.Direction.CW)
            ROUNDED_SQUARE -> p.addRoundRect(RectF(0f, 0f, size, size), size * 0.22f, size * 0.22f, Path.Direction.CW)
            SQUIRCLE -> {
                val n = 4.0
                val steps = 120
                for (i in 0..steps) {
                    val t = 2 * Math.PI * i / steps
                    val c = cos(t)
                    val s = sin(t)
                    val x = half + half * sign(c) * abs(c).pow(2.0 / n)
                    val y = half + half * sign(s) * abs(s).pow(2.0 / n)
                    if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
                }
                p.close()
            }
            TEARDROP -> {
                val r = half
                val small = size * 0.12f
                // Esquinas: sup-izq, sup-der, inf-der, inf-izq
                p.addRoundRect(
                    RectF(0f, 0f, size, size),
                    floatArrayOf(r, r, r, r, small, small, r, r),
                    Path.Direction.CW,
                )
            }
            ARCH -> {
                val r = half
                val small = size * 0.14f
                p.addRoundRect(
                    RectF(0f, 0f, size, size),
                    floatArrayOf(r, r, r, r, small, small, small, small),
                    Path.Direction.CW,
                )
            }
            HEXAGON -> {
                for (i in 0 until 6) {
                    val a = Math.toRadians(60.0 * i - 90.0)
                    val x = (half + half * cos(a)).toFloat()
                    val y = (half + half * sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
        }
        return p
    }

    /** Efecto para suavizar esquinas en formas poligonales. */
    fun pathEffect(size: Float): PathEffect? = when (this) {
        HEXAGON -> CornerPathEffect(size * 0.12f)
        else -> null
    }
}
