package com.monova.launcher.engine

import android.graphics.*
import androidx.core.graphics.ColorUtils
import com.monova.engine.ThemeApplier
import com.monova.engine.ThemePackage
import kotlin.math.cos
import kotlin.math.sin

/** Draws a theme wallpaper procedurally (gradient + optional art). No bitmap assets, fully offline. */
object WallpaperRenderer {
    private fun c(h: String) = ThemeApplier.parseColor(h).toInt()

    fun render(t: ThemePackage, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val cols = t.wallpaper.colors.map { c(it) }.let { if (it.size == 1) listOf(it[0], it[0]) else it }.toIntArray()
        val a = Math.toRadians(t.wallpaper.angle.toDouble())
        val dx = (cos(a) * w / 2).toFloat(); val dy = (sin(a) * h / 2).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(w / 2f - dx, h / 2f - dy, w / 2f + dx, h / 2f + dy, cols, null, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        when (t.wallpaper.art) {
            "ridge" -> ridge(cv, t, w, h)
            "orb" -> orb(cv, t, w, h)
            "lines" -> lines(cv, t, w, h)
        }
        return bmp
    }

    private fun ridge(cv: Canvas, t: ThemePackage, w: Int, h: Int) {
        val seed = t.id.hashCode() % 1000
        val base = c(t.palette.primary); val bg = c(t.wallpaper.colors.last())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val layers = listOf(0.52f to 0.30f, 0.64f to 0.50f, 0.78f to 0.75f)
        layers.forEachIndexed { li, (y0, mix) ->
            val path = Path(); path.moveTo(0f, h.toFloat()); path.lineTo(0f, h * y0)
            val steps = 60
            for (i in 0..steps) {
                val x = w * i / steps.toFloat()
                val n = sin((i + seed) * 0.37 + li * 2.1) * 0.5 + sin((i + seed) * 0.91 + li) * 0.3 + sin((i + seed) * 0.13) * 0.9
                path.lineTo(x, h * y0 + (n * h * 0.045f).toFloat())
            }
            path.lineTo(w.toFloat(), h.toFloat()); path.close()
            p.color = ColorUtils.blendARGB(bg, base, mix * 0.55f); cv.drawPath(path, p)
        }
    }
    private fun orb(cv: Canvas, t: ThemePackage, w: Int, h: Int) {
        val acc = c(t.palette.accent); val pri = c(t.palette.primary)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(w / 2f, h * 0.38f, w * 0.55f, ColorUtils.setAlphaComponent(acc, 150), ColorUtils.setAlphaComponent(acc, 0), Shader.TileMode.CLAMP)
        cv.drawCircle(w / 2f, h * 0.38f, w * 0.55f, p)
        p.shader = null; p.color = ColorUtils.setAlphaComponent(pri, 235)
        cv.drawCircle(w / 2f, h * 0.38f, w * 0.10f, p)
    }
    private fun lines(cv: Canvas, t: ThemePackage, w: Int, h: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(c(t.palette.text), 22); strokeWidth = 2f }
        var x = -h.toFloat()
        while (x < w) { cv.drawLine(x, h.toFloat(), x + h * 0.6f, 0f, p); x += w / 22f }
    }
}
