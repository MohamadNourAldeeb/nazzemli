package com.nazzemli.app.util

import java.util.Calendar

/**
 * التذكير المتكرر. نفس الصيغة اللي بتفهمها نسخة الحاسوب:
 *  DAILY | WEEKLY:SU,MO,TU,WE,TH,FR,SA (أي مجموعة) | MONTHLY:<يوم> | YEARLY:<MM-DD>
 * لما تنجز مهمة متكررة، منعمل المهمة الجاية كسطر جديد (والقديمة بتبقى منجزة بالسجل).
 */
sealed interface Recurrence {
    data object Daily : Recurrence
    /** أيام الأسبوع بأرقام Calendar (الأحد = 1 ... السبت = 7) */
    data class Weekly(val days: Set<Int>) : Recurrence
    data class Monthly(val day: Int) : Recurrence
    data class Yearly(val month: Int, val day: Int) : Recurrence

    fun encode(): String = when (this) {
        Daily -> "DAILY"
        is Weekly -> "WEEKLY:" + days.sorted().joinToString(",") { CODES[it - 1] }
        is Monthly -> "MONTHLY:$day"
        is Yearly -> "YEARLY:%02d-%02d".format(month, day)
    }

    /** وصف قصير بالعربي: "كل يوم"، "كل أحد وخميس"، "كل شهر بيوم 15"... */
    fun label(english: Boolean = false): String = when (this) {
        Daily -> if (english) "Every day" else "كل يوم"
        is Weekly -> when {
            days.size == 7 -> if (english) "Every day" else "كل يوم"
            days == WORKDAYS -> if (english) "Every workday" else "أيام العمل"
            english -> "Every " + days.sorted().joinToString(", ") { EN_DAYS[it - 1] }
            days.size == 1 -> "كل " + AR_DAYS[days.first() - 1]
            else -> "كل " + days.sorted().joinToString(" و") { AR_DAYS[it - 1] }
        }
        is Monthly -> if (english) "Monthly on day $day" else "كل شهر في يوم $day"
        is Yearly -> if (english) "Yearly on %02d/%02d".format(day, month) else "كل سنة في %d/%d".format(day, month)
    }

    /**
     * الموعد الجاي بعد [after]، بنفس ساعة ودقيقة [base] (موعد المهمة الحالية).
     * إذا ما في موعد أصلاً، منستعمل الساعة 9 الصبح.
     */
    /** أول مرة تحين فيها القاعدة من الآن: اليوم الساعة 9 صباحاً إن لم يفت ويطابق، وإلا المرة التالية */
    fun first(now: Long): Long {
        val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val todayOk = c.timeInMillis > now && when (this) {
            Daily -> true
            is Weekly -> c.get(Calendar.DAY_OF_WEEK) in days
            is Monthly -> c.get(Calendar.DAY_OF_MONTH) == day
            is Yearly -> c.get(Calendar.MONTH) + 1 == month && c.get(Calendar.DAY_OF_MONTH) == day
        }
        return if (todayOk) c.timeInMillis else next(null, now)
    }

    fun next(base: Long?, after: Long): Long {
        val c = Calendar.getInstance()
        val hour: Int
        val minute: Int
        if (base != null) {
            c.timeInMillis = base; hour = c.get(Calendar.HOUR_OF_DAY); minute = c.get(Calendar.MINUTE)
        } else { hour = 9; minute = 0 }
        // منبلّش من اليوم اللي بعد الموعد الحالي (أو بعد هلّق، أيهم أبعد)
        c.timeInMillis = maxOf(base ?: after, after)
        c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        val limit = after
        fun ok() = c.timeInMillis > limit && c.timeInMillis > (base ?: Long.MIN_VALUE)
        when (this) {
            Daily -> { c.add(Calendar.DAY_OF_YEAR, 1); while (!ok()) c.add(Calendar.DAY_OF_YEAR, 1) }
            is Weekly -> {
                val set = days.ifEmpty { setOf(c.get(Calendar.DAY_OF_WEEK)) }
                repeat(15) {
                    c.add(Calendar.DAY_OF_YEAR, 1)
                    if (c.get(Calendar.DAY_OF_WEEK) in set && ok()) return c.timeInMillis
                }
            }
            is Monthly -> {
                repeat(24) {
                    c.set(Calendar.DAY_OF_MONTH, 1); c.add(Calendar.MONTH, 1)
                    c.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
                    if (ok()) return c.timeInMillis
                }
            }
            is Yearly -> {
                val y0 = c.get(Calendar.YEAR)
                for (k in 0..4) {
                    c.set(Calendar.DAY_OF_MONTH, 1); c.set(Calendar.YEAR, y0 + k); c.set(Calendar.MONTH, month - 1)
                    c.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
                    if (ok()) return c.timeInMillis
                }
            }
        }
        return c.timeInMillis
    }

    companion object {
        private val CODES = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
        val AR_DAYS = listOf("أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
        private val EN_DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        /** أيام الدوام بسوريا: الأحد للخميس */
        val WORKDAYS = setOf(1, 2, 3, 4, 5)

        /** ما وُجد من تكرار في الكلام: القاعدة والجملة التي دلّت عليه (لتُحذف من العنوان) */
        data class Found(val rule: Recurrence, val phrase: String)

        private const val AL = "(?:ال)?"
        private val AR_DAY_WORDS = listOf(
            1 to "أحد|احد", 2 to "اثنين|إثنين|اتنين|تنين", 3 to "ثلاثاء|ثلاثا|تلاتا|تلات", 4 to "أربعاء|اربعاء|أربعا|اربعا|ربوع",
            5 to "خميس", 6 to "جمعة|جمعه", 7 to "سبت",
        )
        private val EN_DAY_WORDS = listOf(
            1 to "sun(?:day)?s?", 2 to "mon(?:day)?s?", 3 to "tue(?:s|sday)?s?", 4 to "wed(?:nesday)?s?",
            5 to "thu(?:rs|rsday)?s?", 6 to "fri(?:day)?s?", 7 to "sat(?:urday)?s?",
        )
        private val arDayAlt = AR_DAY_WORDS.joinToString("|") { it.second }
        private val enDayAlt = EN_DAY_WORDS.joinToString("|") { it.second }
        private fun dayOf(w: String): Int? {
            val t = w.trim().removePrefix("ال").removePrefix("يوم").trim().removePrefix("ال")
            AR_DAY_WORDS.firstOrNull { (_, alt) -> Regex("^(?:$alt)$").matches(t) }?.let { return it.first }
            return EN_DAY_WORDS.firstOrNull { (_, alt) -> Regex("^(?:$alt)$", RegexOption.IGNORE_CASE).matches(t) }?.first
        }

        private val WORKDAY_RE = Regex("(?:كل\\s+)?أيام\\s+(?:ال)?(?:عمل|دوام)|كل\\s+يوم\\s+(?:عمل|دوام)|every\\s+(?:week|work)\\s*days?|on\\s+weekdays|weekdays", RegexOption.IGNORE_CASE)
        private val WEEKDAYS_AR = Regex("كل\\s+(?:يوم\\s+)?$AL(?:$arDayAlt)(?:\\s*(?:و|،|,|\\s)\\s*(?:يوم\\s+)?$AL(?:$arDayAlt))*")
        private val WEEKDAYS_EN = Regex("(?:every|each|on)\\s+(?:$enDayAlt)(?:\\s*(?:,|and|&)\\s*(?:$enDayAlt))*", RegexOption.IGNORE_CASE)
        private val DAILY_RE = Regex("كل\\s+يوم|يومياً|يوميا|كل\\s+نهار|every\\s*day|daily", RegexOption.IGNORE_CASE)
        private val WEEKLY_RE = Regex("كل\\s+(?:أسبوع|اسبوع|جمعة\\s+وجمعة)|أسبوعياً|اسبوعيا|أسبوعيا|every\\s+week|weekly", RegexOption.IGNORE_CASE)
        private val MONTHLY_RE = Regex("كل\\s+شهر|شهرياً|شهريا|every\\s+month|monthly", RegexOption.IGNORE_CASE)
        private val YEARLY_RE = Regex("كل\\s+(?:سنة|سنه|عام)|سنوياً|سنويا|every\\s+year|yearly|annually", RegexOption.IGNORE_CASE)

        /**
         * يفهم التكرار من الكلام المكتوب أو المنطوق: «كل يوم»، «كل خميس»، «كل أحد وأربعاء»،
         * «أيام العمل»، «كل شهر»، «كل سنة»، و«every day / every Monday / monthly» بالإنجليزية.
         * [base] موعد المهمة إن وُجد، لنعرف يوم الأسبوع أو الشهر حين لا يُذكر.
         */
        fun detect(text: String, base: Long? = null): Found? {
            val c = Calendar.getInstance().apply { if (base != null) timeInMillis = base }
            WORKDAY_RE.find(text)?.let { return Found(Weekly(WORKDAYS), it.value) }
            (WEEKDAYS_AR.find(text) ?: WEEKDAYS_EN.find(text))?.let { m ->
                val days = Regex("$AL(?:$arDayAlt)|(?:$enDayAlt)", RegexOption.IGNORE_CASE).findAll(m.value)
                    .mapNotNull { dayOf(it.value) }.toSet()
                if (days.isNotEmpty()) return Found(Weekly(days), m.value)
            }
            DAILY_RE.find(text)?.let { return Found(Daily, it.value) }
            WEEKLY_RE.find(text)?.let { return Found(Weekly(setOf(c.get(Calendar.DAY_OF_WEEK))), it.value) }
            MONTHLY_RE.find(text)?.let { return Found(Monthly(c.get(Calendar.DAY_OF_MONTH)), it.value) }
            YEARLY_RE.find(text)?.let { return Found(Yearly(c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)), it.value) }
            return null
        }

        /** العنوان بعد حذف جملة التكرار منه */
        fun stripPhrase(text: String, phrase: String): String =
            text.replace(phrase, " ").replace(Regex("\\s+"), " ").trim().trim('،', ',', '-').trim()

        fun parse(s: String?): Recurrence? {
            if (s.isNullOrBlank()) return null
            val parts = s.trim().split(":", limit = 2)
            return when (parts[0].uppercase()) {
                "DAILY" -> Daily
                "WEEKLY" -> Weekly(parts.getOrNull(1).orEmpty().split(",").mapNotNull { d ->
                    CODES.indexOf(d.trim().uppercase()).takeIf { it >= 0 }?.plus(1)
                }.toSet().ifEmpty { return null })
                "MONTHLY" -> parts.getOrNull(1)?.trim()?.toIntOrNull()?.takeIf { it in 1..31 }?.let { Monthly(it) }
                "YEARLY" -> parts.getOrNull(1)?.split("-")?.mapNotNull { it.trim().toIntOrNull() }
                    ?.takeIf { it.size == 2 && it[0] in 1..12 && it[1] in 1..31 }?.let { Yearly(it[0], it[1]) }
                else -> null
            }
        }
    }
}
