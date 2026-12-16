package com.videolizer.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Sepuluh gaya overlay visualizer. */
enum class GayaVisualizer(val judul: String) {
    BATANG("Batang Spektrum"),
    LINGKARAN("Lingkaran"),
    GELOMBANG("Gelombang"),
    GARIS("Garis Spektrum"),
    RADIAL("Spektrum Radial"),
    PARTIKEL("Partikel"),
    CINCIN("Cincin Berdenyut"),
    GELOMBANG_GANDA("Gelombang Ganda"),
    TITIK("Titik Spektrum"),
    CERMIN("Spektrum Cermin")
}

data class PengaturanVisualizer(
    val gaya: GayaVisualizer = GayaVisualizer.BATANG,
    val warna: Color = Color(0xFFD6B15E),
    val transparansi: Float = 0.9f,
    val sensitivitas: Float = 1f,
    val global: Boolean = true
)

/**
 * Overlay transparan yang dapat dipindahkan dan diubah ukurannya dengan gestur dua jari.
 * Nilai amplitudo harus dipasok oleh penganalisis audio; rentang yang disarankan 0f..1f.
 */
@Composable
fun VisualizerOverlay(
    amplitudo: Float,
    pengaturan: PengaturanVisualizer,
    modifier: Modifier = Modifier,
    dapatDigeser: Boolean = true
) {
    var posisi by remember { mutableStateOf(Offset.Zero) }
    var skala by remember { mutableFloatStateOf(1f) }
    val level = (amplitudo * pengaturan.sensitivitas).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .offset { IntOffset(posisi.x.roundToInt(), posisi.y.roundToInt()) }
            .size(width = 280.dp, height = 112.dp)
            .pointerInput(dapatDigeser) {
                if (dapatDigeser) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        posisi += pan
                        skala = (skala * zoom).coerceIn(0.45f, 2.8f)
                    }
                }
            }
    ) {
        Canvas(Modifier.size(width = (280 * skala).dp, height = (112 * skala).dp)) {
            val w = size.width
            val h = size.height
            val color = pengaturan.warna.copy(alpha = pengaturan.transparansi.coerceIn(0f, 1f))
            val center = Offset(w / 2f, h / 2f)
            val count = 36
            val barWidth = w / (count * 1.8f)
            val gap = barWidth * 0.8f

            when (pengaturan.gaya) {
                GayaVisualizer.BATANG, GayaVisualizer.GARIS,
                GayaVisualizer.CERMIN -> {
                    for (i in 0 until count) {
                        val wave = (0.12f + 0.88f * ((sin(i * 0.57f + level * 5f) + 1f) / 2f)) * level
                        val x = i * (barWidth + gap) + barWidth / 2f
                        val height = h * (0.08f + wave * 0.78f)
                        when (pengaturan.gaya) {
                            GayaVisualizer.CERMIN -> {
                                drawLine(color, Offset(x, center.y - height / 2), Offset(x, center.y + height / 2), barWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                            GayaVisualizer.GARIS -> {
                                drawLine(color, Offset(x, center.y - height / 2), Offset(x, center.y + height / 2), (barWidth * 0.45f).coerceAtLeast(1f))
                            }
                            else -> {
                                drawLine(color, Offset(x, h * 0.92f), Offset(x, h * 0.92f - height), barWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                        }
                    }
                }
                GayaVisualizer.LINGKARAN, GayaVisualizer.CINCIN -> {
                    val radius = h * (if (pengaturan.gaya == GayaVisualizer.LINGKARAN) 0.25f else 0.31f)
                    drawCircle(color.copy(alpha = color.alpha * 0.35f), radius = radius + level * 9f, center = center, style = Stroke(width = 3f))
                    drawCircle(color, radius = radius, center = center, style = Stroke(width = 2.5f + level * 3f))
                    for (i in 0 until 48) {
                        val angle = (2.0 * PI * i / 48.0).toFloat()
                        val outer = radius + 8f + level * (12f + 16f * ((i % 7) / 6f))
                        val inner = radius + 3f
                        drawLine(
                            color,
                            Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                            Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                            2.5f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
                GayaVisualizer.GELOMBANG, GayaVisualizer.GELOMBANG_GANDA -> {
                    val layers = if (pengaturan.gaya == GayaVisualizer.GELOMBANG_GANDA) 2 else 1
                    repeat(layers) { layer ->
                        val path = Path()
                        for (i in 0..120) {
                            val x = w * i / 120f
                            val phase = i / 120f * 2f * PI.toFloat() * 2.5f
                            val y = h / 2f + sin(phase + level * 4f + layer * 0.8f) * (h * (0.12f + level * 0.25f)) * (if (layer == 1) -0.65f else 1f)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, if (layer == 1) color.copy(alpha = color.alpha * 0.55f) else color, style = Stroke(width = 3f))
                    }
                }
                GayaVisualizer.RADIAL -> {
                    for (i in 0 until 72) {
                        val angle = (2.0 * PI * i / 72.0).toFloat()
                        val inner = h * 0.18f
                        val outer = inner + h * (0.08f + level * (0.12f + 0.12f * ((i % 9) / 8f)))
                        drawLine(
                            color,
                            Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                            Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                            2.4f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
                GayaVisualizer.PARTIKEL, GayaVisualizer.TITIK -> {
                    for (i in 0 until 48) {
                        val x = w * ((i * 37 % 97) / 97f)
                        val yBase = h * ((i * 19 % 89) / 89f)
                        val drift = (sin(i * 1.7f + level * 7f) * level * 18f)
                        val radius = if (pengaturan.gaya == GayaVisualizer.PARTIKEL) 1.5f + level * (i % 4 + 1) else 2.2f + level * 2f
                        drawCircle(color, radius, Offset(x, yBase + drift))
                    }
                }
            }
        }
    }
}
