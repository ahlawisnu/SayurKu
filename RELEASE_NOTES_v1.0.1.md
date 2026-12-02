# SayurKu v1.0.1

Rilis ini menghadirkan **APK rilis yang ditandatangani secara resmi**, ikon
peluncur baru, serta peningkatan kualitas build.

## Yang Baru

### 1. APK Rilis Bertanda Tangan (Release Signing)
Sebelumnya hanya tersedia APK debug. Sekarang tersedia APK rilis yang
ditandatangani dengan release keystore, siap dipasang sebagai aplikasi produksi.

- Skema tanda tangan: **APK Signature Scheme v2 + v3** (terverifikasi)
- Kunci: **RSA 4096-bit**, sertifikat **SHA384withRSA**
- Masa berlaku sertifikat: hingga **24 November 2056**
- `CN=SayurKu, OU=Mobile, O=SayurKu, L=Jakarta, ST=DKI Jakarta, C=ID`
- Sidik jari sertifikat (SHA-256): `F1:7D:52:ED:88:85:16:B1:A3:95:B4:0B:65:74:0A:FC:D1:A8:71:A4:F2:8A:5E:E7:62:A1:84:54:39:0A:2D:A8`

Kredensial penandatanganan **tidak pernah** ikut ke dalam repositori:
`keystore.properties` dan berkas `*.jks` sudah tercantum di `.gitignore`.
Saat build di CI, kredensial dibaca dari GitHub Actions secrets.

### 2. Ikon Peluncur Baru - Kios Sayur
Ikon lama (lingkaran sederhana) diganti dengan **ikon vektor kios/toko sayur**:
kanopi bergaris, tiang kios, peti sayur, dan dua bulatan hasil panen.

- **Adaptive icon** penuh untuk Android 8.0+ (API 26+)
- Lapisan **monochrome** untuk ikon bertema Material You (Android 13+)
- **Ikon PNG legacy** untuk Android 7.x (API 24-25) pada semua kerapatan
  (mdpi s/d xxxhdpi), karena adaptive icon baru didukung sejak API 26
- Seluruh geometri digambar dengan path vektor, sehingga tetap tajam di segala ukuran

### 3. Ukuran APK Jauh Lebih Kecil
Rilis ini mengaktifkan **R8 minification** dan **resource shrinking**:

| Varian | Ukuran |
|---|---|
| Debug (v1.0.0) | 18 MB |
| **Release (v1.0.1)** | **2,0 MB** |

### 4. Perbaikan Lainnya
- `proguard-rules.pro` ditambahkan dengan aturan keep untuk Room, entitas,
  model domain, ViewModel, dan WorkManager agar tidak rusak saat di-shrink.
- Pemeriksaan lint rilis dipindahkan agar tidak membebani mesin dengan RAM terbatas
  (`./gradlew lint` tetap bisa dijalankan manual).
- `gradle.properties` disesuaikan agar build tetap berhasil pada perangkat
  ber-memori terbatas.

## Informasi Teknis

| Item | Nilai |
|---|---|
| Versi | **1.0.1** (versionCode **2**) |
| Application ID | `com.sayurku.app` |
| Min SDK | 24 (Android 7.0) |
| Target / Compile SDK | 35 (Android 15) |
| Arsitektur | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` |
| APK rilis | `sayurku-1.0.1-release.apk` - 2027555 byte |
| APK debug | `sayurku-1.0.1-debug.apk` |

## Verifikasi

```
SHA-256 (sayurku-1.0.1-release.apk) = 3636d823a4cffb1ee16c602e09411aa83081a63e1078856dfa53b5df8ac30948
```

Verifikasi tanda tangan:

```
apksigner verify --print-certs sayurku-1.0.1-release.apk
```

## Catatan Pemasangan

- Karena kunci penandatanganan **berbeda** dari rilis v1.0.0 (yang memakai debug
  keystore), APK ini **tidak dapat menimpa** pemasangan v1.0.0. Copot dahulu
  aplikasi versi lama, lalu pasang yang baru. Data akan terhapus kecuali Anda
  melakukan cadangan lebih dulu melalui menu **Pengaturan > Cadangan & Pemulihan**.
- Rilis berikutnya (v1.0.2+) akan memakai kunci yang sama, sehingga pembaruan
  dapat dipasang langsung tanpa mencopot aplikasi.

## Penting - Simpan Keystore Anda

Berkas keystore **tidak disertakan** dalam repositori ini. Simpan
`sayurku-release.jks` beserta kata sandinya di tempat yang aman. Jika keystore
hilang, Anda **tidak akan pernah bisa** menerbitkan pembaruan untuk aplikasi
yang sudah terpasang di perangkat pengguna.
