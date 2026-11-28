package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.ImportantDate
import com.example.model.VaultDateUtils
import java.time.ZoneId

class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun syncReminders(dates: List<ImportantDate>, notificationsEnabled: Boolean) {
        ReminderReceiver.ensureChannel(appContext)
        dates.forEach { date ->
            val requestCode = date.id.hashCode()
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_TITLE, date.title)
                putExtra(
                    ReminderReceiver.EXTRA_BODY,
                    "${date.dateTypeEnum.label} • ${VaultDateUtils.formatMonthDay(date.month.toInt(), date.dayOfMonth.toInt())}"
                )
                putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (!notificationsEnabled || !date.reminderEnabled) {
                alarmManager.cancel(pendingIntent)
            } else {
                val nextDate = VaultDateUtils.nextOccurrenceDate(
                    month = date.month.toInt(),
                    dayOfMonth = date.dayOfMonth.toInt(),
                    year = date.year?.toInt(),
                    recurringYearly = date.recurringYearly
                )
                val triggerMillis = nextDate
                    .atTime(9, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()

                if (triggerMillis > System.currentTimeMillis()) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                }
            }
        }
    }
}
