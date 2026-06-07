package com.calllog.ui.calls

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.calllog.model.MonthlyRevenue

class RevenueBarChart @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private var data: List<MonthlyRevenue> = emptyList()

    // Paints
    private val billedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4F8EFD.toInt()
        alpha = 200
    }
    private val receivedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF34D399.toInt()
        alpha = 220
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1A2E48.toInt()
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7A9CB8.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = false
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFEEF2FF.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF3E5870.toInt()
        textAlign = Paint.Align.CENTER
    }

    private val barRect = RectF()

    fun setData(months: List<MonthlyRevenue>) {
        data = months
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val density = resources.displayMetrics.density
        labelPaint.textSize = 10f * density
        valuePaint.textSize = 9f  * density
        emptyPaint.textSize = 13f * density
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        if (data.isEmpty()) {
            canvas.drawText("No repair data yet", w / 2f, h / 2f + emptyPaint.textSize / 3f, emptyPaint)
            return
        }

        val density   = resources.displayMetrics.density
        val padH      = 12f * density
        val padTop    = 10f * density
        val padBottom = 28f * density    // space for month labels
        val chartH    = h - padTop - padBottom
        val chartW    = w - padH * 2f

        val maxVal = data.maxOf { maxOf(it.billed, it.received) }.coerceAtLeast(1.0).toFloat()

        val groupW = chartW / data.size
        val barW   = groupW * 0.26f
        val gap    = groupW * 0.05f
        val bottom = h - padBottom
        val radius = 4f * density

        // Draw 3 subtle horizontal grid lines
        for (step in 1..3) {
            val y = bottom - chartH * (step / 3f)
            canvas.drawLine(padH, y, w - padH, y, gridPaint)
        }

        data.forEachIndexed { i, month ->
            val groupX  = padH + i * groupW
            val centerX = groupX + groupW / 2f

            // ── Billed bar ──────────────────────────────────────
            val billedH = (month.billed.toFloat() / maxVal * chartH).coerceAtLeast(2f * density)
            barRect.set(centerX - barW - gap / 2f, bottom - billedH, centerX - gap / 2f, bottom)
            canvas.drawRoundRect(barRect, radius, radius, billedPaint)

            // Value on top of billed bar (if tall enough)
            if (billedH > 26f * density && month.billed > 0) {
                canvas.drawText(
                    sarShort(month.billed),
                    barRect.centerX(),
                    barRect.top - 4f * density,
                    valuePaint
                )
            }

            // ── Received bar ─────────────────────────────────────
            val receivedH = (month.received.toFloat() / maxVal * chartH).coerceAtLeast(0f)
            if (receivedH > 0f) {
                barRect.set(centerX + gap / 2f, bottom - receivedH, centerX + barW + gap / 2f, bottom)
                canvas.drawRoundRect(barRect, radius, radius, receivedPaint)
            }

            // ── Month label ──────────────────────────────────────
            canvas.drawText(
                month.label,
                centerX,
                bottom + 18f * density,
                labelPaint
            )
        }
    }

    private fun sarShort(v: Double): String {
        return when {
            v >= 1_000_000 -> "${(v / 1_000_000).toInt()}M"
            v >= 1_000     -> "${(v / 1_000).toInt()}k"
            else           -> "${v.toInt()}"
        }
    }
}
