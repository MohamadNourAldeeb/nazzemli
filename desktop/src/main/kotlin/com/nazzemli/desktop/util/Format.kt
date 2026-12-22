package com.nazzemli.desktop.util

import com.nazzemli.desktop.ui.S
import java.util.Calendar
import java.util.Locale

/** Dates and times in the user's language: formal Arabic (Levantine month names) or English. */
object Format {
    private val monthsAr = arrayOf("كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول")
    private val monthsEn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val daysAr = arrayOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    private val daysEn = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    private val ar get() = S.isAr

    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE
    const val DAY = 24 * HOUR

    fun cal(millis: Long): Calendar = Calendar.getInstance().apply { timeInMillis = millis }
    fun startOfDay(millis: Long = System.currentTimeMillis()): Long = cal(millis).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    fun endOfDay(millis: Long = System.currentTimeMillis()): Long = startOfDay(millis) + DAY - 1
    fun dayDiff(millis: Long, now: Long = System.currentTimeMillis()) = Math.round((startOfDay(millis) - startOfDay(now)) / DAY.toDouble()).toInt()

    fun time(millis: Long): String {
        val c = cal(millis)
        var h = c.get(Calendar.HOUR_OF_DAY); val m = c.get(Calendar.MINUTE)
        val suffix = if (ar) (if (h < 12) "ص" else "م") else (if (h < 12) "AM" else "PM")
        h %= 12; if (h == 0) h = 12
        return String.format(Locale.US, "%d:%02d %s", h, m, suffix)
    }

    fun dayName(millis: Long): String = (if (ar) daysAr else daysEn)[cal(millis).get(Calendar.DAY_OF_WEEK) - 1]

    fun shortDate(millis: Long): String {
        val c = cal(millis)
        return if (ar) "${c.get(Calendar.DAY_OF_MONTH)} ${monthsAr[c.get(Calendar.MONTH)]}"
        else "${monthsEn[c.get(Calendar.MONTH)]} ${c.get(Calendar.DAY_OF_MONTH)}"
    }

    fun fullDate(millis: Long): String = if (ar) "${dayName(millis)}، ${shortDate(millis)}" else "${dayName(millis)}, ${shortDate(millis)}"

    /** "اليوم 5:00 م", "غداً 2:00 م", "Tomorrow 2:00 PM" */
    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val t = time(millis)
        return when (val d = dayDiff(millis, now)) {
            0 -> "${S.cur.today} $t"
            1 -> "${S.cur.tomorrow} $t"
            -1 -> "${S.cur.yesterday} $t"
            in 2..6 -> "${dayName(millis)} $t"
            else -> "${shortDate(millis)} $t"
        }
    }

    fun compact(millis: Long, now: Long = System.currentTimeMillis()): String = when (val d = dayDiff(millis, now)) {
        0 -> time(millis)
        1 -> S.cur.tomorrow
        -1 -> S.cur.yesterday
        in 2..6 -> dayName(millis)
        in -6..-2 -> S.cur.daysAgo(-d)
        else -> shortDate(millis)
    }

    fun ago(millis: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - millis
        return when {
            diff < MINUTE -> S.cur.justNow
            diff < HOUR -> S.cur.minutesAgo((diff / MINUTE).toInt())
            startOfDay(millis) == startOfDay(now) -> time(millis)
            dayDiff(millis, now) == -1 -> S.cur.yesterday
            else -> shortDate(millis)
        }
    }

    fun duration(minutes: Int): String = S.cur.duration(minutes)

    /** "بعد ساعة و30 دقيقة" / "in 1 h 30 min" */
    fun until(millis: Long, now: Long = System.currentTimeMillis()): String = S.cur.inDuration(((millis - now) / MINUTE).toInt().coerceAtLeast(0))

    fun hijri(millis: Long = System.currentTimeMillis()): String? = runCatching {
        val d = java.time.chrono.HijrahDate.from(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
        val day = d.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
        val month = d.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
        val namesAr = arrayOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
        val namesEn = arrayOf("Muharram", "Safar", "Rabi I", "Rabi II", "Jumada I", "Jumada II", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah")
        if (ar) "$day ${namesAr[month - 1]}" else "$day ${namesEn[month - 1]}"
    }.getOrNull()
}
