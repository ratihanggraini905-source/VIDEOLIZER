package com.videolizer.app

import android.media.audiofx.Visualizer
import kotlin.math.hypot

/**
 * Membaca FFT dari sesi pemutar audio aplikasi.
 * Gunakan hanya setelah izin RECORD_AUDIO diberikan dan pemutar menyediakan audioSessionId.
 */
class AudioSpectrumAnalyzer(
    audioSessionId: Int,
    private val onAmplitude: (Float) -> Unit
) : AutoCloseable {

    private var visualizer: Visualizer? = null

    init {
        try {
            val capture = Visualizer.getCaptureSizeRange()
            val size = capture[1].coerceAtMost(1024)
            visualizer = Visualizer(audioSessionId).apply {
                captureSize = size
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer,
                            waveform: ByteArray,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer,
                            fft: ByteArray,
                            samplingRate: Int
                        ) {
                            if (fft.size < 4) {
                                onAmplitude(0f)
                                return
                            }
                            var total = 0.0
                            var bins = 0
                            var index = 2
                            while (index + 1 < fft.size) {
                                val real = fft[index].toInt()
                                val imaginary = fft[index + 1].toInt()
                                total += hypot(real.toDouble(), imaginary.toDouble())
                                bins++
                                index += 2
                            }
                            val average = if (bins == 0) 0.0 else total / bins
                            onAmplitude((average / 72.0).toFloat().coerceIn(0f, 1f))
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
        } catch (_: RuntimeException) {
            visualizer?.release()
            visualizer = null
            onAmplitude(0f)
        } catch (_: SecurityException) {
            visualizer?.release()
            visualizer = null
            onAmplitude(0f)
        }
    }

    override fun close() {
        val active = visualizer
        if (active != null) {
            try {
                active.enabled = false
                active.release()
            } catch (_: RuntimeException) {
                // Sesi audio mungkin sudah dihentikan oleh pemutar.
            }
        }
        visualizer = null
    }
}
