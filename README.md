# MyScanner

Aplikasi Android untuk memindai kertas, struk, dan kwitansi. Hasil yang disimpan diratakan dan diperjelas agar terlihat seperti pindaian printer, bukan foto biasa.

## Fitur

- Ambil foto dengan kamera
- Deteksi tepi dokumen otomatis, potong, dan koreksi perspektif
- Rapikan hasil: ratakan pencahayaan, pertegas kontras, serta mode berwarna, abu-abu, atau hitam putih
- Dokumen multihalaman
- Perpustakaan pindaian di perangkat
- Bagikan hasil sebagai PDF atau gambar lewat lembar berbagi Android

## Kebutuhan

- Android Studio Ladybug (2024.2) atau lebih baru
- JDK 17 atau lebih baru
- Android SDK Platform 35 dan Build-Tools 35
- Perangkat atau emulator Android 8.0 (API 26) ke atas dengan kamera

## Membuka dan menjalankan

1. Clone repositori ini, lalu buka foldernya di Android Studio.
2. Tunggu Gradle selesai sinkron. Jika diminta, pasang Android SDK 35.
3. Hubungkan ponsel Android dengan USB debugging, atau jalankan emulator yang memiliki kamera.
4. Pilih konfigurasi **app**, lalu tekan **Run**.
5. Saat pertama memindai, izinkan akses kamera.

Dari terminal, setelah `ANDROID_HOME` mengarah ke Android SDK:

```bash
./gradlew assembleDebug
```

Berkas APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`. Pasang dengan:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Alur pindai

1. Di **Perpustakaan**, ketuk **Pindai**.
2. Posisikan dokumen di bingkai, lalu ambil foto.
3. Aplikasi mendeteksi sudut kertas. Geser sudut jika tepinya belum pas, lalu ketuk **Lanjutkan**.
4. Pilih **Berwarna**, **Abu-abu**, atau **Hitam putih**.
5. Ketuk **Tambah halaman** untuk halaman berikutnya, atau **Simpan** untuk memasukkan dokumen ke perpustakaan.
6. Buka dokumen untuk mengubah nama, menambah atau menghapus halaman, lalu **Bagikan PDF** atau **Bagikan gambar**. Berkas dikirim melalui lembar berbagi sistem ke aplikasi lain.

Pindaian disimpan hanya di penyimpanan internal aplikasi.
