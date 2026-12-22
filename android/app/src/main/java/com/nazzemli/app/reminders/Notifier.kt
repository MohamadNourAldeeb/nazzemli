package com.nazzemli.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nazzemli.app.MainActivity
import com.nazzemli.app.R
import com.nazzemli.app.util.Format

/**
 * الإشعارات: كل نوع إله قناة واهتزاز مميز (فيك تعرف شو هو بدون ما تطلع عالموبايل)،
 * عدّ تنازلي حي للتسليم، أزرار "تم" و"بعد ساعة" و"بكرا"، ورسالة تأكيد صغيرة بعد ما تكبس.
 * رسائل التشجيع بتختفي لحالها إذا ما فتحتها، لحتى ما يتكدّسوا.
 */
object Notifier {
    // نسخة 2 من القنوات: أندرويد ما بيسمح يتغيّر الاهتزاز أو الصوت لقناة موجودة، فعملنا قنوات جديدة
    const val CH_DEADLINE = "deadlines_v2"
    const val CH_REMINDER = "reminders_v2"
    const val CH_MORNING = "morning_v2"
    const val CH_NUDGE = "nudges_v2"
    const val CH_CONFIRM = "confirm_v2"
    private val OLD_CHANNELS = listOf("deadlines", "reminders", "morning", "nudges")
    private const val GROUP_TASKS = "nazzemli_tasks"

    // اهتزاز مميز لكل نوع
    private val VIB_DEADLINE = longArrayOf(0, 180, 120, 180, 120, 420) // تلات نبضات: انتبه
    private val VIB_REMINDER = longArrayOf(0, 140, 90, 140) // نقرتين: تذكير
    private val VIB_SOFT = longArrayOf(0, 90) // نقرة خفيفة: صباح وتشجيع

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNELS.forEach { runCatching { nm.deleteNotificationChannel(it) } }
        nm.createNotificationChannelGroup(NotificationChannelGroup("nazzemli", if (com.nazzemli.app.util.Messages.english) "Nazzemli" else "نظّملي"))
        val tone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        fun ch(id: String, name: String, importance: Int, desc: String, vib: LongArray?, color: Int) =
            NotificationChannel(id, name, importance).apply {
                description = desc
                group = "nazzemli"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                enableLights(true)
                lightColor = color
                if (vib != null) { enableVibration(true); vibrationPattern = vib } else enableVibration(false)
                if (importance >= NotificationManager.IMPORTANCE_DEFAULT) setSound(tone, attrs) else setSound(null, null)
                setShowBadge(importance >= NotificationManager.IMPORTANCE_DEFAULT)
            }
        nm.createNotificationChannels(
            listOf(
                ch(CH_DEADLINE, com.nazzemli.app.util.Messages.N.chDeadline, NotificationManager.IMPORTANCE_HIGH, com.nazzemli.app.util.Messages.N.chDeadlineDesc, VIB_DEADLINE, 0xFFE0A24A.toInt()),
                ch(CH_REMINDER, com.nazzemli.app.util.Messages.N.chReminder, NotificationManager.IMPORTANCE_HIGH, com.nazzemli.app.util.Messages.N.chReminderDesc, VIB_REMINDER, 0xFFD9B26A.toInt()),
                ch(CH_MORNING, com.nazzemli.app.util.Messages.N.chMorning, NotificationManager.IMPORTANCE_DEFAULT, com.nazzemli.app.util.Messages.N.chMorningDesc, VIB_SOFT, 0xFFD9B26A.toInt()),
                ch(CH_NUDGE, com.nazzemli.app.util.Messages.N.chNudge, NotificationManager.IMPORTANCE_DEFAULT, com.nazzemli.app.util.Messages.N.chNudgeDesc, VIB_SOFT, 0xFFD9B26A.toInt()),
                ch(CH_CONFIRM, com.nazzemli.app.util.Messages.N.chConfirm, NotificationManager.IMPORTANCE_LOW, com.nazzemli.app.util.Messages.N.chConfirmDesc, null, 0xFFD9B26A.toInt()),
            ),
        )
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun accent(overdue: Boolean = false): Int = when {
        overdue -> 0xFFD8664F.toInt()
        com.nazzemli.app.ui.theme.C.rose -> 0xFFB8476F.toInt()
        else -> 0xFFD9B26A.toInt()
    }

    private fun openItemIntent(context: Context, itemId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (itemId != null) putExtra(MainActivity.EXTRA_ITEM_ID, itemId)
        }
        return PendingIntent.getActivity(
            context, itemId?.hashCode() ?: 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun action(context: Context, act: String, itemId: String, reminderId: String): PendingIntent {
        val i = Intent(context, ActionReceiver::class.java).apply {
            action = act
            putExtra(ActionReceiver.EXTRA_ITEM, itemId)
            putExtra(ActionReceiver.EXTRA_REMINDER, reminderId)
        }
        return PendingIntent.getBroadcast(
            context, (act.hashCode() * 31 + itemId.hashCode()), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * إشعار مهمة. إذا في موعد تسليم جاي، بيبيّن عدّ تنازلي حي لحد الموعد.
     * [subText] سطر صغير فوق (المشروع أو نوع الشغلة).
     */
    fun showItem(
        context: Context, channel: String, itemId: String, reminderId: String, title: String, body: String,
        deadlineAt: Long? = null, subText: String? = null, overdue: Boolean = false,
    ) {
        if (!canNotify(context)) return
        val now = System.currentTimeMillis()
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(accent(overdue))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_stat_notify).setColor(accent(overdue))
                    .setContentTitle(if (overdue) com.nazzemli.app.util.Messages.N.publicOverdue else com.nazzemli.app.util.Messages.N.publicReminder).build(),
            )
            .setGroup(GROUP_TASKS)
            .setAutoCancel(true)
            .setContentIntent(openItemIntent(context, itemId))
            .addAction(R.drawable.ic_stat_notify, com.nazzemli.app.util.Messages.N.actDone, action(context, ActionReceiver.ACTION_DONE, itemId, reminderId))
            .addAction(R.drawable.ic_stat_notify, com.nazzemli.app.util.Messages.N.actHour, action(context, ActionReceiver.ACTION_SNOOZE, itemId, reminderId))
            .addAction(R.drawable.ic_stat_notify, com.nazzemli.app.util.Messages.N.actTomorrow, action(context, ActionReceiver.ACTION_TOMORROW, itemId, reminderId))
        subText?.takeIf { it.isNotBlank() }?.let { b.setSubText(it) }
        if (deadlineAt != null && deadlineAt > now) {
            // عدّاد تنازلي حي لحد التسليم
            b.setWhen(deadlineAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            // بعد ما يفوت الموعد بينشال، وتنبيه "فات الموعد" بيجي لحاله
            b.setTimeoutAfter(deadlineAt - now + 60_000)
        } else if (deadlineAt != null) {
            b.setWhen(deadlineAt).setShowWhen(true)
        }
        notify(context, itemId.hashCode(), b.build())
    }

    /** رسالة الصبح: العدد بالعنوان، ومهام اليوم كقائمة لما تفتح الإشعار */
    fun showMorning(context: Context, title: String, body: String, lines: List<String> = emptyList(), more: Int = 0) {
        if (!canNotify(context)) return
        val style: NotificationCompat.Style = if (lines.isEmpty()) NotificationCompat.BigTextStyle().bigText(body)
        else NotificationCompat.InboxStyle().also { s ->
            s.addLine(body); lines.forEach { s.addLine("•  $it") }
            if (more > 0) s.setSummaryText(com.nazzemli.app.util.Messages.N.more(more))
        }
        val n = NotificationCompat.Builder(context, CH_MORNING)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(accent())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setTimeoutAfter(6 * 60 * Format.MINUTE) // بيختفي بالضهر إذا ما فتحته
            .setContentIntent(openItemIntent(context, null))
            .build()
        notify(context, MORNING_ID, n)
    }

    fun showNudge(context: Context, slot: Int, title: String, body: String) {
        if (!canNotify(context)) return
        val nm = NotificationManagerCompat.from(context)
        // رسالة التشجيع القديمة بتنشال قبل ما تجي الجديدة، لحتى ما يتكدّسوا
        (0..2).forEach { nm.cancel(NUDGE_ID + it) }
        val n = NotificationCompat.Builder(context, CH_NUDGE)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(accent())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(3 * 60 * Format.MINUTE)
            .setContentIntent(openItemIntent(context, null))
            .build()
        notify(context, NUDGE_ID + slot, n)
    }

    /** بعد ما يكبس زر بالإشعار: رسالة صغيرة بدون صوت بتختفي بعد كم ثانية */
    fun showConfirm(context: Context, itemId: String, text: String) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CH_CONFIRM)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(accent())
            .setContentTitle(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(5_000)
            .setContentIntent(openItemIntent(context, itemId))
            .build()
        notify(context, itemId.hashCode(), n)
    }

    private fun notify(context: Context, id: Int, n: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    fun cancel(context: Context, itemId: String) {
        NotificationManagerCompat.from(context).cancel(itemId.hashCode())
    }

    private const val MORNING_ID = 0x5EED
    private const val NUDGE_ID = 0x6E00
}
