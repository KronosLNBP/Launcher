package com.kronos.iconlauncher.icons

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable

object IconRenderer {

    fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val d = drawable.mutate()
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(bmp))
        return bmp
    }

    /**
     * Dibuja [drawable] en un bitmap de [size] px aplicando la [shape] si [applyShape] es true.
     * Los iconos adaptativos se recortan desde sus capas (fondo + primer plano) para que cualquier
     * forma quede bien. Los iconos antiguos (no adaptativos) se pueden poner sobre un fondo blanco.
     */
    fun render(
        drawable: Drawable,
        size: Int,
        shape: IconShape,
        applyShape: Boolean,
        legacyBackground: Boolean,
    ): Bitmap {
        if (!applyShape || shape == IconShape.ORIGINAL) return drawableToBitmap(drawable, size)

        val src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(src)
        val d = drawable.mutate()
        if (d is AdaptiveIconDrawable) {
            // Las capas adaptativas miden 108dp de los que se ven ~72dp: se amplían un 25% por lado.
            val inset = (size * 0.25f).toInt()
            val bounds = Rect(-inset, -inset, size + inset, size + inset)
            d.background?.let { it.bounds = bounds; it.draw(canvas) }
            d.foreground?.let { it.bounds = bounds; it.draw(canvas) }
        } else {
            if (legacyBackground) {
                canvas.drawColor(Color.WHITE)
                val pad = (size * 0.16f).toInt()
                d.setBounds(pad, pad, size - pad, size - pad)
            } else {
                d.setBounds(0, 0, size, size)
            }
            d.draw(canvas)
        }
        return applyMask(src, size, shape)
    }

    fun applyMask(src: Bitmap, size: Int, shape: IconShape): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            pathEffect = shape.pathEffect(size.toFloat())
        }
        Canvas(out).drawPath(shape.path(size.toFloat()), paint)
        return out
    }
}
