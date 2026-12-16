# VIDEOLIZER

VIDEOLIZER adalah aplikasi Android editor video musik untuk menyusun beberapa lagu MP3 dan foto/video menjadi satu berkas MP4 panjang.

## Ketentuan proyek
- Android Native menggunakan Kotlin dan Jetpack Compose.
- Minimum Android 10 (API 29).
- Antarmuka, menu, petunjuk, dan pesan aplikasi menggunakan Bahasa Indonesia.
- Fungsi inti berjalan lokal tanpa login atau token API.
- Lagu dan visual dipasangkan berdasarkan urutan impor.
- Hasil akhir ditujukan sebagai satu video MP4.
- Pengaturan teks, visual, dan visualizer nantinya mendukung mode Global dan Individual.

## Fitur yang sudah tersedia di kode
- Memilih banyak berkas audio dan banyak foto/video melalui pemilih dokumen Android.
- Menyimpan daftar URI media yang diimpor agar tetap tersedia setelah aplikasi dibuka kembali.
- Menampilkan pasangan lagu dan visual berdasarkan urutan.
- Layar awal dan Studio Visualizer dengan 10 pilihan gaya, warna, transparansi, sensitivitas, dan kontrol geser/ubah ukuran overlay pada pratinjau.
- Mesin ekspor MP4 berbasis AndroidX Media3 Transformer:
  - Foto ditampilkan sepanjang durasi lagu yang dipasangkan.
  - Video pendek diulang dari awal sampai durasi lagu terpenuhi.
  - Audio bawaan video visual dibuang; trek MP3 yang dipilih menjadi audio hasil.
  - Hasil ekspor disimpan ke Galeri pada folder Movies/VIDEOLIZER.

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

## Bagian yang belum selesai / belum terverifikasi
- Editor teks lengkap dan overlay teks pada video hasil.
- Editor visual untuk crop, fit, posisi, dan rotasi per klip.
- Timeline dengan durasi dan pengaturan tiap lagu.
- Penyimpanan proyek lengkap (judul, urutan, pengaturan teks/visual/visualizer); saat ini yang disimpan baru daftar URI media.
- Menghubungkan amplitudo audio nyata ke visualizer saat pratinjau dan ekspor. Pratinjau visualizer saat ini masih menggunakan amplitudo contoh.
- Memastikan pengaturan Global dan Individual benar-benar diterapkan ke hasil ekspor.
- Pengujian ekspor pada perangkat Android fisik, termasuk variasi codec, resolusi, kanal audio, dan berkas besar.

## Pemeriksaan build
GitHub Actions menjalankan `gradle --no-daemon assembleDebug` pada setiap perubahan ke branch `main`. Build APK Debug berhasil pada commit yang tercatat di riwayat Actions; keberhasilan build belum sama dengan pengujian fungsional di perangkat.

## Teknologi
- Kotlin dan Jetpack Compose
- AndroidX Media3 Transformer 1.5.1
- SharedPreferences untuk daftar media yang diimpor
- Minimum SDK 29
