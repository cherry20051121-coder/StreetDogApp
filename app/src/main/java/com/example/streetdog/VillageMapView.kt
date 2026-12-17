package com.example.streetdog

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * 里別示意地圖。餵食點只畫成模糊範圍圈，不標精確座標，
 * 所以不需要 Google Maps API 金鑰，也避免餵食點遭到鎖定。
 */
class VillageMapView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    data class Marker(val point: FeedingPoint, val count: Int)

    var markers: List<Marker> = emptyList()
        set(value) { field = value; invalidate() }
    var onMarkerClick: ((FeedingPoint) -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13 * d; color = Color.rgb(28, 48, 46) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        p.style = Paint.Style.FILL
        p.color = Color.rgb(232, 238, 228)
        c.drawRoundRect(RectF(0f, 0f, w, h), 16 * d, 16 * d, p)

        // 工業區、市場色塊
        p.color = Color.rgb(219, 222, 226)
        c.drawRoundRect(RectF(w * 0.47f, h * 0.60f, w * 0.96f, h * 0.95f), 10 * d, 10 * d, p)
        p.color = Color.rgb(246, 226, 200)
        c.drawRoundRect(RectF(w * 0.06f, h * 0.10f, w * 0.44f, h * 0.27f), 10 * d, 10 * d, p)

        // 排水溝
        p.style = Paint.Style.STROKE
        p.strokeWidth = 13 * d
        p.color = Color.rgb(170, 208, 226)
        p.strokeCap = Paint.Cap.ROUND
        c.drawPath(Path().apply {
            moveTo(w * 0.58f, -20f)
            cubicTo(w * 0.62f, h * 0.3f, w * 0.86f, h * 0.36f, w + 20, h * 0.50f)
        }, p)

        // 道路
        p.strokeWidth = 7 * d
        p.color = Color.WHITE
        c.drawLine(0f, h * 0.53f, w, h * 0.53f, p)
        c.drawLine(w * 0.45f, 0f, w * 0.45f, h, p)

        // 通學路段
        p.strokeWidth = 5 * d
        p.color = Color.rgb(217, 119, 43)
        p.pathEffect = DashPathEffect(floatArrayOf(11 * d, 7 * d), 0f)
        c.drawPath(Path().apply {
            moveTo(w * 0.17f, h * 0.84f)
            lineTo(w * 0.17f, h * 0.53f)
            lineTo(w * 0.40f, h * 0.53f)
        }, p)
        p.pathEffect = null

        // 國小
        p.style = Paint.Style.FILL
        p.color = Color.rgb(31, 95, 91)
        c.drawRoundRect(RectF(w * 0.07f, h * 0.82f, w * 0.27f, h * 0.95f), 6 * d, 6 * d, p)
        text.color = Color.WHITE
        text.textAlign = Paint.Align.CENTER
        text.isFakeBoldText = true
        c.drawText("國小", w * 0.17f, h * 0.905f, text)

        text.color = Color.rgb(160, 80, 18)
        text.textAlign = Paint.Align.LEFT
        c.drawText("通學路段 200m", w * 0.20f, h * 0.68f, text)
        text.color = Color.rgb(120, 96, 66)
        text.isFakeBoldText = false
        c.drawText("傳統市場", w * 0.15f, h * 0.20f, text)
        text.color = Color.rgb(95, 104, 112)
        c.drawText("工業區", w * 0.77f, h * 0.91f, text)
        text.color = Color.rgb(70, 125, 150)
        c.drawText("排水溝", w * 0.80f, h * 0.31f, text)

        for (m in markers) {
            val x = m.point.mapX * w
            val y = m.point.mapY * h
            p.color = Color.argb(70, 217, 119, 43)
            c.drawCircle(x, y, RADIUS * d, p)
            p.color = Color.rgb(217, 119, 43)
            c.drawCircle(x, y, 20 * d, p)
            text.color = Color.WHITE
            text.isFakeBoldText = true
            text.textAlign = Paint.Align.CENTER
            text.textSize = 15 * d
            c.drawText("${m.point.letter}·${m.count}", x, y + 5 * d, text)
            text.textSize = 13 * d
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) {
            markers.firstOrNull { hypot(e.x - it.point.mapX * width, e.y - it.point.mapY * height) < RADIUS * d }?.let {
                performClick()
                onMarkerClick?.invoke(it.point)
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    private companion object { const val RADIUS = 46f }
}
