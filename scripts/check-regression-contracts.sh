#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
rg -q 'class InteractionRouter' app/src/main/java
rg -q 'class CalendarQueryService' app/src/main/java
rg -q 'class NotesQueryService' app/src/main/java
rg -q 'class FinanceQueryService' app/src/main/java
rg -q 'class RagOrchestrator' app/src/main/java
rg -q 'class AiGateway' app/src/main/java
rg -q 'testAskModeDoesNotWriteDatabase' app/src/test
rg -q 'testTransferCreateEditDeleteAlwaysBalancesAsAGroup' app/src/test
rg -q 'testRagEmptyDatabaseReturnsNoData' app/src/test
rg -q 'cancelDoesNotWriteAndConfirmIsIdempotent' app/src/test
rg -q 'fixedJakartaClockLocksDayAndWeekBoundaries' app/src/test
rg -q '<exclude domain="database" path="\."/>' app/src/main/res/xml/backup_rules.xml
! rg -q 'OpenAiClient\.executeWithRetry|RagManager\.retrieveHybrid|repository\.aggregateFinance|repository\.queryEvents|repository\.queryNotes' app/src/main/java/com/example/ui/chat/ChatViewModel.kt
rg -q 'FIRESTORE_BATCH_LIMIT = 450' app/src/main/java/com/example/data/remote/FirebaseSyncService.kt
rg -q 'tombstoneMissingDocuments' app/src/main/java/com/example/data/remote/FirebaseSyncService.kt
rg -q 'Upload rejected: cloud is newer' app/src/main/java/com/example/data/remote/FirebaseSyncService.kt
rg -q 'PlayIntegrityAppCheckProviderFactory' app/src/main/java/com/example/data/remote/FirebaseSyncService.kt
rg -q 'signedInAs\(userId\)' firestore.rules
rg -q 'domainListMutationMutex.withLock' app/src/main/java/com/example/ui/chat/TodoViewModelHelper.kt
rg -q 'domainListMutationMutex.withLock' app/src/main/java/com/example/ui/chat/EventViewModelHelper.kt
rg -q 'domainListMutationMutex.withLock' app/src/main/java/com/example/ui/chat/NotesViewModelHelper.kt
rg -q 'EventWorkspaceMode' app/src/main/java/com/example/ui/chat/EventComponents.kt
rg -q '"agenda_event" -> "event_agenda"' app/src/main/java/com/example/ui/chat/ChatScreen.kt
rg -q '"calendar_event" -> "event_calendar"' app/src/main/java/com/example/ui/chat/ChatScreen.kt
rg -q 'BackHandler(enabled = drawerState.isOpen || activeViewBySidebar != null)' app/src/main/java/com/example/ui/chat/ChatScreen.kt
rg -q 'BringIntoViewRequester' app/src/main/java/com/example/ui/chat/SettingsAndDashboardScreens.kt
rg -q 'FinanceWorkspaceHero' app/src/main/java/com/example/ui/chat/FinanceScreens.kt
rg -q 'class CatAssistantRepository' app/src/main/java/com/example/data/repository/Repository.kt
rg -q 'fun CatAssistantTheme' app/src/main/java/com/example/ui/theme/Theme.kt
! rg -q 'CatMoney\|Cat Money' app/src/main app/src/test app/build.gradle.kts
echo 'Static regression contracts: PASS'
