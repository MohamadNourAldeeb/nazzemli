package com.nazzemli.desktop.util

import java.util.Calendar

/**
 * بيفهم الكلام الطبيعي (عربي فصحى ولهجة شامية) اللي جاي من الإدخال الصوتي:
 *   "ذكرني بكرا الساعة خمسة المسا اتصل بسامر بخصوص الفاتورة، ضروري"
 *   "عندي فكرة لمشروع المتجر نعمل خصم للطلاب"
 *   "في مشكلة بزر الدفع ما عم يشتغل لازم تنحل قبل الخميس الجاي"
 *
 * بيطلّع: العنوان النظيف، النوع، الأولوية، الديدلاين، التنبيهات، المشروع والشخص.
 * كله على الجهاز، بدون إنترنت.
 */
object SmartParser {

    enum class Kind { IDEA, TASK, BUG, FOLLOW_UP }
    enum class Prio { NORMAL, HIGH, URGENT }

    sealed interface Alert {
        data class Before(val minutes: Int) : Alert
        data class At(val millis: Long) : Alert
    }

    data class Result(
        val title: String,
        val kind: Kind?,
        val priority: Prio,
        val deadline: Long?,
        val alerts: List<Alert>,
        val projectName: String?,
        val projectIsNew: Boolean,
        val personName: String?,
        val isReminder: Boolean,
    ) {
        /** نص بصيغة الكتابة السريعة (#مشروع @شخص !) لحتى يكمل عليه QuickParser */
        fun toQuickText(): String = buildString {
            append(title)
            projectName?.let { append(" #").append(it.trim().replace(Regex("\\s+"), "_")) }
            personName?.let { append(" @").append(it.trim().replace(Regex("\\s+"), "_")) }
            when (priority) {
                Prio.URGENT -> append(" !!")
                Prio.HIGH -> append(" !")
                Prio.NORMAL -> {}
            }
        }.trim()
    }

    // ---------------- التطبيع ----------------

    private val diacritics = Regex("[\\u064B-\\u0652\\u0670\\u0640]")

    fun norm(s: String): String {
        val sb = StringBuilder()
        for (ch in diacritics.replace(s, "")) {
            sb.append(
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'ؤ' -> 'و'
                    'ئ' -> 'ي'
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    else -> ch
                },
            )
        }
        return sb.toString().lowercase()
    }

    private val punct = Regex("^[\\p{P}\\p{S}&&[^:#@!]]+|[\\p{P}\\p{S}&&[^:#@!]]+$")

    private class Tok(val orig: String, val n: String) {
        var used = false
    }

    /** بيشيل البادئات اللاصقة: و، ع/عال، بال، لل، فال */
    private fun core(t: String): String {
        var s = t
        if (s.length > 3 && s.startsWith("و") && !s.startsWith("وحد") && !s.startsWith("واحد")) s = s.substring(1)
        return when {
            s.startsWith("عال") && s.length > 4 -> "ال" + s.substring(3)
            s.startsWith("بال") && s.length > 4 -> "ال" + s.substring(3)
            s.startsWith("لل") && s.length > 3 -> "ال" + s.substring(2)
            s.startsWith("فال") && s.length > 4 -> "ال" + s.substring(3)
            else -> s
        }
    }

    private fun bare(t: String): String { val c = core(t); return if (c.startsWith("ال") && c.length > 3) c.substring(2) else c }

    // ---------------- الأرقام ----------------

    private val numWords: Map<String, Int> = buildMap {
        fun put(v: Int, vararg ws: String) = ws.forEach { put(it, v) }
        put(1, "واحد", "وحده", "احد")
        put(2, "اثنين", "اتنين", "تنين", "ثنتين", "تنتين", "اثنان", "اثنتين")
        put(3, "ثلاثه", "تلاته", "ثلاث", "تلات", "تلاتي")
        put(4, "اربعه", "اربع")
        put(5, "خمسه", "خمس")
        put(6, "سته", "ست", "ستي")
        put(7, "سبعه", "سبع")
        put(8, "ثمانيه", "تمانيه", "ثمان", "تمان", "ثماني", "تماني", "تمنه")
        put(9, "تسعه", "تسع")
        put(10, "عشره", "عشر")
        put(11, "احدعش", "حدعش", "احدعشر", "حداعش")
        put(12, "اثنعش", "اطنعش", "طنعش", "اتنعش", "اثناعشر", "اتناعش")
        put(13, "تلتعش", "ثلتعش", "تلطعش")
        put(14, "اربعتعش", "اربعطعش")
        put(15, "خمستعش", "خمسطعش", "ربعتعش")
        put(16, "ستعش", "سطعش")
        put(17, "سبعتعش", "سبعطعش")
        put(18, "تمنتعش", "تمنطعش")
        put(19, "تسعتعش", "تسعطعش")
        put(20, "عشرين")
        put(30, "تلاتين", "ثلاثين")
        put(40, "اربعين")
        put(50, "خمسين")
    }

    /** بيرجع (القيمة، عدد الكلمات) لرقم مكتوب أو محكي */
    private fun number(toks: List<Tok>, i: Int): Pair<Int, Int>? {
        if (i !in toks.indices || toks[i].used) return null
        val t = toks[i].n
        t.toIntOrNull()?.let { return it to 1 }
        val b = bare(t)
        b.toIntOrNull()?.let { return it to 1 }
        var v = numWords[b] ?: numWords[t] ?: return null
        var used = 1
        // "خمسة وعشرين"، "احدى عشر"، "ثلاثة عشر"
        if (v < 10 && i + 1 < toks.size) {
            val nx = toks[i + 1].n
            if (nx == "عشر" || nx == "عشره") { v += 10; used = 2 }
            else if (nx.startsWith("و")) numWords[nx.substring(1)]?.let { if (it >= 20) { v += it; used = 2 } }
        }
        return v to used
    }

    // ---------------- الكلمات ----------------

    private val reminderVerbs = setOf("ذكرني", "ذكريني", "ذكرلي", "فكرني", "نبهني", "نبهيني", "ذكرنى", "صحيني", "نبهلي", "ذكرنا")
    private val leadingFillers = setOf(
        "سجل", "سجلي", "سجللي", "سجلّي", "اكتب", "اكتبلي", "اكتبي", "ضيف", "ضيفلي", "ضيفي", "زيد", "حط", "حطلي", "حطي",
        "طيب", "اوكي", "اوك", "يعني", "امم", "ام", "اه", "ايه", "هيك", "لو", "سمحت", "فضلك", "من", "يا", "نظملي",
        "انو", "انه", "اني", "انك", "انا", "عندي", "عندنا", "في", "فيه", "بدي", "بدنا", "لازم",
        "جديد", "جديده", "مهمه", "فكره", "ملاحظه", "نوت", "تذكير", "اقتراح", "خطا", "غلط", "بغ", "باغ", "مشكله",
    )
    private val connectors = setOf(
        "و", "ع", "على", "عل", "في", "ب", "بـ", "يوم", "الساعه", "ساعه", "من", "الى", "ل", "لـ", "ال",
        "بتاريخ", "تاريخ", "خلال", "حوالي", "تقريبا", "وقت", "بوقت", "لحد", "حد", "قبل", "بعد", "مع", "تبع", "ان", "انو",
    )

    private val weekdays: Map<String, Int> = buildMap {
        fun put(d: Int, vararg ws: String) = ws.forEach { put(it, d) }
        put(Calendar.SUNDAY, "الاحد", "الحد")
        put(Calendar.MONDAY, "الاثنين", "الاتنين", "التنين", "الاثنان")
        put(Calendar.TUESDAY, "الثلاثاء", "الثلاثا", "التلاتا", "التلات", "الثلاث", "التلاتاء")
        put(Calendar.WEDNESDAY, "الاربعاء", "الاربعا", "الاربع", "الربوع")
        put(Calendar.THURSDAY, "الخميس")
        put(Calendar.FRIDAY, "الجمعه")
        put(Calendar.SATURDAY, "السبت")
    }

    private val months: Map<String, Int> = buildMap {
        fun put(m: Int, vararg ws: String) = ws.forEach { put(it, m) }
        put(Calendar.FEBRUARY, "شباط", "فبراير", "فبرير")
        put(Calendar.MARCH, "اذار", "مارس")
        put(Calendar.APRIL, "نيسان", "ابريل", "افريل")
        put(Calendar.MAY, "ايار", "مايو", "ماي")
        put(Calendar.JUNE, "حزيران", "يونيو", "يونيه")
        put(Calendar.JULY, "تموز", "يوليو", "يوليه")
        put(Calendar.AUGUST, "اب", "اغسطس", "اغسطوس")
        put(Calendar.SEPTEMBER, "ايلول", "سبتمبر")
        put(Calendar.JANUARY, "يناير")
        put(Calendar.OCTOBER, "اكتوبر")
        put(Calendar.NOVEMBER, "نوفمبر")
        put(Calendar.DECEMBER, "ديسمبر")
    }

    private val nextWords = setOf("الجاي", "الجايه", "القادم", "القادمه", "الجايي", "الماشي", "الجاييه", "الي", "اللي")

    private enum class Period { MORNING, NOON, AFTERNOON, EVENING, NIGHT }

    private fun periodOf(t: String): Period? = when (core(t)) {
        "الصبح", "الصباح", "صباحا", "صبحا", "الصبحيه", "صبح", "بكير", "الفجر" -> Period.MORNING
        "الضهر", "الظهر", "ظهرا", "ضهرا", "الضهريه", "الظهيره" -> Period.NOON
        "العصر", "عصرا", "العصريه" -> Period.AFTERNOON
        "المسا", "المساء", "مساء", "مسا", "مساءا", "العشيه", "عشيه", "المغرب" -> Period.EVENING
        "الليل", "ليلا", "الليله", "ليل" -> Period.NIGHT
        else -> null
    }

    // ---------------- التحليل ----------------

    fun parse(
        raw: String,
        projectNames: List<String> = emptyList(),
        personNames: List<String> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): Result {
        val toks = raw.replace("،", " ، ").replace(",", " , ").replace("؟", " ").replace("?", " ").replace(".", " . ")
            .split(Regex("\\s+")).filter { it.isNotBlank() }
            .map { w -> val clean = punct.replace(w, ""); Tok(w, norm(clean.ifEmpty { w })) }
            .toMutableList()
        fun isPunct(t: Tok) = t.orig.all { !it.isLetterOrDigit() }
        fun mark(from: Int, count: Int) { for (k in from until (from + count).coerceAtMost(toks.size)) toks[k].used = true }
        fun n(i: Int) = if (i in toks.indices && !toks[i].used) toks[i].n else ""
        fun c(i: Int) = core(n(i))

        // ---- التذكير ----
        var isReminder = false
        toks.forEachIndexed { i, t ->
            val b = t.n.removePrefix("و")
            if (b in reminderVerbs || b.startsWith("ذكرني") || b.startsWith("نبهني")) {
                isReminder = true; t.used = true
                // "ذكرني إنو / إني / بـ"
                if (n(i + 1) in setOf("انو", "اني", "انه", "انا", "ب", "بـ", "ان")) toks[i + 1].used = true
            }
        }

        // ---- الأولوية ----
        var prio = Prio.NORMAL
        val negators = setOf("مو", "مش", "ما", "مانو", "مانه", "مانا", "غير", "بلا", "مافي", "مني")
        for (i in toks.indices) {
            val b = bare(n(i))
            val t = n(i)
            val urgent = b in setOf("عاجل", "عاجله", "مستعجل", "مستعجله", "طارئ", "طارئه", "فورا", "حالا", "ضروريجدا") ||
                t in setOf("فورا", "حالا", "هلق هلق")
            val high = b in setOf("ضروري", "ضروريه", "مهم", "هامه", "هام") || (b == "اولويه")
            if (!urgent && !high) {
                if (t == "رواق" || t == "عالرواق" || t == "برواق") { // "ع رواق" = مو مستعجل
                    toks[i].used = true; if (n(i - 1) in setOf("ع", "على", "عل")) toks[i - 1].used = true
                }
                continue
            }
            if (i > 0 && toks[i - 1].n in negators) { toks[i - 1].used = true; toks[i].used = true; continue }
            var level = if (urgent) Prio.URGENT else Prio.HIGH
            var span = 1
            var start = i
            // "كتير مهم"، "مهم كتير"، "ضروري جدا"، "أولوية عالية / قصوى"
            val boosters = setOf("كتير", "كثير", "جدا", "كتيير", "اكتر", "للغايه", "قصوى", "قصوي", "كبيره", "عاليه")
            if (n(i + 1) in boosters) { level = if (n(i + 1) == "عاليه") Prio.HIGH else Prio.URGENT; span = 2 }
            else if (i > 0 && toks[i - 1].n in boosters && !toks[i - 1].used) { level = Prio.URGENT; start = i - 1; span = 2 }
            if (b == "اولويه" && span == 1) { if (n(i + 1).isEmpty() || n(i + 1) !in boosters) { continue } }
            if (level.ordinal > prio.ordinal) prio = level
            mark(start, span)
            if (start > 0 && toks[start - 1].n in setOf("و", "بس", "كمان", "شي", "هاد", "هي", "هاي", "هالشي")) toks[start - 1].used = true
        }

        // ---- التاريخ والوقت ----
        val nowCal = Calendar.getInstance().apply { timeInMillis = now }
        var dayStart: Long? = null      // بداية اليوم المقصود
        var hour: Int? = null
        var minute = 0
        var period: Period? = null
        var exactAt: Long? = null       // "بعد ساعتين" = وقت دقيق
        val alerts = mutableListOf<Alert>()

        fun startOf(cal: Calendar): Long = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        fun addDays(d: Int): Long = startOf((nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, d) })

        /** مدة: "ساعة"، "ساعتين"، "3 ساعات"، "نص ساعة"، "ربع ساعة"، "ساعة ونص"، "يومين"، "أسبوع" */
        fun duration(i: Int): Pair<Int, Int>? { // (دقايق، عدد الكلمات)
            var j = i
            var qty = 1.0
            var explicit = false
            when (bare(n(j)).removePrefix("ب")) {
                "نص", "نصف" -> { qty = 0.5; j++; explicit = true }
                "ربع" -> { qty = 0.25; j++; explicit = true }
                "تلت", "ثلث" -> { qty = 1.0 / 3; j++; explicit = true }
                "كم", "كام", "شي", "شوي" -> { qty = 2.0; j++; explicit = true }
                else -> number(toks, j)?.let { (v, u) -> qty = v.toDouble(); j += u; explicit = true }
            }
            val unitTok = n(j).removePrefix("ب").let { if (it.startsWith("ال")) it.substring(2) else it }
            val perUnit = when (unitTok) {
                "دقيقه", "دقايق", "دقائق", "دقيقة", "دقيقا", "دقيقتين" -> 1
                "ساعه", "ساعات", "ساعتين", "ساعا" -> 60
                "يوم", "ايام", "يومين", "نهار" -> 1440
                "اسبوع", "اسابيع", "اسبوعين", "جمعه", "جمع", "جمعتين" -> 10080
                "شهر", "شهور", "اشهر", "شهرين" -> 43200
                else -> return null
            }
            if (unitTok.endsWith("تين") || unitTok.endsWith("ين") && unitTok in setOf("يومين", "شهرين", "اسبوعين")) {
                if (!explicit) qty = 2.0
            }
            var minutes = qty * perUnit
            var used = j - i + 1
            // "ساعة ونص"، "ساعتين وربع"
            when (n(j + 1)) {
                "ونص", "ونصف" -> { minutes += perUnit / 2.0; used++ }
                "وربع" -> { minutes += perUnit / 4.0; used++ }
            }
            return minutes.toInt() to used
        }

        // "قبل ساعة"، "قبلها بيوم"، "قبل الموعد بنص ساعة" -> تنبيه
        run {
            var i = 0
            while (i < toks.size) {
                val t = n(i)
                if (t == "قبل" || t == "قبلها" || t == "قبله" || t == "وقبل" || t == "وقبلها") {
                    var j = i + 1
                    if (n(j) in setOf("الموعد", "الديدلاين", "الوقت", "بشي", "ب", "بـ", "فيه", "فيها", "منه", "منها")) j++
                    if (n(j) in setOf("ب", "بـ", "بشي")) j++
                    val d = duration(j)
                    if (d != null) {
                        alerts += Alert.Before(d.first)
                        mark(i, j - i + d.second)
                        i = j + d.second
                        continue
                    }
                }
                i++
            }
        }

        // كلمات الأيام
        for (i in toks.indices) {
            if (toks[i].used) continue
            val t = n(i)
            val k = c(i)
            when {
                // بعد بكرا
                t == "بعد" && core(n(i + 1)) in setOf("بكرا", "بكره", "بكرى", "غدا", "بكرة") -> { dayStart = addDays(2); mark(i, 2) }
                k in setOf("بكرا", "بكره", "بكرى", "غدا", "غدوه", "بكرة") -> { dayStart = addDays(1); mark(i, 1) }
                k == "اليوم" && bare(n(i + 1)) !in weekdays.keys.map { it.removePrefix("ال") } && core(n(i + 1)) !in weekdays -> {
                    dayStart = addDays(0); mark(i, 1)
                }
                k == "الليله" || t == "هالليله" -> { dayStart = dayStart ?: addDays(0); period = Period.NIGHT; mark(i, 1) }
                t == "هالمسا" || t == "هالمساء" -> { dayStart = dayStart ?: addDays(0); period = Period.EVENING; mark(i, 1) }
                t == "هالصبح" -> { dayStart = dayStart ?: addDays(0); period = Period.MORNING; mark(i, 1) }
                // الأسبوع الجاي / الشهر الجاي
                k in setOf("الاسبوع", "الجمعه") && n(i + 1) in nextWords && k == "الاسبوع" -> { dayStart = addDays(7); mark(i, 2) }
                k == "الشهر" && n(i + 1) in nextWords -> {
                    dayStart = startOf((nowCal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }); mark(i, 2)
                }
                (t == "اخر" || t == "آخر") && core(n(i + 1)) in setOf("الاسبوع", "الجمعه") -> {
                    val d = (Calendar.THURSDAY - nowCal.get(Calendar.DAY_OF_WEEK) + 7) % 7
                    dayStart = addDays(d); mark(i, 2)
                }
                (t == "اخر" || t == "آخر") && core(n(i + 1)) == "الشهر" -> {
                    dayStart = startOf((nowCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) })
                    mark(i, 2)
                }
                t == "اول" && core(n(i + 1)) == "الشهر" -> {
                    dayStart = startOf((nowCal.clone() as Calendar).apply { add(Calendar.MONTH, 1); set(Calendar.DAY_OF_MONTH, 1) })
                    mark(i, 2); if (n(i + 2) in nextWords) mark(i + 2, 1)
                }
                t == "اول" && core(n(i + 1)) == "الاسبوع" && n(i + 2) in nextWords -> {
                    val d = (Calendar.SUNDAY - nowCal.get(Calendar.DAY_OF_WEEK) + 7) % 7
                    dayStart = addDays(if (d == 0) 7 else d); mark(i, 3)
                }
            }
        }

        // أيام الأسبوع: "الخميس"، "يوم الخميس"، "الخميس الجاي"، "هالخميس"، "الخميس بعد الجاي"
        for (i in toks.indices) {
            if (toks[i].used) continue
            var k = c(i)
            var thisWeek = false
            if (n(i).startsWith("هال")) { k = "ال" + n(i).substring(3); thisWeek = true }
            val afterYom = i > 0 && core(toks[i - 1].n) in setOf("يوم", "اليوم", "ليوم", "بيوم", "عيوم")
            var wd = weekdays[k] ?: if (afterYom) weekdays["ال$k"] else null
            if (wd == null) continue
            // "الجمعه" بعد رقم أو "بعد" = أسبوع، مو يوم الجمعة
            if (k == "الجمعه" && i > 0 && (toks[i - 1].n == "بعد" || number(toks, i - 1) != null)) continue
            var d = (wd - nowCal.get(Calendar.DAY_OF_WEEK) + 7) % 7
            if (d == 0) d = 7
            var span = 1
            if (n(i + 1) in nextWords) {
                span++
                if (n(i + 2) == "بعد" || n(i + 1) == "بعد") { }
            } else if (n(i + 1) == "بعد" && n(i + 2) in nextWords) { d += 7; span = 3 }
            if (thisWeek && d == 7) d = 0
            dayStart = addDays(d)
            mark(i, span)
            if (afterYom) toks[i - 1].used = true
        }

        // تاريخ صريح: "15 الشهر"، "15 كانون الأول"، "يوم 15"، "15/12"، "15 شهر 12"
        for (i in toks.indices) {
            if (toks[i].used) continue
            val t = n(i)
            Regex("^(\\d{1,2})[/\\-](\\d{1,2})(?:[/\\-](\\d{2,4}))?$").find(t)?.let { m ->
                val d = m.groupValues[1].toInt(); val mo = m.groupValues[2].toInt() - 1
                if (d in 1..31 && mo in 0..11) {
                    dayStart = dateOf(nowCal, d, mo, m.groupValues[3].toIntOrNull()); mark(i, 1)
                }
            }
            if (toks[i].used) continue
            val num = number(toks, i) ?: continue
            val (d, u) = num
            if (d !in 1..31) continue
            var j = i + u
            if (n(j) == "من" || n(j) == "بـ" || n(j) == "ب") j++
            val k = c(j)
            var month: Int? = null
            var used = 0
            when {
                k == "الشهر" && number(toks, j + 1) == null -> { month = nowCal.get(Calendar.MONTH); used = j - i + 1 }
                k == "شهر" || k == "الشهر" -> number(toks, j + 1)?.let { (mo, u2) -> if (mo in 1..12) { month = mo - 1; used = j - i + 1 + u2 } }
                k == "كانون" || k == "تشرين" -> {
                    val second = bare(n(j + 1))
                    val isFirst = second in setOf("اول", "الاول", "الاولاني")
                    val isSecond = second in setOf("ثاني", "الثاني", "التاني", "تاني")
                    if (isFirst || isSecond) {
                        month = if (k == "كانون") (if (isFirst) Calendar.DECEMBER else Calendar.JANUARY) else (if (isFirst) Calendar.OCTOBER else Calendar.NOVEMBER)
                        used = j - i + 2
                    }
                }
                months.containsKey(k) || months.containsKey(bare(n(j))) -> { month = months[k] ?: months[bare(n(j))]; used = j - i + 1 }
            }
            val mo = month ?: run {
                // "يوم 15" / "بـ 15"
                if (i > 0 && core(toks[i - 1].n) in setOf("يوم", "بيوم", "تاريخ", "بتاريخ") && hour == null &&
                    c(i + u) != "الساعه" && duration(i) == null
                ) {
                    toks[i - 1].used = true
                    used = u
                    val cur = nowCal.get(Calendar.MONTH)
                    if (d < nowCal.get(Calendar.DAY_OF_MONTH)) (cur + 1) % 12 else cur
                } else null
            } ?: continue
            var year: Int? = null
            number(toks, i + used)?.let { (y, u3) -> if (y > 2000) { year = y; used += u3 } }
            dayStart = dateOf(nowCal, d, mo, year)
            mark(i, used)
        }

        // "بعد ساعتين"، "بعد ربع ساعة"، "بعد 3 أيام"، "كمان ساعة"، "خلال يومين"
        for (i in toks.indices) {
            if (toks[i].used) continue
            val t = n(i)
            if (t !in setOf("بعد", "كمان", "خلال", "وبعد", "عقب")) continue
            val d = duration(i + 1) ?: continue
            if (d.first >= 1440) {
                dayStart = addDays(d.first / 1440)
            } else {
                exactAt = now + d.first * Format.MINUTE
            }
            mark(i, 1 + d.second)
        }

        // الوقت: "الساعة 5"، "عالساعة خمسة ونص"، "5:30"، "الساعة 4 إلا ربع"، "ع 7 المسا"
        for (i in toks.indices) {
            if (toks[i].used) continue
            val t = n(i)
            val k = c(i)
            Regex("^(\\d{1,2})[:٫.](\\d{2})$").find(t)?.let { m ->
                val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
                if (h in 0..23 && mi in 0..59) { hour = h; minute = mi; mark(i, 1); if (i > 0 && core(toks[i - 1].n) == "الساعه") toks[i - 1].used = true }
            }
            if (toks[i].used) continue
            val isClockWord = k == "الساعه" || t == "ساعه" && i > 0 && core(toks[i - 1].n) in setOf("ع", "على", "عل")
            var j: Int
            var startIdx = i
            if (isClockWord) {
                j = i + 1
            } else if (t in setOf("ع", "على", "عل") && number(toks, i + 1)?.first?.let { it in 1..12 } == true &&
                (periodOf(n(i + 1 + number(toks, i + 1)!!.second)) != null || n(i + 1 + number(toks, i + 1)!!.second) in setOf("ونص", "وربع", "الا", "إلا") || dayStart != null)
            ) {
                j = i + 1
            } else if (k.startsWith("ال") && numWords[k.substring(2)]?.let { it in 1..12 } == true &&
                (t.startsWith("عال") || t.startsWith("بال")) // "عالخمسة"، "بالتلاتة"
            ) {
                hour = numWords[k.substring(2)]; j = i + 1; startIdx = i
                toks[i].used = true
                minuteSuffix(toks, j)?.let { (mi, u, hAdj) -> minute = mi; hour = hour!! + hAdj; mark(j, u); j += u }
                continue
            } else continue
            val num = number(toks, j) ?: continue
            if (num.first !in 0..23) continue
            hour = num.first
            var end = j + num.second
            minuteSuffix(toks, end)?.let { (mi, u, hAdj) -> minute = mi; hour = hour!! + hAdj; end += u }
            mark(startIdx, end - startIdx)
            if (startIdx > 0 && core(toks[startIdx - 1].n) in setOf("ع", "على", "عل", "ب", "بـ")) toks[startIdx - 1].used = true
        }

        // فترة اليوم: "الصبح"، "المسا"، "بالليل"، "بعد الضهر"
        for (i in toks.indices) {
            if (toks[i].used) continue
            if (n(i) == "بعد" && periodOf(n(i + 1)) == Period.NOON) { period = Period.AFTERNOON; mark(i, 2); continue }
            if (n(i) == "نص" && core(n(i + 1)) == "الليل") { hour = 0; minute = 0; period = null; dayStart = (dayStart ?: addDays(0)) + Format.DAY; mark(i, 2); continue }
            val p = periodOf(n(i)) ?: continue
            period = p; mark(i, 1)
            if (i > 0 && toks[i - 1].n in setOf("ب", "بـ", "ع", "على", "في", "وقت")) toks[i - 1].used = true
        }

        // ---- تركيب الديدلاين ----
        var deadline: Long? = null
        if (exactAt != null) {
            deadline = (exactAt!! / Format.MINUTE) * Format.MINUTE
        } else if (dayStart != null || hour != null || period != null) {
            var h = hour
            if (h != null && h < 12) {
                h = when (period) {
                    Period.MORNING -> h
                    Period.NOON -> if (h in 1..5) h + 12 else h
                    Period.AFTERNOON, Period.EVENING -> h + 12
                    Period.NIGHT -> if (h in 6..11) h + 12 else if (h == 12) 0 else h // "2 بالليل" = 2 الفجر
                    null -> if (h in 1..6) h + 12 else h
                }
            } else if (h == 12 && period == Period.NIGHT) h = 0
            if (h == null) {
                h = when (period) {
                    Period.MORNING -> 9
                    Period.NOON -> 13
                    Period.AFTERNOON -> 16
                    Period.EVENING -> 19
                    Period.NIGHT -> 21
                    null -> if (isReminder) 9 else 17
                }
            }
            var base = dayStart ?: addDays(0)
            var at = base + h * Format.HOUR + minute * Format.MINUTE
            if (dayStart == null && at <= now) {
                // بدون يوم: إذا "الساعة 9" والصبح فات، يمكن قصده 9 المسا، وإلا بكرا
                if (hour != null && hour!! in 7..11 && period == null && at + 12 * Format.HOUR > now) at += 12 * Format.HOUR
                else { base += Format.DAY; at += Format.DAY }
            } else if (dayStart != null && dayStart == addDays(0) && at <= now && hour == null) {
                // "اليوم" بدون ساعة وفات الوقت: بعد ساعتين
                at = ((now + 2 * Format.HOUR) / (30 * Format.MINUTE)) * (30 * Format.MINUTE)
            }
            deadline = at
        }

        if (deadline != null) {
            if (isReminder && alerts.none { it is Alert.Before }) alerts += Alert.At(deadline)
            if (alerts.none { it is Alert.Before } && !isReminder) {
                val candidates = listOf(1440, 180, 60, 15).filter { deadline - it * Format.MINUTE > now }
                alerts += candidates.take(2).map { Alert.Before(it) }
            }
        }

        // ---- المشروع ----
        var projectName: String? = null
        var projectIsNew = false
        run {
            val sorted = projectNames.sortedByDescending { it.length }
            for (p in sorted) {
                val pw = norm(p).split(Regex("[\\s_]+")).filter { it.isNotEmpty() }
                if (pw.isEmpty()) continue
                for (i in toks.indices) {
                    if (i + pw.size > toks.size) break
                    val ok = pw.indices.all { k ->
                        val tk = toks[i + k]
                        !tk.used && (tk.n == pw[k] || (k == 0 && stripPrefixes(tk.n).any { it == pw[k] }) ||
                            pw[k].startsWith("ال") && k == 0 && stripPrefixes(tk.n).any { it == pw[k].substring(2) })
                    }
                    if (ok) {
                        projectName = p
                        mark(i, pw.size)
                        // "مشروع"/"لمشروع"/"بمشروع" قبل الاسم
                        if (i > 0 && stripPrefixes(toks[i - 1].n).any { it == "مشروع" }) toks[i - 1].used = true
                        if (i > 1 && toks[i - 1].used && toks[i - 2].n in setOf("ل", "ب", "تبع", "في", "ع", "على", "لـ")) toks[i - 2].used = true
                        if (i > 0 && !toks[i - 1].used && toks[i - 1].n in setOf("تبع", "لـ")) toks[i - 1].used = true
                        break
                    }
                }
                if (projectName != null) break
            }
            if (projectName == null) {
                // "مشروع جديد اسمه X" أو "لمشروع X" -> مشروع جديد
                for (i in toks.indices) {
                    if (toks[i].used) continue
                    if (stripPrefixes(toks[i].n).none { it == "مشروع" }) continue
                    var j = i + 1
                    if (n(j) in setOf("جديد")) j++
                    if (n(j) in setOf("اسمه", "اسمو", "اسمها", "بإسم", "باسم")) j++
                    val cand = if (j in toks.indices && !toks[j].used) toks[j] else null
                    if (cand == null || cand.n in connectors || cand.n.length < 2 || number(toks, j) != null) continue
                    projectName = punct.replace(cand.orig, "")
                    projectIsNew = true
                    mark(i, j - i + 1)
                    break
                }
            }
        }

        // ---- الشخص ----
        var personName: String? = null
        run {
            val sorted = personNames.sortedByDescending { it.length }
            outer@ for (p in sorted) {
                val full = norm(p).split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (full.isEmpty()) continue
                for (cand in listOf(full, full.take(1)).distinct()) {
                    for (i in toks.indices) {
                        if (i + cand.size > toks.size) break
                        val ok = cand.indices.all { k ->
                            val tn = toks[i + k].n
                            tn == cand[k] || (k == 0 && stripPrefixes(tn).any { it == cand[k] })
                        }
                        if (ok) { personName = p; break@outer }
                    }
                }
            }
        }

        // ---- النوع ----
        val all = toks.map { it.n }
        val joined = " " + all.joinToString(" ") + " "
        fun has(vararg ws: String) = ws.any { w -> all.any { t -> t == w || stripPrefixes(t).any { it == w } } }
        fun hasPhrase(vararg ps: String) = ps.any { joined.contains(" $it ") }
        val firstReal = toks.firstOrNull { !it.used && !isPunct(it) && it.n !in setOf("طيب", "اوكي", "يعني", "امم", "اه", "سجل", "سجلي", "اكتب", "ضيف", "عندي", "في", "فيه", "بدي") }?.n
        val kind: Kind? = when {
            firstReal in setOf("فكره", "اقتراح", "ملاحظه", "نوت") || hasPhrase("عندي فكره", "خطرلي", "خطر ببالي", "شو رايك", "فكره حلوه", "فكره جديده", "سجل فكره", "سجلي فكره", "ملاحظه جديده", "اكتب ملاحظه") -> Kind.IDEA
            firstReal in setOf("خطا", "غلط", "بغ", "باغ", "مشكله", "عطل", "كراش") ||
                hasPhrase("في مشكله", "فيه مشكله", "في خطا", "في غلط", "في بغ", "مو شغال", "مش شغال", "ما عم يشتغل", "ما بيشتغل", "مو عم يشتغل", "ما عم تشتغل", "ما بتشتغل", "مو شغاله", "عم يعلق", "عم يضرب", "عم يطلع خطا", "عم يكرش", "عم يوقف", "ما عم يفتح", "ما بيفتح", "ما عم يحفظ", "ما بيحفظ") ||
                has("كراش", "معطل", "خربان", "خربانه", "عطلان", "بغ") -> Kind.BUG
            firstReal in setOf("تابع", "تابعي", "متابعه", "اسال", "اسالي", "تواصل", "اتصل", "احكي", "كلم", "راسل", "ذكر") ||
                hasPhrase("تابع مع", "اسال عن", "اتصل ب", "احكي مع", "رد على", "بانتظار رد", "استنى رد", "ناطر رد") -> Kind.FOLLOW_UP
            firstReal == "مهمه" || isReminder || hasPhrase("لازم", "بدي", "ما تنسى", "لا تنسى", "لازم اعمل") -> Kind.TASK
            personName != null -> Kind.FOLLOW_UP
            else -> null
        }

        // ---- العنوان ----
        // منشيل أدوات الربط اللي ضلت يتيمة جنب الأجزاء المحذوفة
        for (i in toks.indices) {
            if (!toks[i].used) continue
            var j = i - 1
            while (j >= 0 && !toks[j].used && toks[j].n in connectors) { toks[j].used = true; j-- }
        }
        val kept = toks.filter { !it.used }.toMutableList()
        // بداية الجملة: "سجلي فكرة إنو..."، "عندي مهمة جديدة"، "لازم"
        val keepIfAlone = setOf("لازم", "بدي")
        while (kept.isNotEmpty()) {
            val f = kept.first()
            val fn = f.n
            val drop = isPunct(f) || (fn in leadingFillers && !(fn in keepIfAlone && kept.size <= 2)) ||
                fn.trimEnd(':') in setOf("فكره", "مهمه", "خطا", "بغ", "ملاحظه")
            if (!drop) break
            // "في" / "فيه" ممكن تكون جزء من المعنى ("في مشكلة بزر الدفع") -> منشيلها بس قبل نوع أو كلمة حشو
            if (fn in setOf("في", "فيه", "عندي", "عندنا") && kept.size > 1) {
                val nx = kept[1].n
                if (nx !in setOf("فكره", "مهمه", "مشكله", "خطا", "غلط", "بغ", "ملاحظه", "شي", "شغله")) break
            }
            if (fn in setOf("مشكله") && kept.size > 1) break // "مشكلة بزر الدفع" منخليها
            kept.removeAt(0)
        }
        while (kept.isNotEmpty() && (isPunct(kept.last()) || kept.last().n in connectors || kept.last().n in setOf("لو", "سمحت", "فضلك", "شكرا", "يعطيك", "العافيه", "بغ", "باغ", "خطا", "فكره", "مهمه"))) kept.removeAt(kept.size - 1)
        // "ذكرني بالاجتماع" -> "الاجتماع"
        if (isReminder && kept.isNotEmpty() && kept.first().n.startsWith("بال") && kept.first().orig.length > 3) {
            val f = kept.removeAt(0); kept.add(0, Tok(f.orig.substring(1), f.n.substring(1)))
        }
        var title = kept.joinToString(" ") { it.orig }
            .replace(Regex("\\s+([،,.])"), "$1").replace(Regex("([،,])\\s*[،,]+"), "$1")
            .trim().trimStart('،', ',', '-', ':', '.').trimEnd('،', ',', '-', ':').trim()
        if (title.isBlank()) title = raw.trim()

        return Result(
            title = title,
            kind = kind,
            priority = prio,
            deadline = deadline,
            alerts = alerts.distinct(),
            projectName = projectName,
            projectIsNew = projectIsNew,
            personName = personName,
            isReminder = isReminder,
        )
    }

    /** "إلا ربع"، "ونص"، "وربع"، "وعشرة"، "و 20" بعد الساعة -> (دقايق، كلمات، تعديل الساعة) */
    private fun minuteSuffix(toks: List<Tok>, j: Int): Triple<Int, Int, Int>? {
        if (j !in toks.indices || toks[j].used) return null
        val t = toks[j].n
        return when (t) {
            "ونص", "ونصف", "والنص" -> Triple(30, 1, 0)
            "وربع", "والربع" -> Triple(15, 1, 0)
            "وتلت", "وثلث" -> Triple(20, 1, 0)
            "الا", "إلا", "الي" -> when (toks.getOrNull(j + 1)?.n) {
                "ربع" -> Triple(45, 2, -1)
                "تلت", "ثلث" -> Triple(40, 2, -1)
                "عشره", "عشر" -> Triple(50, 2, -1)
                "خمسه", "خمس" -> Triple(55, 2, -1)
                else -> null
            }
            "و" -> number(toks, j + 1)?.let { (v, u) -> if (v in 1..59) Triple(v, 1 + u, 0) else null }
            else -> if (t.startsWith("و")) {
                val rest = t.substring(1)
                (rest.toIntOrNull() ?: numWords[rest])?.let { v -> if (v in 1..59) Triple(v, 1, 0) else null }
            } else null
        }?.let { (m, u, adj) ->
            // "دقيقة" بعدها
            val after = toks.getOrNull(j + u)?.n
            if (after in setOf("دقيقه", "دقايق", "دقائق")) Triple(m, u + 1, adj) else Triple(m, u, adj)
        }
    }

    private fun stripPrefixes(t: String): List<String> {
        val out = mutableListOf(t)
        for (p in listOf("و", "ل", "ب", "لـ", "بـ", "ع", "مع", "وب", "ول", "عند", "لل", "بال", "عال")) {
            if (t.startsWith(p) && t.length > p.length + 1) out += t.substring(p.length)
        }
        if (t.startsWith("لل") && t.length > 3) out += "ال" + t.substring(2)
        if (t.startsWith("بال") && t.length > 4) out += "ال" + t.substring(3)
        return out
    }

    private fun dateOf(now: Calendar, day: Int, month: Int, year: Int?): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (year != null) set(Calendar.YEAR, if (year < 100) 2000 + year else year)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        val todayStart = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        if (year == null && cal.timeInMillis < todayStart) cal.add(Calendar.YEAR, 1)
        return cal.timeInMillis
    }
}
