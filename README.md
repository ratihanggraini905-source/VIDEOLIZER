# VIDEOLIZER

VIDEOLIZER adalah aplikasi Android untuk menyusun beberapa lagu MP3 dan foto/video menjadi satu berkas MP4 panjang.

## Konfigurasi
- Android Native menggunakan Kotlin dan Jetpack Compose.
- Minimum Android 10 (API 29).
- Antarmuka dan pesan aplikasi menggunakan Bahasa Indonesia.
- Pemrosesan media dilakukan di perangkat; tidak memerlukan login atau token API.
- Lagu dan visual dipasangkan berdasarkan urutan impor.
- Hasil ekspor disimpan ke Galeri pada folder Movies/VIDEOLIZER.

## Fitur yang sudah diimplementasikan
- Impor banyak berkas audio dan foto/video melalui pemilih dokumen Android.
- Mempertahankan akses URI media dan menyimpan daftar impor secara lokal.
- Menampilkan pasangan media, mengubah urutan pasangan, dan menghapus pasangan.
- Menyimpan beberapa proyek lokal berdasarkan nama, termasuk media dan pengaturan editor, visualizer, serta timeline.
- Editor teks: isi, ukuran, warna, dan posisi; tersedia mode Global dan Individual.
- Editor visual: mode tampilan, skala, posisi, dan rotasi; tersedia mode Global dan Individual.
- Timeline per lagu: atur titik mulai dan akhir, reset rentang, lalu terapkan pemotongan ke audio dan durasi visual saat ekspor.
- Ekspor menggunakan AndroidX Media3 Transformer:
  - Foto ditahan sepanjang durasi lagu setelah pemotongan.
  - Video visual diulang agar durasi visual mengikuti lagu.
  - Audio bawaan video visual dihapus; audio lagu pilihan digunakan.
  - Pengaturan teks dan transformasi visual diterapkan pada proses ekspor.
  - Progres render MP4 ditampilkan.
- Studio Visualizer dengan 10 gaya, pilihan warna, transparansi, sensitivitas, dan pratinjau audio.
- Visualizer ekspor menggunakan level amplitudo dari audio PCM yang didekode, kemudian digambar sebagai overlay dinamis pada frame video.
- Hasil MP4 disimpan ke Galeri/Movies/VIDEOLIZER.

## 10 gaya visualizer
1. Batang Spektrum
2. Lingkaran
3. Gelombang
4. Garis Spektrum
5. Spektrum Radial
6. Partikel
7. Cincin Berdenyut
8. Gelombang Ganda
9. Titik Spektrum
10. Spektrum Cermin

## Hal yang masih harus diverifikasi
- Pengujian ekspor end-to-end di perangkat Android fisik, termasuk Samsung Galaxy A05/Android 14.
- Memastikan sinkronisasi visualizer, audio, dan potongan klip pada MP3 dengan durasi panjang.
- Pengujian variasi codec audio/video, resolusi, ukuran berkas, dan kondisi ruang penyimpanan.
- Memastikan izin URI media tetap valid setelah aplikasi ditutup, perangkat dimulai ulang, dan proyek dibuka kembali.
- Memeriksa hasil visual dan audio MP4 akhir di pemutar video Android.

## Build dan batas verifikasi
GitHub Actions menjalankan `gradle --no-daemon assembleDebug`. Build yang berhasil membuktikan kode dapat dikompilasi, bukan membuktikan seluruh fitur sudah diuji di perangkat. APK Debug ditujukan untuk pengujian, bukan rilis produksi.

## Teknologi
- Kotlin dan Jetpack Compose
- AndroidX Media3 Transformer dan Effect 1.6.1
- Android MediaCodec/MediaExtractor untuk membaca level amplitudo PCM
- SharedPreferences untuk penyimpanan lokal
- Minimum SDK 29
