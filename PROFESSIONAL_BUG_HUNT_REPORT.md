# Professional Bug Hunt Report

## Scope
Static audit of finance ledger, rooms, chat ownership, reminders, cloud sync, secret storage, AI networking, Room DAOs, Compose lifecycle callbacks, and destructive actions.

## Confirmed critical/high defects fixed

1. **Clear Chat deleted finance transactions directly.** `onClearChat` now clears only chat/session state. It no longer touches ledger data.
2. **Deleting a room corrupted wallet balances.** Room deletion previously removed transaction rows without reversing ledger deltas. It now reverses each transaction group transactionally before deleting the room.
3. **Startup could erase legitimate money.** A name/balance heuristic reset Cash Rp500k and deleted ATM BCA Rp2.5m or GoPay Rp150k. The destructive heuristic was removed.
4. **Deleting referenced wallets/categories created orphan records.** Deletion is now rejected while referenced by transactions, transfers, budgets, savings goals, or recurring transactions.
5. **Google OAuth token was duplicated in plaintext preferences.** Calendar token reads/writes now use encrypted preferences, with one-time migration and plaintext removal.
6. **Chat history containing personal data was plaintext.** History now migrates to encrypted preferences and deletes the legacy plaintext copy.
7. **Firebase sync used a developer email.** Hardcoded identity was removed. Sync requires a configured email matching the currently authenticated Firebase user and uses Firebase UID as the document path.
8. **Private transactions leaked to cloud/RAG.** Private transactions are excluded from Firebase upload and RAG indexing.
9. **Cloud restore lost ledger grouping.** `transactionGroupId` and `entryKind` now round-trip through Firebase, preserving transfer/autosave semantics.
10. **Arbitrary AI endpoints and malformed responses.** AI endpoints now require HTTPS and reject loopback/private-network targets; empty/missing choices return a controlled invalid-response error instead of an NPE.
11. **Notification receiver could throw without permission.** Android 13+ permission is checked before posting, and notification posting is guarded.
12. **Overbroad exact-alarm permission.** `USE_EXACT_ALARM` was removed; the scheduler keeps the user-granted/fallback approach.
13. **Deleted events could retain alarms/reminder rows.** Domain-level event deletion now cancels alarms and removes reminder rows.
14. **Existing note tag edits were ignored.** Existing note tag relations are now rebuilt on save, supporting additions and removals.
15. **Concurrent AI error ownership was wrong.** AI failures now retain the originating request ID instead of attaching to whichever request was most recently active in the room.

## Previously confirmed fixes preserved
- `Gajian 5 juta` is income even after an expense dropdown selection.
- Income does not require category clarification.
- Zero-balance expenses fail safely instead of force-closing.
- Exact-time reminder edits no longer dereference stale Compose state.
- Past reminders are not persisted as active alarms.
- Role-scoped room create/rename/pin/delete remains intact.

## Residual risks requiring runtime/backend work

- The uploaded project still has no executable Gradle wrapper or wrapper JAR, so Android compilation, Room schema verification, Robolectric, and instrumentation tests cannot be run in this environment.
- Firestore security rules and App Check enforcement are backend configuration and cannot be verified from this client repository. Client checks are defense-in-depth, not a substitute for restrictive server rules.
- Firestore upload uses one batch; datasets above Firestore's batch operation limit should be chunked in a future sync refactor.
- Cloud sync is merge-oriented and has no tombstone protocol; server-side stale deletions can reappear unless deletion manifests/versioning are added.
- Whole-list save APIs for tasks/events/notes remain susceptible to stale UI snapshots under unusually rapid concurrent edits; migrate to entity-level commands guarded by a mutation mutex.
- Several UI non-null assertions remain, mostly inside visibility guards. Instrumented Compose stress tests are needed to verify rapid dismiss/click races.

## Validation
- Static regression contracts pass.
- Kotlin brace sanity passes.
- 69 `@Test` cases are present.
- Package excludes `.env`, Gradle caches, build output, signing keys, and VCS metadata.

## Cloud consistency hardening (follow-up)
- Firestore writes now commit in chunks of 450 operations.
- Deleted local records generate `deletedAt` cloud tombstones, and restores apply those tombstones locally.
- A versioned sync manifest rejects stale-device uploads until the newer cloud snapshot is downloaded.
- Task, event, and note list-diff writes are serialized to prevent rapid callbacks from applying stale snapshots concurrently.
- Firebase App Check uses Play Integrity in the Android client; production enforcement still must be enabled in Firebase Console.
- `firestore.rules` denies access outside the authenticated user's UID subtree.
- High-risk Compose dialog/sheet assertions now capture immutable state snapshots instead of dereferencing mutable state with `!!`.

## UI/UX and Android navigation follow-up
- Finance sidebar workspaces for savings goals, debts/installments, and recurring transactions now include action-led summary cards, clear empty states, progress visibility, and direct recurring pause/run controls.
- Event sidebar routes are distinct: **Agenda** opens a schedule-first workspace, while **Kalender** opens a month-first workspace. Both retain an in-place segmented switch for fast context changes.
- The Google Calendar access-token field in Settings uses IME padding plus bring-into-view behavior. Keyboard handling outside Settings was not changed.
- Android back/predictive-back now first closes the drawer, then returns from a full-screen sidebar workspace to chat root. System exit is left to Android only at root.

## Branding consolidation
- Product-facing and Kotlin internal names now use `Cat Assistant` / `CatAssistant` consistently, including theme, repository, top bar, date picker, tests, and assistant replies.
- Local database and ordinary preferences now use `cat_assistant_*` names. One-time migrations preserve existing `catmoney_db` and `cat_money_prefs` data for installed users.

## Completion audit — architecture, integrity, security, and lifecycle

### Architecture and high-risk flows reviewed
- UI state flows through `ChatScreen` / `ChatViewModel`, role routing, parser helpers, repository boundaries, Room, RAG, notification scheduler, and Firebase sync.
- Ledger-changing operations (create, update, delete, reconcile, debt payment, and savings contribution) use Room transactions, idempotency keys, and transaction groups.
- Destructive room deletion reverses ledger groups transactionally before removing room data.
- Rapid task, event, and note list writes are serialized with a shared coroutine mutex.
- Chat edit/delete keeps request ownership and cleans associated derived data through domain handlers.

### Data-integrity and crash audit
- Reviewed transaction grouping, idempotency, room deletion, reminder cleanup, cloud tombstones, and UI list mutation serialization.
- Removed two remaining parser/embedder non-null assertions. Regex matching now has a safe zero-value fallback; failed embedding initialization logs safely without dereferencing nullable state.

### Security and lifecycle audit
- Verified encrypted preferences for secrets/history, HTTPS/private-network restrictions for AI endpoints, authenticated Firebase UID isolation, App Check initialization, Firestore chunking/tombstones/version manifest, notification-permission guards, and reminder cancellation on event deletion.
- Remaining verification boundary: Firestore Rules/App Check production enforcement and Android runtime/instrumentation tests require Firebase Console and a working Gradle/device environment.

### Validation performed
- Kotlin brace sanity passed.
- Static regression contract script passed.
- Source scan found no remaining Kotlin `!!` assertions in the audited finance parser and embedding initialization paths.
- Archive integrity passed.
