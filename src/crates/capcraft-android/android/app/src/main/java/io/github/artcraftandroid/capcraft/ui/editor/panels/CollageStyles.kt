package io.github.artcraftandroid.capcraft.ui.editor.panels

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.RadialGradient
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Collage frames of Forge's own: each a way of placing the pictures (free boxes, turned or cut to a
 * shape) and a background drawn here in code - a film strip, prints on paper, hearts, confetti - for
 * any number of pictures. Nothing here is taken from another app's artwork.
 */
internal class CollageStyle(val id: String, val name: String)

internal val COLLAGE_STYLES = listOf(
    CollageStyle("", "Grid"),
    CollageStyle("pinboard", "Pinboard"),
    CollageStyle("comic", "Comic"),
    CollageStyle("neon", "Neon"),
    CollageStyle("scrapbook", "Scrapbook"),
    CollageStyle("bento", "Bento"),
    CollageStyle("stamps", "Stamps"),
    CollageStyle("film", "Film"),
    CollageStyle("prints", "Prints"),
    CollageStyle("love", "Love"),
    CollageStyle("shapes", "Shapes"),
    CollageStyle("party", "Party"),
    CollageStyle("floral", "Floral"),
    CollageStyle("classic", "Classic"),
)

/** A box in pixels, its turn in degrees and the shape its picture is cut to. */
private class Box(val x: Float, val y: Float, val w: Float, val h: Float, val rot: Float = 0f, val shape: String = "")

/** Rows and columns enough for [n], about as many across as down on a frame of [aspect]. */
private fun grid(n: Int, aspect: Float): Pair<Int, Int> {
    val cols = ceil(sqrt(n * aspect)).toInt().coerceIn(1, n)
    val rows = ceil(n / cols.toFloat()).toInt()
    return cols to rows
}

/** [n] boxes in rows inside `(x0, y0, w, h)`, each [fill] of its slot, the last row centred. */
private fun slots(n: Int, x0: Float, y0: Float, w: Float, h: Float, fill: Float, square: Boolean): List<Box> {
    val (cols, rows) = grid(n, w / h)
    val sw = w / cols
    val sh = h / rows
    return (0 until n).map { i ->
        val r = i / cols
        val inRow = if (r == rows - 1) n - r * cols else cols
        val c = i % cols
        val offset = (cols - inRow) * sw / 2
        var bw = sw * fill
        var bh = sh * fill
        if (square) { val s = minOf(bw, bh); bw = s; bh = s }
        Box(x0 + offset + c * sw + (sw - bw) / 2, y0 + r * sh + (sh - bh) / 2, bw, bh)
    }
}

/** Small turns for loose prints, one per picture in turn. */
private val TILTS = listOf(-5f, 4f, -2f, 6f, -4f, 3f, -6f, 2f, 5f)

/**
 * A bento box: one big tile at the top left (two thirds across, two rows down) and the rest in the
 * rows of three beside and under it, the last row's tiles shared out across it; a gap between all.
 */
private fun bento(n: Int, w: Float, h: Float, m: Float): List<Box> {
    val outer = m * 0.045f
    val g = m * 0.022f
    // x, y, width and height as fractions of the space inside the margin
    val rects: List<FloatArray> = when (n) {
        1 -> listOf(floatArrayOf(0f, 0f, 1f, 1f))
        2 -> listOf(floatArrayOf(0f, 0f, 0.62f, 1f), floatArrayOf(0.62f, 0f, 0.38f, 1f))
        3 -> listOf(floatArrayOf(0f, 0f, 0.6f, 1f), floatArrayOf(0.6f, 0f, 0.4f, 0.5f), floatArrayOf(0.6f, 0.5f, 0.4f, 0.5f))
        else -> {
            val free = generateSequence(0) { it + 1 }.map { (it % 3) to (it / 3) }.filter { (c, r) -> !(c < 2 && r < 2) }.take(n - 1).toList()
            val rows = free.last().second + 1
            val lastRow = free.filter { it.second == rows - 1 }
            listOf(floatArrayOf(0f, 0f, 2f / 3, 2f / rows)) + free.map { (c, r) ->
                if (r == rows - 1 && r >= 2) {
                    val k = lastRow.indexOf(c to r)
                    floatArrayOf(k / lastRow.size.toFloat(), r / rows.toFloat(), 1f / lastRow.size, 1f / rows)
                } else floatArrayOf(c / 3f, r / rows.toFloat(), 1f / 3, 1f / rows)
            }
        }
    }
    val iw = w - 2 * outer
    val ih = h - 2 * outer
    return rects.map { (x, y, bw, bh) -> Box(outer + x * iw + g / 2, outer + y * ih + g / 2, bw * iw - g, bh * ih - g, 0f, "soft") }
}

/** Where [style]'s [n] pictures go on a [w] x [h] frame. */
private fun boxes(style: String, n: Int, w: Float, h: Float): List<Box> {
    val m = minOf(w, h)
    return when (style) {
        // a strip down the middle (two for more than four), a frame per picture between the sprockets
        "film" -> {
            val strips = if (n > 4) 2 else 1
            val per = ceil(n / strips.toFloat()).toInt()
            val stripW = minOf(w * 0.8f / strips, h / per * 1.35f)
            val gap = (w - stripW * strips) / (strips + 1)
            (0 until n).map { i ->
                val s = i / per
                val k = i % per
                val sx = gap + s * (stripW + gap)
                val frameH = (h - m * 0.08f) / per
                Box(sx + stripW * 0.16f, m * 0.04f + k * frameH + frameH * 0.06f, stripW * 0.68f, frameH * 0.88f)
            }
        }
        // prints, a little turned each way
        "prints" -> slots(n, m * 0.08f, m * 0.08f, w - m * 0.16f, h - m * 0.16f, 0.78f, false).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h * 0.86f, if (i % 2 == 0) -5f + i else 4f - i * 0.5f)
        }
        "love" -> slots(n, m * 0.06f, m * 0.06f, w - m * 0.12f, h - m * 0.12f, 0.92f, true).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h, if (n > 1) (if (i % 2 == 0) -6f else 6f) else 0f, "heart")
        }
        "shapes" -> slots(n, m * 0.05f, m * 0.05f, w - m * 0.1f, h - m * 0.1f, 0.9f, true).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h, 0f, listOf("circle", "star", "round", "circle", "heart")[i % 5])
        }
        "party", "floral" -> slots(n, m * 0.1f, m * 0.1f, w - m * 0.2f, h - m * 0.2f, 0.86f, false).map {
            Box(it.x, it.y, it.w, it.h, 0f, "round")
        }
        // one big picture with wide white margins, the rest small beneath it
        "classic" -> {
            val pad = m * 0.08f
            if (n == 1) listOf(Box(pad, pad, w - 2 * pad, h - 2 * pad))
            else {
                val bigH = (h - 3 * pad) * 0.62f
                listOf(Box(pad, pad, w - 2 * pad, bigH)) +
                    slots(n - 1, pad, 2 * pad + bigH, w - 2 * pad, h - 3 * pad - bigH, 0.9f, false)
            }
        }
        // instant prints pinned up: room at the foot of each for the print's wide edge
        "pinboard" -> slots(n, m * 0.08f, m * 0.1f, w - m * 0.16f, h - m * 0.18f, 0.72f, false).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h * 0.84f, if (n > 1) TILTS[i % TILTS.size] else -2f)
        }
        "comic" -> slots(n, m * 0.05f, m * 0.05f, w - m * 0.1f, h - m * 0.1f, 0.9f, false).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h, if (n > 1) (if (i % 2 == 0) -1.5f else 1.5f) else 0f)
        }
        "neon" -> slots(n, m * 0.08f, m * 0.08f, w - m * 0.16f, h - m * 0.16f, 0.8f, false).map { Box(it.x, it.y, it.w, it.h, 0f, "soft") }
        "scrapbook" -> slots(n, m * 0.08f, m * 0.08f, w - m * 0.16f, h - m * 0.16f, 0.74f, false).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h, if (n > 1) TILTS[(i + 3) % TILTS.size] * 0.6f else 2f)
        }
        "bento" -> bento(n, w, h, m)
        "stamps" -> slots(n, m * 0.1f, m * 0.1f, w - m * 0.2f, h - m * 0.2f, 0.72f, false).mapIndexed { i, b ->
            Box(b.x, b.y, b.w, b.h, if (n > 1) TILTS[(i + 5) % TILTS.size] * 0.5f else 0f)
        }
        else -> emptyList()
    }
}

/** A rectangle with a torn edge: its sides wander by up to [amp] every [step]. */
private fun ragged(l: Float, t: Float, r: Float, b: Float, step: Float, amp: Float, rnd: Random): Path {
    val p = Path()
    p.moveTo(l, t)
    fun side(x0: Float, y0: Float, x1: Float, y1: Float, nx: Float, ny: Float) {
        val k = (hypot(x1 - x0, y1 - y0) / step).toInt().coerceAtLeast(1)
        for (i in 1..k) {
            val f = i / k.toFloat()
            val j = if (i == k) 0f else (rnd.nextFloat() - 0.5f) * 2 * amp
            p.lineTo(x0 + (x1 - x0) * f + nx * j, y0 + (y1 - y0) * f + ny * j)
        }
    }
    side(l, t, r, t, 0f, 1f)
    side(r, t, r, b, 1f, 0f)
    side(r, b, l, b, 0f, 1f)
    side(l, b, l, t, 1f, 0f)
    p.close()
    return p
}

/** [style]'s cells for [n] pictures on a [w] x [h] frame, in fractions of the frame. */
internal fun styleCells(style: String, n: Int, w: Int, h: Int): List<Cell> =
    boxes(style, n, w.toFloat(), h.toFloat()).map { Cell(it.x / w, it.y / h, it.w / w, it.h / h, it.rot, it.shape) }

private fun paint(color: Int, style: Paint.Style = Paint.Style.FILL, width: Float = 0f) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.style = style; strokeWidth = width }

/** A heart of width [s] centred on `(cx, cy)`. */
private fun heart(cx: Float, cy: Float, s: Float): Path = Path().apply {
    for (k in 0..60) {
        val t = k / 60.0 * 2 * Math.PI
        val x = 16 * sin(t) * sin(t) * sin(t)
        val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
        val px = cx + (x / 34 * s).toFloat()
        val py = cy - (y / 34 * s).toFloat()
        if (k == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

/** Draws [b]'s rectangle (or rounded one) on [c], turned as it is. */
private fun Canvas.boxed(b: Box, grow: Float, radius: Float, p: Paint) {
    save()
    rotate(b.rot, b.x + b.w / 2, b.y + b.h / 2)
    drawRoundRect(RectF(b.x - grow, b.y - grow, b.x + b.w + grow, b.y + b.h + grow), radius, radius, p)
    restore()
}

/** How many frame backgrounds a project keeps: each is a whole frame, so they are not kept for good. */
private const val KEPT_BACKGROUNDS = 24

/**
 * Draws [style]'s background for [n] pictures on a [w] x [h] frame into a PNG in [dir], and gives its
 * path. The same drawing for the same style, count and size is kept and reused.
 */
internal fun styleBackground(style: String, n: Int, w: Int, h: Int, media: File): String {
    // a folder of their own: the media folder holds the user's imports, under their own names
    val dir = File(media, "collage-frames").apply { mkdirs() }
    val file = File(dir, "$style-$n-${w}x$h.png")
    // in use again: newest, so the clean-up below keeps it
    if (file.exists()) return file.absolutePath.also { file.setLastModified(System.currentTimeMillis()) }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    drawStyleBackground(Canvas(bmp), style, n, w, h)
    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    // the newest few kept, enough for undo to find the ones it goes back to; the rest go
    dir.listFiles { f -> f.name.endsWith(".png") }
        ?.sortedByDescending { it.lastModified() }
        ?.drop(KEPT_BACKGROUNDS)
        ?.forEach { it.delete() }
    return file.absolutePath
}

/** Draws [style]'s background for [n] pictures on a [w] x [h] canvas [c]: for the frame, and small for its preview. */
internal fun drawStyleBackground(c: Canvas, style: String, n: Int, w: Int, h: Int) {
    val fw = w.toFloat()
    val fh = h.toFloat()
    val m = minOf(fw, fh)
    val rnd = Random(n * 31 + style.hashCode())
    val bs = boxes(style, n, fw, fh)
    when (style) {
        "film" -> {
            c.drawColor(0xFF1C1C1E.toInt())
            val strips = if (n > 4) 2 else 1
            val per = ceil(n / strips.toFloat()).toInt()
            val stripW = minOf(fw * 0.8f / strips, fh / per * 1.35f)
            val gap = (fw - stripW * strips) / (strips + 1)
            val hole = paint(0xFFE9E4DA.toInt())
            for (s in 0 until strips) {
                val sx = gap + s * (stripW + gap)
                c.drawRect(sx, 0f, sx + stripW, fh, paint(0xFF050505.toInt()))
                // sprocket holes down both edges
                val hw = stripW * 0.07f
                val hh = hw * 1.3f
                var y = hh
                while (y < fh - hh) {
                    for (hx in listOf(sx + stripW * 0.045f, sx + stripW * 0.955f - hw)) c.drawRoundRect(RectF(hx, y, hx + hw, y + hh), hw * 0.25f, hw * 0.25f, hole)
                    y += hh * 2.1f
                }
            }
        }
        "prints" -> {
            c.drawColor(0xFFEFE6D8.toInt())
            val shadow = paint(0x33000000)
            val white = paint(0xFFFFFFFF.toInt())
            bs.forEach { b ->
                val grow = m * 0.018f
                c.boxed(Box(b.x + m * 0.008f, b.y + m * 0.012f, b.w, b.h, b.rot), grow, 2f, shadow)
                // a print's border, wider at the foot
                c.save()
                c.rotate(b.rot, b.x + b.w / 2, b.y + b.h / 2)
                c.drawRect(b.x - grow, b.y - grow, b.x + b.w + grow, b.y + b.h + grow * 4.5f, white)
                c.restore()
            }
        }
        "love" -> {
            val g = paint(0xFF000000.toInt())
            g.shader = LinearGradient(0f, 0f, 0f, fh, 0xFFFFD6E0.toInt(), 0xFFFF8FAB.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, g)
            val doodle = paint(0xAAFFFFFF.toInt(), Paint.Style.STROKE, m * 0.006f)
            repeat(26) { c.drawPath(heart(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * (0.03f + rnd.nextFloat() * 0.05f)), doodle) }
        }
        "shapes" -> {
            val g = paint(0xFF000000.toInt())
            g.shader = LinearGradient(0f, 0f, fw, fh, 0xFF8EC5FC.toInt(), 0xFFE0C3FC.toInt(), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, fw, fh, g)
            val blob = paint(0x33FFFFFF)
            repeat(9) { c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * (0.05f + rnd.nextFloat() * 0.12f), blob) }
        }
        "party" -> {
            c.drawColor(0xFFFFF4D6.toInt())
            // gold stripes across the corner, and confetti
            val stripe = paint(0x44E0A526)
            var x = -fh
            while (x < fw) {
                c.drawPath(Path().apply { moveTo(x, fh); lineTo(x + m * 0.05f, fh); lineTo(x + fh + m * 0.05f, 0f); lineTo(x + fh, 0f); close() }, stripe)
                x += m * 0.12f
            }
            val colours = listOf(0xFFFF5D8F, 0xFF4CC9F0, 0xFFFFC300, 0xFF7B2FF7, 0xFF2EC4B6).map { it.toInt() }
            repeat(90) { c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * (0.004f + rnd.nextFloat() * 0.008f), paint(colours[it % colours.size])) }
            val gold = paint(0xFFD4A017.toInt(), Paint.Style.STROKE, m * 0.012f)
            bs.forEach { b -> c.boxed(b, m * 0.012f, minOf(b.w, b.h) * 0.14f, gold) }
        }
        "floral" -> {
            c.drawColor(0xFFEAF6EF.toInt())
            val leaf = paint(0x5578B48C)
            val dot = paint(0x88F4A6A6.toInt())
            repeat(30) {
                val cx = rnd.nextFloat() * fw
                val cy = rnd.nextFloat() * fh
                c.save()
                c.rotate(rnd.nextFloat() * 180f, cx, cy)
                c.drawOval(RectF(cx - m * 0.035f, cy - m * 0.012f, cx + m * 0.035f, cy + m * 0.012f), leaf)
                c.restore()
                c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * 0.008f, dot)
            }
            val edge = paint(0xFFF08A7E.toInt(), Paint.Style.STROKE, m * 0.008f)
            bs.forEach { b -> c.boxed(b, m * 0.012f, minOf(b.w, b.h) * 0.14f, edge) }
        }
        "classic" -> {
            c.drawColor(0xFFFFFFFF.toInt())
            val line = paint(0xFFDDDDDD.toInt(), Paint.Style.STROKE, m * 0.002f)
            bs.forEach { b -> c.boxed(b, m * 0.006f, 0f, line) }
        }
        "pinboard" -> {
            // cork: warm brown, flecked lighter and darker
            c.drawColor(0xFFB98A5A.toInt())
            val flecks = listOf(paint(0x22000000), paint(0x1AFFFFFF), paint(0x14000000))
            repeat((fw * fh / 700).toInt().coerceIn(60, 4000)) { c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * (0.002f + rnd.nextFloat() * 0.004f), flecks[it % 3]) }
            val pins = listOf(0xFFE63946, 0xFF2A9D8F, 0xFFF4A261, 0xFF457B9D, 0xFF9B5DE5).map { it.toInt() }
            bs.forEachIndexed { i, b ->
                val grow = m * 0.022f
                c.save()
                c.rotate(b.rot, b.x + b.w / 2, b.y + b.h / 2)
                c.drawRect(b.x - grow + m * 0.008f, b.y - grow + m * 0.012f, b.x + b.w + grow + m * 0.008f, b.y + b.h + grow * 4.5f + m * 0.012f, paint(0x40000000))
                c.drawRect(b.x - grow, b.y - grow, b.x + b.w + grow, b.y + b.h + grow * 4.5f, paint(0xFFFDFBF6.toInt()))
                // a push pin in the print's top edge, with its shadow and shine
                val px = b.x + b.w / 2
                val py = b.y - grow * 0.45f
                val pr = m * 0.016f
                c.drawCircle(px + pr * 0.35f, py + pr * 0.45f, pr, paint(0x55000000))
                c.drawCircle(px, py, pr, paint(pins[i % pins.size]))
                c.drawCircle(px - pr * 0.35f, py - pr * 0.35f, pr * 0.32f, paint(0x99FFFFFF.toInt()))
                c.restore()
            }
        }
        "comic" -> {
            c.drawColor(0xFFFFF7D6.toInt())
            // halftone dots, growing towards the bottom right, and speed lines from the middle
            val dot = paint(0x66FF6B6B)
            val step = m * 0.03f
            var y = 0f
            var row = 0
            while (y < fh + step) {
                var x = if (row % 2 == 0) 0f else step / 2
                while (x < fw + step) {
                    val k = ((x / fw + y / fh) / 2).coerceIn(0f, 1f)
                    c.drawCircle(x, y, step * (0.08f + 0.3f * k), dot)
                    x += step
                }
                y += step
                row++
            }
            val speed = paint(0x33111111, Paint.Style.STROKE, m * 0.003f)
            repeat(48) {
                val a = it * Math.PI / 24
                c.drawLine(fw / 2 + (cos(a) * m * 0.2f).toFloat(), fh / 2 + (sin(a) * m * 0.2f).toFloat(), fw / 2 + (cos(a) * m * 1.2f).toFloat(), fh / 2 + (sin(a) * m * 1.2f).toFloat(), speed)
            }
            // panels: a drop shadow in ink, an ink outline, then a thin white edge to the picture
            val ink = paint(0xFF111111.toInt())
            bs.forEach { b ->
                c.boxed(Box(b.x + m * 0.014f, b.y + m * 0.014f, b.w, b.h, b.rot), m * 0.012f, 0f, ink)
                c.boxed(b, m * 0.012f, 0f, ink)
                c.boxed(b, m * 0.004f, 0f, paint(0xFFFFFFFF.toInt()))
            }
        }
        "neon" -> {
            c.drawColor(0xFF0A0618.toInt())
            val horizon = fh * 0.62f
            // stars, a setting sun and a grid running to the horizon
            repeat(70) { c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * horizon * 0.9f, m * (0.001f + rnd.nextFloat() * 0.002f), paint(0xAAFFFFFF.toInt())) }
            val sun = paint(0)
            sun.shader = LinearGradient(0f, horizon - m * 0.3f, 0f, horizon, 0xFFFFB703.toInt(), 0xFFFF2BD6.toInt(), Shader.TileMode.CLAMP)
            c.save()
            c.clipRect(0f, 0f, fw, horizon)
            c.drawCircle(fw / 2, horizon, m * 0.3f, sun)
            c.restore()
            val grid = paint(0x88FF2BD6.toInt(), Paint.Style.STROKE, m * 0.003f)
            for (i in 0..12) {
                val t = i / 12f
                val gy = horizon + (fh - horizon) * t * t
                c.drawLine(0f, gy, fw, gy, grid)
            }
            for (i in -12..12) c.drawLine(fw / 2 + i * fw * 0.02f, horizon, fw / 2 + i * fw / 6, fh, grid)
            // each picture ringed in a glowing tube
            val tubes = listOf(0xFF00F5FF, 0xFFFF2BD6, 0xFF9DFF00, 0xFFFFB703).map { it.toInt() }
            bs.forEachIndexed { i, b ->
                val col = tubes[i % tubes.size]
                val r = minOf(b.w, b.h) * 0.08f + m * 0.012f
                val glow = paint(col, Paint.Style.STROKE, m * 0.02f).apply { maskFilter = BlurMaskFilter(m * 0.03f, BlurMaskFilter.Blur.NORMAL) }
                c.boxed(b, m * 0.012f, r, glow)
                c.boxed(b, m * 0.012f, r, paint(col, Paint.Style.STROKE, m * 0.005f))
            }
        }
        "scrapbook" -> {
            // kraft paper with its fibres
            c.drawColor(0xFFD8BF98.toInt())
            val fibres = listOf(paint(0x26FFFFFF, Paint.Style.STROKE, m * 0.0015f), paint(0x1A5C3D1E, Paint.Style.STROKE, m * 0.0015f))
            repeat(420) {
                val x = rnd.nextFloat() * fw
                val y = rnd.nextFloat() * fh
                val a = rnd.nextFloat() * Math.PI
                val l = m * (0.01f + rnd.nextFloat() * 0.03f)
                c.drawLine(x, y, x + (cos(a) * l).toFloat(), y + (sin(a) * l).toFloat(), fibres[it % 2])
            }
            val tapes = listOf(0xCCF7B2BD, 0xCCA0D8EF, 0xCCFFE08A, 0xCCB8E0B5).map { it.toInt() }
            bs.forEachIndexed { i, b ->
                val grow = m * 0.03f
                c.save()
                c.rotate(b.rot, b.x + b.w / 2, b.y + b.h / 2)
                val torn = ragged(b.x - grow, b.y - grow, b.x + b.w + grow, b.y + b.h + grow, m * 0.012f, m * 0.005f, rnd)
                c.save()
                c.translate(m * 0.006f, m * 0.009f)
                c.drawPath(torn, paint(0x33000000))
                c.restore()
                c.drawPath(torn, paint(0xFFFFFDF7.toInt()))
                // washi tape across two corners
                for ((k, at) in listOf(b.x - grow * 0.2f to b.y - grow * 0.2f, b.x + b.w + grow * 0.2f to b.y + b.h + grow * 0.2f).withIndex()) {
                    c.save()
                    c.rotate(-40f, at.first, at.second)
                    c.drawRect(at.first - m * 0.07f, at.second - m * 0.02f, at.first + m * 0.07f, at.second + m * 0.02f, paint(tapes[(i + k) % tapes.size]))
                    c.restore()
                }
                c.restore()
            }
        }
        "bento" -> {
            // a pale ground washed with three soft glows of colour
            c.drawColor(0xFFF4F1FF.toInt())
            listOf(Triple(0.15f, 0.2f, 0xFFFFC8DD), Triple(0.85f, 0.35f, 0xFFBDE0FE), Triple(0.45f, 0.9f, 0xFFCDEAC0)).forEach { (x, y, col) ->
                val glow = paint(0)
                glow.shader = RadialGradient(fw * x, fh * y, m * 0.7f, col.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, glow)
            }
            val rim = paint(0xCCFFFFFF.toInt())
            bs.forEach { b -> c.boxed(b, m * 0.006f, minOf(b.w, b.h) * 0.08f + m * 0.006f, rim) }
        }
        "stamps" -> {
            val ground = 0xFFF5EFE3.toInt()
            c.drawColor(ground)
            // an airmail envelope's red and blue edge
            val band = m * 0.035f
            val stripe = m * 0.05f
            c.save()
            c.clipPath(Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, fw, fh, Path.Direction.CW)
                addRect(band, band, fw - band, fh - band, Path.Direction.CW)
            })
            val inks = listOf(paint(0xFFD62828.toInt()), paint(ground), paint(0xFF1D4E89.toInt()), paint(ground))
            var x = -fh
            var k = 0
            while (x < fw + fh) {
                c.drawPath(Path().apply { moveTo(x, 0f); lineTo(x + stripe, 0f); lineTo(x + stripe - fh, fh); lineTo(x - fh, fh); close() }, inks[k % 4])
                x += stripe
                k++
            }
            c.restore()
            // two postmarks: rings and wavy cancel lines
            val mark = paint(0x55333344, Paint.Style.STROKE, m * 0.004f)
            repeat(2) {
                val cx = fw * (0.2f + rnd.nextFloat() * 0.6f)
                val cy = fh * (0.15f + rnd.nextFloat() * 0.7f)
                c.drawCircle(cx, cy, m * 0.09f, mark)
                c.drawCircle(cx, cy, m * 0.065f, mark)
                for (j in 0..3) {
                    val wy = cy - m * 0.05f + j * m * 0.033f
                    c.drawPath(Path().apply {
                        moveTo(cx + m * 0.1f, wy)
                        var wx = cx + m * 0.1f
                        while (wx < cx + m * 0.4f) { quadTo(wx + m * 0.02f, wy - m * 0.015f, wx + m * 0.04f, wy); quadTo(wx + m * 0.06f, wy + m * 0.015f, wx + m * 0.08f, wy); wx += m * 0.08f }
                    }, mark)
                }
            }
            // stamps: white with perforated edges and a thin coloured frame
            val frames = listOf(0xFFE07A5F, 0xFF3D405B, 0xFF81B29A, 0xFFF2CC8F).map { it.toInt() }
            bs.forEachIndexed { i, b ->
                val grow = m * 0.03f
                c.save()
                c.rotate(b.rot, b.x + b.w / 2, b.y + b.h / 2)
                val l = b.x - grow
                val t = b.y - grow
                val r = b.x + b.w + grow
                val bt = b.y + b.h + grow
                c.drawRect(l + m * 0.006f, t + m * 0.008f, r + m * 0.006f, bt + m * 0.008f, paint(0x33000000))
                c.drawRect(l, t, r, bt, paint(0xFFFFFFFF.toInt()))
                val hole = m * 0.009f
                val gap = hole * 2.6f
                val punch = paint(ground)
                var hx = l
                while (hx <= r) { c.drawCircle(hx, t, hole, punch); c.drawCircle(hx, bt, hole, punch); hx += gap }
                var hy = t
                while (hy <= bt) { c.drawCircle(l, hy, hole, punch); c.drawCircle(r, hy, hole, punch); hy += gap }
                c.drawRect(b.x - grow * 0.45f, b.y - grow * 0.45f, b.x + b.w + grow * 0.45f, b.y + b.h + grow * 0.45f, paint(frames[i % frames.size], Paint.Style.STROKE, m * 0.004f))
                c.restore()
            }
        }
        else -> c.drawColor(0xFFFFFFFF.toInt())
    }
}


/**
 * Art drawn over the pictures, on a clear picture the size of the frame: the drawing that sits above a
 * collage. It does not follow the cells, so it stays right through a change of layout.
 */
/** Raised whenever an overlay's drawing changes. */
private const val OVERLAY_VERSION = 2

internal val COLLAGE_OVERLAYS = listOf("viewfinder", "leaks", "doodles", "sparkle", "hearts", "tape", "torn")

/** [kind]'s overlay for a [w] x [h] frame as a PNG in [media], drawn once and kept (a clip uses it). */
internal fun styleOverlay(kind: String, w: Int, h: Int, media: File): String {
    // a folder that is never cleaned: the overlay is a clip's picture for as long as the project has it
    val dir = File(media, "collage-overlays").apply { mkdirs() }
    // the version in the name: a drawing changed in an update is drawn afresh, not taken from the old file
    val file = File(dir, "$kind-v$OVERLAY_VERSION-${w}x$h.png")
    if (file.exists()) return file.absolutePath
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    drawOverlay(Canvas(bmp), kind, w, h)
    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    return file.absolutePath
}

/** A five-pointed star of radius [r] on `(cx, cy)`, its inner points at [inner] of it. */
private fun star(cx: Float, cy: Float, r: Float, points: Int = 5, inner: Float = 0.45f): Path = Path().apply {
    for (k in 0 until points * 2) {
        val a = -Math.PI / 2 + k * Math.PI / points
        val rr = if (k % 2 == 0) r else r * inner
        val x = cx + (cos(a) * rr).toFloat()
        val y = cy + (sin(a) * rr).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Draws overlay [kind] on a clear [w] x [h] canvas [c]: for the frame, and small for its preview. */
internal fun drawOverlay(c: Canvas, kind: String, w: Int, h: Int) {
    val fw = w.toFloat()
    val fh = h.toFloat()
    val m = minOf(fw, fh)
    val rnd = Random(kind.hashCode())
    when (kind) {
        // a camera's viewfinder: corner marks, REC, a running clock, a battery
        "viewfinder" -> {
            val ink = paint(0xF2FFFFFF.toInt(), Paint.Style.STROKE, m * 0.006f).apply { setShadowLayer(m * 0.004f, 0f, 0f, 0x66000000) }
            val pad = m * 0.05f
            val l = m * 0.08f
            listOf(pad to pad, fw - pad to pad, pad to fh - pad, fw - pad to fh - pad).forEach { (x, y) ->
                val dx = if (x < fw / 2) l else -l
                val dy = if (y < fh / 2) l else -l
                c.drawLine(x, y, x + dx, y, ink)
                c.drawLine(x, y, x, y + dy, ink)
            }
            val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xF2FFFFFF.toInt(); textSize = m * 0.036f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setShadowLayer(m * 0.004f, 0f, 0f, 0x66000000)
            }
            val top = pad + l * 0.75f
            c.drawCircle(pad + l * 0.45f, top - m * 0.012f, m * 0.014f, paint(0xFFFF3B30.toInt()))
            c.drawText("REC", pad + l * 0.75f, top, words)
            val clock = "00:00:12:08"
            c.drawText(clock, fw - pad - l * 0.3f - words.measureText(clock), top, words)
            c.drawText("4K  60", pad + l * 0.3f, fh - pad - l * 0.45f, words)
            // the battery, three quarters full
            val bw = m * 0.07f
            val bh = m * 0.034f
            val bx = fw - pad - l * 0.3f - bw
            val by = fh - pad - l * 0.45f - bh
            c.drawRoundRect(RectF(bx, by, bx + bw, by + bh), bh * 0.2f, bh * 0.2f, paint(0xF2FFFFFF.toInt(), Paint.Style.STROKE, m * 0.004f))
            c.drawRect(bx + bw, by + bh * 0.3f, bx + bw + m * 0.006f, by + bh * 0.7f, paint(0xF2FFFFFF.toInt()))
            c.drawRect(bx + m * 0.006f, by + m * 0.006f, bx + (bw - m * 0.012f) * 0.75f + m * 0.006f, by + bh - m * 0.006f, paint(0xF2FFFFFF.toInt()))
            // a quiet mark in the middle
            val faint = paint(0x88FFFFFF.toInt(), Paint.Style.STROKE, m * 0.003f)
            c.drawLine(fw / 2 - m * 0.025f, fh / 2, fw / 2 + m * 0.025f, fh / 2, faint)
            c.drawLine(fw / 2, fh / 2 - m * 0.025f, fw / 2, fh / 2 + m * 0.025f, faint)
        }
        // warm light leaking in at the corners, and a little film dust
        "leaks" -> {
            listOf(Triple(0f, 0f, 0x99FF8A00), Triple(fw, fh * 0.3f, 0x77FF2E63), Triple(fw * 0.15f, fh, 0x66FFD166)).forEach { (x, y, col) ->
                val glow = paint(0)
                glow.shader = RadialGradient(x, y, m * 0.75f, col.toInt(), 0x00FF8A00, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, fw, fh, glow)
            }
            repeat(140) { c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * (0.0008f + rnd.nextFloat() * 0.002f), paint(0x44FFFFFF)) }
            val scratch = paint(0x26FFFFFF, Paint.Style.STROKE, m * 0.0015f)
            repeat(4) {
                val x = rnd.nextFloat() * fw
                c.drawLine(x, rnd.nextFloat() * fh * 0.3f, x + m * 0.01f, fh * (0.6f + rnd.nextFloat() * 0.4f), scratch)
            }
        }
        // white pen doodles round the edges: stars, hearts, squiggles, sparkles, a spiral, an arrow
        "doodles" -> {
            val pen = paint(0xFFFFFFFF.toInt(), Paint.Style.STROKE, m * 0.007f).apply {
                strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; setShadowLayer(m * 0.005f, 0f, 0f, 0x55000000)
            }
            val spots = listOf(0.08f to 0.09f, 0.9f to 0.08f, 0.94f to 0.5f, 0.06f to 0.52f, 0.1f to 0.92f, 0.88f to 0.91f, 0.5f to 0.05f, 0.52f to 0.95f)
            spots.forEachIndexed { i, (fx, fy) ->
                val x = fx * fw
                val y = fy * fh
                val s = m * 0.045f
                when (i % 6) {
                    0 -> c.drawPath(star(x, y, s), pen)
                    1 -> c.drawPath(heart(x, y, s * 1.6f), pen)
                    2 -> c.drawPath(Path().apply { moveTo(x - s * 1.3f, y); var k = 0; while (k < 6) { rQuadTo(s * 0.22f, if (k % 2 == 0) -s * 0.5f else s * 0.5f, s * 0.44f, 0f); k++ } }, pen)
                    3 -> { c.drawLine(x - s, y, x + s, y, pen); c.drawLine(x, y - s, x, y + s, pen); c.drawLine(x - s * 0.6f, y - s * 0.6f, x + s * 0.6f, y + s * 0.6f, pen); c.drawLine(x - s * 0.6f, y + s * 0.6f, x + s * 0.6f, y - s * 0.6f, pen) }
                    4 -> c.drawPath(Path().apply { moveTo(x, y); for (k in 1..40) { val a = k * 0.45; val r = s * k / 40f * 1.2f; lineTo(x + (cos(a) * r).toFloat(), y + (sin(a) * r).toFloat()) } }, pen)
                    else -> { val d = if (fx < 0.5f) 1f else -1f; c.drawLine(x - d * s, y + s * 0.6f, x + d * s, y - s * 0.6f, pen); c.drawLine(x + d * s, y - s * 0.6f, x + d * s * 0.35f, y - s * 0.7f, pen); c.drawLine(x + d * s, y - s * 0.6f, x + d * s * 0.75f, y, pen) }
                }
            }
        }
        // four-pointed sparkles, glowing, with a scatter of glitter
        "sparkle" -> {
            val golds = listOf(0xFFFFFFFF, 0xFFFFE58A, 0xFFFFD1F0).map { it.toInt() }
            repeat(26) {
                val x = rnd.nextFloat() * fw
                val y = rnd.nextFloat() * fh
                val r = m * (0.012f + rnd.nextFloat() * 0.03f)
                val col = golds[it % golds.size]
                c.drawPath(star(x, y, r * 1.6f, 4, 0.22f), paint(col).apply { maskFilter = BlurMaskFilter(r * 0.6f, BlurMaskFilter.Blur.NORMAL) })
                c.drawPath(star(x, y, r, 4, 0.22f), paint(col))
            }
            repeat(120) { c.drawCircle(rnd.nextFloat() * fw, rnd.nextFloat() * fh, m * (0.001f + rnd.nextFloat() * 0.0025f), paint(0xCCFFFFFF.toInt())) }
        }
        // hearts drifting round the edges, kept off the middle
        "hearts" -> {
            val reds = listOf(0xDDFF4D6D, 0xDDFF8FAB, 0xDDFFFFFF, 0xDDE5383B).map { it.toInt() }
            var placed = 0
            while (placed < 22) {
                val x = rnd.nextFloat() * fw
                val y = rnd.nextFloat() * fh
                if (x in fw * 0.2f..fw * 0.8f && y in fh * 0.2f..fh * 0.8f) continue
                c.save()
                c.rotate(rnd.nextFloat() * 40f - 20f, x, y)
                c.drawPath(heart(x, y, m * (0.03f + rnd.nextFloat() * 0.05f)), paint(reds[placed % reds.size]).apply { setShadowLayer(m * 0.004f, 0f, m * 0.002f, 0x44000000) })
                c.restore()
                placed++
            }
        }
        // tape holding the collage down at its four corners
        "tape" -> {
            val tapes = listOf(0xCCF7B2BD, 0xCCA0D8EF, 0xCCFFE08A, 0xCCB8E0B5).map { it.toInt() }
            // each strip across its corner, set in so the whole strip shows
            val inset = m * 0.075f
            listOf(Triple(inset, inset, -45f), Triple(fw - inset, inset, 45f), Triple(inset, fh - inset, 45f), Triple(fw - inset, fh - inset, -45f)).forEachIndexed { i, (x, y, turn) ->
                c.save()
                c.rotate(turn, x, y)
                val tw = m * 0.12f
                val th = m * 0.04f
                c.drawRect(x - tw, y - th, x + tw, y + th, paint(tapes[i]).apply { setShadowLayer(m * 0.004f, 0f, m * 0.002f, 0x33000000) })
                c.restore()
            }
        }
        // a torn white paper edge round the frame
        "torn" -> {
            val inset = m * 0.035f
            val edge = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, fw, fh, Path.Direction.CW)
                addPath(ragged(inset, inset, fw - inset, fh - inset, m * 0.014f, m * 0.012f, rnd))
            }
            c.drawPath(edge, paint(0xFFFDFBF6.toInt()).apply { setShadowLayer(m * 0.006f, 0f, 0f, 0x55000000) })
        }
    }
}
