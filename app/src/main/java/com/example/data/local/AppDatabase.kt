package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Wallet::class,
        Category::class,
        RoomEntity::class,
        TransactionEntity::class,
        Budget::class,
        Debt::class,
        RecurringTransaction::class,
        SavingsGoal::class,
        AppSetting::class,
        TodoTask::class,
        TodoProject::class,
        TodoLabel::class,
        TodoTaskLabelCrossRef::class,
        TodoCalendar::class,
        CatEvent::class,
        EventReminder::class,
        EventException::class,
        Note::class,
        NoteFolder::class,
        NoteTag::class,
        NoteTagCrossRef::class,
        NoteAttachment::class,
        NoteRevision::class,
        NoteFts::class,
        ReminderEntity::class,
        RagChunk::class,
        RagChunkFts::class
    ],
    version = 15,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun roomDao(): RoomDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun debtDao(): DebtDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun settingDao(): SettingDao
    abstract fun todoTaskDao(): TodoTaskDao
    abstract fun todoProjectDao(): TodoProjectDao
    abstract fun todoLabelDao(): TodoLabelDao
    abstract fun todoTaskLabelDao(): TodoTaskLabelDao
    abstract fun todoCalendarDao(): TodoCalendarDao
    abstract fun catEventDao(): CatEventDao
    abstract fun eventReminderDao(): EventReminderDao
    abstract fun eventExceptionDao(): EventExceptionDao
    abstract fun noteDao(): NoteDao
    abstract fun noteFolderDao(): NoteFolderDao
    abstract fun noteTagDao(): NoteTagDao
    abstract fun reminderDao(): ReminderDao
    abstract fun ragChunkDao(): RagChunkDao


    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // No schema changes in this phase, preserving existing structure
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rooms ADD COLUMN assistantRole TEXT NOT NULL DEFAULT 'Keuangan'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create todo_projects table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `todo_projects` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        `color` TEXT NOT NULL
                    )
                """.trimIndent())

                // Create todo_labels table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `todo_labels` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        `color` TEXT NOT NULL
                    )
                """.trimIndent())

                // Create todo_tasks table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `todo_tasks` (
                        `id` TEXT NOT NULL, 
                        `title` TEXT NOT NULL, 
                        `dueDate` TEXT NOT NULL, 
                        `priority` TEXT NOT NULL, 
                        `isCompleted` INTEGER NOT NULL, 
                        `isRecurring` INTEGER NOT NULL, 
                        `recurrencePattern` TEXT, 
                        `projectId` INTEGER, 
                        `sourceRoleId` TEXT, 
                        `sourceRoomId` INTEGER, 
                        `notes` TEXT, 
                        `isFocus` INTEGER NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create todo_task_labels table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `todo_task_labels` (
                        `taskId` TEXT NOT NULL, 
                        `labelId` INTEGER NOT NULL, 
                        PRIMARY KEY(`taskId`, `labelId`)
                    )
                """.trimIndent())

                // Create todo_calendars table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `todo_calendars` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        `color` TEXT NOT NULL
                    )
                """.trimIndent())

                // Create cat_events table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `cat_events` (
                        `id` TEXT NOT NULL, 
                        `title` TEXT NOT NULL, 
                        `date` TEXT NOT NULL, 
                        `time` TEXT NOT NULL, 
                        `location` TEXT NOT NULL, 
                        `isRecurring` INTEGER NOT NULL, 
                        `recurrencePattern` TEXT, 
                        `calendarId` INTEGER, 
                        `sourceRoleId` TEXT, 
                        `sourceRoomId` INTEGER, 
                        `isAllDay` INTEGER NOT NULL, 
                        `notes` TEXT, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create event_reminders table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `event_reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `eventId` TEXT NOT NULL, 
                        `minutesBefore` INTEGER NOT NULL
                    )
                """.trimIndent())

                // Create event_exceptions table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `event_exceptions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `eventId` TEXT NOT NULL, 
                        `exceptionDate` TEXT NOT NULL
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create note_folders table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `note_folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        `color` TEXT NOT NULL
                    )
                """.trimIndent())

                // Create note_tags table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `note_tags` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        `color` TEXT NOT NULL
                    )
                """.trimIndent())

                // Create notes table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` TEXT NOT NULL, 
                        `title` TEXT NOT NULL, 
                        `content` TEXT NOT NULL, 
                        `folderId` INTEGER, 
                        `isPinned` INTEGER NOT NULL, 
                        `isArchived` INTEGER NOT NULL, 
                        `isTrashed` INTEGER NOT NULL, 
                        `updatedAt` INTEGER NOT NULL, 
                        `createdAt` INTEGER NOT NULL, 
                        `sourceRoleId` TEXT, 
                        `sourceRoomId` INTEGER, 
                        `sourceMessageId` TEXT, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create note_tag_cross_ref table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `note_tag_cross_ref` (
                        `noteId` TEXT NOT NULL, 
                        `tagId` INTEGER NOT NULL, 
                        PRIMARY KEY(`noteId`, `tagId`)
                    )
                """.trimIndent())

                // Create note_attachments table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `note_attachments` (
                        `id` TEXT NOT NULL, 
                        `noteId` TEXT NOT NULL, 
                        `type` TEXT NOT NULL, 
                        `uri` TEXT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create note_revisions table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `note_revisions` (
                        `id` TEXT NOT NULL, 
                        `noteId` TEXT NOT NULL, 
                        `content` TEXT NOT NULL, 
                        `updatedAt` INTEGER NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create FTS virtual table
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `notes_fts` USING fts4(`noteId`, `title`, `content`)")

                // Add triggers to automatically sync with FTS
                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `notes_ai` AFTER INSERT ON `notes` BEGIN
                        INSERT INTO `notes_fts`(`noteId`, `title`, `content`) VALUES(new.id, new.title, new.content);
                    END;
                """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `notes_bu` BEFORE UPDATE ON `notes` BEGIN
                        DELETE FROM `notes_fts` WHERE `noteId` = old.id;
                    END;
                """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `notes_au` AFTER UPDATE ON `notes` BEGIN
                        INSERT INTO `notes_fts`(`noteId`, `title`, `content`) VALUES(new.id, new.title, new.content);
                    END;
                """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `notes_bd` BEFORE DELETE ON `notes` BEGIN
                        DELETE FROM `notes_fts` WHERE `noteId` = old.id;
                    END;
                """.trimIndent())
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Migrate wallets
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `wallets_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `balance` INTEGER NOT NULL,
                        `savingsGoalPercent` REAL NOT NULL,
                        `position` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `wallets_new` (`id`, `name`, `type`, `balance`, `savingsGoalPercent`, `position`)
                    SELECT `id`, `name`, `type`, CAST(`balance` AS INTEGER), `savingsGoalPercent`, `position` FROM `wallets`
                """.trimIndent())
                db.execSQL("DROP TABLE `wallets`")
                db.execSQL("ALTER TABLE `wallets_new` RENAME TO `wallets`")

                // Migrate rooms
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `rooms_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `includeArchivedInGlobalReports` INTEGER NOT NULL,
                        `budget` INTEGER,
                        `assistantRole` TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `rooms_new` (`id`, `name`, `isPinned`, `isArchived`, `includeArchivedInGlobalReports`, `budget`, `assistantRole`)
                    SELECT `id`, `name`, `isPinned`, `isArchived`, `includeArchivedInGlobalReports`, CAST(`budget` AS INTEGER), `assistantRole` FROM `rooms`
                """.trimIndent())
                db.execSQL("DROP TABLE `rooms`")
                db.execSQL("ALTER TABLE `rooms_new` RENAME TO `rooms`")

                // Migrate transactions
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `transactions_new` (
                        `id` TEXT NOT NULL,
                        `roomId` INTEGER NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `categoryId` INTEGER,
                        `type` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `isEdited` INTEGER NOT NULL,
                        `editedTimeString` TEXT,
                        `isPrivate` INTEGER NOT NULL,
                        `quantity` TEXT NOT NULL,
                        `destinationWalletId` INTEGER,
                        `debtId` INTEGER,
                        `isRecurringBadge` INTEGER NOT NULL,
                        `receiptPhotosJson` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `transactions_new` (`id`, `roomId`, `walletId`, `categoryId`, `type`, `amount`, `description`, `timestamp`, `isEdited`, `editedTimeString`, `isPrivate`, `quantity`, `destinationWalletId`, `debtId`, `isRecurringBadge`, `receiptPhotosJson`)
                    SELECT `id`, `roomId`, `walletId`, `categoryId`, `type`, CAST(`amount` AS INTEGER), `description`, `timestamp`, `isEdited`, `editedTimeString`, `isPrivate`, `quantity`, `destinationWalletId`, `debtId`, `isRecurringBadge`, `receiptPhotosJson` FROM `transactions`
                """.trimIndent())
                db.execSQL("DROP TABLE `transactions`")
                db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")

                // Migrate budgets
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `budgets_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `categoryId` INTEGER,
                        `walletId` INTEGER,
                        `amount` INTEGER NOT NULL,
                        `period` TEXT NOT NULL,
                        `warningThresholdPercent` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `budgets_new` (`id`, `categoryId`, `walletId`, `amount`, `period`, `warningThresholdPercent`)
                    SELECT `id`, `categoryId`, `walletId`, CAST(`amount` AS INTEGER), `period`, `warningThresholdPercent` FROM `budgets`
                """.trimIndent())
                db.execSQL("DROP TABLE `budgets`")
                db.execSQL("ALTER TABLE `budgets_new` RENAME TO `budgets`")

                // Migrate debts
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `debts_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon` TEXT NOT NULL,
                        `totalBill` INTEGER NOT NULL,
                        `monthlyInstallment` INTEGER NOT NULL,
                        `dueDay` INTEGER NOT NULL,
                        `paidSoFar` INTEGER NOT NULL DEFAULT 0,
                        `isPaidOff` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `debts_new` (`id`, `name`, `icon`, `totalBill`, `monthlyInstallment`, `dueDay`, `paidSoFar`, `isPaidOff`)
                    SELECT `id`, `name`, `icon`, CAST(`totalBill` AS INTEGER), CAST(`monthlyInstallment` AS INTEGER), `dueDay`, CAST(`paidSoFar` AS INTEGER), `isPaidOff` FROM `debts`
                """.trimIndent())
                db.execSQL("DROP TABLE `debts`")
                db.execSQL("ALTER TABLE `debts_new` RENAME TO `debts`")

                // Migrate recurring_transactions
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `recurring_transactions_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `type` TEXT NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `frequencyDays` INTEGER NOT NULL,
                        `lastTriggeredTimestamp` INTEGER NOT NULL,
                        `isAuto` INTEGER NOT NULL,
                        `isPaused` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `recurring_transactions_new` (`id`, `type`, `walletId`, `categoryId`, `amount`, `description`, `frequencyDays`, `lastTriggeredTimestamp`, `isAuto`, `isPaused`)
                    SELECT `id`, `type`, `walletId`, `categoryId`, CAST(`amount` AS INTEGER), `description`, `frequencyDays`, `lastTriggeredTimestamp`, `isAuto`, `isPaused` FROM `recurring_transactions`
                """.trimIndent())
                db.execSQL("DROP TABLE `recurring_transactions`")
                db.execSQL("ALTER TABLE `recurring_transactions_new` RENAME TO `recurring_transactions`")

                // Migrate savings_goals
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `savings_goals_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `targetAmount` INTEGER NOT NULL,
                        `targetDeadline` INTEGER,
                        `savingsWalletId` INTEGER NOT NULL,
                        `status` TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `savings_goals_new` (`id`, `name`, `targetAmount`, `targetDeadline`, `savingsWalletId`, `status`)
                    SELECT `id`, `name`, CAST(`targetAmount` AS INTEGER), `targetDeadline`, `savingsWalletId`, `status` FROM `savings_goals`
                """.trimIndent())
                db.execSQL("DROP TABLE `savings_goals`")
                db.execSQL("ALTER TABLE `savings_goals_new` RENAME TO `savings_goals`")

                // Migrate settings
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `settings_new` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `pin` TEXT,
                        `isBiometricEnabled` INTEGER NOT NULL,
                        `jumboThresholdAmount` INTEGER NOT NULL,
                        `lowBalanceThresholdAmount` INTEGER NOT NULL,
                        `notificationBudgetEnabled` INTEGER NOT NULL,
                        `notificationDebtEnabled` INTEGER NOT NULL,
                        `notificationRecurringEnabled` INTEGER NOT NULL,
                        `notificationNightReminderTime` TEXT,
                        `isDarkMode` INTEGER NOT NULL,
                        `isAiAssistantEnabled` INTEGER NOT NULL,
                        `transactionColorIncome` TEXT NOT NULL,
                        `transactionColorExpense` TEXT NOT NULL,
                        `transactionColorDebt` TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `settings_new` (`id`, `pin`, `isBiometricEnabled`, `jumboThresholdAmount`, `lowBalanceThresholdAmount`, `notificationBudgetEnabled`, `notificationDebtEnabled`, `notificationRecurringEnabled`, `notificationNightReminderTime`, `isDarkMode`, `isAiAssistantEnabled`, `transactionColorIncome`, `transactionColorExpense`, `transactionColorDebt`)
                    SELECT `id`, `pin`, `isBiometricEnabled`, CAST(`jumboThresholdAmount` AS INTEGER), CAST(`lowBalanceThresholdAmount` AS INTEGER), `notificationBudgetEnabled`, `notificationDebtEnabled`, `notificationRecurringEnabled`, `notificationNightReminderTime`, `isDarkMode`, `isAiAssistantEnabled`, `transactionColorIncome`, `transactionColorExpense`, `transactionColorDebt` FROM `settings`
                """.trimIndent())
                db.execSQL("DROP TABLE `settings`")
                db.execSQL("ALTER TABLE `settings_new` RENAME TO `settings`")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add columns assistantId, roleId, sourceContext to wallets
                db.execSQL("ALTER TABLE wallets ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE wallets ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE wallets ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")

                // Add columns assistantId, roleId, sourceContext to categories
                db.execSQL("ALTER TABLE categories ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE categories ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE categories ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")

                // Add columns assistantId, roleId, sourceContext, idempotencyKey to transactions
                db.execSQL("ALTER TABLE transactions ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN idempotencyKey TEXT")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_idempotencyKey` ON `transactions` (`idempotencyKey`)")

                // Add columns assistantId, roleId, sourceContext to budgets
                db.execSQL("ALTER TABLE budgets ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE budgets ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE budgets ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")

                // Add columns assistantId, roleId, sourceContext to debts
                db.execSQL("ALTER TABLE debts ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE debts ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE debts ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")

                // Add columns assistantId, roleId, sourceContext to recurring_transactions
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")

                // Add columns assistantId, roleId, sourceContext to savings_goals
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN assistantId TEXT NOT NULL DEFAULT 'cat_assistant'")
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN roleId TEXT NOT NULL DEFAULT 'Keuangan'")
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN sourceContext TEXT NOT NULL DEFAULT 'manual'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create app_reminders table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `app_reminders` (
                        `id` TEXT NOT NULL, 
                        `targetType` TEXT NOT NULL, 
                        `targetId` TEXT NOT NULL, 
                        `triggerTimeMs` INTEGER NOT NULL, 
                        `isScheduled` INTEGER NOT NULL, 
                        `isTriggered` INTEGER NOT NULL, 
                        `deepLinkUrl` TEXT NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create rag_chunks table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `rag_chunks` (
                        `id` TEXT NOT NULL, 
                        `assistantId` TEXT NOT NULL, 
                        `roleId` TEXT NOT NULL, 
                        `sourceType` TEXT NOT NULL, 
                        `sourceId` TEXT NOT NULL, 
                        `roomId` INTEGER, 
                        `chunkText` TEXT NOT NULL, 
                        `contentHash` TEXT NOT NULL, 
                        `embeddingModel` TEXT NOT NULL, 
                        `embeddingVersion` INTEGER NOT NULL, 
                        `embeddingBlob` BLOB NOT NULL, 
                        `createdAt` INTEGER NOT NULL, 
                        `updatedAt` INTEGER NOT NULL, 
                        `deletedAt` INTEGER, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                // Create rag_chunks_fts table
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `rag_chunks_fts` USING fts4(`chunkId`, `chunkText`, `assistantId`, `roleId`)")

                // Add triggers to automatically sync with FTS
                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `rag_chunks_ai` AFTER INSERT ON `rag_chunks` BEGIN
                        INSERT INTO `rag_chunks_fts`(`chunkId`, `chunkText`, `assistantId`, `roleId`) VALUES(new.id, new.chunkText, new.assistantId, new.roleId);
                    END;
                """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `rag_chunks_bu` BEFORE UPDATE ON `rag_chunks` BEGIN
                        DELETE FROM `rag_chunks_fts` WHERE `chunkId` = old.id;
                    END;
                """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `rag_chunks_au` AFTER UPDATE ON `rag_chunks` BEGIN
                        INSERT INTO `rag_chunks_fts`(`chunkId`, `chunkText`, `assistantId`, `roleId`) VALUES(new.id, new.chunkText, new.assistantId, new.roleId);
                    END;
                """.trimIndent())

                db.execSQL("""
                    CREATE TRIGGER IF NOT EXISTS `rag_chunks_bd` BEFORE DELETE ON `rag_chunks` BEGIN
                        DELETE FROM `rag_chunks_fts` WHERE `chunkId` = old.id;
                    END;
                """.trimIndent())
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    UPDATE rooms SET assistantRole = CASE UPPER(assistantRole)
                        WHEN 'KEUANGAN' THEN 'FINANCE'
                        WHEN 'TUGAS' THEN 'TODO'
                        WHEN 'TO-DO' THEN 'TODO'
                        WHEN 'CATATAN' THEN 'NOTES'
                        WHEN 'EVENT' THEN 'EVENT'
                        ELSE assistantRole END
                """.trimIndent())

                listOf(
                    "wallets", "categories", "transactions", "budgets", "debts",
                    "recurring_transactions", "savings_goals"
                ).forEach { table ->
                    db.execSQL("UPDATE $table SET assistantId = 'cat_assistant'")
                    db.execSQL("""
                        UPDATE $table SET roleId = CASE UPPER(roleId)
                            WHEN 'KEUANGAN' THEN 'FINANCE'
                            WHEN 'TUGAS' THEN 'TODO'
                            WHEN 'TO-DO' THEN 'TODO'
                            WHEN 'CATATAN' THEN 'NOTES'
                            WHEN 'EVENT' THEN 'EVENT'
                            ELSE roleId END
                    """.trimIndent())
                }

                db.execSQL("UPDATE rag_chunks SET assistantId = 'cat_assistant'")
                db.execSQL("""
                    UPDATE rag_chunks SET roleId = CASE UPPER(roleId)
                        WHEN 'KEUANGAN' THEN 'FINANCE'
                        WHEN 'TUGAS' THEN 'TODO'
                        WHEN 'TO-DO' THEN 'TODO'
                        WHEN 'CATATAN' THEN 'NOTES'
                        WHEN 'EVENT' THEN 'EVENT'
                        ELSE roleId END
                """.trimIndent())
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cat_events ADD COLUMN startEpochMillis INTEGER")
                db.execSQL("ALTER TABLE cat_events ADD COLUMN endEpochMillis INTEGER")
                db.execSQL("ALTER TABLE cat_events ADD COLUMN zoneId TEXT NOT NULL DEFAULT 'Asia/Jakarta'")
                db.execSQL("ALTER TABLE cat_events ADD COLUMN isLegacyDate INTEGER NOT NULL DEFAULT 1")

                // Best-effort conversion for the ISO date/time format produced by the existing parser.
                db.execSQL("""
                    UPDATE cat_events
                    SET startEpochMillis = CAST(strftime('%s',
                        date || ' ' || CASE
                            WHEN isAllDay = 1 OR lower(time) = 'seharian' THEN '00:00'
                            ELSE substr(time, 1, 5)
                        END,
                        '-7 hours') AS INTEGER) * 1000
                    WHERE date GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'
                """.trimIndent())
                db.execSQL("""
                    UPDATE cat_events
                    SET endEpochMillis = CASE
                        WHEN isAllDay = 1 OR lower(time) = 'seharian'
                            THEN startEpochMillis + 86399999
                        WHEN instr(time, '-') = 0
                            THEN startEpochMillis
                        WHEN substr(time, instr(time, '-') + 1, 5) <= substr(time, 1, 5)
                            THEN CAST(strftime('%s', date || ' ' || substr(time, instr(time, '-') + 1, 5), '+1 day', '-7 hours') AS INTEGER) * 1000
                        ELSE CAST(strftime('%s', date || ' ' || substr(time, instr(time, '-') + 1, 5), '-7 hours') AS INTEGER) * 1000
                    END
                    WHERE startEpochMillis IS NOT NULL
                """.trimIndent())
                db.execSQL("UPDATE cat_events SET isLegacyDate = 0 WHERE startEpochMillis IS NOT NULL")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN transactionGroupId TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN entryKind TEXT NOT NULL DEFAULT 'PRIMARY'")
                db.execSQL("UPDATE transactions SET transactionGroupId = id WHERE transactionGroupId IS NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transactionGroupId ON transactions(transactionGroupId)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE todo_tasks ADD COLUMN sourceMessageId TEXT")
                db.execSQL("ALTER TABLE cat_events ADD COLUMN sourceMessageId TEXT")
            }
        }

        /** One-time file rename preserves existing on-device data after branding. */
        private fun migrateLegacyDatabaseName(context: Context) {
            val target = context.getDatabasePath("cat_assistant_db")
            if (target.exists()) return
            val legacy = context.getDatabasePath("catmoney_db")
            if (!legacy.exists()) return
            legacy.renameTo(target)
            listOf("-wal", "-shm").forEach { suffix ->
                val oldSidecar = context.getDatabasePath("catmoney_db$suffix")
                if (oldSidecar.exists()) oldSidecar.renameTo(context.getDatabasePath("cat_assistant_db$suffix"))
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                migrateLegacyDatabaseName(context.applicationContext)
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cat_assistant_db"
                )
                .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
                .build()
                INSTANCE = instance
                instance
            }
        }

    }
}
