package com.dynobyte.mindscroll.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Shared Canvas bitmap renderers for home screen widget rings, rounded progress pills,
 * and 7-day arch bar charts.
 */
internal object WidgetGraphicsRenderer {

    fun renderGaugeRingBitmap(
        sizePx: Int,
        trackColorHex: String,
        score: Int?,
        tone: MssStatusTone
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokeWidth = sizePx * 0.10f
        val inset = strokeWidth / 2f + 2f
        val bounds = RectF(inset, inset, sizePx - inset, sizePx - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = Color.parseColor(trackColorHex)
        }
        canvas.drawArc(bounds, 0f, 360f, false, trackPaint)

        if (score != null && score > 0) {
            val arcColor = when (tone) {
                MssStatusTone.LIME -> Color.parseColor("#A0C878")
                MssStatusTone.AMBER -> Color.parseColor("#F2B56B")
                MssStatusTone.CORAL -> Color.parseColor("#F28F9B")
                MssStatusTone.NEUTRAL -> Color.parseColor("#A4A398")
            }
            val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                this.strokeWidth = strokeWidth
                color = arcColor
            }
            val sweepAngle = (score.coerceIn(0, 100) / 100f) * 360f
            canvas.drawArc(bounds, -90f, sweepAngle, false, progressPaint)
        }

        return bitmap
    }

    fun renderGoalProgressBitmap(
        progressPct: Int,
        overCap: Boolean,
        widthPx: Int = 280,
        heightPx: Int = 24
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f

        val trackFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#FFFDF6")
        }
        val trackStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#E6E0CE")
        }
        val outerRect = RectF(1f, 1f, widthPx - 1f, heightPx - 1f)
        canvas.drawRoundRect(outerRect, radius, radius, trackFill)
        canvas.drawRoundRect(outerRect, radius, radius, trackStroke)

        val clamped = progressPct.coerceIn(0, 100)
        if (clamped > 0) {
            val pad = 4f
            val innerWidth = widthPx - pad * 2f
            val innerHeight = heightPx - pad * 2f
            val fillWidth = (innerWidth * (clamped / 100f)).coerceAtLeast(innerHeight)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = if (overCap) Color.parseColor("#F28F9B") else Color.parseColor("#A0C878")
            }
            val fillRect = RectF(pad, pad, pad + fillWidth, heightPx - pad)
            canvas.drawRoundRect(fillRect, innerHeight / 2f, innerHeight / 2f, fillPaint)
        }

        return bitmap
    }

    fun renderSevenDayArchChartBitmap(
        bars: List<DayBarItem>,
        widthPx: Int = 350,
        heightPx: Int = 110
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val count = bars.size.coerceAtLeast(1)
        val gap = 14f
        val barWidth = (widthPx - gap * (count - 1)) / count.toFloat()
        val bottom = heightPx.toFloat() - 2f
        val maxBarHeight = heightPx.toFloat() - 6f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        bars.forEachIndexed { index, item ->
            val left = index * (barWidth + gap)
            val right = left + barWidth
            val barHeight = (maxBarHeight * item.fraction.coerceIn(0.08f, 1f))
                .coerceAtLeast(barWidth * 0.25f)
            val top = (bottom - barHeight).coerceAtLeast(2f)
            val archRadius = (barWidth / 2f).coerceAtMost(barHeight)

            paint.color = when (item.tone) {
                OverviewBarTone.LIME -> Color.parseColor("#DDEB9D")
                OverviewBarTone.SAGE -> Color.parseColor("#A0C878")
                OverviewBarTone.CORAL -> Color.parseColor("#F28F9B")
                OverviewBarTone.EMPTY -> Color.parseColor("#E6E0CE")
            }

            val path = Path().apply {
                addRoundRect(
                    RectF(left, top, right, bottom),
                    floatArrayOf(archRadius, archRadius, archRadius, archRadius, 0f, 0f, 0f, 0f),
                    Path.Direction.CW
                )
            }
            canvas.drawPath(path, paint)
        }

        return bitmap
    }
}
