# VIDEOLIZER

VIDEOLIZER adalah aplikasi Android untuk menyusun beberapa lagu MP3 dan foto/video menjadi satu berkas MP4 panjang.

## Konfigurasi
- Android Native menggunakan Kotlin dan Jetpack Compose.
- Minimum Android 10 (API 29).
- Antarmuka dan pesan aplikasi menggunakan Bahasa Indonesia.
- Pemrosesan media dilakukan di perangkat; tidak memerlukan login atau token API.
- Lagu dan visual dipasangkan berdasarkan urutan impor.
- Hasil ekspor ditujukan sebagai satu video MP4 di Galeri/Movies/VIDEOLIZER.

## Fitur yang sudah ada di kode
- Impor banyak berkas audio dan foto/video melalui pemilih dokumen Android.
- Mempertahankan akses URI media dan menyimpan daftar impor secara lokal.
- Menampilkan pasangan media, mengubah urutan pasangan, dan menghapus pasangan.
- Menyimpan judul proyek lokal.
- Editor teks: isi, ukuran, warna, dan posisi; tersedia mode Global dan Individual.
- Editor visual: mode tampilan, skala, posisi, dan rotasi; tersedia mode Global dan Individual.
- Ekspor menggunakan AndroidX Media3 Transformer:
  - Foto ditahan sepanjang durasi lagu pasangannya.
  - Video visual diulang dari awal sampai durasi lagu terpenuhi.
  - Audio bawaan video visual dihapus; audio lagu pilihan digunakan.
  - Pengaturan teks dan transformasi visual diterapkan pada proses ekspor.
- Studio Visualizer menyediakan 10 gaya, pilihan warna, transparansi, sensitivitas, serta pratinjau audio reaktif jika perangkat mengizinkan Android Visualizer API.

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

## Pekerjaan yang masih diperlukan sebelum dinyatakan final
- Mengintegrasikan visualizer ke MP4 hasil ekspor. Saat ini visualizer hanya tersedia di layar pratinjau.
- Timeline penyuntingan yang lengkap, termasuk scrub, trim, dan pratinjau seluruh segmen.
- Penyimpanan dan pengelolaan beberapa proyek terpisah; saat ini data proyek masih berupa satu proyek lokal.
- Memastikan seluruh mode Global/Individual, tata letak, dan perilaku ekspor melalui pengujian fungsional.
- Pengujian pada perangkat Android fisik, termasuk Samsung Galaxy A05/Android 14, berkas panjang, variasi codec, dan kondisi penyimpanan.

## Build
GitHub Actions menjalankan `gradle --no-daemon assembleDebug`. Build APK yang berhasil hanya membuktikan kode dapat dikompilasi; belum membuktikan seluruh fitur bekerja di perangkat. APK Debug bukan rilis produksi.

## Teknologi
- Kotlin dan Jetpack Compose
- AndroidX Media3 Transformer 1.5.1
- SharedPreferences untuk penyimpanan lokal
- Minimum SDK 29
