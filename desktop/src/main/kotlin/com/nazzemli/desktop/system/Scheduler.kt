package com.nazzemli.desktop.system

import com.nazzemli.desktop.data.ReminderKind
import com.nazzemli.desktop.data.Repo
import com.nazzemli.desktop.util.Format
import com.nazzemli.desktop.util.Messages
import kotlinx.coroutines.delay
import java.util.Calendar

sealed interface Notice {
    val title: String; val body: String
    data class Task(override val title: String, override val body: String, val itemId: String) : Notice
    data class Morning(override val title: String, override val body: String) : Notice
    data class NoSync(override val title: String, override val body: String) : Notice
}

/** Fires due reminders, the morning message and the "a day without syncing" notice. One loop, every 20 seconds. */
class Scheduler(private val repo: Repo, private val notify: (Notice) -> Unit) {
    suspend fun run() {
        while (true) {
            runCatching { tick() }
            delay(20_000)
        }
    }

    private fun tick() {
        val t = System.currentTimeMillis()
        val p = repo.profile.value
        if (!p.onboarded) return
        // Reminders due now. Ones more than 12 hours late (e.g. the computer was off) are marked without a popup.
        val due = repo.db.pendingReminders().filter { it.remindAt <= t }
        // One notice per task even if several of its reminders are due together; wording follows the real time left.
        due.forEach { repo.markFired(it) }
        due.groupBy { it.itemId }.forEach { (itemId, rs) ->
            val item = repo.item(itemId)
            if (item == null || !item.isOpen || rs.all { t - it.remindAt > 12 * Format.HOUR }) return@forEach
            val r = rs.maxBy { it.remindAt }
            val d = item.deadlineAt
            val title = when {
                d != null && d <= t && r.kind != ReminderKind.AT_TIME -> Messages.overdueTitle()
                r.kind == ReminderKind.BEFORE_DEADLINE && d != null -> Messages.beforeTitle(((d - t) / Format.MINUTE).toInt().coerceAtLeast(1))
                r.kind == ReminderKind.OVERDUE -> Messages.overdueTitle()
                else -> Messages.atTitle()
            }
            notify(Notice.Task(title, item.title, item.id))
        }
        val today = Format.startOfDay(t).toString()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (p.morningEnabled && hour >= p.morningHour && hour < 12 && repo.db.getMeta("morningShown") != today) {
            repo.db.setMeta("morningShown", today)
            val s = repo.daySummary()
            notify(Notice.Morning(Messages.morningTitle(p), Messages.morningBody(s.openToday + s.overdue)))
        }
        // Gentle nudges at 1 PM, 5 PM and 9 PM, once each, only when something is still open today.
        if (p.nudgesEnabled) listOf(13, 17, 21).lastOrNull { hour >= it }?.let { slot ->
            val key = "$today:$slot"
            if (hour < slot + 2 && repo.db.getMeta("nudgeShown") != key) {
                repo.db.setMeta("nudgeShown", key)
                val s = repo.daySummary()
                val left = s.openToday + s.overdue
                if (left > 0) notify(Notice.Morning(
                    com.nazzemli.desktop.ui.tr(if (slot == 21) "قبل أن ينتهي اليوم" else "كيف يسير يومك؟", if (slot == 21) "Before the day ends" else "How's your day going?"),
                    com.nazzemli.desktop.ui.tr("أنجزت ${s.doneToday}، وبقي $left" + (s.nextTitle?.let { ". التالي: $it" } ?: ""), "${s.doneToday} done, $left left" + (s.nextTitle?.let { ". Next: $it" } ?: ""))))
            }
        }
        if (p.remindNoSync && hour >= 10 && repo.db.getMeta("noSyncShown") != today) {
            val last = repo.db.getMeta("lastSync")?.toLongOrNull()
            if (last != null && t - last > Format.DAY) {
                val pending = repo.db.changesSince(last).size
                if (pending > 0) {
                    repo.db.setMeta("noSyncShown", today)
                    notify(Notice.NoSync(Messages.noSyncTitle(), Messages.noSyncBody(pending)))
                }
            }
        }
        if (due.isNotEmpty()) repo.changed()
    }
}
