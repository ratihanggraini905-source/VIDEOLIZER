package com.videolizer.app

import android.net.Uri
import androidx.compose.ui.graphics.Color

data class PengaturanTeks(
    val isi: String = "",
    val ukuranSp: Float = 28f,
    val warna: Color = Color.White,
    val posisiX: Float = 0.5f,
    val posisiY: Float = 0.82f,
    val tampil: Boolean = true
)

data class PengaturanVisual(
    val modeIsi: ModeTampilanVisual = ModeTampilanVisual.PENUH,
    val skala: Float = 1f,
    val posisiX: Float = 0.5f,
    val posisiY: Float = 0.5f,
    val putarDerajat: Float = 0f
)

enum class ModeTampilanVisual(val label: String) {
    PENUH("Penuhi layar"),
    SESUAI("Sesuaikan"),
    POTONG("Potong"),
    BURAM("Latar buram")
}

data class KlipLagu(
    val id: String,
    val judul: String,
    val uriLagu: Uri,
    val uriVisual: Uri?,
    val durasiMs: Long = 0L,
    val teks: PengaturanTeks = PengaturanTeks(),
    val visual: PengaturanVisual = PengaturanVisual(),
    val visualizer: PengaturanVisualizer = PengaturanVisualizer()
)

data class PengaturanProyek(
    val judul: String = "Proyek VIDEOLIZER",
    val lebar: Int = 1920,
    val tinggi: Int = 1080,
    val frameRate: Int = 30,
    val bitrate: Int = 12_000_000,
    val teksGlobal: PengaturanTeks = PengaturanTeks(),
    val visualGlobal: PengaturanVisual = PengaturanVisual(),
    val visualizerGlobal: PengaturanVisualizer = PengaturanVisualizer()
)
