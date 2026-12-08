<h1 align="center">CashLens: Aplikasi Pencatat Keuangan Pintar Berbasis Android</h1>

<p align="center">
  <img src="https://img.shields.io/badge/ANDROID-JAVA-0E3B2E?style=for-the-badge&logo=android&logoColor=5EBE97" alt="Android Java" />
  <img src="https://img.shields.io/badge/API-24%20--%2034-174D38?style=for-the-badge" alt="API 24 to 34" />
  <img src="https://img.shields.io/badge/TESSERACT%20OCR-4.9.0-2E7D5B?style=for-the-badge" alt="Tesseract OCR 4.9.0" />
  <img src="https://img.shields.io/badge/MAPLIBRE%20GL-13.6.1-0E3B2E?style=for-the-badge&logo=mapbox&logoColor=white" alt="MapLibre GL 13.6.1" />
  <img src="https://img.shields.io/badge/SQLITE-v6%20OFFLINE-003B57?style=for-the-badge&logo=sqlite&logoColor=white" alt="SQLite v6" />
  <img src="https://img.shields.io/badge/FIREBASE-AUTH-DD2C00?style=for-the-badge&logo=firebase&logoColor=FFCA28" alt="Firebase Auth" />
  <img src="https://img.shields.io/badge/JUNIT-35%2F35%20PASS-2E7D5B?style=for-the-badge&logo=junit5&logoColor=white" alt="JUnit 35 of 35 Pass" />
</p>

<p align="center">
  <strong>Pencatatan Keuangan Offline-First dengan OCR Struk On-Device, Input Suara Bahasa Indonesia, Peta Pengeluaran, Multi-Kantong, dan Kunci Biometrik</strong>
</p>

<p align="center">
  <em>Final Project Mata Kuliah Pemrograman Mobile A · Semester 5 · Institut Teknologi Sepuluh Nopember</em>
</p>

<p align="center">
  <a href="#anggota-kelompok-3">Anggota</a> ·
  <a href="#abstrak">Abstrak</a> ·
  <a href="#fitur-utama-dan-4-sensor-perangkat">Fitur &amp; Sensor</a> ·
  <a href="#arsitektur-sistem-dan-alur-data">Arsitektur</a> ·
  <a href="#skema-database-sqlite-v6">Database</a> ·
  <a href="#sistem-desain-midnight-emerald">UI/UX</a> ·
  <a href="#tech-stack-dan-dependensi">Tech Stack</a> ·
  <a href="#struktur-proyek">Struktur</a> ·
  <a href="#instalasi-dan-menjalankan-aplikasi">Instalasi</a> ·
  <a href="#pengujian-otomatis">Pengujian</a>
</p>

---

## Anggota Kelompok 3

| No. | Nama | NRP |
| :-: | :--- | :-: |
| 1 | Putu Yudi Nandanjaya Wiraguna | `5027241080` |
| 2 | I Gede Bagus Saka Sinatrya | `5027241088` |
| 3 | Danuja Prasasta Bastu | `5027241037` |

---

## Abstrak

Pencatatan keuangan harian secara manual sering terlewat karena proses input yang memakan waktu, bukti struk kertas yang mudah hilang, serta saldo yang tersebar di berbagai dompet (tunai, rekening bank, dan e-wallet). **CashLens** dikembangkan sebagai aplikasi Android native berbasis Java yang bekerja secara **offline-first** menggunakan SQLite v6 dan memadukan **4 kapabilitas sensor dan perangkat keras Android** secara terpadu: **GPS / Location Services** (`MapLibre GL 13.6.1`), **Kamera + EXIF Orientation** dengan **Tesseract4Android OCR 4.9.0** secara on-device, **Mikrofon** (`SpeechRecognizer` + parser NLP Bahasa Indonesia), dan **Sensor Biometrik** (`BiometricPrompt 1.1.0`).

Selain pencatatan multi-input, CashLens memisahkan **Form Pengeluaran (2 tahap)** dan **Form Pemasukan Tersendiri (1 halaman)** beserta shortcut langsung di Beranda, menyediakan manajemen **Multi-Kantong** dengan fitur auto-route kategori dan transfer saldo, visualisasi analitik bulanan berbasis **MPAndroidChart 3.1.0**, ekspor laporan ke **CSV** dan **PDF**, pengingat harian pukul 20:00 lewat **WorkManager 2.9.0**, serta autentikasi akun menggunakan **Firebase Authentication** dan **Mode Tamu** lokal.

---

## Fitur Utama dan 4 Sensor Perangkat

### Ringkasan 4 Sensor dan Hardware Android

| No. | Sensor / Hardware | API & Library | Izin (`AndroidManifest.xml`) | Peran di CashLens |
| :-: | :--- | :--- | :--- | :--- |
| 1 | **GPS & Location Services** | `LocationManagerCompat`, `MapLibre GL 13.6.1` | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Menentukan titik lokasi belanja (`LocationPickerActivity`) dan memetakan pin pengeluaran (`SpendingMapActivity`) |
| 2 | **Kamera & EXIF Orientation** | `TakePicture`, `FileProvider`, `ExifInterface 1.3.7`, `Tesseract4Android 4.9.0` | Intent kamera + penyimpanan file lokal aplikasi | Memotret struk belanja, mengoreksi rotasi gambar otomatis, dan membaca nominal total secara on-device (`ReceiptOcr.java`) |
| 3 | **Mikrofon (Speech-to-Text)** | `SpeechRecognizer`, `RecognizerIntent` | `RECORD_AUDIO` | Menangkap ucapan transaksi Bahasa Indonesia real-time (`VoiceInputSheet.java`) dan mem-parsing nominal/kategori (`VoiceExpense.java`) |
| 4 | **Sensor Biometrik** | `BiometricPrompt 1.1.0`, `BiometricManager` | Hardware biometrik / kunci layar perangkat | Mengunci akses aplikasi saat dibuka kembali (`AppLockHelper.java`) dengan sidik jari dan fallback PIN/pola |

### Eksplorasi Detail Teknis (Klik untuk Membuka)

<details>
<summary><strong>1. GPS, Location Services, dan Peta Pengeluaran (MapLibre GL)</strong></summary>

<br />

- **Pengambilan lokasi adaptif (`CashMapActivity.java`):** Membaca posisi perangkat melalui `LocationManagerCompat.getCurrentLocation()` dengan urutan fallback provider `fused`, `LocationManager.NETWORK_PROVIDER`, dan `LocationManager.GPS_PROVIDER` (jika `ACCESS_FINE_LOCATION` diizinkan).
- **Pemilihan titik transaksi (`LocationPickerActivity.java`):** Pengguna dapat mengetuk peta atau mengambil lokasi terkini untuk menyimpan label tempat serta koordinat `latitude` dan `longitude`.
- **Peta Pengeluaran (`SpendingMapActivity.java`):** Menampilkan transaksi pengeluaran berkoordinat (`db.getMappedExpenses`) sebagai pin interaktif menggunakan **MapLibre GL 13.6.1**, lengkap dengan filter bulan, filter kategori, dan ringkasan pengeluaran di area peta.

</details>

<details>
<summary><strong>2. Kamera, Koreksi EXIF, dan Pipeline Tesseract OCR On-Device</strong></summary>

<br />

- **Pengambilan gambar aman (`FormActivity.java`):** Menggunakan `ActivityResultContracts.TakePicture` dengan `FileProvider` (`${applicationId}.fileprovider`) atau pemilihan dari galeri (`GetContent`), lalu memutar bitmap otomatis berdasarkan metadata `ExifInterface`.
- **Preprocessing gambar (`ReceiptOcr.java`):** Mengonversi bitmap struk menjadi salinan grayscale berkontras tinggi (`OCR_CONTRAST = 1.5f` menggunakan `ColorMatrix` dan `ColorMatrixColorFilter`) tanpa mengubah file gambar asli di penyimpanan.
- **Ekstraksi total dual-pass:** Menggunakan `TessBaseAPI` dengan data bahasa lokal `assets/tessdata/eng.traineddata` yang disalin secara aman lewat `AtomicFile`. Mesin menjalankan `PSM_AUTO`, lalu otomatis fallback ke `PSM_SINGLE_COLUMN` jika total belum ditemukan.
- **Prioritas regex nominal:** Mencocokkan label berprioritas (`grand total` > `total bayar` > `jumlah bayar` > `total` > `jumlah`) secara asynchronous di `ExecutorService` agar UI tetap responsif.

</details>

<details>
<summary><strong>3. Mikrofon dan Parser Bahasa Indonesia (VoiceExpense)</strong></summary>

<br />

- **Pengenalan suara real-time (`VoiceInputSheet.java`):** Memakai `SpeechRecognizer` lokal Indonesia (`in-ID`) dengan fallback `RecognizerIntent` jika layanan pengenalan suara latar belakang tidak tersedia.
- **Konversi angka & terbilang (`VoiceExpense.java`):** Mengenali format angka (`Rp 18.000`, `8.500.000`, `25 ribu`) maupun kata terbilang Bahasa Indonesia (`seratus lima puluh ribu`, `dua juta rupiah`, `seribu`, `sejuta`).
- **Disambiguasi satuan vs harga:** Memisahkan kuantitas barang dari harga, misalnya `"2 porsi bakso 30 ribu"` -> nominal `30.000`, judul `"2 porsi bakso"`.
- **Deteksi otomatis Pengeluaran vs Pemasukan & Kategori:**
  - `"terima gaji 5 juta"` -> Pemasukan (`Rp5.000.000`), judul `"Gaji"`, kategori `"Gaji"`.
  - `"pemasukan freelance desain 750 ribu"` -> Pemasukan (`Rp750.000`), kategori `"Freelance & Usaha"`.
  - `"bayar gaji karyawan 1 juta"` -> Pengeluaran (`Rp1.000.000`) karena kata kerja pengeluaran (`bayar`) diprioritaskan.

</details>

<details>
<summary><strong>4. Sensor Biometrik, Privasi Saldo, dan Autentikasi Multi-Akun</strong></summary>

<br />

- **Kunci aplikasi adaptif (`AppLockHelper.java`):** Memakai `BIOMETRIC_STRONG | DEVICE_CREDENTIAL` pada Android 11+ (API 30+) dan `BIOMETRIC_WEAK | DEVICE_CREDENTIAL` pada API 24-29.
- **Proteksi kebocoran tampilan:** Method `enforceLock()` langsung mengubah root view menjadi `View.INVISIBLE` di `onResume()` sebelum menampilkan `BiometricPrompt`, sehingga nominal saldo tidak sempat terlihat di layar.
- **Isolasi akun (`AuthActivity.java` & `SessionManager.java`):** Mendukung akun terdaftar melalui **Firebase Authentication** maupun **Mode Tamu** lokal, di mana seluruh data transaksi, kantong, dan anggaran diisolasi per `user_id`.
- **Masking saldo:** Tombol mata pada kartu saldo Beranda mengubah tampilan nominal menjadi `Rp •••••••` secara instan.

</details>

<details>
<summary><strong>5. Pemisahan Form Pengeluaran vs Form Pemasukan Tersendiri</strong></summary>

<br />

| Aspek | Form Pengeluaran (2 Tahap) | Form Pemasukan Tersendiri (1 Halaman) |
| :--- | :--- | :--- |
| **Akses Buka** | FAB `+`, tombol `Catat`, atau `Pindai struk` | Shortcut **Catat Pemasukan** di Beranda, **Isi Saldo** kantong, Voice, atau switcher di `FormActivity` |
| **Kategori** | 7 kategori: `Makanan dan minuman`, `Transportasi`, `Belanja`, `Pendidikan`, `Hiburan`, `Kesehatan`, `Lainnya` | 7 kategori: `Gaji`, `Bonus & THR`, `Freelance & Usaha`, `Uang Saku`, `Investasi & Dividen`, `Hadiah & Cashback`, `Lainnya` |
| **Field Spesifik** | Toko (opsional), Lokasi Peta, Auto-route kantong, Foto Struk + OCR | Masuk ke kantong (langsung di halaman utama), Sumber / Pengirim (opsional), Bukti Transfer (opsional, tanpa OCR belanja) |
| **Alur Simpan** | `Lanjut` -> Detail (Kantong, Struk, Lokasi) -> `Simpan` | 1 klik langsung `Simpan pemasukan` |

</details>

<details>
<summary><strong>6. Multi-Kantong, Insight Grafik, Ekspor CSV/PDF, dan Pengingat Harian</strong></summary>

<br />

- **Multi-Kantong (`PocketSheets.java` & `TransferActivity.java`):** Mendukung kantong bertipe `SPENDING` dan `SAVING` (dengan target nominal & progress bar `%`), transfer dana antar kantong (`is_transfer = 1` sehingga tidak mengacaukan total pemasukan/pengeluaran), serta penautan kategori untuk auto-route pengeluaran.
- **Insight & Anggaran (`AnalysisActivity.java` & `BudgetActivity.java`):** Visualisasi grafik batang/lingkaran menggunakan **MPAndroidChart 3.1.0** dengan custom `RoundedBarChartRenderer` dan `CashChartMarkerView`, dilengkapi pengaturan anggaran bulanan serta batas per kategori.
- **Ekspor Laporan (`ReportExporter.java`):** Menghasilkan file laporan **CSV (Excel)** dan **PDF (Rekap Bulanan)** langsung dari data lokal.
- **Pengingat Harian (`DailyReminderWorker.java`):** Menjadwalkan notifikasi rutin pukul **20:00** setiap hari menggunakan **WorkManager 2.9.0** (`POST_NOTIFICATIONS`).

</details>

---

## Arsitektur Sistem dan Alur Data

### Arsitektur 4 Lapis CashLens

```mermaid
flowchart LR
    subgraph UI["1. Presentation & UI Layer"]
        MAIN["MainActivity (Beranda & Riwayat)"]
        FORM["FormActivity (Pengeluaran & Pemasukan)"]
        MAP["SpendingMap & LocationPicker"]
        INSIGHT["AnalysisActivity & ProfileActivity"]
    end

    subgraph DOMAIN["2. Sensor & Domain Layer"]
        OCR["ReceiptOcr (Tesseract 4.9.0)"]
        VOICE["VoiceExpense (NLP Bahasa Indonesia)"]
        LOCK["AppLockHelper (BiometricPrompt)"]
        EXPORT["ReportExporter (CSV / PDF)"]
    end

    subgraph CONC["3. Concurrency Layer"]
        EXEC["AppExecutors (DiskIO & MainThread)"]
        WORK["WorkManager (DailyReminderWorker 20:00)"]
    end

    subgraph DATA["4. Data & Auth Layer"]
        SQL["DBHelper (SQLite v6: money.db)"]
        AUTH["Firebase Auth & SessionManager"]
    end

    UI --> DOMAIN
    UI --> CONC
    DOMAIN --> CONC
    CONC --> DATA
    UI --> DATA
```

### Alur Input Transaksi Multi-Kanal

```mermaid
flowchart TD
    START["Pengguna Membuka CashLens"] --> MODE{"Pilih Kanal Input"}
    MODE -->|"Pindai Struk"| CAM["Kamera / Galeri + ExifInterface"]
    CAM --> OCR_STEP["ReceiptOcr: Grayscale 1.5x -> Tesseract Dual-Pass"]
    OCR_STEP --> EXP_FORM["Form Pengeluaran (2 Tahap)"]

    MODE -->|"Input Suara"| MIC["SpeechRecognizer (in-ID)"]
    MIC --> NLP["VoiceExpense.parse(): Nominal, Tipe, Judul, Kategori"]
    NLP -->|"Pengeluaran"| EXP_FORM
    NLP -->|"Pemasukan"| INC_FORM["Form Pemasukan (1 Halaman)"]

    MODE -->|"Shortcut Catat Pemasukan / Isi Saldo"| INC_FORM
    MODE -->|"Manual / FAB +"| TOGGLE["Switcher Pengeluaran | Pemasukan"]
    TOGGLE -->|"Pengeluaran"| EXP_FORM
    TOGGLE -->|"Pemasukan"| INC_FORM

    EXP_FORM --> DB["Simpan ke SQLite v6 (DBHelper) via AppExecutors"]
    INC_FORM --> DB
    DB --> REFRESH["Update Saldo Kantong, Riwayat, Peta & Grafik Insight"]
```

---

## Skema Database SQLite v6

Basis data lokal (`money.db`, versi `6`) dikelola oleh [DBHelper.java](app/src/main/java/com/example/moneymanager/DBHelper.java) dengan isolasi data berbasis `user_id`.

```mermaid
erDiagram
    WALLETS ||--o{ TRANSACTIONS : "wallet_id"

    WALLETS {
        INTEGER id PK
        TEXT user_id
        TEXT name
        TEXT type "CASH / BANK / EWALLET"
        INTEGER initial_balance
        TEXT pocket_kind "SPENDING / SAVING"
        TEXT target_amount
        TEXT icon_key
        TEXT linked_category
        INTEGER is_archived
    }

    TRANSACTIONS {
        INTEGER id PK
        TEXT user_id
        INTEGER wallet_id FK
        TEXT date "yyyy-MM-dd"
        INTEGER amount
        INTEGER income "0=Expense, 1=Income"
        INTEGER is_transfer "0/1"
        TEXT category
        TEXT method
        TEXT title
        TEXT store "Toko / Sumber Pengirim"
        TEXT location
        REAL latitude
        REAL longitude
        TEXT notes
        TEXT photo
    }

    BUDGETS {
        INTEGER id PK
        TEXT user_id
        TEXT month_key "yyyy-MM"
        TEXT category
        INTEGER amount
    }
```

<details>
<summary><strong>Lihat Daftar Indeks dan Constraint SQLite v6</strong></summary>

<br />

- `idx_transactions_user_date` pada `transactions(user_id, date DESC, id DESC)` untuk mempercepat pemuatan daftar riwayat terbaru.
- `idx_transactions_user_wallet` pada `transactions(user_id, wallet_id)` untuk mempercepat agregasi saldo tiap kantong.
- `idx_wallets_user` pada `wallets(user_id)` dan `idx_wallets_user_active` pada `wallets(user_id, is_archived)`.
- `idx_budgets_user_month` pada `budgets(user_id, month_key)` dengan constraint `UNIQUE(user_id, month_key, category) ON CONFLICT REPLACE`.

</details>

---

## Sistem Desain Midnight Emerald

CashLens menggunakan sistem desain internal **Midnight Emerald** yang didefinisikan di [colors.xml](app/src/main/res/values/colors.xml) dan helper [CashScreen.java](app/src/main/java/com/example/moneymanager/CashScreen.java):

| Token Warna | Hex | Penggunaan |
| :--- | :---: | :--- |
| `emerald_deepest` / `cash_text` | `#071D16` | Teks utama dan permukaan gelap berhierarki tinggi |
| `emerald_midnight` / `cash_green` | `#0E3B2E` | Warna merek utama, tombol primer, header hero saldo |
| `emerald_vibrant` / `cash_income_text` | `#2E7D5B` | Aksen nominal pemasukan dan petunjuk auto-route (kontras >= 4.9:1, WCAG AA) |
| `emerald_mint` | `#5EBE97` | Indikator progress anggaran dan aksen interaktif |
| `emerald_ice` / `cash_mint` | `#D6F7E8` | Latar pill terpilih, badge ikon, dan state aktif |
| `emerald_canvas` / `cash_background` | `#F7FAF8` | Kanvas latar belakang utama aplikasi |
| `emerald_surface` / `cash_surface` | `#FFFFFF` | Permukaan kartu, input field, dan bottom sheet |
| `cash_danger_text` / `cash_danger_bg` | `#B91C1C` / `#FEE2E2` | Validasi error dan tombol aksi hapus |

- **Tipografi:** **Plus Jakarta Sans** (`Regular`, `Medium`, `SemiBold`, `Bold`) dengan fitur angka tabular (`tnum`) agar seluruh nominal rupiah sejajar secara vertikal.
- **Aksesibilitas:** Target sentuh minimal `48dp`, `labelFor` pada input field, `ACCESSIBILITY_LIVE_REGION_POLITE` pada pesan validasi, serta navigasi 4 tab (`Beranda`, `Riwayat`, `Peta`, `Insight`) + FAB tambah.

---

## Tech Stack dan Dependensi

| Kategori | Teknologi / Library | Versi |
| :--- | :--- | :--- |
| **Bahasa & Platform** | Android Java (`minSdk 24`, `targetSdk 34`, `compileSdk 34`) | Java 8 target, ViewBinding |
| **Build System** | Gradle Wrapper & Android Gradle Plugin (AGP) | Gradle `9.6.0` · AGP `9.4.1` |
| **UI & Material** | `androidx.appcompat`, `com.google.android.material`, `constraintlayout`, `recyclerview` | `1.6.1` · `1.11.0` · `2.1.4` · `1.3.2` |
| **OCR & Gambar** | `cz.adaptech.tesseract4android:tesseract4android`, `androidx.exifinterface` | `4.9.0` · `1.3.7` |
| **Peta & Jaringan** | `org.maplibre.gl:android-sdk`, `com.squareup.okhttp3:okhttp` | `13.6.1` · `4.12.0` |
| **Autentikasi** | `com.google.firebase:firebase-bom` (`firebase-auth`) & `google-services` | BOM `34.1.0` · Plugin `4.4.4` |
| **Grafik & Visualisasi** | `com.github.PhilJay:MPAndroidChart` | `v3.1.0` |
| **Keamanan & Jadwal** | `androidx.biometric:biometric`, `androidx.work:work-runtime` | `1.1.0` · `2.9.0` |
| **Pengujian** | `junit:junit` | `4.13.2` |

> [!NOTE]
> Repositori ini juga menyertakan direktori eksperimen [`receipt-training/`](receipt-training/README.md) berisi notebook Colab (`receipt.ipynb`) untuk penyiapan dataset deteksi struk YOLO di Google Drive.

---

## Struktur Proyek

<details>
<summary><strong>Klik untuk Melihat Struktur Direktori dan Modul Utama</strong></summary>

<br />

```text
CashLens/
├── build.gradle                         # Konfigurasi plugin root (AGP 9.4.1, Google Services 4.4.4)
├── settings.gradle                      # Repositori (Google, MavenCentral, JitPack)
├── gradle.properties                    # android.useAndroidX=true
├── receipt-training/                    # Notebook & panduan dataset YOLO struk untuk Colab
│   ├── README.md
│   └── receipt.ipynb
└── app/
    ├── build.gradle                     # applicationId "com.cashlens.app", namespace "com.example.moneymanager"
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml      # Deklarasi 10 Activity, FileProvider, dan izin perangkat
        │   ├── assets/tessdata/         # Model bahasa Tesseract on-device (eng.traineddata)
        │   ├── res/                     # Layout XML, vector icons (ic_cash_*), font Plus Jakarta Sans, token warna
        │   └── java/com/example/moneymanager/
        │       ├── OnboardingActivity.java      # Layar awal & routing sesi
        │       ├── AuthActivity.java            # Login/Daftar Firebase & Mode Tamu
        │       ├── MainActivity.java            # Beranda, saldo, kantong, shortcut pemasukan, riwayat & filter
        │       ├── FormActivity.java            # Form Pengeluaran (2 tahap) & Form Pemasukan Tersendiri (1 halaman)
        │       ├── TransferActivity.java        # Transfer saldo antar kantong
        │       ├── BudgetActivity.java          # Pengaturan batas anggaran bulanan
        │       ├── AnalysisActivity.java        # Grafik insight & pengelolaan anggaran per kategori
        │       ├── CashMapActivity.java         # Base map MapLibre & pembacaan lokasi perangkat
        │       ├── LocationPickerActivity.java  # Pemilih titik lokasi transaksi
        │       ├── SpendingMapActivity.java     # Peta sebaran pengeluaran bulanan & kategori
        │       ├── ProfileActivity.java         # Profil, ekspor laporan, kunci biometrik & pengingat 20:00
        │       ├── ReceiptOcr.java              # Pipeline preprocessing grayscale 1.5x & Tesseract OCR
        │       ├── VoiceExpense.java            # Parser suara Bahasa Indonesia (nominal, terbilang, tipe, kategori)
        │       ├── VoiceInputSheet.java         # Bottom sheet SpeechRecognizer real-time
        │       ├── AppLockHelper.java           # BiometricPrompt & proteksi layar onResume
        │       ├── DailyReminderWorker.java     # WorkManager notifikasi harian pukul 20:00
        │       ├── ReportExporter.java          # Ekspor laporan transaksi ke CSV & PDF
        │       ├── DBHelper.java                # SQLiteOpenHelper v6 (transactions, wallets, budgets)
        │       ├── CashScreen.java              # Komponen UI Midnight Emerald & bottom sheet helper
        │       ├── PocketSheets.java            # Bottom sheet buat/edit/detail kantong
        │       ├── TransactionDetailSheet.java  # Bottom sheet detail transaksi kontekstual
        │       ├── Transaction.java / Wallet.java / TransactionLocation.java / AppExecutors.java
        └── test/java/com/example/moneymanager/
            ├── VoiceExpenseTest.java            # 18 unit test parser suara & kategori
            ├── ReceiptOcrParserTest.java        # 7 unit test ekstraksi total struk
            ├── TransactionLocationTest.java     # 7 unit test lokasi & bundle
            └── TransactionCategoryTest.java     # 3 unit test kategori pengeluaran/pemasukan
```

</details>

---

## Instalasi dan Menjalankan Aplikasi

### Prasyarat

- **Android Studio** terbaru (mendukung AGP `9.4.1` dan Gradle `9.6.0`) dengan JetBrains Runtime (JDK 17+).
- **Android SDK Platform 34** (`compileSdk 34` / `targetSdk 34`).
- Perangkat Android fisik atau Emulator minimal **Android 7.0 (API 24)**.

> [!IMPORTANT]
> Demi keamanan kredensial dan portabilitas mesin, file `local.properties` dan `app/google-services.json` sengaja dimasukkan ke `.gitignore`. Keduanya **wajib dibuat secara lokal** sebelum melakukan build.

### Langkah Setup

1. **Clone repositori:**
   ```bash
   git clone https://github.com/DanujaBastu/CashLens.git
   cd CashLens
   ```

2. **Buat file `local.properties`** di root proyek yang mengarah ke folder Android SDK kamu:
   ```properties
   # Contoh di Windows:
   sdk.dir=C\:\\Users\\<username>\\AppData\\Local\\Android\\Sdk

   # Contoh di macOS:
   # sdk.dir=/Users/<username>/Library/Android/sdk
   ```

3. **Tambahkan file `app/google-services.json`:**
   - Unduh `google-services.json` dari Firebase Console untuk package name **`com.cashlens.app`** (Firebase Authentication aktif), lalu letakkan di `app/google-services.json`.

4. **Sync dan Jalankan di Android Studio:**
   - Buka folder `CashLens` di Android Studio.
   - Klik **File > Sync Project with Gradle Files** dan tunggu sampai selesai.
   - Pilih perangkat Android/Emulator, lalu klik **Run**.

5. **Atau Build lewat Terminal (CLI):**
   ```powershell
   # Windows PowerShell (pastikan JAVA_HOME menunjuk ke JDK 17+ / JBR Android Studio)
   .\gradlew.bat :app:assembleDebug
   ```
   ```bash
   # macOS / Linux
   ./gradlew :app:assembleDebug
   ```

<details>
<summary><strong>Troubleshooting Umum saat Build & Run</strong></summary>

<br />

- **`SDK location not found`**: Pastikan `local.properties` sudah ada di root proyek atau environment variable `ANDROID_HOME` telah diarahkan ke folder Android SDK.
- **`Invalid Gradle JDK configuration found`**: Di Android Studio buka **Settings > Build, Execution, Deployment > Build Tools > Gradle**, lalu pilih **Gradle JDK** ke JetBrains Runtime (`jbr`) bawaan Android Studio.
- **`Activity class {com.example.moneymanager/...} does not exist`**: Terjadi jika cache IDE masih memakai `applicationId` lama sebelum berubah menjadi `com.cashlens.app`. Jalankan **File > Sync Project with Gradle Files** (atau **File > Invalidate Caches > Invalidate and Restart**), lalu klik **Run** kembali.

</details>

---

## Pengujian Otomatis

Seluruh logika parsing inti dan model data diuji dengan unit test JUnit 4 tanpa memerlukan emulator:

```powershell
# Windows PowerShell
.\gradlew.bat :app:testDebugUnitTest
```

```bash
# macOS / Linux
./gradlew :app:testDebugUnitTest
```

### Hasil Verifikasi Suite Pengujian (`35 / 35` Lulus)

| Test Suite | Jumlah Test | Status | Cakupan Pengujian |
| :--- | :-: | :-: | :--- |
| [VoiceExpenseTest.java](app/src/test/java/com/example/moneymanager/VoiceExpenseTest.java) | 18 | Lulus | Parsing ribuan/jutaan, kata terbilang Bahasa Indonesia, kuantitas vs harga, deteksi pengeluaran vs pemasukan, dan klasifikasi kategori |
| [ReceiptOcrParserTest.java](app/src/test/java/com/example/moneymanager/ReceiptOcrParserTest.java) | 7 | Lulus | Ekstraksi regex `grand total`, `total bayar`, `jumlah bayar`, format pemisah ribuan/desimal rupiah |
| [TransactionLocationTest.java](app/src/test/java/com/example/moneymanager/TransactionLocationTest.java) | 7 | Lulus | Validasi koordinat `latitude`/`longitude`, label lokasi, dan serialisasi `Bundle` |
| [TransactionCategoryTest.java](app/src/test/java/com/example/moneymanager/TransactionCategoryTest.java) | 3 | Lulus | Pemisahan kategori pengeluaran/pemasukan, gabungan `allCategories()` tanpa duplikasi `Lainnya`, dan normalisasi kategori lama |

---


