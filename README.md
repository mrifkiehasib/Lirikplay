<div align="center">

<img src="app/src/main/res/drawable/ic_lirikplay_mark_1796912730302.jpg" alt="LirikPlay Logo" width="88" style="border-radius: 20px;" />

# LirikPlay

Pemutar musik offline Android dengan sinkronisasi lirik lokal `.lrc`, pencarian otomatis LRCLIB yang tersimpan offline, dukungan *word-sync* bergaya karaoke, Equalizer 5-band, dan tema adaptif dari sampul lagu.

![Platform](https://img.shields.io/badge/Android-SDK%2024%E2%80%9336-3DDC84?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-neutral?style=flat-square)

</div>

---

## Ringkasan

LirikPlay dibuat untuk mendengarkan koleksi audio lokal tanpa bergantung pada koneksi internet terus-menerus. Aplikasi membaca file `.lrc` di penyimpanan lokal terlebih dahulu; jika belum tersedia, aplikasi akan mencari ke [LRCLIB](https://lrclib.net/) lalu menyimpannya ke database Room agar tetap bisa dibuka offline di pemutaran berikutnya.

## Fitur Utama

- **Pustaka Audio Offline & Impor Manual**  
  Memindai folder musik perangkat lewat `MediaStore` serta mendukung penambahan file audio secara manual melalui Android Storage Access Framework (SAF). Mendukung tab filter *Lagu*, *Album*, *Artis*, dan *Dengan Lirik* beserta pencarian instan.

- **Lirik Real-Time: Baris & Word-Sync**  
  Mendukung file LRC standar per baris, teks polos, hingga *Enhanced LRC* dengan timestamp per kata (`<mm:ss.xx>` atau `[mm:ss.xx]` inline) yang dirender dengan sapuan warna halus ala karaoke.

- **Proteksi Lirik Lokal**  
  Saat lagu sudah memiliki lirik lokal atau hasil edit manual, aplikasi akan menampilkan dialog konfirmasi pilihan sebelum menimpanya dengan lirik baru dari pencarian online.

- **Editor Lirik & Penyelarasan Waktu**  
  Akses cepat dari header panel lirik maupun menu `⋮` di daftar lagu untuk mengatur *global offset* (`-0.5s` s/d `+0.5s`), menandai timestamp baris secara langsung saat lagu berjalan, atau mengedit teks LRC mentah.

- **Equalizer 5-Band & Efek Audio**  
  Terintegrasi langsung ke `audioSessionId` ExoPlayer dengan kurva respons frekuensi interaktif, 9 preset genre (*Flat, Pop, Rock, Jazz, Klasik, Bass Boost, Vokal, Elektronik, Kustom*), pengatur **Bass Boost**, dan **Virtualizer 3D**.

- **Tema Dinamis Adaptif Sampul**  
  Tombol ganti tema cepat (*Ikuti Sistem*, *Gelap*, *Terang*) yang mengambil warna aksen dan latar ambient langsung dari gambar tertanam di file lagu (prioritas utama) atau sampul album menggunakan `Palette API`.

- **Kontrol Pemutaran Lengkap**  
  Notifikasi kontrol media sistem (`MediaSessionService`), antrean putar yang bisa diubah urutannya, mode *Shuffle* dan *Repeat*, *Sleep Timer* (durasi atau akhir lagu), serta manajemen *Playlist* lokal.

---

## Alur Resolusi Lirik

```text
Lagu Diputar
   │
   ├─► Cek Lirik Lokal (.lrc di folder yang sama / cache Room)
   │      └─ Ada ──► Tampilkan langsung (offline)
   │
   └─► Tidak ada ──► Query ke LRCLIB API
                        ├─ Ketemu ──► Simpan ke Room DB ──► Tampilkan real-time
                        └─ Kosong ──► Bisa cari manual / impor file .lrc
```

---

## Teknologi yang Digunakan

| Komponen | Implementasi |
| :--- | :--- |
| **Bahasa & Concurrency** | Kotlin, Coroutines, StateFlow |
| **Antarmuka (UI)** | Jetpack Compose, Material Design 3, Edge-to-Edge, Adaptive Layout (`NavigationBar` / `NavigationRail`) |
| **Audio Engine** | AndroidX Media3 (`ExoPlayer`, `MediaSessionService`), Android `Equalizer`, `BassBoost`, `Virtualizer` |
| **Penyimpanan Lokal** | Room Database (+ KSP), Jetpack DataStore Preferences |
| **Jaringan & Parsing** | Retrofit, OkHttp, Moshi Codegen |
| **Media & Warna** | Coil, `MediaMetadataRetriever`, AndroidX Palette |

---

## Build dari Source

### Prasyarat
- JDK 21
- Android SDK (API 36)
- Android Studio terbaru atau Gradle CLI

### Menjalankan Secara Lokal

```bash
# Clone repositori
git clone https://github.com/USERNAME/LirikPlay.git
cd LirikPlay

# Jalankan unit test parser lirik
./gradlew :app:testDebugUnitTest --tests "com.example.LrcParserTest"

# Build APK Debug
./gradlew :app:assembleDebug
```

---

## Rilis Otomatis APK via GitHub Actions

Repositori ini sudah dilengkapi workflow `.github/workflows/release-apk.yml` untuk membangun APK Release, menjalankan unit test, menghitung checksum `SHA-256`, dan membuat halaman **GitHub Release** lengkap dengan catatan perubahan (*changelog*).

### 1. Konfigurasi Signing Keystore (Disarankan)

Agar update APK bisa di-install menimpa versi sebelumnya dengan signature yang konsisten, tambahkan secret berikut di **Settings → Secrets and variables → Actions**:

| Secret Name | Keterangan |
| :--- | :--- |
| `KEYSTORE_BASE64` | Isi file `.jks` / `.keystore` (dengan alias `upload`) yang sudah di-encode ke Base64 |
| `STORE_PASSWORD` | Password keystore |
| `KEY_PASSWORD` | Password key alias `upload` |

> Jika secret di atas belum diisi, workflow tetap berjalan menggunakan keystore sementara agar proses build tidak gagal.

### 2. Membuat Release Baru

Push tag berawalan `v` untuk memicu pembuatan GitHub Release otomatis:

```bash
git tag v1.1.0
git push origin v1.1.0
```

Atau jalankan secara manual dari tab **Actions → Build Release APK → Run workflow**.

---

## Struktur Direktori Inti

```text
app/src/main/java/com/example/
├── data/
│   ├── local/        # Room entities, DAO, database, DataStore preferences
│   ├── remote/       # Retrofit API & DTO untuk LRCLIB
│   └── repository/   # MusicRepository & LyricsRepository
├── lyrics/           # LrcParser (LRC standar, Enhanced word-sync, offset, serializer)
├── model/            # Model Track, LyricLine, WordToken, Playlist, SleepTimer
├── player/           # ExoPlayer Controller, MediaPlaybackService, EqualizerManager, Palette
└── ui/
    ├── components/   # MiniPlayerBar, TrackArtwork
    ├── screens/      # LibraryScreen, NowPlayingSheet, PlaylistsScreen
    ├── sheets/       # EqualizerSheet, LyricsEditorSheet, LyricsSearchSheet, QueueSheet
    └── theme/        # Material 3 Color tokens, Typography, Animated Adaptive Theme
```

---

## Lisensi

Proyek ini dirilis di bawah lisensi [MIT](LICENSE).
