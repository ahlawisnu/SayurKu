# Penandatanganan Rilis (Release Signing)

SayurKu memakai **satu release keystore** untuk semua APK rilis.
Siapa pun yang memegang keystore ini dapat menerbitkan pembaruan aplikasi,
jadi perlakukan seperti kredensial produksi.

## Identitas Kunci

| Item | Nilai |
|---|---|
| Berkas | `keystore/sayurku-release.jks` (**tidak** ada di repo) |
| Tipe | PKCS12 |
| Alias | `sayurku` |
| Kunci | RSA 4096-bit |
| Sertifikat | SHA384withRSA |
| Berlaku sampai | 24 November 2056 |
| SHA-256 sidik jari | `F1:7D:52:ED:88:85:16:B1:A3:95:B4:0B:65:74:0A:FC:D1:A8:71:A4:F2:8A:5E:E7:62:A1:84:54:39:0A:2D:A8` |

Verifikasi APK apa pun yang dipublikasikan:

```bash
apksigner verify --print-certs --verbose app-release.apk
```

Sidik jari SHA-256 yang tampil **harus sama** dengan nilai di tabel atas.

---

## Cara Build APK Rilis Secara Lokal

1. Salin berkas contoh lalu isi nilainya:

   ```bash
   cp keystore.properties.example keystore.properties
   ```

2. Letakkan keystore di `keystore/sayurku-release.jks` dan isi
   `storePassword` / `keyPassword` pada `keystore.properties`.

3. Build:

   ```bash
   ./gradlew assembleRelease
   ```

   Hasil: `app/build/outputs/apk/release/app-release.apk` (sudah tertandatangan).

`keystore.properties` **tidak akan pernah** ikut ter-commit (lihat `.gitignore`).
Jika keystore tidak ditemukan, varian rilis tetap bisa dibangun tetapi
menghasilkan `app-release-unsigned.apk` yang **tidak dapat dipasang**.

---

## Cara Build Bertanda Tangan di GitHub Actions

CI membaca kredensial dari **repository secrets**, sehingga keystore tidak perlu
ada di repo. Tambahkan empat secret berikut:

| Nama secret | Isi |
|---|---|
| `SAYURKU_KEYSTORE_BASE64` | isi berkas `.jks` yang di-encode base64 |
| `SAYURKU_STORE_PASSWORD` | kata sandi keystore |
| `SAYURKU_KEY_ALIAS` | `sayurku` |
| `SAYURKU_KEY_PASSWORD` | kata sandi kunci (biasanya sama) |

### Cepat: lewat script

```bash
pip install pynacl
export GITHUB_TOKEN=github_pat_...      # butuh izin Secrets: Read and write
export SAYURKU_PASSWORD='...'
python3 scripts/set-github-secrets.py
```

### Manual: lewat antarmuka GitHub

1. Buka **Settings > Secrets and variables > Actions**.
2. Klik **New repository secret**, lalu tambahkan satu per satu.
3. Untuk `SAYURKU_KEYSTORE_BASE64`, buat nilainya lebih dulu:

   ```bash
   base64 -w0 keystore/sayurku-release.jks
   ```

### Izin token yang dibutuhkan

Token akses harus boleh menulis secret. Untuk *fine-grained* PAT, pada
**Repository permissions**:

| Izin | Tingkat |
|---|---|
| Secrets | **Read and write** |
| Contents | Read and write |
| Actions | Read and write *(opsional, untuk memicu workflow)* |
| Variables | Read and write *(opsional)* |

Untuk classic PAT, aktifkan scope `repo` dan `workflow`.

Setelah secret tersimpan, jalankan ulang workflow **Android CI / Release**.
Langkah **Decode release keystore** akan menuliskan berkas `.jks`,
langkah **Verify APK signature** akan mencetak sidik jari sertifikat ke log,
dan APK yang sudah tertandatangan akan dilampirkan ke GitHub Release.
Jika secret tidak ada, CI tetap berhasil tetapi menerbitkan APK **unsigned**
disertai peringatan.

---

## Peringatan Penting

- **Jangan pernah** meng-commit `keystore.properties`, `*.jks`, atau `*.keystore`.
- **Cadangkan keystore dan kata sandinya** di tempat terpisah. Jika hilang, Anda
  kehilangan kemampuan menerbitkan pembaruan untuk aplikasi yang sudah terpasang
  di perangkat pengguna — selamanya. Play Store bahkan mewajibkan kunci yang sama
  seumur hidup aplikasi.
- Bergantian kunci berarti pengguna harus **mencopot pemasangan** aplikasi lama
  sebelum memasang yang baru (data lokal hilang kecuali dicadangkan).
- Simpan salinan keystore **di luar** perangkat yang dipakai membangun aplikasi.
