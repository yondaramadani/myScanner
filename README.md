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
- Ambil otomatis saat halaman diam, dengan sakelar yang terlihat; tombol rana tetap ada
- Pembersihan tambahan untuk bayangan, jari, dan noda
- Pelurusan kertas melengkung pada struk atau kwitansi terlipat
- Terapkan satu filter atau putaran ke semua halaman
- Geser urutan halaman, tambah halaman ke dokumen tersimpan, dan gabungkan dokumen
- Ukuran halaman PDF seperti A4
- Kompres PDF atau gambar saat berkas yang dibagikan besar
- Tag seperti struk dan kwitansi
- Baca teks di ponsel, utamakan bahasa Indonesia, lalu salin
- Ambil pedagang, tanggal, dan total struk jika terbaca
- Mode buku, kartu identitas, dan papan tulis
- Coretan, tanda tangan, dan PDF ber kata sandi, tanpa watermark
- Beberapa struk dalam satu foto jika tepinya dapat dipisah
- Susun beberapa struk kecil di satu halaman PDF
- Status gratis atau premium, dengan kode kupon untuk membuka premium

## Kebutuhan

- Android Studio Meerkat (2024.3.1) atau lebih baru
- JDK 17 atau lebih baru
- Android SDK Platform 36 dan Build-Tools 36
- Perangkat atau emulator Android 8.0 (API 26) ke atas

Identitas rilis:

- `applicationId`: `com.yondaramadani.myscanner`
- `versionCode`: `2`
- `versionName`: `1.1.0`
- `targetSdk`: `36`

Setiap unggahan berikutnya ke Google Play harus menaikkan `versionCode`.

## Membuka dan menjalankan

1. Clone repositori ini, lalu buka foldernya di Android Studio.
2. Tunggu Gradle selesai sinkron. Jika diminta, pasang Android SDK 36.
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
2. Di kamera, pilih mode **Dokumen**, **Buku**, **Kartu identitas**, **Papan tulis**, atau **Beberapa struk**. Garis kuning mengikuti tepi. Ketuk tombol rana, atau biarkan **Ambil otomatis** memotret saat halaman diam.
3. Geser sudut jika perlu, putar halaman, lalu ketuk **Lanjutkan**. Mode buku dan beberapa struk dapat langsung menambah beberapa halaman.
4. Pilih filter, nyalakan pembersihan noda atau pelurusan lengkungan, lalu putar atau ulangi foto bila hasilnya belum benar.
5. Ketuk **Tambah halaman** untuk halaman berikutnya, atau **Tinjau halaman**.
6. Di tinjauan, beri nama dan tag, geser urutan, hapus halaman yang gagal, lalu **Simpan**.
7. Buka dokumen untuk memeriksa halaman, membaca teks, menambah coretan atau tanda tangan, lalu **Bagikan PDF** atau **Bagikan gambar**. Pilih ukuran A4, kompres berkas besar, atau kata sandi PDF bila perlu. Berkas dikirim melalui lembar berbagi sistem.

Pindaian disimpan hanya di penyimpanan internal aplikasi. Cadangan Android dapat menyertakan data aplikasi jika pencadangan perangkat aktif.

## Gratis dan premium

Pindai, simpan, dan bagikan sebagai PDF atau gambar tetap gratis. Tidak ada kupon yang diperlukan untuk alur itu.

Premium dibuka dengan kode kupon. Di **Perpustakaan**, ketuk status **Gratis** atau **Premium**, tempel kupon, lalu **Buka premium**. Kupon yang sah menyimpan status premium di ponsel itu. Kupon yang tidak sah menampilkan pesan kesalahan dan aplikasi tetap gratis.

Aplikasi hanya berisi kunci publik untuk memeriksa kupon. Kunci privat tidak ikut di APK dan tidak boleh masuk repositori, karena APK bisa dibongkar.

## Membuat kupon

Alat ini dijalankan pemilik di luar aplikasi. Dibutuhkan Python 3 dan OpenSSL.

1. Simpan kunci privat pemilik di `tools/coupon/owner-private.pem`. Berkas itu tidak ada di repositori. Jika belum ada kunci sama sekali:

```bash
python3 tools/coupon/generate_coupon.py --init
```

Perintah itu menulis kunci privat ke `tools/coupon/owner-private.pem` dan kunci publik ke `app/src/main/res/raw/coupon_public.pem`. Simpan kunci privat hanya di komputer pemilik. Jangan commit berkas itu. Jika kunci publik di aplikasi sudah ada, jangan membuat kunci baru kecuali APK akan dibangun ulang.

2. Jika kunci publik di aplikasi berubah, bangun ulang bundel rilis sebelum mengunggahnya.

3. Buat kupon:

```bash
python3 tools/coupon/generate_coupon.py
```

Salin seluruh baris yang diawali `MS1.` dan berikan kepada pengguna.

## Kunci unggah Play

Google Play memakai Play App Signing. Pemilik membuat **kunci unggah**, menandatangani Android App Bundle dengan kunci itu, lalu mengunggah bundelnya. Google menyimpan kunci penandatanganan aplikasi. Jangan commit keystore, kata sandi, `keystore.properties`, atau kunci privat kupon.

Buat kunci unggah sekali, di komputer pemilik:

```bash
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Pada JDK 17 atau lebih baru, `keytool` membuat keystore PKCS12. Untuk jenis itu, kata sandi kunci harus sama dengan kata sandi keystore.

Simpan `upload-keystore.jks` dan kata sandinya di tempat pribadi, plus salinan cadangan di luar komputer kerja. Jika kunci unggah hilang, pemilik harus meminta reset kunci unggah di Play Console. Jangan memakai kunci debug untuk unggahan Play.

Salin `keystore.properties.example` menjadi `keystore.properties` di akar repositori, lalu isi:

```properties
storeFile=upload-keystore.jks
storePassword=kata-sandi-keystore
keyAlias=upload
keyPassword=kata-sandi-keystore
```

`storeFile` boleh berupa jalur absolut, atau jalur relatif terhadap akar repositori. Sebagai ganti berkas itu, atau untuk nilai yang masih kosong, Gradle membaca:

- `MYSCANNER_STORE_FILE`
- `MYSCANNER_STORE_PASSWORD`
- `MYSCANNER_KEY_ALIAS`
- `MYSCANNER_KEY_PASSWORD`

Jika keystore atau kata sandi belum ada, `bundleRelease` tetap berjalan dan menghasilkan bundel yang belum ditandatangani. Bundel itu tidak dapat diunggah ke Play.

## Membangun Android App Bundle

Setelah kunci unggah terpasang:

```bash
./gradlew bundleRelease
```

Bundel ada di `app/build/outputs/bundle/release/app-release.aab`. Unggah berkas itu, bukan APK debug.

Tanpa keystore, pemeriksaan rilis yang tidak ditandatangani:

```bash
./gradlew assembleRelease
```

APK rilis unsigned ada di `app/build/outputs/apk/release/`.

## Yang masih harus dilakukan pemilik di Play Console

Repositori ini menyiapkan bundel, kebijakan privasi, dan teks listing. Unggahan dan formulir Play tetap dikerjakan pemilik.

1. Buat aplikasi di [Play Console](https://play.google.com/console) dengan nama **MyScanner**, bahasa default Indonesia, dan jenis aplikasi.
2. Aktifkan Play App Signing saat diminta, lalu unggah `app-release.aab` yang sudah ditandatangani kunci unggah ke jalur pengujian internal lebih dulu.
3. Terbitkan teks `store/privacy-policy.md` di URL publik yang bisa dibuka tanpa login, lalu tempel URL itu di kebijakan privasi Play Console. Play mewajibkan URL, bukan hanya berkas di repositori.
4. Isi listing toko dari `store/play-store-listing.md`: nama, deskripsi singkat, dan deskripsi lengkap. Unggah ikon `store/play-icon-512.png` (512 × 512).
5. Siapkan grafis yang belum ada di repositori: feature graphic 1024 × 500, serta tangkapan layar ponsel. Ambil tangkapan layar dari aplikasi di perangkat.
6. Isi email kontak pengembang. Kebijakan privasi merujuk ke email itu.
7. Isi formulir **Keamanan data**: aplikasi memproses foto kamera dan foto yang dipilih pengguna di perangkat; pindaian disimpan lokal; kode kupon diperiksa di ponsel; tidak ada akun; data tidak dikirim ke server pengembang. Nyatakan bahwa berbagi menyerahkan berkas ke aplikasi yang dipilih pengguna, dan bahwa cadangan Android dapat menyertakan data aplikasi jika pencadangan perangkat aktif.
8. Isi kuesioner rating konten, target audiens, iklan (tidak ada iklan), dan akses aplikasi (semua fungsi tersedia tanpa login khusus).
9. Nyatakan bahwa aplikasi memakai izin kamera untuk memotret dokumen. Jika Play menampilkan izin jaringan dari pustaka pembaca teks, jelaskan bahwa teks dibaca di ponsel dan pindaian tidak diunggah ke server pengembang.
10. Setelah pengujian internal lolos, kirim rilis ke peninjauan produksi.

Jangan unggah keystore, kata sandi, atau `tools/coupon/owner-private.pem`.
