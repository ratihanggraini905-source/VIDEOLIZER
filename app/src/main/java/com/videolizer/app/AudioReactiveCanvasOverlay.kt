package com.videolizer.app

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import androidx.media3.effect.CanvasOverlay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Dynamic Media3 overlay driven by decoded PCM amplitude, not a synthetic animation. */
@androidx.media3.common.util.UnstableApi
class AudioReactiveCanvasOverlay(
    private val levels: FloatArray,
    private val style: GayaVisualizer,
    private val argb: Int,
    private val opacity: Float,
    private val sensitivity: Float,
    private val timeOffsetMs: Long = 0L
) : CanvasOverlay(true) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
        canvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (levels.isEmpty()) return
        val timeMs = presentationTimeUs / 1000L + timeOffsetMs
        val index = (timeMs / 100L).toInt().coerceIn(0, levels.lastIndex)
        val level = (levels[index] * sensitivity).coerceIn(0f, 1f)
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val baseAlpha = (opacity.coerceIn(0f, 1f) * 255f).toInt()
        val sourceColor = argb
        val resolvedColor = android.graphics.Color.argb(baseAlpha, android.graphics.Color.red(sourceColor), android.graphics.Color.green(sourceColor), android.graphics.Color.blue(sourceColor))
        paint.color = resolvedColor
        fillPaint.color = resolvedColor
        paint.strokeWidth = (h * 0.006f).coerceAtLeast(2f)
        paint.style = Paint.Style.STROKE
        val centerX = w / 2f
        val centerY = h * 0.78f
        when (style) {
            GayaVisualizer.BATANG, GayaVisualizer.GARIS, GayaVisualizer.CERMIN, GayaVisualizer.TITIK -> {
                val count = 48
                val slot = w / count
                for (i in 0 until count) {
                    val shape = 0.25f + 0.75f * (0.5f + 0.5f * sin(i * 0.43f))
                    val height = h * (0.015f + level * shape * 0.22f)
                    val x = (i + 0.5f) * slot
                    when (style) {
                        GayaVisualizer.GARIS -> canvas.drawLine(x, centerY, x, centerY - height * 2f, paint)
                        GayaVisualizer.CERMIN -> canvas.drawLine(x, centerY - height, x, centerY + height, paint)
                        GayaVisualizer.TITIK -> canvas.drawCircle(x, centerY - height, (h * 0.006f + height * 0.08f).coerceAtLeast(2f), fillPaint)
                        else -> canvas.drawRoundRect(x - slot * 0.28f, centerY - height, x + slot * 0.28f, centerY, slot * 0.2f, slot * 0.2f, fillPaint)
                    }
                }
            }
            GayaVisualizer.LINGKARAN, GayaVisualizer.CINCIN, GayaVisualizer.RADIAL -> {
                val radius = h * 0.11f
                canvas.drawCircle(centerX, h * 0.5f, radius + level * h * 0.06f, paint)
                if (style == GayaVisualizer.CINCIN) {
                    canvas.drawCircle(centerX, h * 0.5f, radius * 0.62f + level * h * 0.025f, paint)
                }
                val count = if (style == GayaVisualizer.RADIAL) 72 else 48
                for (i in 0 until count) {
                    val angle = (2.0 * PI * i / count).toFloat()
                    val local = 0.2f + 0.8f * (0.5f + 0.5f * sin(i * 0.71f))
                    val inner = radius + h * 0.025f
                    val outer = inner + h * (0.015f + level * local * 0.13f)
                    canvas.drawLine(centerX + cos(angle) * inner, h * 0.5f + sin(angle) * inner, centerX + cos(angle) * outer, h * 0.5f + sin(angle) * outer, paint)
                }
            }
            GayaVisualizer.GELOMBANG, GayaVisualizer.GELOMBANG_GANDA -> {
                val layers = if (style == GayaVisualizer.GELOMBANG_GANDA) 2 else 1
                repeat(layers) { layer ->
                    val path = Path()
                    for (i in 0..180) {
                        val x = w * i / 180f
                        val envelope = 0.25f + 0.75f * absSin(i * 0.07f)
                        val y = h * (0.5f + (if (layer == 0) -1f else 1f) * sin(i * 0.085f) * level * envelope * 0.22f)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, paint)
                }
            }
            GayaVisualizer.PARTIKEL -> {
                for (i in 0 until 64) {
                    val x = ((i * 97) % 997) / 997f * w
                    val y = h * (0.35f + ((i * 53) % 613) / 1000f)
                    val radius = (h * 0.003f + level * h * 0.018f * ((i % 5 + 1) / 5f)).coerceAtLeast(1.5f)
                    canvas.drawCircle(x, y, radius, fillPaint)
                }
            }
        }
    }

    private fun absSin(value: Float): Float = kotlin.math.abs(sin(value))
}