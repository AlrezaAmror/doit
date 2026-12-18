# doit.sh — Terminal Personal Finance Ledger (Android Native)

Aplikasi pencatatan keuangan pribadi Android bertema terminal/command-line yang dibangun dengan **Kotlin + Jetpack Compose (Material3 override penuh)**, **Hilt**, **Room (SQLite)**, dan **DataStore**. Seluruh data ledger tersimpan 100% lokal di perangkat; izin `INTERNET` hanya digunakan untuk fitur opsional **Scan Struk (ML Kit OCR + DeepSeek)** dan asisten **doit.ai** menggunakan API key DeepSeek milik pengguna sendiri.

---

## 1. Struktur Proyek (Package by Feature)

```text
android/app/src/main/java/id/doitsh/app/
├── DoitShApplication.kt                # Entry point @HiltAndroidApp
├── MainActivity.kt                     # Biometric/PIN gate, root shell, nav bar, persistent CLI command bar
├── core/
│   ├── database/
│   │   ├── DoitDatabase.kt             # Room database + callback seed aturan default
│   │   ├── Converters.kt               # TypeConverters enum Room
│   │   ├── entity/                     # AccountEntity, TransactionEntity, BudgetEntity, ParserRuleEntity,
│   │   │                               # MerchantCategoryRuleEntity, PendingNotificationEntity,
│   │   │                               # UnparsedLogEntity, WhitelistedPackageEntity
│   │   └── dao/                        # AccountDao, TransactionDao, BudgetAndCategoryDao, RulesDao, NotificationInboxDao
│   ├── datastore/
│   │   ├── SettingsDataStore.kt        # Preferences DataStore (scanline, typewriter, retensi 1-7 hari, PIN PBKDF2, biometric)
│   │   └── SecureApiKeyStore.kt        # EncryptedSharedPreferences (AES-256-GCM) untuk DeepSeek API key pengguna
│   ├── designsystem/
│   │   ├── TerminalTheme.kt            # #0D1117 bg, #00FF41 phosphor, #FFB000 amber, #FF5555 red, #8BE9FD cyan, 0dp shapes
│   │   └── AsciiComponents.kt          # AsciiBox (┌─┐ │ └─┘), ShellPromptHeader, AsciiProgressBar, CommandBar, ScanlineOverlay
│   ├── di/
│   │   └── DatabaseModule.kt           # Hilt module penyedia Room & DAO + seed awal
│   └── util/
│       ├── CurrencyFormatter.kt        # Format Rupiah locale id-ID (thread-safe) & utilitas tanggal
│       └── DeduplicationHasher.kt      # SHA-256(package + normalizedText + bucket 2 menit)
├── data/
│   ├── backup/
│   │   └── BackupAndCsvManager.kt      # Ekspor/Impor CSV + backup lokal terenkripsi AES-256-GCM (.dshbak)
│   ├── remote/
│   │   └── DeepSeekClient.kt           # Client HTTPS opsional untuk ekstraksi struk & chatbot doit.ai
│   └── repository/
│       └── LedgerRepository.kt         # Transaksi atomik Room, rekonsiliasi saldo, alert budget lokal 80%/100%
├── domain/
│   ├── command/
│   │   └── CliCommandParser.kt         # Parser perintah shell (add, ls, rm, report, budget set, review, help)
│   └── parser/
│       ├── ParserEngine.kt             # Mesin regex aturan dinamis + normalisasi nominal Rupiah + auto-kategori
│       └── DefaultSeedData.kt          # Aturan bawaan BCA, Mandiri, BRImo, BNI, GoPay, OVO, DANA, ShopeePay, LinkAja, Tokopedia, Grab
└── feature/
    ├── boot/                           # BootScreen (typewriter check + onboarding izin Notification Access & Battery Optimization)
    ├── shell/                          # ShellViewModel (eksekusi command bar global)
    ├── notification/                   # DoitNotificationListenerService, BootCompletedReceiver, NotificationPermissionHelper
    ├── home/                           # HomeScreen & HomeViewModel (ringkasan saldo, dompet, warning listener mati, quick entry)
    ├── transactions/                   # TransactionsScreen & TransactionsViewModel (`ls` + filter + grep)
    ├── review/                         # ReviewScreen & ReviewViewModel (inbox pending + log unparsed)
    ├── report/                         # ReportScreen & ReportViewModel (ringkasan harian/mingguan/bulanan + ASCII bar)
    ├── budget/                         # BudgetScreen & BudgetViewModel (limit kategori + warning 80%/100%)
    ├── rules/                          # RulesScreen & RulesViewModel (kelola regex, whitelist package, auto-approve, keyword kategori)
    ├── scan/                           # ScanReceiptScreen & ScanReceiptViewModel (ML Kit OCR + DeepSeek)
    ├── profile/                        # ProfileScreen (identitas shell, API key DeepSeek, reset data)
    └── settings/                       # SettingsScreen & SettingsViewModel (efek CRT, privasi 7 hari, biometric/PIN, CSV, AES backup)
```

---

## 2. Cara Menambah Aturan Parser Baru

Aturan parser disimpan di tabel Room `parser_rules` dan bisa ditambah langsung dari UI tanpa rilis ulang APK:
1. Buka tab **rules** (atau ketik `rules` di command bar) → pastikan package aplikasi target sudah ada di tab **WHITELIST**.
2. Jika ada notifikasi baru yang gagal terbaca, buka layar **review → UNPARSED**, lalu tekan **`[BUAT ATURAN]`**. Package dan teks mentah otomatis terisi ke Simulator Regex.
3. Definisikan pola regex dengan minimal **Capture Group 1** untuk nominal dan **Capture Group 2** untuk nama merchant/pengirim (opsional **Group 3** untuk sisa saldo):
   ```regex
   Pembayaran\s+QRIS\s+(?:Rp|IDR)\s*([0-9.,]+)\s+di\s+([A-Za-z0-9 .,'&/-]+?)(?:\.\s*Saldo\s+Rp\s*([0-9.,]+)|\s*$)
   ```
4. Uji pola di kotak **SIMULATOR TEST PARSER**, lalu simpan.
5. Untuk sumber yang sudah sangat akurat, aktifkan **AUTO-APPROVE** di tab `WHITELIST` atau per rule agar transaksi langsung masuk ledger tanpa menunggu di inbox `review`.

---

## 3. Perintah CLI Terminal (`user@ledger:~$`)

- `add -50000 makan siang #food` (opsional `@bca` / `@gopay`)
- `add +2500000 gaji #income @bca`
- `ls --today` | `ls --week` | `ls --month` | `ls --all`
- `rm 12` (menghapus transaksi ID #12 dan mengembalikan saldo akun)
- `report --day` | `report --week` | `report --month`
- `budget set food 1500000`
- `review`, `rules`, `settings`, `home`, `clear`, `help`

---

## 4. Keterbatasan & Catatan Lapangan

1. **Perubahan Format Notifikasi Bank/E-Wallet**: Aplikasi perbankan dan e-wallet sering mengubah kalimat notifikasi atau memindahkan detail nominal ke `EXTRA_BIG_TEXT` saat update aplikasi. Karena itu `doit.sh` menyimpan notifikasi gagal ke log `unparsed` agar pengguna bisa menyesuaikan regex secara lokal tanpa menunggu update APK.
2. **OEM Android Agresif Mematikan Background Service**: Vendor seperti **Xiaomi (MIUI/HyperOS)**, **Oppo (ColorOS)**, **Vivo (FuntouchOS)**, dan **Samsung (OneUI Sleeping Apps)** sering membunuh `NotificationListenerService` di latar belakang meski izin sudah diberikan.
   - Pastikan pengguna menonaktifkan Battery Optimization melalui tombol onboarding (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
   - Pada MIUI/ColorOS/FuntouchOS, pengguna mungkin perlu mengaktifkan *Autostart* dan mengunci (`Lock`) aplikasi di Recent Apps.
   - `HomeScreen` mendeteksi secara aktif bila service terputus (`isServiceConnected == false`) dan menampilkan banner peringatan `[REBIND SERVICE]`.
3. **Privasi & Keamanan**: Data ledger tersimpan lokal (cloud backup Android dimatikan via `allowBackup="false"`), izin `INTERNET` hanya aktif saat pengguna memakai fitur opsional Scan Struk/doit.ai (DeepSeek), hanya package whitelist yang diproses, notifikasi OTP/kode verifikasi difilter agar tidak disimpan ke `unparsed_logs`, dan teks notifikasi mentah otomatis di-redact maksimal dalam 7 hari.
