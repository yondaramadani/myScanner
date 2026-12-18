# Kebijakan Privasi MyScanner

Berlaku mulai 17 Desember 2026.

Kebijakan ini menjelaskan data yang dipakai aplikasi Android MyScanner (`com.yondaramadani.myscanner`) dan cara data itu diproses. MyScanner memindai kertas, struk, dan kwitansi di ponsel. Aplikasi tidak meminta akun.

## Siapa yang bertanggung jawab

Pengembang MyScanner adalah pemilik aplikasi yang menerbitkan MyScanner di Google Play. Pertanyaan tentang kebijakan ini dapat dikirim melalui alamat email pengembang yang tercantum di listing Google Play.

## Data yang diproses di ponsel

MyScanner memproses data berikut hanya di perangkat:

- Foto dari kamera, ketika pengguna memotret dokumen.
- Foto yang sudah ada di ponsel, ketika pengguna memilih **Impor foto**. Aplikasi membuka pemilih foto sistem dan hanya menerima gambar yang dipilih pengguna. Aplikasi tidak membaca seluruh galeri.
- Hasil pindaian: gambar JPEG halaman, gambar mini, nama dokumen, tag, teks yang dibaca dari pindaian, isian struk yang terbaca, serta tanggal pembuatan dan perubahan.
- Coretan atau tanda tangan yang digambar pengguna pada halaman.
- Kata sandi PDF, jika pengguna mengisinya saat berbagi. Kata sandi dipakai di ponsel untuk mengunci berkas yang dibagikan dan tidak disimpan sebagai akun.
- Kode kupon yang ditempel pengguna, jika pengguna ingin membuka status premium.
- Status premium di ponsel itu, setelah kupon yang sah diterima.

Aplikasi tidak meminta nama, email, nomor telepon, lokasi, kontak, atau data akun.

## Kamera

Izin kamera dipakai untuk melihat pratinjau dan memotret dokumen, struk, atau kwitansi. Lampu kilat memakai kamera yang sama. Foto diproses di ponsel: tepi terdeteksi, halaman dipotong dan diratakan, lalu hasil dirapikan. Pembacaan teks juga berjalan di ponsel. Jika izin kamera ditolak, pengguna masih dapat mengimpor foto yang sudah ada.

## Foto di ponsel

Impor memakai pemilih foto Android. Sistem menyerahkan URI gambar yang dipilih. MyScanner menyalin dan memproses gambar itu untuk pindaian. Aplikasi tidak meminta izin membaca semua foto.

## Penyimpanan lokal

Pindaian disimpan di penyimpanan internal aplikasi, di folder `scans` pada data aplikasi. Status premium disimpan di preferensi privat aplikasi. Berkas PDF atau JPEG untuk dibagikan disiapkan di cache aplikasi, lalu dibuka melalui lembar berbagi Android.

Pengguna dapat menghapus halaman atau dokumen dari dalam aplikasi. Menghapus data aplikasi atau mencopot pemasangan menghapus pindaian dan status premium dari ponsel itu, kecuali data sudah tercadangkan oleh sistem atau sudah dibagikan ke aplikasi lain.

Cadangan Android dapat menyertakan data aplikasi jika pencadangan perangkat aktif. Cadangan itu diatur oleh Android dan akun Google di perangkat, bukan oleh server MyScanner.

## Berbagi

Saat pengguna membagikan PDF atau gambar, MyScanner memberikan berkas itu kepada aplikasi yang dipilih di lembar berbagi, misalnya WhatsApp, email, atau Drive. Setelah berkas keluar dari MyScanner, kebijakan aplikasi tujuan yang berlaku.

## Pemeriksaan kupon

Premium dibuka dengan kode kupon. Kode diperiksa di ponsel memakai kunci publik yang ada di aplikasi. Aplikasi tidak mengirim kode kupon ke server MyScanner. Jika kupon sah, aplikasi menyimpan status premium di ponsel itu. Jika kupon tidak sah, aplikasi tetap gratis dan menampilkan pesan kesalahan.

Pindai, simpan, dan bagikan PDF atau gambar tetap tersedia tanpa kupon dan tanpa akun.

## Jaringan, iklan, dan analitik

MyScanner tidak memiliki akun pengguna dan tidak mengirim pindaian ke server pengembang. Aplikasi tidak memuat iklan dan tidak memakai layanan analitik pihak ketiga.

Pembacaan teks memakai pustaka di perangkat. Pustaka itu dapat mendeklarasikan izin jaringan dan status jaringan. Model pengenal teks dibundel di aplikasi. MyScanner tidak memakai izin itu untuk mengunggah pindaian atau membuat akun.

Google Play, layanan Google di perangkat, atau aplikasi yang dipilih untuk berbagi dapat memproses data menurut kebijakan mereka sendiri.

## Anak-anak

MyScanner ditujukan untuk penggunaan umum memindai dokumen. Aplikasi tidak mengumpulkan data pribadi untuk membuat profil pengguna.

## Perubahan

Jika cara aplikasi memproses data berubah, kebijakan ini akan diperbarui dan tanggal berlakunya diganti. Versi terbaru diletakkan di repositori aplikasi dan di URL kebijakan privasi pada listing Google Play.

## Kontak

Hubungi pengembang melalui email yang tercantum di listing Google Play MyScanner.
