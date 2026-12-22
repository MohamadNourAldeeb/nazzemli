package com.nazzemli.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.nazzemli.app.data.Reminder
import com.nazzemli.app.util.Messages
import java.util.Calendar

/** كل التذكيرات محلية عن طريق منبه نظام أندرويد، بدون أي خدمة خارجية */
object Scheduler {
    private fun am(context: Context) = context.getSystemService(AlarmManager::class.java)

    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am(context).canScheduleExactAlarms()

    private fun reminderIntent(context: Context, reminderId: String): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.EXTRA_ID, reminderId)
        return PendingIntent.getBroadcast(
            context, reminderId.hashCode(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun setAlarm(context: Context, at: Long, pi: PendingIntent) {
        val manager = am(context)
        if (canExact(context)) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun schedule(context: Context, r: Reminder) {
        if (r.isFired) return
        val at = maxOf(r.remindAt, System.currentTimeMillis() + 2_000)
        setAlarm(context, at, reminderIntent(context, r.id))
    }

    fun cancel(context: Context, reminderId: String) {
        am(context).cancel(reminderIntent(context, reminderId))
    }

    // ---- ملخص الصبح ----
    private fun morningIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0x5EED, Intent(context, MorningReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun scheduleMorning(context: Context, hour: Int) {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        setAlarm(context, c.timeInMillis, morningIntent(context))
    }

    fun cancelMorning(context: Context) {
        am(context).cancel(morningIntent(context))
    }

    // ---- رسائل التشجيع: الضهر والعصر والعشا ----
    private fun nudgeIntent(context: Context, slot: Messages.Slot): PendingIntent = PendingIntent.getBroadcast(
        context, 0x6000 + slot.ordinal,
        Intent(context, NudgeReceiver::class.java).putExtra(NudgeReceiver.EXTRA_SLOT, slot.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun scheduleNudge(context: Context, slot: Messages.Slot) {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, slot.defaultHour); set(Calendar.MINUTE, slot.defaultMinute)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        // مو لازم بالثانية: منبه عادي بيوفر بطارية
        am(context).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, nudgeIntent(context, slot))
    }

    fun scheduleNudges(context: Context) = Messages.Slot.entries.forEach { scheduleNudge(context, it) }

    fun cancelNudges(context: Context) = Messages.Slot.entries.forEach { am(context).cancel(nudgeIntent(context, it)) }
}
