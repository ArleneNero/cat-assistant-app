# Laporan Remediasi — Perbaikan Build & Logic Cat Assistant

Basis kerja: arsip `cat-assistant-v1.0-logic-hardened.zip`
Acuan: **PRD Remediasi — Perbaikan Build & Logic Cat Assistant (Rev. Pasca-Audit)**
Latar belakang: **Audit Defect ZIP Logic-Hardened — Masalah, Evaluasi & Solusi**

> Catatan kejujuran pelaporan (PRD §9 / Prinsip P6): laporan ini hanya menandai
> "selesai" untuk hal yang benar-benar dieksekusi dan diperiksa. Tahap yang tidak
> dapat dijalankan pada lingkungan kerja ini ditandai **BELUM TERVERIFIKASI**,
> bukan "selesai".

---

## 1. Ringkasan status per requirement

| Req | Ruang lingkup | Status | Bukti |
| --- | --- | --- | --- |
| **R1** | Blocker kompilasi `state.selectedType` | **Selesai** | `ChatViewModel.handleFinanceBatchInput` kini memakai `state.transactionType`; `grep -rn "state.selectedType" app/src` = 0 hasil |
| **R2** | Resolusi asset avatar + kegagalan yang terlihat | **Selesai (kode)** | `resolveCatAssetCandidates()` + `loadCatBitmap()` di `CatAssistantComponents.kt`; setiap kandidat gagal ditulis ke Logcat tag `CatAvatar` |
| **R3** | Gerbang intent hapus berbasis perintah | **Selesai** | `InputHardening.isDestructiveCommand()`; `grep -rn 'contains("buang")' app/src` = 0 hasil |
| **R4** | Unit test disinkronkan dengan kebijakan direct-save | **Selesai (kode test)** | `ChatViewModelInteractionModeTest.inputKurangSlotMembuatSesi` + `inputLengkapLangsungTersimpan` |
| **R5** | Degradasi mode Tanya yang spesifik | **Selesai** | `AskDegradation` + `AskDegradationPolicy` di `AiGateway.kt`, tersambung ke `speakWithGemini` |
| **R6** | Penyempitan fact envelope | **Selesai** | `buildAskFactEnvelope` diganti: domain relevan, maks 20 baris/domain, catatan berupa snippet 160 karakter |
| **R7** | Kompatibilitas tanda tangan publik | **Selesai (statis)** | `AiGateway.chat(..., temperature: Float = 0.7f)` sudah berdefault; implementor `FinanceRepository` hanya `CatAssistantRepository` dan sudah punya `addTransactionsBatch` |

---

## 2. Rincian perubahan

### R1 — Blocker kompilasi (A1.1–A1.3)

`app/src/main/java/com/example/ui/chat/ChatViewModel.kt`

```diff
- val parsed = segments.map { parseFinance(it, state.categories, state.selectedType) }
+ val parsed = segments.map { parseFinance(it, state.categories, state.transactionType) }
```

`ChatUiState.Success` tidak pernah memiliki `selectedType`; properti yang benar adalah
`transactionType`. Parameter `selectedType` pada `parseFinance` dan variabel lokal
`selectedType` di `FinanceComponents.kt` (tipe wallet) **tidak diubah** karena keduanya sah.

### R2 — Avatar (A2.1–A2.3)

- Nama profil boleh berspasi (`Little Princess`), berkas asset memakai underscore
  (`Little_Princess.png`). Kandidat dicoba berurutan: underscore → apa adanya → tanpa spasi.
- Kegagalan tidak lagi ditelan: `Log.w` untuk asset tidak ditemukan / gagal decode,
  `Log.e` bila seluruh kandidat gagal.
- Placeholder lama (bulatan `#2C2C2C` + huruf pertama) dipertahankan **apa adanya**;
  tidak ada perubahan ukuran, bentuk, `ContentScale`, maupun komposisi UI lain.

### R3 — Gerbang perintah destruktif (A3.1–A3.4)

Gerbang murni ditempatkan di `InputHardening` agar dipakai bersama semua domain:

```kotlin
fun isDestructiveCommand(text: String, verbs: List<String>, targetNouns: List<String>): Boolean
fun isBareDestructiveCommand(text: String, verbs: List<String>): Boolean
```

Aturan: verba harus **memimpin kalimat** (bukan `contains()`), lalu sisanya wajib berupa
target eksplisit — angka, judul dikutip, atau kata benda domain.

| Domain | Verba | Catatan |
| --- | --- | --- |
| To-do | `hapus`, `delete`, `remove`, `batalkan` | `buang` **dikeluarkan sepenuhnya** dan juga dihapus dari `stopWords` `findTaskByQuery` |
| Catatan | buang: `buang`/`tong sampah`/`keranjang`/`trash`; hapus: `hapus`/`delete`/`remove` | `"Buang sampah besok"` → sisa `"sampah besok"` bukan target → bukan perintah |
| Acara | `batalkan`, `cancel`, `hapus`, `delete`, `remove` | `"…meeting yang dibatalkan sepihak"` tidak lagi memicu penghapusan |

Tambahan sesuai A3.2–A3.3:

- `parseTodoDeleteOrdinal()` → `"Hapus tugas 2"`, `"Hapus nomor 2"`, `"Hapus 2"` menghapus
  tugas aktif ke-2; di luar rentang tidak menghapus apa pun.
- Perintah destruktif tanpa target (`"Hapus"`) kini **bertanya balik** di To-do, Catatan,
  dan Acara, tanpa satu pun operasi tulis.

### R4 — Test direct-save (A4.1–A4.2)

`testInputModeCreatesDraft` diganti dua test yang mengunci perilaku nyata:

1. `inputKurangSlotMembuatSesi` — `"Beli bakso 20rb"` (tanpa kategori) → sesi rule engine
   terbentuk, slot `financeCategory` kosong, dan tabel transaksi tetap kosong.
2. `inputLengkapLangsungTersimpan` — `"Gajian 5 juta"` dengan satu wallet → 1 transaksi
   `Pemasukan` Rp 5.000.000 tersimpan langsung, sesi bersih, **tanpa** kartu konfirmasi.

### R5 — Degradasi mode Tanya (A5.1–A5.2)

`AskDegradation` membedakan penyebab: `AiDisabled`, `ApiKeyMissing`, `RetrievalEmpty`,
dan `Failed(AiError)` (rate limit, jaringan, unauthorized, konfigurasi, provider,
respons tidak valid, tidak dikenal). Setiap penyebab punya pesan berbeda dan langkah
lanjut yang jelas.

Mode Tanya **tetap** "retrieval + AI, nol write": kebijakan ini hanya menjelaskan
kegagalan, tidak menyulihkan jawaban deterministik. `RetrievalEmpty` hanya menyala bila
retrieval kosong **dan** fact envelope tidak memuat baris domain, sehingga pertanyaan
saldo tetap berjalan lewat jalur retrieval + AI.

### R6 — Penyempitan fact envelope (A6.1–A6.3)

`buildAskFactEnvelope` sebelumnya selalu mengirim hingga 100 baris domain peran aktif dan
isi catatan sampai 500 karakter. Sekarang:

- domain dipilih lewat `InputHardening.askDomains()` (sinyal kata kunci + peran aktif);
- maksimum `ASK_ENVELOPE_MAX_ROWS_PER_DOMAIN = 20` baris per domain;
- pengurutan berdasarkan skor leksikal lalu kebaruan;
- catatan dikirim sebagai judul + snippet 160 karakter dan hanya bila relevan;
- penanda sumber `id=` tetap ada agar atribusi jawaban tidak hilang;
- envelope mengembalikan `hasFacts` untuk mendukung `RetrievalEmpty` pada R5.

### R7 — Kompatibilitas tanda tangan (A7.1–A7.3)

- `AiGateway.chat(...)` sudah memiliki `temperature: Float = 0.7f`. Dua pemanggil:
  uji koneksi (memakai default) dan `speakWithGemini` (mengirim nilai eksplisit).
- `FinanceRepository.addTransactionsBatch` hanya diimplementasikan oleh
  `CatAssistantRepository`; tidak ada fake/implementor lain yang perlu disesuaikan.
- A7.3 (tidak ada crash setelah clean build) **BELUM TERVERIFIKASI** — lihat §3.

---

## 3. Status verifikasi V1–V6

| Tahap | Status | Keterangan |
| --- | --- | --- |
| **V1 — grep statis** | **Lulus** | `state.selectedType` = 0, `contains("buang")` = 0, `cats/$catName.png` = 0, dua pesan Tanya generik = 0, `take(100)` di ChatViewModel = 0. Kurung kurawal seimbang di seluruh berkas yang disunting. |
| **V2 — clean build** | **BELUM TERVERIFIKASI** | Lingkungan kerja tidak memiliki Gradle, Kotlin compiler, Android SDK, dan akses jaringan; arsip juga tidak menyertakan Gradle wrapper. |
| **V3 — unit test** | **BELUM TERVERIFIKASI** | Alasan sama dengan V2. Test sudah ditulis tetapi belum pernah dijalankan. |
| **V4 — buka aplikasi** | **BELUM TERVERIFIKASI** | Butuh emulator/perangkat Android. |
| **V5 — matriks regresi manual** | **BELUM TERVERIFIKASI** | Butuh aplikasi berjalan. Logika murni R2/R3/R5/R6 sudah dikunci unit test di `RegressionMatrixTest`. |
| **V6 — enam avatar** | **BELUM TERVERIFIKASI** | Butuh aplikasi berjalan. Keenam berkas asset (`Dudul`, `Sumbul`, `Little_Princess`, `Xiaomimi`, `Tut`, `Joy`) ikut terkirim utuh. |

Langkah yang harus dijalankan pemilik repo untuk menutup V2–V6:

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest
```

Catatan risiko dari audit: setelah blocker R1 diperbaiki, error yang sebelumnya
tersembunyi di belakangnya bisa muncul — terutama di `ChatViewModel.kt`. Selesaikan
berdasarkan keluaran compiler yang nyata, jangan berdasarkan dugaan.

---

## 4. Berkas yang disunting

```
app/src/main/java/com/example/ui/chat/ChatViewModel.kt            (R1, R5, R6)
app/src/main/java/com/example/ui/chat/CatAssistantComponents.kt   (R2)
app/src/main/java/com/example/ui/chat/InputHardening.kt           (R3, R6)
app/src/main/java/com/example/ui/chat/TodoViewModelHelper.kt      (R3)
app/src/main/java/com/example/ui/chat/NotesViewModelHelper.kt     (R3)
app/src/main/java/com/example/ui/chat/EventViewModelHelper.kt     (R3)
app/src/main/java/com/example/data/remote/AiGateway.kt            (R5)
app/src/test/java/com/example/ui/chat/ChatViewModelInteractionModeTest.kt (R4)
app/src/test/java/com/example/ui/chat/RegressionMatrixTest.kt     (regresi R2/R3/R5/R6)
```

Tidak ada perubahan pada tata letak UI, tema, warna, ukuran, maupun teks di luar pesan
asisten yang memang diminta PRD.
