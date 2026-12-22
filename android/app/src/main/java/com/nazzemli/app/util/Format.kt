package com.nazzemli.app.util

import java.util.Calendar

object Format {
    private val monthsAr = arrayOf(
        "كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران",
        "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول",
    )
    private val monthsEn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val daysAr = arrayOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    private val daysEn = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    private val en get() = Messages.english
    private val months get() = if (en) monthsEn else monthsAr
    private val days get() = if (en) daysEn else daysAr
    private fun L(ar: String, en: String) = if (Messages.english) en else ar

    fun cal(millis: Long): Calendar = Calendar.getInstance().apply { timeInMillis = millis }

    fun startOfDay(millis: Long = System.currentTimeMillis()): Long = cal(millis).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun endOfDay(millis: Long = System.currentTimeMillis()): Long = startOfDay(millis) + DAY - 1

    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE
    const val DAY = 24 * HOUR

    fun time(millis: Long): String {
        val c = cal(millis)
        var h = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        val suffix = if (en) (if (h < 12) "AM" else "PM") else (if (h < 12) "ص" else "م")
        h %= 12
        if (h == 0) h = 12
        return String.format(java.util.Locale.US, "%d:%02d %s", h, m, suffix)
    }

    fun dayName(millis: Long): String = days[cal(millis).get(Calendar.DAY_OF_WEEK) - 1]

    fun fullDate(millis: Long): String {
        val c = cal(millis)
        return if (en) "${dayName(millis)}, ${months[c.get(Calendar.MONTH)]} ${c.get(Calendar.DAY_OF_MONTH)}"
        else "${dayName(millis)}، ${c.get(Calendar.DAY_OF_MONTH)} ${months[c.get(Calendar.MONTH)]}"
    }

    fun shortDate(millis: Long): String {
        val c = cal(millis)
        return if (en) "${months[c.get(Calendar.MONTH)]} ${c.get(Calendar.DAY_OF_MONTH)}" else "${c.get(Calendar.DAY_OF_MONTH)} ${months[c.get(Calendar.MONTH)]}"
    }

    /** "اليوم 5:00 م"، "بكرا 2:00 م"، "أمس"، "الخميس 5:00 م" */
    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val today = startOfDay(now)
        val dayDiff = ((startOfDay(millis) - today) / DAY).toInt()
        val t = time(millis)
        return when (dayDiff) {
            0 -> L("اليوم $t", "Today $t")
            1 -> L("غداً $t", "Tomorrow $t")
            -1 -> L("أمس $t", "Yesterday $t")
            in 2..6 -> "${dayName(millis)} $t"
            else -> "${shortDate(millis)} $t"
        }
    }

    /** وقت قصير للقوائم: "5:00 م" إذا اليوم، وإلا التاريخ */
    fun compact(millis: Long, now: Long = System.currentTimeMillis()): String {
        val dayDiff = ((startOfDay(millis) - startOfDay(now)) / DAY).toInt()
        return when (dayDiff) {
            0 -> time(millis)
            1 -> L("غداً", "Tomorrow")
            -1 -> L("منذ أمس", "Yesterday")
            in 2..6 -> dayName(millis)
            in -6..-2 -> L("منذ ${-dayDiff} أيام", "${-dayDiff} days ago")
            else -> shortDate(millis)
        }
    }

    fun ago(millis: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - millis
        return when {
            diff < MINUTE -> L("الآن", "just now")
            diff < HOUR -> L("قبل ${diff / MINUTE} دقيقة", "${diff / MINUTE} min ago")
            diff < DAY && startOfDay(millis) == startOfDay(now) -> time(millis)
            diff < 2 * DAY -> L("أمس", "Yesterday")
            else -> shortDate(millis)
        }
    }

    fun duration(minutes: Int): String = if (en) when {
        minutes < 60 -> "$minutes min"
        minutes < 1440 && minutes % 60 == 0 -> if (minutes == 60) "1 hour" else "${minutes / 60} hours"
        minutes == 10080 -> "1 week"
        minutes % 1440 == 0 -> if (minutes == 1440) "1 day" else "${minutes / 1440} days"
        else -> "${minutes / 60} h ${minutes % 60} min"
    } else when {
        minutes < 60 -> "$minutes دقيقة"
        minutes == 60 -> "ساعة"
        minutes == 120 -> "ساعتان"
        minutes < 1440 && minutes % 60 == 0 -> "${minutes / 60} ساعات"
        minutes == 1440 -> "يوم"
        minutes == 2880 -> "يومان"
        minutes == 10080 -> "أسبوع"
        minutes % 1440 == 0 -> "${minutes / 1440} أيام"
        else -> "${minutes / 60} ساعة و${minutes % 60} دقيقة"
    }

    /** "خمسة ونص المسا" بصيغة بتنقرا منيح */
    fun spokenTime(millis: Long): String {
        val c = cal(millis)
        val h24 = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        var h = h24 % 12
        if (h == 0) h = 12
        val mins = when (m) {
            0 -> ""
            15 -> " وربع"
            30 -> " ونص"
            45 -> " إلا ربع"
            else -> " و$m دقيقة"
        }
        val hh = if (m == 45) (if (h == 12) 1 else h + 1) else h
        val period = when (h24) {
            in 4..11 -> "الصبح"
            12, 13, 14 -> "الضهر"
            in 15..17 -> "العصر"
            in 18..20 -> "المسا"
            else -> "بالليل"
        }
        return "$hh$mins $period"
    }

    fun spokenDay(millis: Long, now: Long = System.currentTimeMillis()): String =
        when (((startOfDay(millis) - startOfDay(now)) / DAY).toInt()) {
            0 -> "اليوم"
            1 -> "بكرا"
            2 -> "بعد بكرا"
            else -> "يوم ${dayName(millis)}"
        }

    /** مصدر المهمة للعرض: القيم المحفوظة قديماً بالعربية تُعرض بالفصحى أو بالإنجليزية */
    fun source(s: String): String {
        val known = mapOf(
            "كتابة سريعة" to ("إدخال سريع" to "Quick capture"),
            "إدخال صوتي" to ("إدخال صوتي" to "Voice"),
            "مشاركة من تطبيق تاني" to ("مشاركة من تطبيق آخر" to "Shared from another app"),
            "مشاركة من تطبيق آخر" to ("مشاركة من تطبيق آخر" to "Shared from another app"),
            "المساعد" to ("المساعد" to "Assistant"),
            "مشاركة برمز" to ("مشاركة برمز" to "Shared by code"),
            "الويدجت" to ("الويدجت" to "Widget"),
        )
        known[s]?.let { return if (en) it.second else it.first }
        if (en) {
            if (s.startsWith("مشاركة من ")) return "Shared by " + s.removePrefix("مشاركة من ")
            if (s.startsWith("رسالة صوتية من ")) return "Voice note from " + s.removePrefix("رسالة صوتية من ")
        }
        return s
    }
}
