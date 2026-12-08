package com.xoyo.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

/** Vòng tròn đo hiệu năng, vẽ trực tiếp trên Canvas nên không tốn view con. */
class MetricRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#1FFFFFFF")
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 13f * density
        strokeCap = Paint.Cap.ROUND
        alpha = 38
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 9.5f * scaledDensity
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        color = Color.parseColor("#8F87A8")
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 19f * scaledDensity
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }

    private var percent: Int? = null
    private var label: String = ""
    private var valueText: String = "—"
    private var accent: Int = Color.WHITE

    /** [percent] là tỷ lệ 0..100 để vẽ cung; [display] là số thật hiển thị ở giữa. */
    fun setMetric(label: String, percent: Int?, display: String, accent: Int) {
        if (this.label == label && this.percent == percent && this.valueText == display && this.accent == accent) return
        this.label = label
        this.percent = percent
        this.valueText = display
        this.accent = accent
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        if (size <= 0f) return
        val inset = 7f * density
        val rect = RectF(inset, inset, size - inset, size - inset)
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        percent?.let { value ->
            val sweep = 360f * value.coerceIn(0, 100) / 100f
            glowPaint.color = accent
            canvas.drawArc(rect, -90f, sweep, false, glowPaint)
            arcPaint.color = accent
            canvas.drawArc(rect, -90f, sweep, false, arcPaint)
        }

        labelPaint.color = Color.parseColor("#8F87A8")
        canvas.drawText(label, width / 2f, height / 2f - 3f * density, labelPaint)
        valuePaint.color = accent
        canvas.drawText(valueText, width / 2f, height / 2f + 17f * density, valuePaint)
    }
}
