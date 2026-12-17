# MyScanner

Aplikasi Android untuk memindai kertas, struk, dan kwitansi. Hasil yang disimpan diratakan dan diperjelas agar terlihat seperti pindaian printer, bukan foto biasa. Tidak ada akun dan tidak ada watermark pada berkas yang dibagikan.

## Fitur

- Ambil foto dengan tombol rana, lengkap dengan lampu kilat
- Garis tepi langsung di kamera, lalu potong otomatis
- Sesuaikan sudut dan putar halaman
- Rapikan hasil secara bawaan: kertas lebih putih, teks lebih tegas, bayangan berkurang
- Filter berwarna, abu-abu, hitam putih, dan pembersihan lebih lembut untuk struk pudar
- Ulangi foto atau hapus halaman yang gagal
- Dokumen multihalaman dengan tinjauan sebelum disimpan
- Impor foto yang sudah ada di ponsel
- Simpan di perangkat tanpa akun, beri nama, dan lihat daftar pindaian
- Bagikan PDF lewat lembar berbagi Android
- Bagikan gambar JPEG; jika dokumen punya lebih dari satu halaman, bagikan per halaman

## Kebutuhan

- Android Studio Ladybug (2024.2) atau lebih baru
- JDK 17 atau lebih baru
- Android SDK Platform 35 dan Build-Tools 35
- Perangkat atau emulator Android 8.0 (API 26) ke atas

## Membuka dan menjalankan

1. Clone repositori ini, lalu buka foldernya di Android Studio.
2. Tunggu Gradle selesai sinkron. Jika diminta, pasang Android SDK 35.
3. Hubungkan ponsel Android dengan USB debugging, atau jalankan emulator.
4. Pilih konfigurasi **app**, lalu tekan **Run**.
5. Saat pertama memindai, izinkan akses kamera. Impor foto memakai pemilih foto sistem.

Dari terminal, setelah `ANDROID_HOME` mengarah ke Android SDK:

```bash
./gradlew assembleDebug
```

Berkas APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`. Pasang dengan:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Alur pindai

1. Di **Perpustakaan**, ketuk **Pindai** atau **Impor foto**.
2. Di kamera, garis kuning mengikuti tepi dokumen. Ketuk tombol rana, atau impor foto lain.
3. Geser sudut jika perlu, putar halaman, lalu ketuk **Lanjutkan**.
4. Pilih **Berwarna**, **Abu-abu**, **Hitam putih**, atau **Struk pudar**. Putar atau ulangi foto bila hasilnya belum benar.
5. Ketuk **Tambah halaman** untuk halaman berikutnya, atau **Tinjau halaman**.
6. Di tinjauan, beri nama dokumen, hapus halaman yang gagal, lalu **Simpan**.
7. Buka dokumen untuk memeriksa halaman, lalu **Bagikan PDF** atau **Bagikan gambar** / **Bagikan halaman ini**. Berkas dikirim melalui lembar berbagi sistem.

Pindaian disimpan hanya di penyimpanan internal aplikasi.
