# IMIP Kalender (My Work Calendar – TSI IMIP)

Aplikasi kalender kerja **pribadi** untuk karyawan PT TSI di kawasan IMIP, Morowali.
Bukan aplikasi resmi perusahaan dan tidak terhubung dengan sistem HRD. Semua data disimpan di perangkat (offline).

- Kotlin + Jetpack Compose + Material 3
- Room (database lokal), DataStore (pengaturan), WorkManager (pengingat harian)
- minSdk 26 (Android 8.0) · targetSdk 35 · Zona waktu WITA (UTC+8)

---

## 1. Cara mendapatkan file APK

APK perlu dibangun (build) sekali. Pilih salah satu cara.

### Cara A — GitHub (tanpa Android Studio, bisa dari HP)
1. Buat akun di github.com, lalu buat repository baru (misalnya `my-work-calendar`).
2. Upload **seluruh isi** folder project ini (termasuk folder `.github`, `gradle`, file `gradlew`).
   Di halaman repo: *Add file › Upload files*, seret semua file/folder, lalu *Commit*.
3. Buka tab **Actions** → workflow **Build APK** akan berjalan otomatis (±5–8 menit).
   Jika tidak jalan, pilih *Build APK › Run workflow*.
4. Setelah centang hijau, buka hasil run → bagian **Artifacts** → unduh **MyWorkCalendar-APK** (file .zip berisi `app-debug.apk`).

### Cara B — Android Studio (komputer)
1. Instal Android Studio versi terbaru.
2. *File › Open* → pilih folder `MyWorkCalendar`. Tunggu sinkronisasi Gradle selesai.
3. *Build › Build App Bundle(s) / APK(s) › Build APK(s)*.
4. APK ada di `app/build/outputs/apk/debug/app-debug.apk`.

Lewat terminal: `./gradlew testDebugUnitTest assembleDebug`

## 2. Instalasi di HP Android
1. Salin `app-debug.apk` ke HP (atau unduh langsung di HP).
2. Buka file tersebut. Jika muncul peringatan, izinkan **"Instal aplikasi tidak dikenal"** untuk aplikasi File/Chrome.
3. Ketuk **Instal**, lalu buka **IMIP Kalender** (logo IMIP; animasi pembuka bisa dilewati dengan mengetuk layar).
4. Saat diminta, **izinkan notifikasi** agar pengingat berfungsi.
5. Agar pengingat tidak dimatikan sistem, sebaiknya atur *Baterai › Tanpa batasan* untuk aplikasi ini (terutama HP Xiaomi/Oppo/Vivo/Samsung).

## 3. Langkah pertama setelah instal
1. **Pengaturan › Profil**: unggah **foto profil**, isi nama, **nomor ID karyawan**, **departemen**, **divisi**, **nama perusahaan (PT)**, lokasi,
   dan **Tanggal mulai bekerja** (default tanggal 16, atur bulan & tahunnya).
2. **Jadwal shift** (di Kalender atau Pengaturan › *Atur / Ganti shift*): pilih jenis shift, tanggal mulai berlaku,
   dan posisi Anda pada tanggal itu. Pratinjau 10 hari muncul sebelum disimpan. Jenis shift:
   - **Reguler** 07.30–17.30, pilih hari OFF tiap minggu (bawaan: Selasa).
   - **3 Shift 3 Regu** Pagi 08–16, Sore 16–00, Malam 00–08. Hari overshift (bawaan Rabu): Pagi 08–20, Sore 20–08,
     Malam OFF; besoknya Pagi→Sore, Sore→Malam, Malam→Pagi.
   - **2 Shift 3 Regu** Pagi 07.30–19.30 → Malam 19.30–07.30 → OFF → Pagi … (rotasi harian).
   Jika shift berganti di tengah periode, cukup tambah jadwal baru dengan tanggal mulainya; jadwal lama tetap berlaku sebelum tanggal itu.
   Di kalender, kode shift tampil di tiap tanggal (P, S, M, P12/S12 = overshift).
   Tentukan apakah tanggal merah / cuti bersama Anda libur atau tetap masuk (shift).
3. **Pengaturan › Aturan cuti tahunan** dan **cuti family**: cocokkan dengan kebijakan HRD
   (lihat bagian 5). Setelah dikonfirmasi ke HRD, aktifkan *"Kebijakan sudah dikonfirmasi"*.

## 4. Cara pakai
| Menu | Fungsi |
|---|---|
| **Beranda** | Status hari ini, jadwal berikutnya, kartu cuti tahunan & family, statistik bulan ini, libur & cuti mendatang |
| **Kalender** | Tampilan **Periode** (tgl 21 s.d. 20 sesuai tutup buku, lengkap dengan ringkasan Kerja/OFF/SPL/Libur & total jam SPL) / Bulan / Minggu / Hari. Geser kiri-kanan untuk ganti bulan, ikon 📅 *Hari ini*, ikon PDF untuk ekspor |
| **Cuti** | Catat, ubah, hapus cuti tahunan & family dengan validasi otomatis |
| **Riwayat** | Riwayat semua cuti + statistik kerja/OFF/SPL/libur per bulan & per tahun |
| **Pengaturan** | Profil, jadwal OFF, aturan cuti, notifikasi, tema gelap/terang, hari libur, backup/restore, PDF |

**Tekan sebuah tanggal** di kalender untuk: melihat status & keterangan, **Tambah SPL** (dengan jam), **Jadikan OFF**,
**Jadikan hari kerja** (kerja tambahan), **Kembalikan reguler**, **Tambah catatan**, atau **Catat cuti**.

Warna kalender: 🟩 Hari kerja · 🟦 OFF · 🟪 SPL · 🟥 Tanggal merah · 🟧 Hari raya · 🟨 Cuti tahunan · 🩷 Cuti family · 🩵 Sakit (SKS).

**SKS (Surat Keterangan Sakit)**: tekan tanggal di kalender › *Tambah SKS*, isi tanggal mulai–selesai sesuai surat dan keterangan (diagnosa/klinik). SKS tidak memotong jatah cuti, tampil di Riwayat (filter SKS) dan di ringkasan periode gaji.
Titik kecil di bawah tanggal = ada catatan, hak cuti family baru, atau libur yang tertimpa jadwal lain.

**Periode gaji (tutup buku)**: default tanggal 20 → satu periode = 21 bulan lalu s.d. 20 bulan ini
(contoh 21 Des – 20 Jan = periode gaji Januari). Beranda menampilkan jumlah hari SPL dan total jam SPL periode berjalan;
rincian per periode ada di **Riwayat › Periode Gaji**. Tanggal tutup buku bisa diubah di Pengaturan › Jadwal kerja.
Jam SPL ditulis dengan **titik**, contoh `07.30` (bisa juga `0730`); SPL yang melewati tengah malam dihitung otomatis.

**Pencarian** (ikon 🔍): cari nama libur, SPL, catatan, cuti, atau ketik tanggal seperti `17/8/2027`.

**Widget layar utama**: tekan lama layar utama HP › *Widget* › cari **My Work Calendar** › seret
**Status Kerja Hari Ini** ke layar. Ukuran kecil menampilkan tanggal, status, dan sisa cuti; ukuran lebar
(perbesar ke 3–4 kolom) juga menampilkan keterangan, jadwal berikutnya, serta sisa cuti tahunan & family.
Widget diperbarui otomatis saat data berubah dan setiap ±30 menit. Ketuk widget untuk membuka aplikasi.

## 5. Aturan perhitungan (semua bisa diubah)
**Cuti tahunan** — default: jatah 12 hari, maksimal 2 periode, maksimal 6 hari per periode, periode = tahun kalender.
Secara default hari OFF dan tanggal merah **tidak** dihitung sebagai hari cuti; cuti bersama dihitung.
Aplikasi menolak pengambilan yang melebihi 6 hari, melebihi 2 periode, melebihi sisa, atau bentrok dengan cuti lain.

**Cuti family** — default: jatah 12 hari per siklus 5 bulan, siklus dihitung dari tanggal mulai bekerja,
hak pertama setelah 1 siklus penuh. Contoh: mulai 16 Jan 2026 → hak 16 Jun 2026, 16 Nov 2026, 16 Apr 2027, dst.
Selama *"Kebijakan sudah dikonfirmasi"* belum diaktifkan, angka cuti family ditandai **perkiraan**.

Jika aturan diubah, gunakan **Pengaturan › Hitung ulang semua catatan cuti** agar riwayat ikut menyesuaikan.

## 6. Data hari libur
- Data bawaan: **SKB 3 Menteri** tentang Hari Libur Nasional dan Cuti Bersama
  tahun **2026** (No. 1497/2/5 Tahun 2025) dan **2027** (No. 1205/3/2 Tahun 2026).
- Tahun yang belum ada data resminya: hanya libur bertanggal tetap (1 Jan, 1 Mei, 1 Jun, 17 Agu, 25 Des)
  yang ditampilkan sebagai **PERKIRAAN**. Hari raya Islam, Imlek, Nyepi, Paskah, dan Waisak **tidak** dikarang.
- Memperbarui: **Pengaturan › Kelola hari libur** → impor file JSON, atau unduh dari URL (https) file JSON.
  Format ada di halaman tersebut dan di `app/src/main/assets/holidays.json`.
- Libur perusahaan bisa ditambahkan manual (tombol *Libur perusahaan*).

## 7. Backup & restore
**Pengaturan › Data › Backup data** menyimpan semua jadwal, catatan, cuti, hari libur, pengaturan, dan foto profil ke file `.json`.
Simpan di Google Drive/WhatsApp agar aman. **Restore data** memulihkan dari file tersebut (menimpa data saat ini).

## 8. Pengujian
Logika inti (status hari, OFF/SPL, perhitungan cuti tahunan & family, statistik, perkiraan libur) diuji di
`app/src/test/.../CalendarEngineTest.kt` — 21 test, dijalankan otomatis oleh workflow GitHub sebelum APK dibuat.

## Struktur project
```
app/src/main/java/id/tsi/imip/workcalendar/
├── domain/   Models, CalendarEngine (logika murni), HolidayEstimator
├── data/     Room entities & DAO, AppRepository, SettingsRepository (DataStore)
├── notify/   Notifications, ReminderWorker + ReminderScheduler (WorkManager)
├── widget/   WorkWidget (widget layar utama, Jetpack Glance)
├── io/       JsonCodec (backup & data libur), PdfExporter
└── ui/       AppRoot (navigasi), AppViewModel, theme, components, screens
```
