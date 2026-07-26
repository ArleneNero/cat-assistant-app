package com.example.core.reminder

import android.content.Context
import com.example.data.local.AppDatabase
import java.util.Locale

object DefaultSchedulerGateway {
    fun buildDeepLink(assistantId: String, roleId: String, targetId: String): String {
        val lowercaseRole = roleId.lowercase(Locale.ROOT)
        return "catassistant://assistant/$assistantId/$lowercaseRole/$targetId"
    }

    suspend fun recoverReminders(context: Context, db: AppDatabase) {
        // Mock recovery of reminders by setting isScheduled flag for un-triggered reminders
        val activeReminders = db.reminderDao().getActiveReminders()
        activeReminders.forEach { reminder ->
            db.reminderDao().insertReminder(reminder.copy(isScheduled = true))
        }
    }
}
