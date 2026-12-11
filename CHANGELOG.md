# Changelog

Catatan perubahan proyek **LirikPlay**.

## [Unreleased]

### Ditambahkan
- Dukungan **Theme Mode** 3 pilihan (`Ikuti Sistem`, `Gelap`, `Terang`) dengan tombol ganti cepat di Library dan Now Playing.
- Ekstraksi warna adaptif dari artwork lagu (prioritas gambar tertanam di file audio, lalu sampul album) untuk mode gelap maupun terang.
- Dukungan **Enhanced LRC / Word-Sync** (`<mm:ss.xx>` dan `[mm:ss.xx]` inline) beserta animasi sapuan warna per kata ala karaoke.
- Dialog konfirmasi sebelum menimpa lirik lokal atau cache offline dengan hasil pencarian online LRCLIB.
- Fitur **Equalizer 5-Band** lengkap dengan 9 preset genre, kurva respons frekuensi, **Bass Boost**, **Virtualizer**, dan persistensi via DataStore.

### Diubah
- Tombol **Edit Lirik** di bilah bawah Now Playing diganti menjadi tombol **Equalizer**; akses Edit Lirik dipindahkan ke header panel lirik dan menu titik tiga lagu.
- Peningkatan kelancaran animasi transisi tema, perpindahan tab, sampul album, dan fokus baris lirik.
- Optimasi performa UI dengan mengisolasi pembaruan `currentPositionMs`, penskalaan ticker (33ms saat layar penuh, 150ms saat mini player), dan debounce pencarian 120ms.

## [1.0.0] - 2026-12-10

### Ditambahkan
- Pemutar musik offline berbasis **Media3 ExoPlayer** dan **MediaSession** lengkap dengan kontrol notifikasi.
- Pemindaian otomatis pustaka audio perangkat (`MediaStore`) dan impor file audio manual melalui SAF.
- Pencarian lirik otomatis berjenjang: file `.lrc` lokal, cache Room, hingga pencarian online **LRCLIB** yang langsung disimpan offline.
- **Editor Lirik & Waktu** untuk mengatur offset global maupun menandai timestamp per baris secara langsung.
- Antrean putar (reorder, hapus, putar berikutnya), mode Shuffle/Repeat, daftar putar (Playlist), dan Sleep Timer.
- Workflow GitHub Actions untuk membangun Release APK bertanda tangan secara otomatis.
