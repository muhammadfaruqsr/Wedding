# Panduan: Membuat APK dengan GitHub Actions

Hasil: file `WeddingGuestbook.apk` yang dibuat otomatis oleh GitHub (tanpa Android Studio, tanpa instal apa pun di laptop).
Aplikasi dibungkus dengan Capacitor: seluruh berkas web ikut DI DALAM APK, jadi berjalan offline dan tidak bergantung pada GitHub Pages.

## A. Sekali saja: unggah proyek ke GitHub
1. Buka repo Anda di github.com → tombol **Add file → Upload files**.
2. Ekstrak `guestbook-tahap8.zip`, lalu seret SEMUA isi folder `guestbook` (termasuk folder `.github`, `scripts`, `fonts`, `icons`) ke halaman upload.
   - Folder `.github` tersembunyi di beberapa sistem: di Windows aktifkan *Hidden items*, di Mac tekan Cmd+Shift+titik.
   - Jika `.github` tidak bisa diunggah lewat web, buat manual: **Add file → Create new file**, ketik nama `.github/workflows/build-apk.yml`, lalu tempel isi file tersebut.
3. Klik **Commit changes** (ke branch `main`).
4. Pastikan struktur di repo: `index.html`, `package.json`, `capacitor.config.json`, `scripts/prepare-android.sh`, `.github/workflows/build-apk.yml`.

## B. Menjalankan build
1. Di repo, buka tab **Actions**. Jika muncul tombol hijau "I understand my workflows, go ahead and enable them", klik.
2. Di kiri pilih **Build APK** → di kanan klik **Run workflow** → **Run workflow** (hijau).
3. Tunggu 5–12 menit sampai ada centang hijau ✓. Jika silang merah ✗, buka run tersebut → klik job `apk` → buka langkah yang merah dan kirim teks errornya ke saya.

## C. Mengambil APK
1. Klik run yang sukses → gulir ke bagian **Artifacts** di bawah.
2. Unduh **WeddingGuestbook-apk** (berupa .zip) → ekstrak → didapat `WeddingGuestbook.apk`.
3. Alternatif: buat tag `v1.0.0` (Releases → Draft a new release → Choose a tag → ketik `v1.0.0` → Create new tag → Publish). Build berjalan sendiri dan APK terlampir di halaman Release, bisa diunduh langsung dari tablet.

## D. Instal di tablet / HP Android
1. Pindahkan APK ke tablet (USB, Google Drive, atau unduh langsung dari halaman Release).
2. Buka file APK di tablet. Jika diminta, izinkan **Instal aplikasi tidak dikenal** untuk aplikasi (Files/Chrome) yang dipakai membuka.
3. Buka **Wedding Guestbook**. Izinkan akses **Kamera** dan **Mikrofon** saat diminta (pilih "Selama aplikasi digunakan").
4. Rekam satu video uji. Cek folder **Dokumen/WeddingGuestbook** (aplikasi File/Files by Google): salinan video harus ada di sana.
5. Admin: ketuk 3 kali di pojok kiri atas layar sambutan → PIN (default 1234, segera ganti).

## E. Laptop
- File APK tidak bisa dipasang langsung di Windows/Mac/Linux (hanya lewat emulator Android).
- Untuk laptop pakai versi web (PWA): buka alamat GitHub Pages di Chrome/Edge → ikon **Instal** di bar alamat → Instal. Di laptop, salinan otomatis masuk ke folder **Unduhan** (Chrome mungkin sekali meminta izin "unduh banyak file": pilih Izinkan).

## F. Memperbarui aplikasi
Ubah file di repo → jalankan lagi **Run workflow** → unduh APK baru → instal DI ATAS yang lama (jangan uninstal, agar video di IndexedDB tidak hilang). Jangan hapus data aplikasi / uninstal sebelum semua video dicadangkan.

## Catatan penting
- APK ini bertipe **debug** yang ditandatangani otomatis: cukup untuk dipasang sendiri di tablet. Untuk Play Store dibutuhkan APK/AAB release dengan keystore sendiri (tidak termasuk di sini).
- Video tetap disimpan di IndexedDB aplikasi (tampil di galeri admin) + disalin ke perangkat. Kegagalan menyalin tidak menghilangkan video di IndexedDB.
- Mematikan salinan otomatis: di `app.js` ubah `autoExport: true` menjadi `false`.
- Build ini BELUM diuji di GitHub Actions maupun di perangkat Android oleh saya; lakukan uji pada bagian D dan laporkan hasilnya.

## Tombol Bluetooth / remote selfie
- Di **APK**: tombol volume (atas/bawah), tombol kamera, headset, dan tombol media dari remote Bluetooth diteruskan ke aplikasi. Satu tombol = aksi utama layar: sambutan → MULAI, intro → LEWATI, merekam → SELESAI, terima kasih → KEMBALI KE AWAL. Konsekuensinya: tombol volume tablet tidak mengubah volume selama aplikasi terbuka.
- Di **Chrome/PWA**: Chrome tidak meneruskan tombol volume ke halaman web. Yang bekerja: Enter, Spasi, PageUp/PageDown, dan tombol media. Untuk tombol volume gunakan APK.
