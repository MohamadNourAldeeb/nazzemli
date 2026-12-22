package com.nazzemli.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nazzemli.app.data.ReminderKind
import com.nazzemli.app.data.Repository
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Messages
import com.nazzemli.app.util.Variety
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

/** وقت التنبيه: بيطلع إشعار برسالة تشجيعية حسب النوع */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        runAsync {
            val repo = Repository.get(context)
            val r = repo.reminder(id) ?: return@runAsync
            if (r.isFired) return@runAsync
            repo.markFired(r)
            val item = repo.itemNow(r.itemId) ?: return@runAsync
            if (!item.isOpen) return@runAsync
            val p = repo.profiles.current()
            val (channel, title, body) = when (r.kind) {
                ReminderKind.BEFORE_DEADLINE -> Triple(
                    Notifier.CH_DEADLINE,
                    Messages.beforeDeadlineTitle(p, r.offsetMinutes),
                    Messages.beforeDeadlineBody(item.title),
                )
                ReminderKind.OVERDUE -> Triple(Notifier.CH_DEADLINE, Messages.overdueTitle(p), Messages.overdueBody(item.title))
                ReminderKind.AT_TIME -> Triple(Notifier.CH_REMINDER, Messages.atTimeTitle(p), Messages.atTimeBody(item.title))
            }
            val sub = repo.projectName(item.projectId) ?: item.type.label
            Notifier.showItem(
                context, channel, item.id, r.id, title, body,
                deadlineAt = item.deadlineAt, subText = sub, overdue = r.kind == ReminderKind.OVERDUE,
            )
        }
    }

    companion object {
        const val EXTRA_ID = "reminder_id"
    }
}

/** أزرار الإشعار: "تم، الحمدلله" و"أجّل ساعة" */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getStringExtra(EXTRA_ITEM) ?: return
        val act = intent.action
        runAsync {
            val repo = Repository.get(context)
            Notifier.cancel(context, itemId)
            when (act) {
                ACTION_DONE -> {
                    repo.setStatus(itemId, com.nazzemli.app.data.ItemStatus.DONE)
                    val p = repo.profiles.current()
                    Notifier.showConfirm(context, itemId, Messages.doneToast(p))
                    if (p.naturalVoice && !Messages.english) {
                        val left = runCatching { repo.countDueToday() }.getOrDefault(-1)
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            com.nazzemli.app.util.Speaker.playDone(context, left)
                        }
                    }
                }
                ACTION_SNOOZE -> {
                    repo.snooze(itemId, 60)
                    Notifier.showConfirm(context, itemId, Messages.N.snoozedTo(Format.time(System.currentTimeMillis() + 60 * Format.MINUTE)))
                }
                ACTION_TOMORROW -> {
                    val at = repo.snoozeTomorrow(itemId)
                    Notifier.showConfirm(context, itemId, Messages.N.tomorrowAt(Format.time(at)))
                }
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.nazzemli.app.DONE"
        const val ACTION_SNOOZE = "com.nazzemli.app.SNOOZE"
        const val ACTION_TOMORROW = "com.nazzemli.app.TOMORROW"
        const val EXTRA_ITEM = "item_id"
        const val EXTRA_REMINDER = "reminder_id"
    }
}

/** رسالة الصبح: "صباح الخير يا باش مهندس محمد، عندك 3 مهام اليوم. توكل على الله" */
class MorningReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runAsync {
            val repo = Repository.get(context)
            val p = repo.profiles.current()
            if (!p.morningEnabled) return@runAsync
            val count = repo.countDueToday()
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val (lines, more) = repo.morningLines()
            Notifier.showMorning(context, Messages.morningTitle(p, hour), Messages.morningBody(count), lines, more)
            Scheduler.scheduleMorning(context, p.morningHour)
        }
    }
}

/** الضهر والعصر والعشا: تشجيع، ومعه شو الجديد إذا في */
class NudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getStringExtra(EXTRA_SLOT)?.let { runCatching { Messages.Slot.valueOf(it) }.getOrNull() } ?: return
        runAsync {
            val repo = Repository.get(context)
            val p = repo.profiles.current()
            Scheduler.scheduleNudge(context, slot)
            if (!p.nudgesEnabled || !p.onboarded) return@runAsync
            val s = repo.daySummary()
            val now = System.currentTimeMillis()
            // إذا كان فاتح التطبيق من شوي، ما في داعي نذكّره بشي شافه هلّق (إلا رسالة العشا)
            if (slot != Messages.Slot.ISHA && now - Variety.lastAt("app_open") < 45 * Format.MINUTE) return@runAsync
            // إذا ما تغيّر شي من آخر رسالة اليوم وما في شي مستعجل، منسكت بدل ما نعيد نفس الكلام
            val sig = "${Format.startOfDay(now)}|${s.openToday}|${s.overdue}|${s.doneToday}|${s.newToday}"
            if (slot != Messages.Slot.ISHA && sig == Variety.lastText("nudge_sig") && s.openToday + s.overdue == 0) return@runAsync
            Variety.markText("nudge_sig", sig)
            val n = Messages.nudge(p, slot, s.openToday, s.overdue, s.doneToday, s.newToday, s.nextTitle)
            Notifier.showNudge(context, slot.ordinal, n.title, n.body)
        }
    }

    companion object {
        const val EXTRA_SLOT = "slot"
    }
}

/** بعد إعادة التشغيل أو تغيير الوقت: منرجع نسجل كل المنبهات من قاعدة البيانات */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runAsync { Repository.get(context).rescheduleAll() }
    }
}
