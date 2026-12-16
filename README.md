# KasirKu

Aplikasi kasir & manajemen stok sayur — Android native (Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager), offline-first.

**Versi aplikasi: 1.0.3 (versionCode 4)**

## Fitur

Seluruh 11 Tahap pengembangan KasirKu telah disusun secara modular dan offline-first menggunakan Kotlin, Jetpack Compose, Material Design 3, MVVM, Room, Coroutines/Flow, DataStore, Storage Access Framework, FileProvider, Android Sharesheet, PrintManager, dan WorkManager:
 * Dashboard Utama: Menampilkan total jenis barang, total stok tersedia, jumlah barang dipesan, barang tersisa, pesanan hari ini, pendapatan hari ini, pesanan belum selesai, serta pintasan cepat.
 * Manajemen Stok & Daftar Stok: Menambah, mengedit, menghapus, mencari, memfilter (Semua Barang, Tersedia, Stok Menipis, Habis), menambah/mengurangi stok dengan riwayat pergerakan stok, serta menampilkan indikator HABIS dan STOK MENIPIS.
 * Pesanan, Perhitungan Otomatis & Konversi Paket: Mendukung harga satuan, harga paket, harga khusus, konversi paket ke satuan dasar, diskon nominal/persentase, tipe Long untuk Rupiah, status pesanan & pembayaran, dan transaksi Room yang aman.
 * Struk Digital, Berbagi & Cetak: Menghasilkan gambar JPG dan PNG tajam, pratinjau struk, kirim via WhatsApp, Bluetooth, Sharesheet, simpan ke Galeri, cetak via PrintManager, serta riwayat transaksi lengkap.
 * Backup, Restore & Pengaturan Toko: Backup/restore format JSON dan ZIP via Storage Access Framework + backup otomatis WorkManager, serta pengaturan profil toko, logo, format tanggal, ukuran/kualitas struk, tema terang/gelap, dan penanganan form dengan keyboard Android (imePadding, BringIntoViewRequester, FocusRequester, layar penuh).

## Build

```bash
# APK debug - langsung bisa dipasang (ditandatangani debug key)
./gradlew assembleDebug

# APK rilis - butuh keystore, lihat SIGNING.md
./gradlew assembleRelease
```

Rincian penandatanganan rilis, penyiapan GitHub Actions secrets, dan cara
memverifikasi sidik jari sertifikat ada di **[SIGNING.md](SIGNING.md)**.
