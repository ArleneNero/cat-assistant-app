package com.example.core.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import java.text.SimpleDateFormat
import java.util.*

object LocalNotificationScheduler {
    private const val CHANNEL_ID = "cat_assistant_reminders"
    private const val CHANNEL_NAME = "Pengingat Cat Assistant"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Saluran untuk pengingat tugas dan acara"
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun scheduleReminder(
        context: Context,
        id: String,
        title: String,
        message: String,
        dueDateStr: String, // "yyyy-MM-dd"
        dueTimeStr: String?, // "HH:mm" or null (default to "08:00" for tasks if null)
        reminderMinutesOffset: Int // offset in minutes (e.g. 0, 60, 720, 1440)
    ): Boolean {
        return try {
            if (reminderMinutesOffset < 0) return false
            createNotificationChannel(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

            // Normalize Date Format to yyyy-MM-dd if it contains non-hyphen elements
            var normalizedDate = dueDateStr
            val dueDateLower = dueDateStr.lowercase(Locale.ROOT)
            if (!dueDateStr.contains("-") && (dueDateLower.contains("hari ini") || dueDateLower.contains("esok") || dueDateLower.contains("besok"))) {
                val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                }
                val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
                if (dueDateLower.contains("esok") || dueDateLower.contains("besok")) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                normalizedDate = sdfDate.format(cal.time)
            }

            val timeStr = dueTimeStr
                ?.substringBefore("-")
                ?.trim()
                ?.takeIf { it.matches(Regex("\\d{1,2}:\\d{2}")) }
                ?: "08:00"
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                isLenient = false
            }
            val parsedDate = sdf.parse("$normalizedDate $timeStr") ?: return false
            val calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
                time = parsedDate
            }

            // Subtract customizable offset
            calendar.add(Calendar.MINUTE, -reminderMinutesOffset)

            val triggerTimeMs = calendar.timeInMillis
            if (triggerTimeMs <= System.currentTimeMillis()) {
                Log.d("Scheduler", "Trigger time ${Date(triggerTimeMs)} is in the past, skipping schedule.")
                cancelReminder(context, id)
                return false
            }

            val intent = Intent(context, NotificationReceiver::class.java).apply {
                putExtra("id", id)
                putExtra("title", title)
                putExtra("message", message)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMs,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMs,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTimeMs,
                    pendingIntent
                )
            }
            Log.d("Scheduler", "Successfully scheduled reminder for $title at ${Date(triggerTimeMs)}")
            true
        } catch (e: Exception) {
            Log.e("Scheduler", "Failed to schedule exact alarm", e)
            false
        }
    }

    fun cancelReminder(context: Context, id: String) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, NotificationReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
                Log.d("Scheduler", "Cancelled reminder for id: $id")
            }
        } catch (e: Exception) {
            Log.e("Scheduler", "Failed to cancel alarm", e)
        }
    }

    fun getMinutesOffset(reminderStr: String): Int {
        val clean = reminderStr.lowercase(Locale.ROOT)
        return when {
            clean.contains("1 jam") || clean.contains("1 hour") -> 60
            clean.contains("12 jam") || clean.contains("12 hour") -> 720
            clean.contains("1 hari") || clean.contains("1 day") || clean.contains("24 jam") -> 1440
            clean.contains("tepat") || clean.contains("at due") || clean.contains("0") -> 0
            else -> -1 // -1 means do not schedule
        }
    }
}
