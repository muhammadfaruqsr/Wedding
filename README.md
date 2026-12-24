# Wedding Video Guestbook (Android native)

Kotlin + CameraX. Sepenuhnya offline, tanpa izin internet.

## Ambil APK
Tab **Actions** → run "Build APK" terbaru → Artifacts → `WeddingGuestbook-apk`. Ekstrak, pasang di tablet (Android 10+).

## Pakai
- Admin: ketuk 3x pojok kiri atas layar sambutan. PIN awal `1234`, segera ganti.
- Video tamu: folder `Movies/WeddingGuestbook` di tablet (tetap ada walau aplikasi dihapus).
- Tombol volume / remote Bluetooth = aksi utama layar (Mulai, Lewati, Selesai, Kembali).
- Nama pengantin, video intro, logo (PNG/JPG/WebP), dan kualitas video diatur di Admin.

## Catatan
- APK debug: kunci tanda tangan berubah tiap build, jadi **hapus aplikasi dulu sebelum memasang versi baru**.
  Video tetap aman di `Movies/`, tetapi pengaturan hilang dan galeri Admin tidak lagi menampilkan video lama
  (lihat lewat aplikasi Galeri/File).
- APK lama (Capacitor) tetap terpasang terpisah. Cadangkan videonya sebelum menghapusnya.
- Versi web/PWA ada di riwayat git (commit `fb70dd3`).
- Font: Cormorant Garamond & Montserrat (OFL, lihat `licenses/`).
