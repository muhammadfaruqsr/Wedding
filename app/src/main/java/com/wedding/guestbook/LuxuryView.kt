package com.wedding.guestbook

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val GOLD = 0xFFC9A96A.toInt()
private const val LIGHT_GOLD = 0xFFF4E2B4.toInt()

/**
 * Latar mewah untuk layar sambutan & terima kasih: cahaya, mandala berputar, ukiran sudut,
 * bokeh, debu emas berkelip, dan hujan confetti. Hanya menggambar saat terlihat,
 * jadi tidak membebani layar kamera.
 */
class LuxuryView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private class Dot(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)

    private val density = resources.displayMetrics.density
    private val dust = List(130) { dot(0.6f, 2.6f, 0.008f, 0.03f) }
    private val bokeh = List(16) { dot(14f, 56f, 0.004f, 0.012f) }
    private val confetti = List(160) { dot(2.5f, 6f, 0.12f, 0.32f) }

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = GOLD }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, intArrayOf(0x66F4E2B4, 0x22C9A96A, 0), null, Shader.TileMode.CLAMP)
    }
    private val petal = Path().apply {
        moveTo(0f, -1f); cubicTo(0.09f, -0.9f, 0.1f, -0.78f, 0f, -0.66f)
        cubicTo(-0.1f, -0.78f, -0.09f, -0.9f, 0f, -1f)
    }
    private val flourish = Path().apply {
        moveTo(8f, 170f); lineTo(8f, 50f); cubicTo(8f, 24f, 24f, 8f, 50f, 8f); lineTo(170f, 8f)
        moveTo(22f, 140f); lineTo(22f, 62f); cubicTo(22f, 40f, 40f, 22f, 62f, 22f); lineTo(140f, 22f)
        moveTo(40f, 40f); cubicTo(40f, 82f, 90f, 82f, 90f, 50f); cubicTo(90f, 28f, 58f, 28f, 58f, 48f)
        cubicTo(58f, 62f, 74f, 62f, 74f, 52f)
        moveTo(36f, 92f); cubicTo(58f, 96f, 76f, 116f, 80f, 146f)
        moveTo(92f, 36f); cubicTo(96f, 58f, 116f, 76f, 146f, 80f)
    }
    private val segment = Path()
    private var shownAt = 0L
    private var burstAt = 0L

    private fun dot(minSize: Float, maxSize: Float, minSpeed: Float, maxSpeed: Float) = Dot(
        Random.nextFloat(), Random.nextFloat(),
        minSize + Random.nextFloat() * (maxSize - minSize),
        minSpeed + Random.nextFloat() * (maxSpeed - minSpeed),
        Random.nextFloat() * 6.28f,
    )

    /** Mulai ulang animasi ukiran; [celebrate] menambah hujan confetti emas. */
    fun play(celebrate: Boolean = false) {
        shownAt = SystemClock.uptimeMillis()
        burstAt = if (celebrate) shownAt else 0L
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        glow.shader = RadialGradient(
            w / 2f, h * 0.45f, maxOf(w, h, 1) * 0.6f,
            intArrayOf(0x55B8894A, 0x18B8894A, Color.TRANSPARENT), null, Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val animate = Settings(context).effects
        val now = SystemClock.uptimeMillis()
        val t = if (animate) now / 1000f else 0f
        val w = width.toFloat()
        val h = height.toFloat()

        glow.alpha = (210 + 45 * sin(t * 0.7f)).toInt()
        canvas.drawRect(0f, 0f, w, h, glow)

        for (d in bokeh) {
            val y = wrap(d.y - t * d.speed) * h
            val x = d.x * w + sin(t * 0.25f + d.phase) * 30 * density
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(d.size * density, d.size * density)
            soft.alpha = (90 + 60 * sin(t * 0.6f + d.phase)).toInt()
            canvas.drawCircle(0f, 0f, 1f, soft)
            canvas.restore()
        }

        mandala(canvas, w / 2, h / 2, min(w, h) * 0.56f, t)

        for (d in dust) {
            val twinkle = (sin(t * 2.2f + d.phase * 3) + 1) / 2
            val x = d.x * w + sin(t * 0.5f + d.phase) * 18 * density
            val y = wrap(d.y - t * d.speed) * h
            fill.color = LIGHT_GOLD
            fill.alpha = (40 + 200 * twinkle).toInt()
            canvas.drawCircle(x, y, d.size * density * 0.8f, fill)
            if (d.size > 2.2f && twinkle > 0.8f) sparkle(canvas, x, y, d.size * density * 4 * twinkle)
        }

        corners(canvas, w, h, if (animate) ((now - shownAt) / 2600f).coerceIn(0f, 1f) else 1f)
        if (animate && burstAt > 0 && now - burstAt < 7000) rain(canvas, w, h, (now - burstAt) / 1000f)
        if (animate) postInvalidateOnAnimation()
    }

    private fun wrap(v: Float) = ((v % 1f) + 1f) % 1f

    private fun sparkle(canvas: Canvas, x: Float, y: Float, r: Float) {
        stroke.strokeWidth = density * 0.8f
        stroke.alpha = 150
        canvas.drawLine(x - r, y, x + r, y, stroke)
        canvas.drawLine(x, y - r, x, y + r, stroke)
    }

    private fun mandala(canvas: Canvas, cx: Float, cy: Float, radius: Float, t: Float) {
        fun ring(scale: Float, petals: Int, turn: Float, alpha: Int) {
            val r = radius * scale
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(turn)
            stroke.alpha = alpha
            stroke.strokeWidth = density / r // skala ikut kanvas
            canvas.scale(r, r)
            canvas.drawCircle(0f, 0f, 1.02f, stroke)
            canvas.drawCircle(0f, 0f, 0.64f, stroke)
            repeat(petals) {
                canvas.drawPath(petal, stroke)
                canvas.rotate(360f / petals)
            }
            canvas.restore()
        }
        ring(1f, 48, t * 2f, 55)
        ring(0.72f, 32, -t * 3f, 45)
        ring(0.5f, 20, t * 4f, 32)
    }

    private fun corners(canvas: Canvas, w: Float, h: Float, progress: Float) {
        val scale = min(w, h) / 800f
        segment.rewind()
        val measure = PathMeasure(flourish, false)
        do {
            measure.getSegment(0f, measure.length * progress, segment, true)
        } while (measure.nextContour())
        for ((sx, sy) in listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
            canvas.save()
            canvas.translate(if (sx > 0) 0f else w, if (sy > 0) 0f else h)
            canvas.scale(sx * scale, sy * scale)
            stroke.alpha = 210
            stroke.strokeWidth = 1.8f
            canvas.drawPath(segment, stroke)
            fill.color = GOLD
            canvas.drawCircle(14f, 14f, 5f * progress, fill)
            canvas.drawCircle(80f, 154f, 3.5f * progress, fill)
            canvas.drawCircle(154f, 80f, 3.5f * progress, fill)
            canvas.restore()
        }
    }

    private fun rain(canvas: Canvas, w: Float, h: Float, age: Float) {
        for (d in confetti) {
            val y = (-d.y * 0.6f + age * d.speed) * h
            if (y < 0 || y > h) continue
            val x = d.x * w + sin(age * 2 + d.phase) * 40 * density
            fill.color = if (d.phase > 3.14f) LIGHT_GOLD else GOLD
            fill.alpha = (255 * (1 - age / 7f)).toInt().coerceIn(0, 255)
            canvas.save()
            canvas.rotate((age * 180 + d.phase * 180 / PI.toFloat()) % 360, x, y)
            val s = d.size * density
            canvas.drawRect(x - s / 2, y - s, x + s / 2, y + s, fill)
            canvas.restore()
        }
    }
}
