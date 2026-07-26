# Rule Engine Repair — Backend Only

## Scope

Perbaikan mengikuti PRD Rule Engine & Parser tanpa mengubah file Compose, layout, theme, komponen, atau perilaku visual.

## Ponytail decisions

- Menghapus confidence gate INPUT, bukan menambah classifier framework baru.
- Memakai `java.time`, `Clock`, dan `ZoneId` bawaan; tidak menambah dependency.
- Memperbaiki helper bersama agar seluruh parser mendapat validasi yang sama.
- Mempertahankan model `RuleEngineSession` existing dan hanya memperbaiki state wallet yang hilang.
- Menambah satu regression test terfokus untuk logic non-trivial.

## Perbaikan

1. INPUT tidak lagi ditolak hanya karena confidence kurang dari 0,75.
2. Tipe transaksi eksplisit mengalahkan dropdown Finance.
3. Draft Finance disimpan sebelum wallet clarification dan dilanjutkan oleh jawaban wallet.
4. Event create tidak lagi dianggap query hanya karena mengandung kata `acara`.
5. To-do hanya mewajibkan judul; deadline tetap opsional.
6. Parser tanggal mendukung relative date, nama hari, ISO, `dd/MM/yyyy`, `dd-MM-yyyy`, dan tanggal Indonesia.
7. Parser strict mengembalikan `null` untuk tanggal invalid, bukan hari ini.
8. Parser waktu menolak angka tanpa sinyal waktu dan jam tidak valid.
9. Slot Event tidak lagi mengubah jawaban invalid menjadi `00:00`.
10. Respons cross-role disimpan pada stream room aktif; `authorRole` hanya menentukan persona.

## File logic yang berubah

- `parser/CommonParser.kt`
- `parser/TodoParser.kt`
- `parser/EventParser.kt`
- `ui/chat/CommonRuleEngine.kt` — logic engine, bukan UI visual
- `ui/chat/EventViewModelHelper.kt` — routing backend
- `ui/chat/ChatViewModel.kt` — orchestration backend
- `test/.../RuleEngineRepairTest.kt`

## UI untouched

Tidak ada perubahan pada `ChatScreen.kt`, file `*Components.kt`, theme, drawable, resource layout, navigation UI, atau Composable.

## Validation

Jalankan:

```bash
./gradlew testDebugUnitTest
bash scripts/check-regression-contracts.sh
```

Archive awal tidak memiliki Gradle Wrapper, sehingga compile/test Gradle memerlukan wrapper standar di environment Android development.
