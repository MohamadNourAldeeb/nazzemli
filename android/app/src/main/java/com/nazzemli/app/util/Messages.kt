package com.nazzemli.app.util

import com.nazzemli.app.data.Profile
import java.util.Calendar

/**
 * عبارات تشجيعية من روح الدين، بتتبدل كل مرة، وبتنتبه لليوم والوقت:
 * الجمعة، رمضان، العشر من ذي الحجة، العيدين، أول السنة الهجرية، الصبح والمسا.
 */
object Messages {

    // ---------------- صيغة المؤنث ونسخة تالا ----------------

    /** بيتعبّوا من الملف الشخصي كل ما ينقرا (ProfileStore)، منشان الرسائل والصوت يحكوا مع الشخص صح */
    @Volatile var female: Boolean = false
    @Volatile var tala: Boolean = false

    private val femRules = listOf(
        "كل عام وانت بخير" to "كل عام وانتي بخير",
        "لا تنسى" to "لا تنسي",
        "خلصت" to "خلصتي",
        "ما شاء الله عليك" to "ما شاء الله عليكي",
        "يعطيك العافية" to "يعطيكي العافية",
        "توكل على الله" to "توكلي على الله",
        "وانت قدها" to "وانتي قدها",
        "وانت أتقنتها" to "وانتي أتقنتيها",
        "الله يجزيك الخير" to "الله يجزيكي الخير",
        "كمّل هيك" to "كمّلي هيك",
        "وكمّل" to "وكمّلي",
        "الله يقوّيك" to "الله يقوّيكي",
        "يمسّيك" to "يمسّيكي",
        "يبارك فيك" to "يبارك فيكي",
        "خود نفس، صلّي الضهر وارتاح شوي" to "خدي نفس، صلّي الضهر وارتاحي شوي",
        "ركّز" to "ركّزي",
        "وانت عم تستغلها" to "وانتي عم تستغليها",
        "استغفر الله" to "استغفري الله",
        "ما لحقت" to "ما لحقتي",
        "ارتاح وتصبح" to "ارتاحي وتصبحي",
        "تصبح على خير" to "تصبحي على خير",
        "استغل وقتك بشي بتحبه" to "استغلي وقتِك بشي بتحبيه",
        "انت قدها" to "انتي قدها",
        "خلصها" to "خلصيها",
        "حطّلها" to "حطّيلها",
        "أجّلها" to "أجّليها",
        "استغلّه بشي بتحبه" to "استغلّيه بشي بتحبّيه",
        "ارتاح منيح" to "ارتاحي منيح",
        "وارتاح شوي" to "وارتاحي شوي",
        "بتخلصها" to "بتخلصيها",
        "برافو عليك" to "برافو عليكي",
        "يسعد صباحك" to "يسعد صباحِك",
        "يسعد مساك" to "يسعد مساكي",
        "كمّل عالنفس" to "كمّلي عالنفس",
        "ذكّرتني إذكّرك" to "ذكّرتيني إذكّرِك",
        "منبّهك" to "منبّهِك",
        "بدك وقت" to "بدِّك وقت",
        "يومك" to "يومِك",
        "عندك" to "عندِك",
    )

    /** بيحوّل الجملة لصيغة المؤنث إذا لازم. أسماء المهام ما بتمرق من هون */
    fun fem(text: String): String = if (!female) text else femRules.fold(text) { acc, (m, f) -> acc.replace(m, f) }

    private const val SLOT = "\u0001"
    private fun femWith(template: String, title: String) = fem(template).replace(SLOT, title)

    // ---------------- التقويم الهجري ----------------

    private data class Hijri(val day: Int, val month: Int) // month: 1 = محرم ... 9 = رمضان ... 12 = ذو الحجة

    private fun hijri(millis: Long = System.currentTimeMillis()): Hijri? = runCatching {
        val c = android.icu.util.IslamicCalendar().apply {
            calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            timeInMillis = millis
        }
        Hijri(c.get(android.icu.util.Calendar.DAY_OF_MONTH), c.get(android.icu.util.Calendar.MONTH) + 1)
    }.getOrNull()

    private val hijriMonths = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )

    /** مناسبة اليوم إذا في: "رمضان كريم"، "جمعة مباركة"، "عيدك مبارك" */
    fun occasion(millis: Long = System.currentTimeMillis()): String? = occasionRaw(millis)?.let { fem(it) }

    /** نفس نص المناسبة بصيغة المذكر، لنلاقي المقطع الصوتي تبعها */
    fun occasionRaw(millis: Long = System.currentTimeMillis()): String? {
        val h = hijri(millis)
        val dow = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.DAY_OF_WEEK)
        return when {
            h != null && h.month == 10 && h.day <= 3 -> "عيد فطر مبارك، تقبّل الله منا ومنكم"
            h != null && h.month == 12 && h.day in 10..13 -> "عيد أضحى مبارك، كل عام وانت بخير"
            h != null && h.month == 12 && h.day == 9 -> "اليوم يوم عرفة، لا تنسى الدعاء"
            h != null && h.month == 9 && h.day >= 21 -> "العشر الأواخر من رمضان، الله يبلّغنا ليلة القدر"
            h != null && h.month == 9 -> "رمضان كريم، الله يتقبّل صيامك"
            h != null && h.month == 12 && h.day < 9 -> "أيام العشر من ذي الحجة، أحب الأيام لله"
            h != null && h.month == 1 && h.day == 1 -> "كل عام وانت بخير بالسنة الهجرية الجديدة"
            h != null && h.month == 1 && h.day == 10 -> "اليوم عاشوراء، الله يتقبّل"
            dow == Calendar.FRIDAY -> "جمعة مباركة"
            else -> null
        }
    }

    fun hijriDate(millis: Long = System.currentTimeMillis()): String? =
        hijri(millis)?.let { "${it.day} ${hijriMonths[(it.month - 1).coerceIn(0, 11)]}" }

    // ---------------- الإنجاز ----------------

    /** رسالة الإنجاز (توست، وتأكيد زر "تم" بالإشعار). فصحى أو إنكليزي حسب لغة التطبيق */
    fun doneToast(p: Profile): String {
        val n = who(p)
        return if (english) Variety.pick("done_toast_en", listOf(
            "Done! Great work, $n", "One less to go, $n", "Nicely done", "Checked off. Keep it up",
            "That's another one done", "Well done, $n", "Clean work", "Crossed off the list",
        )) else Variety.pick("done_toast", listOf(
            "الحمد لله! ${g("أحسنتَ", "أحسنتِ")} يا $n",
            "ما شاء الله، مهمة أقل يا $n",
            "الحمد لله، بارك الله في عملك",
            "تبارك الله، ${g("واصِل", "واصِلي")} على هذا النحو",
            "الحمد لله الذي بنعمته تتم الصالحات",
            "إن الله يحب إذا عمل أحدكم عملاً أن يتقنه، وقد ${g("أتقنتَه", "أتقنتِه")}",
            "جزاك الله خيراً يا $n، ${g("أنجزتَ", "أنجزتِ")} مهمة أخرى",
            "عمل متقن، ما شاء الله",
            "${g("أحسنتَ", "أحسنتِ")}! شُطبت من القائمة",
            "ممتاز، واحدة تلو الأخرى",
            "القائمة تخفّ، ${g("واصِل", "واصِلي")}",
            "تمّ بحمد الله",
        ))
    }

    fun doneArchiveLine(n: Int): String = if (english) when (n) {
        0 -> "Everything you finish gathers here"
        1 -> "1 task done"
        else -> "$n tasks done"
    } else when (n) {
        0 -> "كل ما تُنجزه يجتمع هنا"
        1 -> g("أنجزتَ مهمة واحدة، الحمد لله", "أنجزتِ مهمة واحدة، الحمد لله")
        2 -> g("أنجزتَ مهمتين، الحمد لله", "أنجزتِ مهمتين، الحمد لله")
        in 3..10 -> g("أنجزتَ $n مهام، ما شاء الله", "أنجزتِ $n مهام، ما شاء الله")
        else -> g("أنجزتَ $n مهمة، ما شاء الله تبارك الله", "أنجزتِ $n مهمة، ما شاء الله تبارك الله")
    }

    // ---------------- التحية ----------------

    /** التحية المكتوبة فوق الاسم. مع لقب: «صباح الخير أيها المهندس»، ودونه: «صباح الخير» */
    fun greeting(hour: Int, title: String = ""): String {
        if (english) {
            return when (hour) { in 4..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
        }
        val base = when (hour) { in 4..11 -> "صباح الخير"; in 12..16 -> "طاب يومك"; else -> "مساء الخير" }
        return if (title.isBlank()) base else "$base ${g("أيها", "أيتها")} $title"
    }

    /** المناسبة للعرض المكتوب بالفصحى أو بالإنجليزية */
    fun occasionText(millis: Long = System.currentTimeMillis()): String? {
        val h = hijri(millis)
        val dow = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.DAY_OF_WEEK)
        fun t(ar: String, en: String) = if (english) en else ar
        return when {
            h != null && h.month == 10 && h.day <= 3 -> t("عيد فطر مبارك", "Eid Mubarak")
            h != null && h.month == 12 && h.day in 10..13 -> t("عيد أضحى مبارك", "Eid Mubarak")
            h != null && h.month == 12 && h.day == 9 -> t("اليوم يوم عرفة", "Today is the Day of Arafah")
            h != null && h.month == 9 && h.day >= 21 -> t("العشر الأواخر من رمضان", "The last ten nights of Ramadan")
            h != null && h.month == 9 -> t("رمضان كريم", "Ramadan Kareem")
            h != null && h.month == 12 && h.day < 9 -> t("أيام العشر من ذي الحجة", "The first ten days of Dhul Hijjah")
            h != null && h.month == 1 && h.day == 1 -> t("كل عام وأنتم بخير", "Happy Hijri New Year")
            h != null && h.month == 1 && h.day == 10 -> t("اليوم عاشوراء", "Today is Ashura")
            dow == Calendar.FRIDAY -> t("جمعة مباركة", "Jumu'ah Mubarak")
            else -> null
        }
    }

    fun heroLine(remaining: Int): String = if (english) when {
        remaining <= 0 -> occasionText()?.let { "$it. All done for today" } ?: "All done for today"
        remaining == 1 -> "Just one left for today"
        else -> "$remaining left for today"
    } else when {
        remaining <= 0 -> occasionText()?.let { "$it، " + g("وقد أنجزتَ كل شيء لليوم", "وقد أنجزتِ كل شيء لليوم") } ?: g("الحمد لله، أنجزتَ كل شيء لليوم", "الحمد لله، أنجزتِ كل شيء لليوم")
        remaining == 1 -> g("وفّقك الله، بقيت لك مهمة واحدة", "وفّقكِ الله، بقيت لكِ مهمة واحدة")
        else -> g("وفّقك الله، بقي لك $remaining لليوم", "وفّقكِ الله، بقي لكِ $remaining لليوم")
    }

    /** تحية بتنقرا بالصوت */
    fun spokenGreeting(hour: Int, name: String): String {
        val n = if (name.isBlank()) "" else " يا $name"
        val base = when (hour) {
            in 4..11 -> Variety.pick("sp_greet_m", listOf("صباح الخير$n، صبّحك الله بالخير", "صباح النور$n، الله يجعل يومك موفّق", "صباح الخير$n، بسم الله منبلّش", "صباح الورد$n"))
            in 12..15 -> Variety.pick("sp_greet_n", listOf("الله يعطيك العافية$n", "أهلا وسهلا$n، الله يقوّيك", "أهلين$n، كيف ماشي يومك؟"))
            in 16..18 -> Variety.pick("sp_greet_e", listOf("مساء الخير$n، الله يعطيك العافية", "أهلين$n، الله يبارك بوقتك", "مسا الورد$n"))
            else -> Variety.pick("sp_greet_x", listOf("مساء الخير$n، الله يمسّيك بالخير", "مسا النور$n", "يسعد مساك$n"))
        }
        return fem(occasionRaw()?.let { "$base. $it" } ?: base)
    }

    fun spokenClosing(hour: Int, remaining: Int): String = fem(when {
        remaining == 0 && hour >= 19 -> "يومك كان منيح الحمدلله، ارتاح وتصبح على خير"
        remaining == 0 -> "استغل وقتك بشي بتحبه، الله يبارك فيك"
        hour >= 21 -> "إذا ما لحقت، بكرا يوم جديد بإذن الله. تصبح على خير"
        else -> Variety.pick("sp_close", listOf(
            "توكل على الله وانت قدها",
            "بسم الله، الله ييسّرلك أمورك",
            "اللهم لا سهل إلا ما جعلته سهلاً، الله يوفقك",
            "خطوة خطوة، والله معك",
            "ركّز عالأهم، والباقي بيمشي",
        ))
    })

    // ---------------- لغة الإشعارات: فصحى أو إنكليزي ----------------

    /** بيتعبّى من الملف الشخصي (ProfileStore). بالإنكليزي ما في قراءة صوتية */
    @Volatile var english: Boolean = false

    /** صيغة المذكر أو المؤنث (فصحى) */
    private fun g(m: String, f: String) = if (female) f else m

    /** كيف نناديه بالإشعار: الاسم، وإلا اللقب بالفصحى، وإلا "صديقي" */
    fun who(p: Profile): String {
        if (p.isTala) return if (english) "Tala" else "تالا"
        if (p.name.isNotBlank()) return p.name.trim()
        if (english) return "friend"
        val t = when (p.profession) {
            com.nazzemli.app.data.Profession.ENGINEER, com.nazzemli.app.data.Profession.DEVELOPER -> g("مهندس", "مهندسة")
            com.nazzemli.app.data.Profession.DOCTOR -> g("دكتور", "دكتورة")
            com.nazzemli.app.data.Profession.TEACHER, com.nazzemli.app.data.Profession.LAWYER,
            com.nazzemli.app.data.Profession.MANAGER -> g("أستاذ", "أستاذة")
            com.nazzemli.app.data.Profession.DESIGNER -> g("مبدع", "مبدعة")
            com.nazzemli.app.data.Profession.WORKER -> g("معلّم", "معلّمة")
            com.nazzemli.app.data.Profession.OTHER -> ""
        }
        return t.ifBlank { g("صديقي", "صديقتي") }
    }

    /** مدة بالكلمات: "ساعة"، "3 ساعات"، "يومين"... */
    private fun dur(minutes: Int): String = if (english) when {
        minutes < 60 -> "$minutes min"
        minutes < 24 * 60 -> (minutes / 60).let { if (it == 1) "1 hour" else "$it hours" }
        minutes < 7 * 24 * 60 -> (minutes / (24 * 60)).let { if (it == 1) "1 day" else "$it days" }
        else -> (minutes / (7 * 24 * 60)).let { if (it == 1) "1 week" else "$it weeks" }
    } else when {
        minutes < 60 -> if (minutes in 3..10) "$minutes دقائق" else "$minutes دقيقة"
        minutes < 24 * 60 -> when (val h = minutes / 60) { 1 -> "ساعة"; 2 -> "ساعتان"; in 3..10 -> "$h ساعات"; else -> "$h ساعة" }
        minutes < 7 * 24 * 60 -> when (val d = minutes / (24 * 60)) { 1 -> "يوم"; 2 -> "يومان"; else -> "$d أيام" }
        else -> when (val w = minutes / (7 * 24 * 60)) { 1 -> "أسبوع"; 2 -> "أسبوعان"; else -> "$w أسابيع" }
    }

    /** عدد المهام بالفصحى: مهمة واحدة، مهمتان، 3 مهام، 11 مهمة */
    private fun tasks(n: Int): String = if (english) (if (n == 1) "1 task" else "$n tasks") else when (n) {
        1 -> "مهمة واحدة"; 2 -> "مهمتان"; in 3..10 -> "$n مهام"; else -> "$n مهمة"
    }

    // ---------------- التنبيهات ----------------

    /**
     * عنوان التنبيه قبل التسليم: بيتغيّر حسب قديش باقي، ومو دايماً باسمه
     * لحتى ما يحس إنه نفس الإشعار كل مرة.
     */
    fun beforeDeadlineTitle(p: Profile, offsetMinutes: Int?): String {
        val n = who(p)
        val near = offsetMinutes != null && offsetMinutes <= 60
        val far = offsetMinutes != null && offsetMinutes >= 24 * 60
        val left = offsetMinutes?.let { dur(it) }
        val opts = if (english) when {
            left == null -> listOf("Deadline coming up", "Heads up, $n", "Due soon")
            near -> listOf("Only $left left", "$n, it's close: $left", "Last $left before the deadline", "Due in $left")
            far -> listOf("Early heads-up: $left left", "$n, $left to the deadline", "Keep it in mind: $left left", "Plenty of time, but $left left")
            else -> listOf("$n, $left to the deadline", "Due in $left", "Reminder: deadline in $left", "$left until it's due")
        } else when {
            left == null -> listOf("اقترب موعد التسليم", "تنبيه يا $n", "الموعد قريب")
            near -> listOf("بقي $left فقط على التسليم", "يا $n، اقترب الموعد: $left", "آخر $left قبل التسليم", "التسليم بعد $left")
            far -> listOf("تذكير مبكر: بقي $left", "يا $n، بقي $left على التسليم", "${g("ضعها", "ضعيها")} في بالك، بقي $left", "${g("لديك", "لديكِ")} وقت، لكن بقي $left")
            else -> listOf("يا $n، بقي $left على التسليم", "بقي $left على الموعد", "تذكير: التسليم بعد $left", "${g("ننبّهك", "ننبّهكِ")} قبل الموعد بـ $left")
        }
        return Variety.pick("t_before_${if (english) "en" else "ar"}_${offsetMinutes ?: 0}", opts)
    }

    fun beforeDeadlineBody(title: String): String = if (english) Variety.pick("b_before_en", listOf(
        "$title. You've got this!", "$title. Focus on it now and it's done", "$title. Need more time? Snooze it from here",
        "$title. A small step now saves stress later", title,
    )) else Variety.pick("b_before", listOf(
        "$title بإذن الله. وفّقك الله!",
        "$title بإذن الله. ${g("توكّل", "توكّلي")} على الله، ${g("أنت", "أنتِ")} ${g("قادر", "قادرة")} عليها",
        "$title. يسّر الله أمرك",
        "$title. اللهم لا سهل إلا ما جعلته سهلاً",
        "$title. ${g("ركّز", "ركّزي")} عليها الآن وستنتهي",
        "$title. إن ${g("احتجت", "احتجتِ")} وقتاً أطول، ${g("أجّلها", "أجّليها")} من هنا",
        "$title. خطوة صغيرة الآن تريحك لاحقاً",
    ))

    fun atTimeTitle(p: Profile): String = if (english) Variety.pick("t_at_en", listOf(
        "Reminder, ${who(p)}", "It's time", "Time for this one", "You asked me to remind you", "Quick reminder",
    )) else Variety.pick("t_at", listOf(
        "تذكير يا ${who(p)}", "حان وقتها", "هذا وقتها يا ${who(p)}", "${g("طلبتَ", "طلبتِ")} أن ${g("أذكّرك", "أذكّركِ")}", "تذكير سريع",
    ))

    fun atTimeBody(title: String): String = if (english) Variety.pick("b_at_en", listOf(title, title, "$title. Now or later?", "$title. Let's go"))
    else Variety.pick("b_at", listOf(title, title, "$title. ${g("أتنجزها", "أتنجزينها")} الآن أم لاحقاً؟", "$title. بسم الله"))

    fun overdueTitle(p: Profile): String = if (english) Variety.pick("t_over_en", listOf(
        "No worries, ${who(p)}", "Missed the deadline, but there's still time", "This one's running late", "Let's catch up on it",
    )) else Variety.pick("t_over", listOf(
        "لا بأس يا ${who(p)}", "فات الموعد، وما زال اللحاق ممكناً", "مهمة تأخرت قليلاً", "لنلحق بها معاً يا ${who(p)}",
    ))

    fun overdueBody(title: String): String = if (english) Variety.pick("b_over_en", listOf(
        "$title is past due. Let's get it done today", "$title is still waiting. Nothing's lost, keep going",
        "$title is a bit late. Finish it now or set a new date", "$title is still open. One at a time",
    )) else Variety.pick("b_over", listOf(
        "$title فات موعدها. يسّرها الله، لننجزها اليوم بإذن الله",
        "$title ما زالت تنتظرك. لم يفُت شيء، ${g("توكّل", "توكّلي")} على الله ${g("وتابع", "وتابعي")}",
        "$title تأخرت قليلاً. ${g("أنجزها", "أنجزيها")} الآن، أو ${g("حدّد", "حدّدي")} لها موعداً جديداً",
        "$title ما زالت مفتوحة. واحدة تلو الأخرى وتنتهي",
    ))

    fun morningTitle(p: Profile, hour: Int): String {
        val n = who(p)
        return if (english) when (hour) {
            in 4..11 -> Variety.pick("morning_title_en", listOf("Good morning, $n", "Morning, $n", "Rise and shine, $n"))
            in 12..16 -> "Good afternoon, $n"
            else -> "Good evening, $n"
        } else when (hour) {
            in 4..11 -> Variety.pick("morning_title", listOf("صباح الخير يا $n", "صباح النور يا $n", "صباح الورد يا $n", "أسعد الله صباحك يا $n"))
            in 12..16 -> "طاب يومك يا $n"
            else -> "مساء الخير يا $n"
        }
    }

    fun morningBody(count: Int): String {
        val base = if (english) when (count) {
            0 -> Variety.pick("morning_free_en", listOf("Nothing urgent today. Have a great day", "No deadlines today. Good time to sort your inbox", "A free day. Use it for something you enjoy"))
            else -> "You have ${tasks(count)} today. " + Variety.pick("morning_tail_en", listOf("Let's go", "You've got this", "Have a productive day"))
        } else when (count) {
            0 -> Variety.pick("morning_free", listOf(
                "${g("ليس لديك", "ليس لديكِ")} شيء عاجل اليوم. يوماً سعيداً بإذن الله",
                "يومك خالٍ من المهام العاجلة، ${g("استثمره", "استثمريه")} فيما ${g("تحب", "تحبين")}",
                "لا مواعيد اليوم. وقت مناسب لترتيب الوارد",
            ))
            else -> "${g("لديك", "لديكِ")} ${tasks(count)} اليوم. " + Variety.pick("morning_tail", listOf(
                "${g("توكّل", "توكّلي")} على الله", "لنبدأ", "${g("أنت", "أنتِ")} ${g("قادر", "قادرة")} عليها", "يسّر الله أمرك", "يوماً موفقاً",
            ))
        }
        val occ = if (english) null else occasionFusha()
        return occ?.let { "$it. $base" } ?: base
    }

    /** مناسبة اليوم بالفصحى للإشعارات */
    private fun occasionFusha(millis: Long = System.currentTimeMillis()): String? = when (occasionRaw(millis)) {
        null -> null
        "عيد فطر مبارك، تقبّل الله منا ومنكم" -> "عيد فطر مبارك، تقبّل الله منا ومنكم"
        "عيد أضحى مبارك، كل عام وانت بخير" -> "عيد أضحى مبارك، ${g("وكل عام وأنت بخير", "وكل عام وأنتِ بخير")}"
        "اليوم يوم عرفة، لا تنسى الدعاء" -> "اليوم يوم عرفة، ${g("لا تنسَ", "لا تنسي")} الدعاء"
        "العشر الأواخر من رمضان، الله يبلّغنا ليلة القدر" -> "العشر الأواخر من رمضان، بلّغنا الله ليلة القدر"
        "رمضان كريم، الله يتقبّل صيامك" -> "رمضان كريم، تقبّل الله صيامك"
        "أيام العشر من ذي الحجة، أحب الأيام لله" -> "العشر من ذي الحجة، أحب الأيام إلى الله"
        "كل عام وانت بخير بالسنة الهجرية الجديدة" -> "${g("كل عام وأنت بخير", "كل عام وأنتِ بخير")} بمناسبة العام الهجري الجديد"
        "اليوم عاشوراء، الله يتقبّل" -> "اليوم عاشوراء، تقبّل الله منا ومنكم"
        "جمعة مباركة" -> "جمعة مباركة"
        else -> null
    }

    // ---------------- نصوص الإشعارات الثابتة (أزرار وقنوات وتأكيد) ----------------

    fun unblockedToast(title: String) = if (english) "You can start now: ${title.take(40)}" else "أصبح بإمكانك البدء: ${title.take(40)}"
    val linkLoop get() = if (english) "These tasks already wait on each other" else "لا يمكن الربط: المهمتان تنتظران بعضهما"

    object N {
        val actDone get() = if (english) "Done" else "تمّ، الحمد لله"
        val actHour get() = if (english) "In 1 hour" else "بعد ساعة"
        val actTomorrow get() = if (english) "Tomorrow AM" else "غداً صباحاً"
        fun snoozedTo(time: String) = if (english) "OK, I'll remind you at $time" else "حسناً، ${g("سأذكّرك", "سأذكّركِ")} الساعة $time"
        fun tomorrowAt(time: String) = if (english) "OK, I'll remind you tomorrow at $time" else "حسناً، ${g("سأذكّرك", "سأذكّركِ")} غداً الساعة $time"
        val publicReminder get() = if (english) "Reminder from Nazzemli" else "تذكير من نظّملي"
        val publicOverdue get() = if (english) "A task is past due" else "مهمة فات موعدها"
        val overdueTag get() = if (english) "overdue" else "متأخرة"
        fun more(n: Int) = if (english) "+$n more" else "و$n غيرها"
        val chDeadline get() = if (english) "Deadlines" else "مواعيد التسليم"
        val chDeadlineDesc get() = if (english) "Before a deadline and when it's missed. Three-pulse vibration" else "تنبيهات قبل موعد التسليم وعند فواته. اهتزاز بثلاث نبضات"
        val chReminder get() = if (english) "Reminders" else "التذكيرات"
        val chReminderDesc get() = if (english) "Reminders at a set time. Double-tap vibration" else "تذكيرات في وقت محدد. اهتزاز بنقرتين"
        val chMorning get() = if (english) "Morning summary" else "ملخص الصباح"
        val chMorningDesc get() = if (english) "Morning message with today's tasks" else "رسالة الصباح مع قائمة مهام اليوم"
        val chNudge get() = if (english) "Check-ins" else "رسائل التشجيع"
        val chNudgeDesc get() = if (english) "A short note at noon, afternoon and evening with what's new" else "رسالة قصيرة ظهراً وعصراً ومساءً مع آخر المستجدات"
        val chConfirm get() = if (english) "Button confirmations" else "تأكيد الأزرار"
        val chConfirmDesc get() = if (english) "A quiet note after you tap Done or Snooze" else "رسالة صامتة بعد الضغط على تمّ أو التأجيل"
    }

    // ---------------- رسائل التشجيع (الضهر، العصر، العشا) ----------------

    enum class Slot(val label: String, val defaultHour: Int, val defaultMinute: Int) {
        NOON("الظهر", 13, 0), ASR("العصر", 16, 0), ISHA("العشاء", 20, 0)
    }

    data class Nudge(val title: String, val body: String)

    /**
     * رسالة حسب الوقت وحسب شو عنده: إذا في شي جديد أو متأخر منذكّره بلطف،
     * وإذا كل شي تمام منبعتله تشجيع بس.
     */
    fun nudge(p: Profile, slot: Slot, openToday: Int, overdue: Int, doneToday: Int, newToday: Int, nextTitle: String?): Nudge =
        if (english) nudgeEn(p, slot, openToday, overdue, doneToday, newToday, nextTitle)
        else nudgeAr(p, slot, openToday, overdue, doneToday, newToday, nextTitle)

    private fun nudgeAr(p: Profile, slot: Slot, openToday: Int, overdue: Int, doneToday: Int, newToday: Int, nextTitle: String?): Nudge {
        val n = who(p)
        val title = when (slot) {
            Slot.NOON -> Variety.pick("n_t_noon", listOf("يعطيك العافية يا $n", "منتصف النهار يا $n", "استراحة الظهر يا $n", "كيف يسير يومك؟", "وقفة قصيرة في منتصف النهار"))
            Slot.ASR -> Variety.pick("n_t_asr", listOf("حلّ العصر يا $n", "قوّاك الله يا $n", "همّة قليلة يا $n", "الدفعة الأخيرة لليوم", "كيف الحال حتى الآن؟"))
            Slot.ISHA -> Variety.pick("n_t_isha", listOf("مساء الخير يا $n", "نهاية اليوم يا $n", "أمسيتَ بخير يا $n".let { if (female) "أمسيتِ بخير يا $n" else it }, "حصيلة اليوم", "مساء الورد يا $n"))
        }
        val parts = mutableListOf<String>()
        if (slot == Slot.NOON) occasionFusha()?.let { parts += it }
        if (doneToday > 0) parts += "${g("أنجزتَ", "أنجزتِ")} ${tasks(doneToday)} اليوم، " + if (doneToday == 1) "الحمد لله" else "ما شاء الله"
        if (newToday > 0) parts += if (newToday == 1) "أُضيفت مهمة جديدة اليوم" else "أُضيفت ${tasks(newToday)} جديدة اليوم"
        if (overdue > 0) parts += if (overdue == 1) "هناك مهمة فات موعدها، يسّرها الله" else "هناك ${tasks(overdue)} فات موعدها، خطوة خطوة"
        if (openToday > 0) parts += "${g("بقي لك", "بقي لكِ")} ${tasks(openToday)} اليوم" + (nextTitle?.let { ": $it" } ?: "")
        val busy = openToday + overdue > 0
        parts += when (slot) {
            Slot.NOON -> if (busy) Variety.pick("n_b_noon_busy", listOf("${g("توكّل", "توكّلي")} على الله ${g("وتابع", "وتابعي")}", "${g("ركّز", "ركّزي")} على الأهم ${g("وتابع", "وتابعي")}", "واحدة تلو الأخرى وتنتهي")) else Variety.pick("n_b_noon", listOf(
                "${g("خذ", "خذي")} نفساً، ${g("صلِّ", "صلّي")} الظهر ${g("واسترح", "واستريحي")} قليلاً",
                "${g("ركّز", "ركّزي")} على المهم ${g("واترك", "واتركي")} الباقي لاحقاً",
                "اللهم بارك لنا في أوقاتنا",
                "مضى نصف النهار على خير، ${g("واصل", "واصلي")} بالهمّة نفسها",
            ))
            Slot.ASR -> if (busy) Variety.pick("n_b_asr_busy", listOf("بقي القليل، يسّر الله لك", "دفعة أخيرة وتنتهي", "شيئاً فشيئاً، ${g("أنت", "أنتِ")} ${g("قادر", "قادرة")} عليها")) else Variety.pick("n_b_asr", listOf(
                "والعصر، الوقت نعمة ${g("وأنت تستثمره", "وأنتِ تستثمرينه")} جيداً",
                "عملك يسير على ما يرام، بارك الله فيك",
                "${g("استغفر", "استغفري")} الله ${g("وأكمل", "وأكملي")} يومك بخير",
                "يوم منظّم، ${g("أحسنت", "أحسنتِ")}",
            ))
            Slot.ISHA -> if (busy) Variety.pick("n_b_isha_busy", listOf("إن لم ${g("تلحق", "تلحقي")}، فغداً يوم جديد بإذن الله", "نكمل ما تبقّى غداً، ${g("استرح", "استريحي")}", "${g("اترك", "اتركي")} الباقي للغد ${g("واسترح", "واستريحي")} قليلاً")) else Variety.pick("n_b_isha", listOf(
                "كان يومك مباركاً، ${g("استرح", "استريحي")} وتصبح على خير".let { if (female) "كان يومك مباركاً، استريحي وتصبحين على خير" else it },
                "${g("لا تنسَ", "لا تنسي")} أذكار المساء، حفظك الله",
                "الحمد لله على يوم انقضى بخير",
                "يوم مثمر، ${g("استرح", "استريحي")} جيداً",
            ))
        }
        return Nudge(title, parts.joinToString(". "))
    }

    private fun nudgeEn(p: Profile, slot: Slot, openToday: Int, overdue: Int, doneToday: Int, newToday: Int, nextTitle: String?): Nudge {
        val n = who(p)
        val title = when (slot) {
            Slot.NOON -> Variety.pick("n_t_noon_en", listOf("Midday check-in, $n", "How's your day going?", "Halfway through the day", "Quick break, $n"))
            Slot.ASR -> Variety.pick("n_t_asr_en", listOf("Afternoon, $n", "Final push for today", "How's it going so far?", "Keep it up, $n"))
            Slot.ISHA -> Variety.pick("n_t_isha_en", listOf("Good evening, $n", "End of the day, $n", "Today's wrap-up", "Evening, $n"))
        }
        val parts = mutableListOf<String>()
        if (doneToday > 0) parts += "You finished ${tasks(doneToday)} today"
        if (newToday > 0) parts += if (newToday == 1) "1 new task was added today" else "$newToday new tasks were added today"
        if (overdue > 0) parts += if (overdue == 1) "1 task is past due" else "${tasks(overdue)} are past due"
        if (openToday > 0) parts += "${tasks(openToday)} left for today" + (nextTitle?.let { ": $it" } ?: "")
        val busy = openToday + overdue > 0
        parts += when (slot) {
            Slot.NOON -> if (busy) Variety.pick("n_b_noon_busy_en", listOf("Keep going", "Focus on what matters most", "One at a time")) else Variety.pick("n_b_noon_en", listOf("Take a breath and rest a bit", "Focus on what matters, leave the rest for later", "Half the day done well, keep it up"))
            Slot.ASR -> if (busy) Variety.pick("n_b_asr_busy_en", listOf("Almost there", "One last push", "Step by step, you've got this")) else Variety.pick("n_b_asr_en", listOf("You're using your time well", "Your work is on track", "An organized day, well done"))
            Slot.ISHA -> if (busy) Variety.pick("n_b_isha_busy_en", listOf("Didn't make it? Tomorrow is a new day", "We'll pick up the rest tomorrow, get some rest", "Leave the rest for tomorrow")) else Variety.pick("n_b_isha_en", listOf("A good day. Rest well", "A productive day, good night", "Everything's done. Enjoy your evening"))
        }
        return Nudge(title, parts.joinToString(". "))
    }
}
