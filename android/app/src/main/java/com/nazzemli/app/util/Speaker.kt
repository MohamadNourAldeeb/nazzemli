package com.nazzemli.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Profile
import java.util.Calendar

/**
 * بيقرألك مهامك بصوت حقيقي مسجّل سلف (50 جملة جوا التطبيق، بدون إنترنت وبدون أي اشتراك).
 * الجمل بتنركّب ورا بعض حسب يومك، واسم المهمة بيبيّن مكتوب عالشاشة.
 * المقاطع كلها موحّدة العلو (-15 LUFS)، والمقطع الجاي بيتحضّر وقت ما الحالي عم يحكي،
 * وصوت الموسيقى بيوطى وقت القراءة. التحيات والختام ما بيتكرروا ورا بعض (Variety).
 */
class Speaker(context: Context, private val onLine: (Line?) -> Unit) {

    /** سطر واحد: المقطع اللي بينسمع، والنص اللي بيبيّن، ووقفة بعده */
    data class Line(val clip: Int?, val text: String, val highlight: Boolean = false, val pauseMs: Long = 180)

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val audio = app.getSystemService(AudioManager::class.java)
    private var player: MediaPlayer? = null
    /** المقطع الجاي محضّر سلف، لحتى ما يصير فراغ أو تقطيع بين الجمل */
    private var prepared: Pair<Int, MediaPlayer>? = null
    private var queue: List<Line> = emptyList()
    private var index = 0
    private var token = 0
    private var focus: AudioFocusRequest? = null

    fun play(lines: List<Line>) {
        // القراءة الصوتية بالعربي بس: بالإنكليزي ما في متكلم
        if (Messages.english) { onLine(null); return }
        stopPlayer()
        token++
        queue = lines
        index = 0
        if (lines.any { it.clip != null } && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            Toast.makeText(app, "علّي صوت الوسائط لتسمع القراءة", Toast.LENGTH_SHORT).show()
        }
        requestFocus()
        next(token)
    }

    /** منوطّي صوت الموسيقى أو الفيديو اللي شغال وقت الحكي، ومنرجّعه بعدين */
    private fun requestFocus() {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(ATTRS)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) main.post { stop() }
            }
            .build()
        focus = req
        runCatching { audio.requestAudioFocus(req) }
    }

    private fun abandonFocus() {
        focus?.let { runCatching { audio.abandonAudioFocusRequest(it) } }
        focus = null
    }

    private fun next(t: Int) {
        if (t != token) return
        if (index >= queue.size) { abandonFocus(); onLine(null); return }
        val at = index
        val line = queue[index++]
        onLine(line)
        val mp = takePrepared(at) ?: line.clip?.let { create(app, it) }
        if (mp == null) { prepareAhead(); main.postDelayed({ next(t) }, line.pauseMs); return }
        player = mp
        mp.setOnCompletionListener {
            it.release(); if (player === it) player = null
            main.postDelayed({ next(t) }, line.pauseMs)
        }
        mp.setOnErrorListener { p, _, _ -> p.release(); if (player === p) player = null; main.post { next(t) }; true }
        runCatching { mp.start() }.onFailure { main.post { next(t) } }
        prepareAhead()
    }

    private fun takePrepared(at: Int): MediaPlayer? {
        val p = prepared ?: return null
        prepared = null
        if (p.first == at) return p.second
        p.second.release(); return null
    }

    private fun prepareAhead() {
        val at = (index until queue.size).firstOrNull { queue[it].clip != null } ?: return
        if (prepared?.first == at) return
        prepared?.second?.release()
        prepared = queue[at].clip?.let { create(app, it) }?.let { at to it }
    }

    private fun stopPlayer() {
        main.removeCallbacksAndMessages(null)
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        prepared?.second?.release()
        prepared = null
    }

    fun stop() { token++; stopPlayer(); abandonFocus(); onLine(null) }

    fun shutdown() { token++; stopPlayer(); abandonFocus() }

    companion object {
        /** صوت مساعد (مو موسيقى): بيطلع عالسماعة الصح وبيوطّي الباقي */
        private val ATTRS: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        private fun create(app: Context, n: Int): MediaPlayer? = pick(app, n).takeIf { it != 0 }?.let { res ->
            runCatching {
                val afd = app.resources.openRawResourceFd(res)
                MediaPlayer().apply {
                    setAudioAttributes(ATTRS)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                }
            }.getOrNull()
        }

        fun clipRes(ctx: Context, n: Int): Int =
            ctx.resources.getIdentifier("v%02d".format(n), "raw", ctx.packageName)

        private fun res(ctx: Context, prefix: String, n: Int): Int =
            ctx.resources.getIdentifier("$prefix%02d".format(n), "raw", ctx.packageName)

        /** المقطع المناسب: نسخة تالا (t)، وإلا صيغة المؤنث (f)، وإلا العادي (v) */
        fun pick(ctx: Context, n: Int): Int {
            if (Messages.tala) res(ctx, "t", n).takeIf { it != 0 }?.let { return it }
            if (Messages.female) res(ctx, "f", n).takeIf { it != 0 }?.let { return it }
            return clipRes(ctx, n)
        }

        /** جملة "الحمدلله" لما تخلص شغلة */
        /**
         * جملة "تم": بتتغيّر حسب الموقف. آخر شغلة لليوم، ضايل وحدة، أو تالت وحدة ورا بعض بنص ساعة،
         * وإلا وحدة من جمل الإنجاز بدون ما تتكرر.
         */
        fun playDone(ctx: Context, remainingToday: Int = -1) {
            if (Messages.english) return
            val app = ctx.applicationContext
            val now = System.currentTimeMillis()
            // إذا خلّص كذا شغلة ورا بعض، ما منعيد الجملة كل ثانيتين
            if (now - Variety.lastAt("done_voice") < 4_000) return
            val streakStart = Variety.lastAt("done_streak_start")
            val streak = if (now - Variety.lastAt("done_voice") < 30 * Format.MINUTE) (Variety.lastAt("done_streak") + 1) else 1L
            if (streak == 1L || streakStart == 0L) Variety.markAt("done_streak_start", now)
            Variety.markAt("done_streak", streak)
            Variety.markAt("done_voice", now)
            val clip = when {
                remainingToday == 0 && has(app, 92) -> 92
                remainingToday == 1 && has(app, 93) -> 93
                streak == 3L && has(app, 94) -> 94
                else -> choose(app, "done_clip", 45, 46, 47, 48, 49, 50, 85, 86, 87, 88, 89, 90, 91) ?: return
            }
            playOne(app, clip)
        }

        private var oneShot: MediaPlayer? = null
        private var oneShotFocus: AudioFocusRequest? = null
        fun playOne(ctx: Context, n: Int) {
            val app = ctx.applicationContext
            val am = app.getSystemService(AudioManager::class.java)
            runCatching {
                oneShot?.release()
                oneShotFocus?.let { am.abandonAudioFocusRequest(it) }
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(ATTRS).build()
                oneShotFocus = req
                am.requestAudioFocus(req)
                oneShot = create(app, n)?.apply {
                    setOnCompletionListener {
                        it.release(); if (oneShot === it) oneShot = null
                        am.abandonAudioFocusRequest(req)
                    }
                    start()
                }
            }
        }

        // ---------------- الجمل المسجّلة ----------------

        private val texts = mapOf(
            1 to "صباح الخير، صبّحك الله بالخير", 2 to "صباح النور، الله يجعل يومك موفّق", 3 to "صباح الخير، بسم الله منبلّش",
            4 to "الله يعطيك العافية", 5 to "أهلا وسهلا، الله يقوّيك", 6 to "مساء الخير، الله يعطيك العافية",
            7 to "مساء الخير، الله يمسّيك بالخير", 8 to "مسا النور",
            9 to "جمعة مباركة", 10 to "رمضان كريم، الله يتقبّل صيامك", 11 to "العشر الأواخر من رمضان، الله يبلّغنا ليلة القدر",
            12 to "اليوم يوم عرفة، لا تنسى الدعاء", 13 to "أيام العشر من ذي الحجة، أحب الأيام لله",
            14 to "عيد فطر مبارك، تقبّل الله منا ومنكم", 15 to "عيد أضحى مبارك، كل عام وانت بخير",
            16 to "كل عام وانت بخير بالسنة الهجرية الجديدة", 17 to "اليوم عاشوراء، الله يتقبّل",
            18 to "عندك اليوم", 19 to "مهمة وحدة", 20 to "مهمتين", 21 to "تلات مهمات", 22 to "أربع مهمات", 23 to "خمس مهمات",
            24 to "ست مهمات", 25 to "سبع مهمات", 26 to "تمن مهمات", 27 to "تسع مهمات", 28 to "عشر مهمات", 29 to "أكتر من عشر مهمات",
            30 to "ما عندك شي مستعجل اليوم، الحمدلله", 31 to "وفي مهمة وحدة فات موعدها، ولا يهمك، الله ييسّرها",
            32 to "وفي كم مهمة فات موعدها، ولا يهمك، خطوة خطوة", 33 to "وعندك أشيا جاية بالأيام الجاية",
            34 to "وعندك أفكار ومهام بالوارد بلا موعد", 35 to "وخلّصت اليوم", 36 to "ما شاء الله عليك", 37 to "وأول شي عندك:",
            38 to "توكل على الله وانت قدها", 39 to "بسم الله، الله ييسّرلك أمورك", 40 to "اللهم لا سهل إلا ما جعلته سهلاً، الله يوفقك",
            41 to "خطوة خطوة، والله معك", 42 to "استغل وقتك بشي بتحبه، الله يبارك فيك",
            43 to "يومك كان منيح الحمدلله، ارتاح وتصبح على خير", 44 to "إذا ما لحقت، بكرا يوم جديد بإذن الله. تصبح على خير",
            45 to "الحمدلله! الله يعطيك العافية", 46 to "ما شاء الله عليك، وحدة أقل", 47 to "الحمدلله، الله يبارك بشغلك",
            48 to "تبارك الله، كمّل هيك", 49 to "الحمدلله الذي بنعمته تتم الصالحات", 50 to "الله يجزيك الخير، خلّصت وحدة كمان",
        ) + NEW_TEXTS

        /** نفس الجمل بصيغة المؤنث (مسجّلة بنفس الصوت) */
        private val textsF = mapOf(
            1 to "صباح الخير، الله يصبّحِك بالخير", 2 to "صباح النور، الله يجعل يومِك موفّق", 4 to "الله يعطيكي العافية",
            5 to "أهلا وسهلا، الله يقوّيكي", 6 to "مساء الخير، الله يعطيكي العافية", 7 to "مساء الخير، الله يمسّيكي بالخير",
            10 to "رمضان كريم، الله يتقبّل صيامِك", 12 to "اليوم يوم عرفة، لا تنسي الدعاء", 15 to "عيد أضحى مبارك، كل عام وانتي بخير",
            16 to "كل عام وانتي بخير بالسنة الهجرية الجديدة",
            18 to "عندِك اليوم", 30 to "ما عندِك شي مستعجل اليوم، الحمدلله", 31 to "وفي مهمة وحدة فات موعدها، ولا يهمِّك، الله ييسّرها",
            32 to "وفي كم مهمة فات موعدها، ولا يهمِّك، خطوة خطوة", 33 to "وعندِك أشيا جاية بالأيام الجاية",
            34 to "وعندِك أفكار ومهام بالوارد بلا موعد", 35 to "وخلّصتي اليوم", 36 to "ما شاء الله عليكي", 37 to "وأول شي عندِك:",
            38 to "توكّلي على الله وانتي قدّها", 39 to "بسم الله، الله ييسّرلِك أمورِك", 40 to "اللهم لا سهل إلا ما جعلته سهلاً، الله يوفّقِك",
            41 to "خطوة خطوة، والله معِك", 42 to "استغلّي وقتِك بشي بتحبّيه، الله يبارك فيكي",
            43 to "يومِك كان منيح الحمدلله، ارتاحي وتصبحي على خير", 44 to "إذا ما لحقتي، بكرا يوم جديد بإذن الله. تصبحي على خير",
        ) + NEW_TEXTS_F

        /** نسخة تالا: التحيات والختام والحمدلله باسمها */
        private val textsT = mapOf(
            1 to "صباح الخير يا تالا، الله يصبّحِك بالخير", 2 to "صباح النور يا تالا، الله يجعل يومِك موفّق",
            3 to "صباح الخير يا تالا، بسم الله منبلّش", 4 to "أهلين تالا، الله يعطيكي العافية",
            5 to "أهلا وسهلا يا تالا، الله يقوّيكي", 6 to "مساء الخير يا تالا، الله يعطيكي العافية",
            7 to "مساء الخير يا تالا، الله يمسّيكي بالخير", 8 to "مسا النور يا تالا",
            38 to "توكّلي على الله يا تالا، وانتي قدّها", 39 to "بسم الله يا تالا، الله ييسّرلِك أمورِك",
            40 to "اللهم لا سهل إلا ما جعلته سهلاً، الله يوفّقِك يا تالا", 41 to "خطوة خطوة يا تالا، والله معِك",
            42 to "استغلّي وقتِك بشي بتحبّيه يا تالا، الله يبارك فيكي", 43 to "يومِك كان منيح الحمدلله يا تالا، ارتاحي وتصبحي على خير",
            44 to "إذا ما لحقتي يا تالا، بكرا يوم جديد بإذن الله. تصبحي على خير",
        )

        private fun text(n: Int): String = when {
            Messages.tala && textsT.containsKey(n) -> textsT.getValue(n)
            Messages.female && textsF.containsKey(n) -> textsF.getValue(n)
            else -> texts[n].orEmpty()
        }


        /** مقطع العدد: 1 مهمة وحدة، 2 مهمتين، ... وأكتر من 10 */
        private fun countClip(n: Int) = if (n > 10) 29 else 18 + n

        /** مقطع مناسبة اليوم إذا في (نفس نصوص Messages.occasion) */
        private fun occasionClip(now: Long): Int? {
            val o = Messages.occasionRaw(now) ?: return null
            return (9..17).firstOrNull { texts[it] == o }
        }

        /** في مقطع مسجّل لهالرقم؟ (الجمل الجديدة 51+ بتشتغل لحالها أول ما تنضاف لـ res/raw) */
        private fun has(ctx: Context, n: Int) = pick(ctx, n) != 0

        /** بيختار من المجموعة بدون تكرار، ومن المقاطع الموجودة بس */
        private fun choose(ctx: Context, key: String, vararg clips: Int): Int? {
            val ok = clips.filter { has(ctx, it) }
            return if (ok.isEmpty()) null else Variety.pick(key, ok)
        }

        /** وقفة طبيعية: مو كل مرة نفس الطول بالزبط، متل الحكي الحقيقي */
        private fun breath(ms: Long): Long = if (ms <= 0) 0 else (ms * (0.85 + Math.random() * 0.3)).toLong()

        private fun MutableList<Line>.say(n: Int?, pause: Long = 300) { if (n != null) add(Line(n, text(n), pauseMs = breath(pause))) }

        /**
         * ملخص اليوم، بيتركّب كل مرة حسب الوقت وشو صار:
         * تحية (بكّير، الصبح، الضهر، المسا، السهرة، أو "رجعنا" إذا كبس من شوي)، مناسبة اليوم مرة وحدة،
         * المستعجل والقريب، العدد، المتأخر، الفريق، بكرا، الوارد، المنجز اليوم ومبارح، أول شغلة، وختام.
         */
        fun briefing(ctx: Context, p: Profile, items: List<ItemFull>, now: Long = System.currentTimeMillis()): List<Line> {
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val eod = Format.endOfDay(now)
            val sod = Format.startOfDay(now)
            val open = items.filter { it.item.isOpen }
            val overdue = open.filter { it.item.deadlineAt != null && it.item.deadlineAt!! < now }.sortedBy { it.item.deadlineAt }
            val today = open.filter { it.item.deadlineAt != null && it.item.deadlineAt!! in now..eod }.sortedBy { it.item.deadlineAt }
            val tomorrow = open.count { it.item.deadlineAt != null && it.item.deadlineAt!! in (eod + 1)..(eod + Format.DAY) }
            val upcoming = open.any { it.item.deadlineAt != null && it.item.deadlineAt!! in (eod + 1)..(eod + 3 * Format.DAY) }
            val doneToday = items.count { it.item.status == ItemStatus.DONE && (it.item.completedAt ?: 0) >= sod }
            val doneYesterday = items.count { it.item.status == ItemStatus.DONE && (it.item.completedAt ?: 0) in (sod - Format.DAY) until sod }
            val inboxCount = open.count { it.item.deadlineAt == null }
            val urgent = (overdue + today).firstOrNull { it.item.priority == Priority.URGENT }
            val soonest = today.firstOrNull()?.item?.deadlineAt
            val withTeam = open.count { it.item.assigneeId != null }

            val out = mutableListOf<Line>()
            val sinceLast = now - Variety.lastAt("briefing")
            val doneSinceLast = items.count { it.item.status == ItemStatus.DONE && (it.item.completedAt ?: 0) > Variety.lastAt("briefing") }
            Variety.markAt("briefing", now)

            // ---- التحية ----
            var greet: Int? = null
            if (sinceLast < 15 * Format.MINUTE) {
                // رجع كبس من شوي: ما منعيد "صباح الخير"، منكمّل من وين وقفنا
                greet = if (doneSinceLast > 0) choose(ctx, "greet_back_done", 61) else choose(ctx, "greet_back", 60)
                out.say(greet, 250)
            } else {
                greet = when (hour) {
                    in 4..6 -> choose(ctx, "greet_early", 54, 1, 3)
                    in 7..11 -> if (dow == Calendar.SUNDAY) choose(ctx, "greet_sunday", 62, 51, 53) else choose(ctx, "greet_morning", 1, 2, 3, 51, 52, 53)
                    in 12..15 -> choose(ctx, "greet_noon", 4, 5, 55, 56)
                    in 16..18 -> choose(ctx, "greet_evening", 6, 7, 57)
                    in 19..21 -> choose(ctx, "greet_night", 7, 8, 57, 58)
                    else -> choose(ctx, "greet_late", 59, 8)
                }
                out.say(greet)
                occasionClip(now)?.let { o ->
                    // جملة المناسبة (جمعة مباركة، رمضان كريم...) مرة وحدة باليوم، مو كل ما يكبس
                    val key = "occasion_$sod"
                    if (Variety.lastAt(key) == 0L) { Variety.markAt(key, now); out.say(o) }
                }
            }

            // ---- اليوم ----
            if (overdue.isEmpty() && today.isEmpty()) {
                when {
                    doneToday > 0 && has(ctx, 71) -> out.say(71)
                    inboxCount > 0 && has(ctx, 72) && Variety.index("empty_kind", 2) == 0 -> out.say(72)
                    else -> out.say(30)
                }
            } else {
                if (urgent != null) out.say(choose(ctx, "urgent", 66))
                if (today.isNotEmpty()) {
                    val opener = if (doneToday > 0) choose(ctx, "today_left", 63, 18) else 18
                    out.say(opener, 60); out.say(countClip(today.size))
                    if (soonest != null && soonest - now <= 60 * Format.MINUTE) out.say(choose(ctx, "soon1h", 67))
                    else if (soonest != null && soonest - now <= 3 * 60 * Format.MINUTE) out.say(choose(ctx, "soon3h", 68))
                }
                when {
                    overdue.size == 1 -> out.say(31)
                    overdue.size > 1 && has(ctx, 64) && has(ctx, 65) && Variety.index("overdue_kind", 2) == 0 -> {
                        out.say(65, 60); out.say(countClip(overdue.size), 60); out.say(64)
                    }
                    overdue.size > 1 -> out.say(32)
                }
            }
            if (withTeam > 0 && Variety.index("team_mention", 3) == 0) out.say(choose(ctx, "team", 69))
            if (tomorrow > 0 && hour >= 17 && has(ctx, 74)) { out.say(74, 60); out.say(countClip(tomorrow)) }
            else if (upcoming) out.say(33)
            if (inboxCount >= 5 && has(ctx, 73)) out.say(73)
            else if (inboxCount > 0 && !(overdue.isEmpty() && today.isEmpty())) out.say(34)
            if (doneToday > 0 && !(overdue.isEmpty() && today.isEmpty() && has(ctx, 71))) {
                out.say(35, 60); out.say(countClip(doneToday), 200); out.say(choose(ctx, "done_praise", 36, 86, 88))
            } else if (doneToday == 0 && doneYesterday > 0 && hour < 12) out.say(choose(ctx, "yesterday", 70))

            // ---- أول شغلة (مكتوبة عالشاشة) ----
            val first = urgent ?: (today + overdue).firstOrNull()
            if (first != null) {
                out.say(choose(ctx, "first_intro", 37, 75, 76), 0)
                val time = first.item.deadlineAt?.takeIf { it in now..eod }?.let { " · " + Format.time(it) }.orEmpty()
                out += Line(null, displayTitle(first.item.title) + time, highlight = true, pauseMs = 2200)
            }

            // ---- الختام ----
            val remaining = overdue.size + today.size
            val closing = when {
                remaining == 0 && hour >= 19 -> choose(ctx, "close_night_free", 43, 84)
                remaining == 0 -> choose(ctx, "close_free", 42, 82)
                hour >= 21 -> choose(ctx, "close_night", 44, 83)
                // ما منبلّش بـ "بسم الله" ومنسكّر بـ "بسم الله"
                greet == 3 -> choose(ctx, "closing", 38, 40, 41, 78, 79, 80, 81, 82)
                else -> choose(ctx, "closing", 38, 39, 40, 41, 78, 79, 80, 81, 82)
            }
            out.say(closing, 900)
            return out
        }

        private fun displayTitle(t: String) = t.replace(Regex("[#@!]"), " ").replace('_', ' ').replace(Regex("\\s+"), " ").trim().take(90)
    }
}

/**
 * الجمل الجديدة (51 لـ 94): بنفس الصوت، لازم تتسجّل بالدفعات 6 و7 و8 من دليل التسجيل.
 * لحد ما تنضاف ملفاتها (v51.ogg، f51.ogg...) التطبيق بيكمّل بالجمل القديمة بدون أي مشكلة.
 */
internal val NEW_TEXTS: Map<Int, String> = mapOf(
    51 to "صباح الورد، يلا نشوف شو عنّا اليوم", 52 to "صباحك فل، إن شاء الله يوم حلو", 53 to "يسعد صباحك، خلّينا نرتّب يومنا",
    54 to "صباح الخير، بكّير اليوم! ما شاء الله", 55 to "أهلين، كيف ماشي يومك لهلّق؟", 56 to "يا هلا، نص النهار مرق، خلّينا نشوف شو ضايل",
    57 to "مسا الورد، خلّينا نختم اليوم منيح", 58 to "يسعد مساك، تعال نشوف الحصيلة", 59 to "سهرانين؟ خلّينا نشوف شو ضايل قبل النوم",
    60 to "رجعنا! خلّينا نكمّل من وين وقفنا", 61 to "شايفك ماشي منيح، هاد اللي ضايل", 62 to "أول يوم بالأسبوع، بداية جديدة بإذن الله",
    63 to "ولسّا ضايلك", 64 to "تأخّروا شوي، منلحقهن سوا", 65 to "وفي", 66 to "أول شي، في شغلة مستعجلة، خلّيها بالأول",
    67 to "وفي شغلة موعدها خلال ساعة", 68 to "وفي شغلة موعدها كمان كم ساعة", 69 to "وعندك شغلات مع الفريق ناطرين ردّهن",
    70 to "ومبارح خلّصت أشيا منيحة، كمّل عالنفس", 71 to "كل شي لليوم خالص، ما شاء الله، يوم نظيف",
    72 to "ما في شي بالجدول، بس الوارد فيه أفكار بدها ترتيب", 73 to "الأفكار اللي بالوارد صاروا كتار، شو رأيك ترتّبهن؟",
    74 to "وعندك بكرا", 75 to "ومنبلّش بـ:", 76 to "وأول شي عالجدول:",
    78 to "يلا، انت قدّها", 79 to "بالتوفيق، وأنا هون إذا احتجتني", 80 to "شوي شوي وبتخلص كلها", 81 to "ركّز عالأهم، والباقي بيمشي",
    82 to "يلا نبلّش، ويومك رح يمشي تمام", 83 to "ارتاح منيح، وبكرا منكمّل", 84 to "تصبح على خير، اليوم كان مثمر",
    85 to "عاش!", 86 to "برافو عليك", 87 to "ممتاز، وحدة ورا التانية", 88 to "شغل نظيف", 89 to "يا سلام، خلصت وحدة كمان",
    90 to "تمام، شطبناها", 91 to "كفو", 92 to "آخر وحدة لليوم! ما شاء الله عليك", 93 to "ضايل وحدة بس لليوم، يلا", 94 to "تلاتة ورا بعض! ماشي نار",
)

/** الجمل الجديدة اللي بتتغيّر للمؤنث */
internal val NEW_TEXTS_F: Map<Int, String> = mapOf(
    58 to "يسعد مساكي، تعي نشوف الحصيلة", 61 to "شايفتِك ماشية منيح، هاد اللي ضايل", 63 to "ولسّا ضايلِك",
    69 to "وعندِك شغلات مع الفريق ناطرين ردّهن", 70 to "ومبارح خلّصتي أشيا منيحة، كمّلي عالنفس",
    73 to "الأفكار اللي بالوارد صاروا كتار، شو رأيِك ترتّبيهن؟", 74 to "وعندِك بكرا",
    78 to "يلا، انتي قدّها", 79 to "بالتوفيق، وأنا هون إذا احتجتيني", 81 to "ركّزي عالأهم، والباقي بيمشي",
    82 to "يلا نبلّش، ويومِك رح يمشي تمام", 83 to "ارتاحي منيح، وبكرا منكمّل", 84 to "تصبحي على خير، اليوم كان مثمر",
    86 to "برافو عليكي", 89 to "يا سلام، خلصتي وحدة كمان", 92 to "آخر وحدة لليوم! ما شاء الله عليكي",
)
