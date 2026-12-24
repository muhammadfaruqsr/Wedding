package com.wedding.guestbook

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

/** Teks berkilau emas: pita cahaya menyapu tiap beberapa detik. */
class ShimmerTextView(context: Context, attrs: AttributeSet?) : AppCompatTextView(context, attrs) {
    private val matrix = Matrix()
    private var gradient: LinearGradient? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val gold = 0xFFD9BC7E.toInt()
        gradient = LinearGradient(
            0f, 0f, w.coerceAtLeast(1).toFloat(), h * 0.4f,
            intArrayOf(gold, 0xFFC19B58.toInt(), 0xFFFFF8E4.toInt(), 0xFFC19B58.toInt(), gold),
            floatArrayOf(0f, 0.35f, 0.5f, 0.65f, 1f), Shader.TileMode.CLAMP,
        )
        paint.shader = gradient
    }

    override fun onDraw(canvas: Canvas) {
        val animate = Settings(context).effects
        val phase = if (animate) (SystemClock.uptimeMillis() % 4500) / 4500f else 0.5f
        matrix.setTranslate((phase * 2 - 1) * width, 0f)
        gradient?.setLocalMatrix(matrix)
        super.onDraw(canvas)
        if (animate) postInvalidateDelayed(33)
    }
}
