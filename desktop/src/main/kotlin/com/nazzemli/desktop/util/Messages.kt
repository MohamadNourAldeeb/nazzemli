package com.nazzemli.desktop.util

import com.nazzemli.desktop.data.Profile
import com.nazzemli.desktop.ui.S
import com.nazzemli.desktop.ui.tr
import java.util.Calendar

/** Friendly lines in formal Arabic (or English), matching the phone app's tone. */
object Messages {
    private fun hour() = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun address(p: Profile): String {
        val name = p.name.ifBlank { tr(if (p.female) "صديقتي" else "صديقي", "friend") }
        val title = S.cur.title(p.profession, p.female)
        return if (title.isBlank()) name else "$title $name"
    }

    fun greeting(p: Profile): String {
        val h = hour()
        val name = p.name.ifBlank { address(p) }
        return when {
            h in 4..11 -> tr("صباح الخير، $name", "Good morning, $name")
            h in 12..16 -> tr("طاب يومك، $name", "Good afternoon, $name")
            else -> tr("مساء الخير، $name", "Good evening, $name")
        }
    }

    private val doneAr = listOf("الحمد لله، أحسنت", "بارك الله فيك، مهمة أخرى انتهت", "ما شاء الله، تقدّم جميل", "أُنجزت، الحمد لله")
    private val doneArF = listOf("الحمد لله، أحسنتِ", "بارك الله فيكِ، مهمة أخرى انتهت", "ما شاء الله، تقدّم جميل", "أُنجزت، الحمد لله")
    private val doneEn = listOf("Done, alhamdulillah", "Nice work, one more off the list", "Great progress", "That's done")
    fun doneToast(p: Profile) = (if (!S.isAr) doneEn else if (p.female) doneArF else doneAr).random()

    fun doneLine(n: Int) = if (n == 0) tr("لم تُنجز شيئاً بعد", "Nothing done yet") else tr("$n مهمة مُنجزة، الحمد لله", "$n tasks done")

    fun morningTitle(p: Profile) = tr("صباح الخير يا ${address(p)}", "Good morning, ${p.name.ifBlank { "friend" }}")
    fun morningBody(count: Int) = when (count) {
        0 -> tr("لا مهام مستحقة اليوم. يوم موفّق", "Nothing due today. Have a good day")
        1 -> tr("لديك مهمة واحدة اليوم. توكّل على الله", "You have 1 task today")
        2 -> tr("لديك مهمتان اليوم. توكّل على الله", "You have 2 tasks today")
        in 3..10 -> tr("لديك $count مهام اليوم. توكّل على الله", "You have $count tasks today")
        else -> tr("لديك $count مهمة اليوم. توكّل على الله", "You have $count tasks today")
    }
    fun beforeTitle(minutes: Int?) = tr("اقترب الموعد" + (minutes?.let { " · بعد ${S.cur.duration(it)}" } ?: ""), "Coming up" + (minutes?.let { " in ${S.cur.duration(it)}" } ?: ""))
    fun atTitle() = tr("تذكير", "Reminder")
    fun overdueTitle() = tr("فات الموعد", "Overdue")
    fun noSyncTitle() = tr("مرّ يوم دون مزامنة", "A day without syncing")
    fun noSyncBody(n: Int) = tr("لديك $n تغييراً على هذا الحاسوب لم تصل إلى الهاتف.", "$n changes on this computer haven't reached your phone.")
}
