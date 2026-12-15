# Inferno Floating (Android 11+)

## 1. Build APK lewat GitHub
1. Buat repo baru di GitHub, upload semua isi folder ini (termasuk folder `.github`).
2. Buka tab **Actions** → **Build APK** → **Run workflow** (otomatis juga saat push).
3. Setelah selesai, unduh artifact **InfernoFloating-debug** lalu install `app-debug.apk` di HP.
   Izinkan install dari sumber tidak dikenal.
4. Jika build gagal, kirim log error dari tab Actions.

## 2. Siapkan Shizuku (untuk floating WA/TikTok/IG)
1. Install **Shizuku** dari GitHub resmi (RikkaApps/Shizuku) atau Play Store.
2. Di HP: Pengaturan → Opsi Pengembang → aktifkan **Debug Nirkabel**.
3. Buka app Shizuku → pilih **Pairing dengan kode** → masukkan kode pairing dari HP.
   Kode dimasukkan di app Shizuku, bukan di Inferno.
4. Lanjutkan start Shizuku dari app Shizuku (atau lewat Debug Nirkabel), lalu kembali ke Inferno.

## 3. Pakai Inferno
1. Buka Inferno → izinkan Notifikasi, Tampilkan di atas aplikasi lain, Akses Notifikasi Aplikasi, dan Mesin Aplikasi (Shizuku).
2. Nyalakan **Floating Inferno**.
3. Tekan bulatan 🔥 untuk memilih aplikasi yang mau di-floating.
4. Notifikasi muncul sebagai bulatan kecil dengan badge. Tekan untuk membuka.
5. Jendela freeform bisa diubah ukurannya lewat sudut jendela (bawaan Android).
   Jika jendela tidak bisa mengecil, aktifkan Opsi Pengembang → Freeform windows (nama menu bisa beda per HP).

## Keterbatasan
- Belum diuji di perangkat. Build dan perilaku di HP tiap merek bisa berbeda.
- Perintah `am start --windowingMode 5` bergantung versi Android dan HP.
- Membuka chat dalam mode floating dari notifikasi masih eksperimental.
- Tombol X di menu hanya menutup menu. Menutup jendela freeform yang sudah terbuka pakai tombol close bawaan Android.
- Aplikasi biasa tidak bisa menampilkan isi aplikasi lain di dalam jendela sendiri tanpa izin shell (Shizuku).
