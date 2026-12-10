package com.xoyo.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** Biểu đồ nhỏ vẽ dữ liệu đo thật (phần trăm CPU theo thời gian). */
class SparklineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val capacity = 48
    private val values = IntArray(capacity)
    private var count = 0
    private var head = 0

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.parseColor("#C4B5FD")
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private val fillPath = Path()

    fun push(percent: Int) {
        values[head] = percent.coerceIn(0, 100)
        head = (head + 1) % capacity
        if (count < capacity) count++
        invalidate()
    }

    fun reset() {
        count = 0
        head = 0
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0x668B5CF6, 0x0D8B5CF6),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (count < 2) return
        val maxValue = maxOf(30, (0 until count).maxOf { values[it] }).toFloat()
        val stepX = width.toFloat() / (capacity - 1)
        path.reset()
        fillPath.reset()
        for (index in 0 until count) {
            val rawIndex = (head - count + index + capacity) % capacity
            val ratio = values[rawIndex] / maxValue
            val x = index * stepX
            val y = height - (ratio * height * 0.82f + height * 0.12f)
            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, height.toFloat())
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((count - 1) * stepX, height.toFloat())
        fillPath.close()
        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(path, strokePaint)
    }
}
