# HadirKu Web (React 18) — Versi Web Lengkap

Aplikasi web real-time berbasis **React 18 + HTM** (tanpa perlu build/compile rumit) yang mengonversi **seluruh fitur aplikasi Android HadirKu** dan terhubung langsung ke database Firestore yang sama (`gen-lang-client-0354652702`).

## Fitur Lengkap yang Sudah Dikonversi
- **Beranda**: hero persentase kehadiran, KPI harian (`Total Siswa`, `Hadir`, `Terlambat`, `Alpa/Izin/Sakit`), aktivitas hari ini, dan tombol cepat.
- **Absensi Multi-Faktor**:
  - **QR Code (NIPD)**: scan kamera browser (`BarcodeDetector`) + input NIPD manual/USB scanner.
  - **Peta GPS (Leaflet + OpenStreetMap)**: cek jarak real-time terhadap radius geofence sekolah.
  - **Deteksi Wajah**: kamera depan dengan panduan oval & verifikasi (`FaceDetector` jika didukung browser).
  - **Manual / Izin / Sakit / Alpa** dengan catatan & audit petugas pencatat.
- **Panel Admin (4 tab)**:
  - **Sekolah**: nama sekolah, peta interaktif klik-untuk-geser titik sekolah, tombol lokasi GPS, slider radius geofence, jam batas terlambat.
  - **Siswa**: tombol **Muat 78 Siswa Bawaan** (+ registrasi akun otomatis), tambah/ubah/hapus, pencarian & filter kelas, impor/ekspor CSV, preview & **download Kartu QR PNG**, badge email akun siswa + **Reset Tautan Akun**.
  - **Guru**: tambah/ubah/hapus, impor/ekspor CSV.
  - **Petugas**: **Kode Sekolah Real-Time** (buat/salin/buat ulang), tambah petugas (`Ketua Kelas`, `Wakil Ketua`, `Sekretaris`, `Pengurus`, `Wali Kelas`, `Admin`) dengan pemilih dari daftar siswa, aktif/nonaktif, hapus.
- **Panel Wali Kelas** (mode switcher `Admin` / `Walas`): pilih kelas, lihat wali kelas, absen cepat (`H/T/I/S/A`), kartu QR, dan ekspor CSV/HTML per kelas.
- **Laporan & Persentase**: filter periode (`Hari Ini`, `7 Hari`, `Bulan Ini`, `Semua`) & filter kelas, bar persentase per kelas, tabel per siswa, **Ekspor CSV**, **Ekspor Web (HTML)** mandiri, dan **Cetak / PDF**.
- **Riwayat Absensi**: pencarian, filter status, pil verifikasi (`QR`/`GPS`/`Wajah`), jarak, catatan, dan audit pencatat.
- **Portal Siswa (3 tab)**:
  - **Beranda**: ringkasan persentase kehadiran & riwayat pribadi real-time.
  - **Kartu QR**: preview kartu digital + **Download PNG** + salin data.
  - **Profil**: ubah nama, no. HP siswa/orang tua, alamat, dan bio.
- **Gabung Sekolah**: tab **Petugas** (Kode Sekolah) dan tab **Siswa** (Kode Sekolah + NIPD + NISN).

## Cara Menjalankan & Hosting
1. Di **Firebase Console** (`gen-lang-client-0354652702`), buka **Project Settings → Your apps → Add Web App (`</>`)** lalu catat `apiKey` dan `appId`.
2. **Pilih cara hosting:**
   - **Netlify (paling cepat via drag & drop):** buka `https://app.netlify.com/drop` lalu seret folder `web/`. Atau hubungkan repo GitHub (konfigurasi `netlify.toml` sudah siap di root).
   - **Vercel (via GitHub):** impor repo GitHub di `https://vercel.com/new` (biarkan Root Directory default `/`; konfigurasi `vercel.json` otomatis memublikasikan folder `web/`).
   - **Lokal:** jalankan `npx serve web` atau Live Server VS Code.
3. **Wajib agar Login Google berfungsi:** di **Firebase Console → Authentication → Settings → Authorized domains**, tambahkan domain hasil deploy (mis. `nama-app.netlify.app` atau `nama-app.vercel.app`).
4. Saat pertama kali membuka URL web, masukkan **`apiKey`** dan **`appId`** Web App Firebase (atau buat file `web/firebase-config.js` dari `firebase-config.example.js`).

> Catatan: Fitur kamera QR/Wajah dan GPS di browser mewajibkan akses melalui **HTTPS** (otomatis aktif di Netlify/Vercel) atau `http://localhost`.
