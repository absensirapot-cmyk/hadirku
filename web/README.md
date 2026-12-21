# HadirKu — Versi Web (PC / Laptop / Browser)

Folder ini berisi aplikasi web real-time **HadirKu** yang terhubung langsung ke **database Firestore yang sama** dengan aplikasi Android (`gen-lang-client-0354652702`).

## Fitur
- **Admin**: kelola nama & pengaturan sekolah, data siswa (CRUD, impor/ekspor CSV, cetak/download Kartu QR PNG, reset tautan akun siswa), data guru (CRUD, impor/ekspor CSV), kelola petugas & **Kode Sekolah Real-Time**, laporan persentase kehadiran (filter periode, ekspor CSV, cetak PDF), dan riwayat absensi.
- **Wali Kelas / Petugas Kelas**: gabung pakai **Kode Sekolah**, scan QR via kamera browser (Chrome/Edge) atau input NIPD, serta absen cepat per kelas.
- **Siswa**: gabung pakai **Kode Sekolah + NIPD + NISN**, lihat persentase & riwayat kehadiran pribadi, **download ulang Kartu QR PNG**, dan **ubah profil sendiri**.

## Cara Menjalankan
1. Di **Firebase Console** (`gen-lang-client-0354652702`), buka **Project Settings → Your apps → Add Web App (`</>`)**.
2. Daftarkan domain tempat web dibuka pada **Authentication → Settings → Authorized domains** (contoh: `localhost`, domain GitHub Pages, atau Firebase Hosting).
3. Salin `firebase-config.example.js` menjadi `firebase-config.js` lalu isi `apiKey` dan `appId` — **atau** cukup buka web lalu tempelkan keduanya di form konfigurasi browser.
4. Jalankan secara lokal dengan salah satu cara:
   - `npx serve web`
   - atau ekstensi **Live Server** di VS Code
   - atau upload folder `web/` ke **GitHub Pages** / **Firebase Hosting**.
