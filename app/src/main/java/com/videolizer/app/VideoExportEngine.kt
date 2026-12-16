package com.videolizer.app

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.common.util.UnstableApi
import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.ScaleAndRotateTransformation
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * Ekspor pasangan lagu + foto/video menjadi satu MP4.
 *
 * Foto ditahan selama durasi lagu. Video pendek diulang dari awal agar durasi
 * visual tetap mengikuti lagu. Audio asli video sumber dibuang; hanya MP3
 * yang dipilih pengguna menjadi audio hasil.
 */
@OptIn(UnstableApi::class)
object VideoExportEngine {

    @Volatile private var activeTransformer: Transformer? = null
    @Volatile private var preparingExport: Boolean = false

    data class PasanganMedia(val audio: Uri, val visual: Uri, val nama: String, val pengaturan: PengaturanEditorKlip? = null, val trimStartMs: Long = 0L, val trimEndMs: Long = 0L)

    fun export(
        context: Context,
        pasangan: List<PasanganMedia>,
        onStarted: () -> Unit,
        onSuccess: (Uri) -> Unit,
        onError: (String) -> Unit,
        onProgress: (Int) -> Unit = {}
    ) {
        if (pasangan.isEmpty()) {
            onError("Belum ada pasangan lagu dan visual untuk diekspor.")
            return
        }
        synchronized(this) {
            if (activeTransformer != null || preparingExport) {
                onError("Ekspor lain masih berjalan. Tunggu sampai proses sebelumnya selesai.")
                return
            }
            preparingExport = true
        }
        val appContext = context.applicationContext
        onStarted()
        Thread({
            try {
                val visualizerSettings = loadVisualizerSettings(appContext)
                val audioLevels = if (visualizerSettings != null) {
                    pasangan.map { AudioAmplitudeSampler.sample(appContext, it.audio) }
                } else emptyList()
                Handler(Looper.getMainLooper()).post {
                    preparingExport = false
                    exportPrepared(appContext, pasangan, onStarted, onSuccess, onError, onProgress, audioLevels, visualizerSettings)
                }
            } catch (error: Exception) {
                Handler(Looper.getMainLooper()).post {
                    preparingExport = false
                    onError("Tidak dapat menyiapkan visualizer dari audio: " + (error.localizedMessage ?: "format audio tidak didukung") + ".")
                }
            }
        }, "VIDEOLIZER-Audio-Sampler").start()
    }

    private fun loadVisualizerSettings(context: Context): PengaturanVisualizer? {
        val raw = context.getSharedPreferences("videolizer_visualizer", Context.MODE_PRIVATE)
            .getString("settings", "{}") ?: "{}"
        val saved = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        if (!saved.optBoolean("aktif", false) || !saved.optBoolean("global", true)) return null
        val style = runCatching { GayaVisualizer.valueOf(saved.optString("gaya", "BATANG")) }
            .getOrDefault(GayaVisualizer.BATANG)
        return PengaturanVisualizer(
            gaya = style,
            warna = Color(saved.optLong("warna", 0xFFD6B15E)),
            transparansi = saved.optDouble("transparansi", 0.9).toFloat().coerceIn(0f, 1f),
            sensitivitas = saved.optDouble("sensitivitas", 1.0).toFloat().coerceIn(0.1f, 3f),
            global = true
        )
    }

    private fun exportPrepared(
        context: Context,
        pasangan: List<PasanganMedia>,
        onStarted: () -> Unit,
        onSuccess: (Uri) -> Unit,
        onError: (String) -> Unit,
        onProgress: (Int) -> Unit,
        audioLevels: List<FloatArray>,
        visualizerSettings: PengaturanVisualizer?
    ) {
        if (pasangan.isEmpty()) {
            onError("Belum ada pasangan lagu dan visual untuk diekspor.")
            return
        }

        if (activeTransformer != null) {
            onError("Ekspor lain masih berjalan. Tunggu sampai proses sebelumnya selesai.")
            return
        }

        val appContext = context.applicationContext
        val temporaryOutput = File(appContext.cacheDir, "videolizer-${System.currentTimeMillis()}.mp4")

        try {
            val audioItems = ArrayList<EditedMediaItem>()
            val videoItems = ArrayList<EditedMediaItem>()

            pasangan.forEachIndexed { index, pair ->
                val audioDurationMs = durationMs(appContext, pair.audio)
                require(audioDurationMs > 0L) {
                    "Durasi lagu ke-${index + 1} tidak dapat dibaca. Pastikan berkas audio dapat dibuka."
                }

                val trimStartMs = pair.trimStartMs.coerceIn(0L, (audioDurationMs - 1000L).coerceAtLeast(0L))
                val trimEndMs = (if (pair.trimEndMs <= 0L) audioDurationMs else pair.trimEndMs)
                    .coerceIn((trimStartMs + 1000L).coerceAtMost(audioDurationMs), audioDurationMs)
                val clipDurationMs = trimEndMs - trimStartMs
                require(clipDurationMs >= 1000L) { "Rentang potong lagu ke-${index + 1} terlalu pendek." }

                val audioMedia = MediaItem.Builder()
                    .setUri(pair.audio)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs)
                            .setEndPositionMs(trimEndMs)
                            .build()
                    )
                    .build()
                audioItems += EditedMediaItem.Builder(audioMedia)
                    .setRemoveVideo(true)
                    .build()

                val mime = appContext.contentResolver.getType(pair.visual).orEmpty()
                if (mime.startsWith("image/")) {
                    val still = MediaItem.Builder()
                        .setUri(pair.visual)
                        .setImageDurationMs(clipDurationMs)
                        .build()
                    videoItems += EditedMediaItem.Builder(still)
                        .setFrameRate(30)
                        .setEffects(createEffects(pair.pengaturan, visualizerSettings, audioLevels.getOrNull(index), trimStartMs))
                        .build()
                } else if (mime.startsWith("video/")) {
                    val sourceDurationMs = durationMs(appContext, pair.visual)
                    require(sourceDurationMs > 0L) {
                        "Durasi video visual ke-${index + 1} tidak dapat dibaca."
                    }

                    var remainingMs = clipDurationMs
                    var visualStartMs = trimStartMs % sourceDurationMs
                    var segmentOffsetMs = 0L
                    if (sourceDurationMs - visualStartMs in 1L..999L) visualStartMs = 0L
                    while (remainingMs > 0L) {
                        val segmentMs = minOf(sourceDurationMs - visualStartMs, remainingMs)
                        val clip = MediaItem.Builder()
                            .setUri(pair.visual)
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(visualStartMs)
                                    .setEndPositionMs(visualStartMs + segmentMs)
                                    .build()
                            )
                            .build()
                        videoItems += EditedMediaItem.Builder(clip)
                            .setRemoveAudio(true)
                            .setFrameRate(30)
                            .setEffects(createEffects(pair.pengaturan, visualizerSettings, audioLevels.getOrNull(index), trimStartMs + segmentOffsetMs))
                            .build()
                        remainingMs -= segmentMs
                        segmentOffsetMs += segmentMs
                        visualStartMs = 0L
                    }
                } else {
                    throw IllegalArgumentException(
                        "Format visual pasangan ke-${index + 1} tidak dikenali. Pilih foto JPG/PNG atau video yang didukung Android."
                    )
                }
            }

            require(videoItems.isNotEmpty() && audioItems.isNotEmpty()) {
                "Susunan media belum lengkap."
            }

            val videoSequence = EditedMediaItemSequence.Builder(videoItems).build()
            val audioSequence = EditedMediaItemSequence.Builder(audioItems).build()
            val composition = Composition.Builder(videoSequence, audioSequence).build()

            val progressHandler = Handler(Looper.getMainLooper())
            val progressHolder = ProgressHolder()
            lateinit var progressPoll: Runnable
            progressPoll = object : Runnable {
                override fun run() {
                    val current = activeTransformer ?: return
                    val state = current.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress.coerceIn(0, 100))
                    }
                    if (activeTransformer != null) progressHandler.postDelayed(this, 500L)
                }
            }

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, result: ExportResult) {
                    activeTransformer = null
                    progressHandler.removeCallbacks(progressPoll)
                    onProgress(100)
                    Thread({
                        try {
                            val savedUri = saveToGallery(appContext, temporaryOutput)
                            temporaryOutput.delete()
                            Handler(Looper.getMainLooper()).post { onSuccess(savedUri) }
                        } catch (error: Exception) {
                            temporaryOutput.delete()
                            val message = "Video selesai dibuat, tetapi gagal disimpan ke Galeri: ${error.message ?: "kesalahan penyimpanan"}"
                            Handler(Looper.getMainLooper()).post { onError(message) }
                        }
                    }, "VIDEOLIZER-Gallery-Save").start()
                }

                override fun onError(
                    composition: Composition,
                    result: ExportResult,
                    exception: ExportException
                ) {
                    activeTransformer = null
                    progressHandler.removeCallbacks(progressPoll)
                    temporaryOutput.delete()
                    onError("Ekspor gagal: ${exception.localizedMessage ?: "kesalahan pemrosesan media"}")
                }
            }

            val transformer = Transformer.Builder(appContext)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(listener)
                .build()

            activeTransformer = transformer
            transformer.start(composition, temporaryOutput.absolutePath)
            progressHandler.post(progressPoll)
        } catch (error: Exception) {
            activeTransformer = null
            temporaryOutput.delete()
            onError(error.localizedMessage ?: "Tidak dapat memulai proses ekspor.")
        }
    }


    private fun createEffects(
        settings: PengaturanEditorKlip?,
        visualizer: PengaturanVisualizer?,
        audioLevels: FloatArray?,
        audioOffsetMs: Long
    ): Effects {
        val effects = ArrayList<androidx.media3.common.Effect>()
        if (settings != null) {
            val skalaMode = when (settings.visualMode) {
                "POTONG" -> 1.15f
                "SESUAI" -> 0.9f
                else -> 1f
            }
            val skalaFinal = (settings.skalaVisual * skalaMode).coerceIn(0.35f, 2.5f)
            if (skalaFinal != 1f || settings.rotasiVisual != 0f) {
                effects += ScaleAndRotateTransformation.Builder()
                    .setScale(skalaFinal, skalaFinal)
                    .setRotationDegrees(settings.rotasiVisual)
                    .build()
            }
            if (settings.posisiVisualX != 0.5f || settings.posisiVisualY != 0.5f) {
                effects += MatrixTransformation { _ ->
                    Matrix().apply {
                        postTranslate((settings.posisiVisualX.coerceIn(0f, 1f) - 0.5f) * 0.8f,
                            (0.5f - settings.posisiVisualY.coerceIn(0f, 1f)) * 0.8f)
                    }
                }
            }
        }
        val overlays = ArrayList<androidx.media3.effect.TextureOverlay>()
        if (settings != null && settings.teks.isNotBlank()) {
            val bitmap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = settings.warnaTeks.toInt()
                textSize = settings.ukuranTeks.coerceIn(12f, 120f) * 2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(5f, 2f, 2f, android.graphics.Color.BLACK)
            }
            val x = settings.posisiTeksX.coerceIn(0f, 1f) * 1920f
            val y = settings.posisiTeksY.coerceIn(0f, 1f) * 1080f
            val lines = ArrayList<String>()
            var line = ""
            settings.teks.split(Regex("\\s+")).forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > 1800f && line.isNotEmpty()) {
                    lines += line
                    line = word
                } else line = candidate
            }
            if (line.isNotEmpty()) lines += line
            val lineHeight = paint.textSize * 1.2f
            val startY = y - ((lines.size - 1) * lineHeight / 2f)
            lines.forEachIndexed { index, text ->
                canvas.drawText(text, x, startY + index * lineHeight, paint)
            }
            overlays += BitmapOverlay.createStaticBitmapOverlay(bitmap)
        }
        if (visualizer != null && audioLevels != null && audioLevels.isNotEmpty()) {
            overlays += AudioReactiveCanvasOverlay(
                levels = audioLevels,
                style = visualizer.gaya,
                argb = visualizer.warna.value.toLong().toInt(),
                opacity = visualizer.transparansi,
                sensitivity = visualizer.sensitivitas,
                timeOffsetMs = audioOffsetMs
            )
        }
        if (overlays.isNotEmpty()) effects += OverlayEffect(overlays)
        return Effects(emptyList(), effects)
    }

    private fun durationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: RuntimeException) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveToGallery(context: Context, source: File): Uri {
        if (!source.exists() || source.length() == 0L) {
            throw IOException("Berkas hasil ekspor kosong.")
        }

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "VIDEOLIZER_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VIDEOLIZER")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val destination = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Android tidak dapat membuat berkas di Galeri.")

        try {
            resolver.openOutputStream(destination, "w")?.use { output ->
                FileInputStream(source).use { input -> input.copyTo(output) }
            } ?: throw IOException("Tidak dapat membuka lokasi penyimpanan Galeri.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(destination, ready, null, null)
            }
            return destination
        } catch (error: Exception) {
            resolver.delete(destination, null, null)
            throw error
        }
    }
}
