# VIDEOLIZER

Aplikasi Android untuk menyusun banyak lagu MP3 menjadi satu video panjang dengan pasangan foto/video, teks, dan audio visualizer overlay.

## Ketentuan proyek
- Android Native menggunakan Kotlin dan Jetpack Compose.
- Minimum Android 10 (API 29).
- Antarmuka, menu, petunjuk, dan pesan aplikasi menggunakan Bahasa Indonesia.
- Tidak wajib login dan tidak membutuhkan token API untuk fungsi inti.
- Satu lagu dipasangkan dengan satu foto atau video berdasarkan urutan.
- Semua pasangan disusun menjadi satu video MP4 panjang.
- Pengaturan Global dan Individual untuk teks, visual, dan visualizer.
- Visualizer berupa overlay transparan, dapat dipindahkan, diubah ukuran, warna, dan transparansinya.
- Pratinjau dan hasil ekspor harus menggunakan transformasi/posisi yang sama.

## 10 gaya visualizer yang direncanakan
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

## Status saat ini
Kerangka awal proyek Android dan layar beranda dasar sudah ditambahkan. Fitur impor media, pemasangan otomatis, mesin visualizer, editor, penyimpanan proyek, dan ekspor video masih perlu diimplementasikan dan diuji.

## Teknologi awal
- Kotlin, Jetpack Compose
- Android Media3 Transformer untuk proses ekspor
- Room untuk penyimpanan proyek (tahap integrasi berikutnya)
- Minimum SDK 29
