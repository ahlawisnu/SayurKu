# SayurKu v1.0.0 — Rilis Awal

Aplikasi manajemen toko sayur offline-first untuk Android.
Dibangun dengan Kotlin, Jetpack Compose, Material 3, dan Room.

## Fitur Utama

- **Inventaris sayur** — stok masuk, stok tersedia, harga satuan & harga paket (bundle),
  kategori, foto barang, ambang stok rendah, dan catatan.
- **Pencatatan pesanan** — keranjang dengan mode harga satuan/paket/kustom,
  perhitungan subtotal, diskon (nominal & persen), dan total otomatis.
- **Alokasi stok otomatis** — pesanan yang dikonfirmasi mengurangi stok tersedia;
  pembatalan mengembalikan stok tanpa pengurangan ganda.
- **Audit pergerakan stok** — setiap alokasi, penyesuaian, dan pengembalian stok tercatat
  sebagai entri `StockMovement` yang dapat ditelusuri.
- **Status pesanan & pembayaran** — Draft → Menunggu Konfirmasi → Dikonfirmasi →
  Sedang Disiapkan → Siap Diambil → Selesai / Dibatalkan; serta Belum Dibayar,
  Dibayar Sebagian, dan Lunas.
- **Struk digital** — pratinjau struk yang dapat disesuaikan (58 mm, 80 mm, 1080 px),
  ekspor ke PNG/JPG, bagikan sebagai gambar, atau bagikan sebagai PDF.
- **Dashboard** — ringkasan harian: penjualan, jumlah pesanan, stok menipis.
- **Cadangan & pemulihan** — ekspor/impor basis data JSON, plus backup otomatis via WorkManager.
- **Offline-first** — seluruh data tersimpan lokal di perangkat (Room/SQLite).

## Informasi Teknis

| Item | Nilai |
|---|---|
| Versi | 1.0.0 (versionCode 1) |
| Application ID | `com.sayurku.app` |
| Min SDK | 24 (Android 7.0) |
| Target / Compile SDK | 35 (Android 15) |
| Arsitektur | `arm64-v8a`, `armeabi-v7a`, `x86_64` |
| Ukuran APK | ±18 MB |
| Bahasa | Kotlin 2.x |
| UI | Jetpack Compose + Material 3 |
| Basis data | Room 2.6.x |

## Catatan Rilis

- APK pada rilis ini ditandatangani dengan **debug keystore** sehingga dapat langsung
  dipasang untuk pengujian. Untuk distribusi ke Play Store diperlukan keystore rilis terpisah.
- Aktifkan "Instal dari sumber tidak dikenal" pada perangkat sebelum memasang APK.
- Rilis ini adalah **rilis awal (initial release)**; API dan skema basis data masih dapat berubah.

## Verifikasi

```
SHA-256 (app-debug.apk)   = ba4ef38160e629111a5e8eb2fece01be08e842a36f25421794c3f2e5b6347da4
SHA-1   sertifikat penanda = 7233001d2939238239a6eb08eda6f09343080954
```
