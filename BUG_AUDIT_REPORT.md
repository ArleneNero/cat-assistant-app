# Bug Audit Report — Finance Input, AI Routing, and Reminders

## Root causes fixed

1. **`Gajian 5 juta` could inherit the toolbar's previous expense type.** Explicit income/expense wording now overrides the toolbar fallback.
2. **Income incorrectly required a category.** Category is now optional for income in both rule-engine session flow and queued transaction flow.
3. **INPUT fallback entered personal-data RAG.** INPUT now follows deterministic flow first, then AI without being blocked by an empty personal-data index.
4. **TANYA mixed generic knowledge with personal-data retrieval.** Generic questions now go directly to AI; personal-data questions use stronger grounded retrieval (`0.45`, previously `0.30`).
5. **Zero-balance expenses threw an uncaught ledger exception.** Expense writes now have balance preflight checks and guarded repository writes. Manual recurring transactions are guarded too.
6. **Reminder edit used mutable `editingEvent!!` inside asynchronous work.** Event IDs are captured before launching coroutines, removing the observed null dereference/force-close path.
7. **Past exact-time reminders remained visible.** Reminder scheduling now returns success/failure. The database reminder row is written only when an alarm was actually scheduled; past alarms are cancelled and stale rows are cleared.
8. **Reminder time ranges could fail parsing.** The scheduler normalizes `HH:mm-HH:mm` to the start time and uses strict Asia/Jakarta parsing.
9. **Conflict-save discarded the selected reminder.** The chosen reminder offset is preserved through conflict confirmation.
10. **Similar mutable-state risks in task and note editors.** IDs are captured safely before save/delete callbacks.

## Regression coverage added

- `Gajian 5 juta` parses as income even if the previous dropdown value was expense.
- Income does not require a category.
- Zero-balance expense is rejected safely; income into a zero-balance wallet remains valid.
- TANYA distinguishes personal-data grounding from generic AI questions.

The project now contains 68 `@Test` cases. Static regression contracts and Kotlin brace checks pass.

## Build limitation

The uploaded project contains Gradle caches but no standard `gradlew` executable or `gradle-wrapper.jar`, and the sandbox has no system Gradle/Kotlin compiler. Therefore an actual Android compile/instrumented run could not be executed here. The package intentionally excludes `.env`, `.gradle`, build output, and VCS metadata.
