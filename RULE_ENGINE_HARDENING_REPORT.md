# Rule Engine Hardening Report — v1.0 (3)

Basis: PRD **Hardening Input, Tanya & Rule Engine Cat Assistant**.

## Scope

Perubahan hanya menyentuh parser, routing/orchestration, persistence handling, dan regression tests. Tidak ada perubahan pada layout, theme, drawable, screen, component visual, atau Composable UI.

## Perbaikan yang diimplementasikan

### Global routing
- Mention diselesaikan sebelum `Format?` dan `help`, sehingga `@todo Format?` memakai role To-do.
- `help` diproses sebelum parser pada INPUT maupun ASK.
- Source room tetap dipertahankan; target role hanya menentukan persona dan domain handler.

### Finance
- Amount kosong tidak lagi menjadi `0`; amount tetap nullable dan menjadi missing slot.
- Slot klarifikasi berubah menjadi `financeAmount` dengan pertanyaan nominal yang eksplisit.
- Nominal nol/negatif diblokir sebelum commit.
- Jawaban wallet dikonsumsi hanya untuk wallet dan tidak diteruskan ke category/slot lain.
- Finance create memakai preview/confirmation yang sama dengan role lain.
- Success response eksplisit dikirim setelah repository menyelesaikan insert.
- Idempotency key tetap memakai request ID existing.

### To-do
- Parsed time digabungkan dengan tanggal saat disimpan ke field `dueDate` existing, tanpa migration schema.
- Delete memakai preview/confirmation.
- Completion task berulang memakai preview/confirmation dan re-read sebelum mutation.
- Mutation dengan target tidak ditemukan berhenti dengan error eksplisit dan tidak jatuh ke create parser.
- Snooze tanpa tanggal meminta klarifikasi dan tidak default ke hari ini.
- Ditambahkan query ASK deterministik untuk status aktif/selesai, hari ini, overdue, priority, serta count.

### Event
- Prefix `buat acara`, `tambah event`, dan `jadwalkan` dihapus dari title.
- State waktu membedakan absent, valid, dan invalid melalui `eventTimeInvalid`.
- Jam invalid tidak lagi berubah menjadi all-day.
- Fallback `00:00` pada save path dihapus.
- Query dan availability INPUT/ASK memakai read-only path yang sama.
- Reschedule tanpa tanggal meminta klarifikasi.
- Reschedule dengan jam invalid ditolak.
- Respons reminder membedakan sukses scheduling dan reminder failure.

### Catatan
- Explicit create diarahkan ke pipeline parser → preview → confirm → commit.
- Checklist create memakai confirmation.
- Archive dan replace seluruh isi memakai confirmation dan stale-target re-read.
- Open target tidak ditemukan berhenti dengan error dan tidak membuat note baru.
- Output truncation dilabeli `Cuplikan catatan`, bukan `Ringkasan`.
- Revision tetap dibuat sebelum replace content.

## Regression coverage

`RuleEngineRepairTest` ditambah untuk:
- amount Finance yang hilang;
- Event invalid time bukan all-day;
- create prefix Event dan Notes;
- strict date/time existing;
- optional deadline To-do;
- Finance total/type precedence.

Total anotasi `@Test`: **77**.

## Validasi

- `scripts/check-regression-contracts.sh`: PASS.
- Raw Kotlin brace sanity: PASS.
- Forbidden default scans: PASS setelah hardening.
- ZIP integrity: diverifikasi saat packaging.
- Tidak ada file visual UI yang berubah.

## Batasan build

Full Android compile/unit test belum dapat dijalankan karena proyek tidak menyertakan executable `gradlew` dan `gradle-wrapper.jar`, sementara sandbox tidak memiliki Gradle/Kotlin compiler sistem. Validasi deliverable bersifat static regression, source-contract, dan archive integrity.

## Pekerjaan lanjutan yang belum dipaksakan dalam patch minimal

- Pending candidate-ID state generik lintas role.
- Idempotency persistence lintas restart aplikasi untuk seluruh mutation.
- Query To-do lengkap untuk relasi project/label jika DAO khusus belum tersedia.
- Summarization Notes generatif yang benar-benar grounded; saat ini fallback dilabeli jujur sebagai cuplikan.
- Refactor seluruh handler ke sealed `MessageOutcome`; patch ini mempertahankan kontrak Boolean existing untuk meminimalkan risiko dan file yang disentuh.
