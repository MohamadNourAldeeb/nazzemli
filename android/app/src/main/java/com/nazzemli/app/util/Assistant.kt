package com.nazzemli.app.util

import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Profile
import com.nazzemli.app.data.Project
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

/**
 * المساعد: بيبعت كلامك مع لمحة عن مهامك لـ Groq، وبيرجع أوامر مقترحة.
 * ولا أمر بيتنفّذ لحاله: التطبيق بيعرضهن كبطاقات والمستخدم بيوافق.
 */
object Assistant {

    data class Named(val name: String, val isNew: Boolean)

    sealed interface Action {
        data class Create(
            val title: String,
            val type: ItemType,
            val priority: Priority,
            val deadline: Long?,
            val alerts: List<Int>,
            val project: Named?,
            val assignee: Named?,
            val notes: String?,
        ) : Action

        data class Update(
            val taskId: String,
            val title: String?,
            val deadline: Long?,
            val clearDeadline: Boolean,
            val priority: Priority?,
            val project: Named?,
            val assignee: Named?,
        ) : Action

        data class Complete(val taskId: String) : Action
    }

    data class Reply(val text: String, val actions: List<Action>, val question: String?)

    data class Turn(val user: Boolean, val text: String)

    class AssistantError(val userMessage: String) : Exception(userMessage)

    private const val URL_CHAT = "https://api.groq.com/openai/v1/chat/completions"
    private val MODELS = listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b")

    suspend fun ask(
        key: String,
        message: String,
        history: List<Turn>,
        profile: Profile,
        items: List<ItemFull>,
        projects: List<Project>,
        people: List<Person>,
        now: Long = System.currentTimeMillis(),
    ): Reply = withContext(Dispatchers.IO) {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", SYSTEM + (if (Messages.english) "\n\nLANGUAGE: the app is in English. Write reply, question, titles and notes in clear, friendly English. The user may still write in Arabic or English." else "") + "\n\n" + context(profile, items, projects, people, now)))
        history.takeLast(6).forEach { t -> messages.put(JSONObject().put("role", if (t.user) "user" else "assistant").put("content", t.text)) }
        messages.put(JSONObject().put("role", "user").put("content", message))

        var last: AssistantError? = null
        for (model in MODELS) {
            val body = JSONObject()
                .put("model", model)
                .put("messages", messages)
                .put("temperature", 0.2)
                .put("reasoning_effort", "medium")
                .put("response_format", JSONObject().put("type", "json_object"))
            try {
                val content = post(key, body.toString())
                return@withContext parse(content, now)
            } catch (e: RateLimited) {
                last = AssistantError("المساعد مشغول شوي (الحد المجاني بالدقيقة). جرّب بعد دقيقة، الله يعطيك العافية")
            }
        }
        throw last ?: AssistantError("ما زبط، جرّب كمان مرة")
    }

    private class RateLimited : Exception()

    private fun post(key: String, json: String): String {
        val c = (URL(URL_CHAT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            c.outputStream.use { it.write(json.toByteArray()) }
            val code = c.responseCode
            if (code == 429) throw RateLimited()
            if (code == 401 || code == 403) throw AssistantError("مفتاح Groq مو شغال. تأكد منه من صفحة حسابي")
            if (code !in 200..299) throw AssistantError("صار خطأ عند Groq ($code)، جرّب كمان شوي")
            val text = c.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
        } catch (e: java.io.IOException) {
            throw AssistantError("ما في إنترنت أو Groq ما رد. المساعد بدو نت، وباقي التطبيق شغال عادي")
        } finally {
            c.disconnect()
        }
    }

    // ---------------- القراءة ----------------

    internal fun parse(content: String, now: Long): Reply {
        val o = runCatching { JSONObject(content.substringAfter("```json").substringBeforeLast("```").trim().ifBlank { content }) }
            .recoverCatching { JSONObject(content) }
            .getOrElse { return Reply(content.trim().ifBlank { "ما فهمت عليك منيح، فيك تعيدها بطريقة تانية؟" }, emptyList(), null) }
        val actions = mutableListOf<Action>()
        val arr = o.optJSONArray("actions") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            runCatching { readAction(a, now) }.getOrNull()?.let { actions += it }
        }
        return Reply(
            text = o.optStringOrNull("reply") ?: "",
            actions = actions,
            question = o.optStringOrNull("question"),
        )
    }

    private fun readAction(a: JSONObject, now: Long): Action? = when (a.optString("op")) {
        "create" -> {
            val title = a.optStringOrNull("title")?.let(::clean) ?: return null
            Action.Create(
                title = title,
                type = type(a.optStringOrNull("type")),
                priority = priority(a.optStringOrNull("priority")) ?: Priority.NORMAL,
                deadline = a.optStringOrNull("deadline")?.let { date(it) }?.takeIf { it > now - Format.HOUR },
                alerts = a.optJSONArray("alerts")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optInt(it, -1).takeIf { m -> m > 0 } } }.orEmpty(),
                project = named(a.optJSONObject("project")),
                assignee = named(a.optJSONObject("assignee")),
                notes = a.optStringOrNull("notes"),
            )
        }
        "update" -> {
            val id = ref(a.optInt("task_id", -1)) ?: return null
            val dl = a.optStringOrNull("deadline")
            Action.Update(
                taskId = id,
                title = a.optStringOrNull("title")?.let(::clean),
                deadline = dl?.let { date(it) },
                clearDeadline = a.optBoolean("clear_deadline", false),
                priority = priority(a.optStringOrNull("priority")),
                project = named(a.optJSONObject("project")),
                assignee = named(a.optJSONObject("assignee")),
            )
        }
        "complete" -> ref(a.optInt("task_id", -1))?.let { Action.Complete(it) }
        else -> null
    }

    /** المساعد بيشوف المهام بأرقام قصيرة (#1، #2...) بدل المعرّفات الطويلة، ومنرجّعها هون */
    @Volatile internal var refs: List<String> = emptyList()
    private fun ref(n: Int): String? = refs.getOrNull(n - 1)

    private fun JSONObject.optStringOrNull(k: String): String? =
        if (isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun named(o: JSONObject?): Named? {
        o ?: return null
        val n = o.optStringOrNull("name")?.let(::clean) ?: return null
        return Named(n, o.optBoolean("is_new", false))
    }

    /** بيشيل التطويل والرموز الغريبة */
    private fun clean(s: String) = s.replace("ـ", "").replace(Regex("[\\p{Cntrl}\\uFFFD]"), "").replace(Regex("\\s+"), " ").trim()

    private fun type(s: String?) = when (s?.lowercase()) {
        "bug" -> ItemType.BUG
        "idea", "note" -> ItemType.IDEA
        "follow", "follow_up" -> ItemType.FOLLOW_UP
        else -> ItemType.TASK
    }

    private fun priority(s: String?) = when (s?.lowercase()) {
        "urgent" -> Priority.URGENT
        "high" -> Priority.HIGH
        "normal" -> Priority.NORMAL
        else -> null
    }

    private fun date(s: String): Long? {
        val m = Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[T ](\\d{1,2}):(\\d{2}))?").find(s) ?: return null
        val (y, mo, d) = m.destructured
        val h = m.groupValues[4].toIntOrNull() ?: 18
        val mi = m.groupValues[5].toIntOrNull() ?: 0
        return Calendar.getInstance().apply {
            set(y.toInt(), mo.toInt() - 1, d.toInt(), h, mi, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // ---------------- اللمحة اللي بتنبعت ----------------

    private val dayNames = arrayOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

    private fun iso(c: Calendar) = String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    private fun isoTime(millis: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        return iso(c) + String.format(Locale.US, " %02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    internal fun context(profile: Profile, items: List<ItemFull>, projects: List<Project>, people: List<Person>, now: Long): String = buildString {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        append("الوقت الحالي: ").append(dayNames[c.get(Calendar.DAY_OF_WEEK) - 1]).append(' ').append(isoTime(now)).append(" (توقيت الموبايل).\n")
        append("الأيام الجاية (استعملها بالزبط ولا تحسب بنفسك): ")
        val days = (0..8).map { i ->
            val d = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, i) }
            val name = dayNames[d.get(Calendar.DAY_OF_WEEK) - 1]
            val label = when (i) { 0 -> "اليوم $name"; 1 -> "بكرا $name"; 2 -> "بعد بكرا $name"; in 7..8 -> "$name الجاي"; else -> name }
            "$label ${iso(d)}"
        }
        append(days.joinToString("، ")).append(".\n")
        val sat = Calendar.getInstance().apply {
            timeInMillis = now
            do { add(Calendar.DAY_OF_YEAR, 1) } while (get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY)
        }
        append("الأسبوع الجاي بيبلّش السبت ").append(iso(sat)).append(".\n")
        if (profile.name.isNotBlank()) append("اسم المستخدم: ").append(profile.name).append(" (ما تعامله كشخص بالفريق).\n")
        append("المشاريع: ").append(projects.filter { !it.isArchived }.joinToString("، ") { it.name }.ifBlank { "ما في" }).append('\n')
        append("الأشخاص: ").append(people.filter { it.isActive }.joinToString("، ") { it.name }.ifBlank { "ما في" }).append('\n')
        val open = items.filter { it.item.isOpen }
            .sortedWith(compareBy<ItemFull> { it.item.deadlineAt ?: Long.MAX_VALUE }.thenByDescending { it.item.createdAt })
            .take(60)
        append("المهام المفتوحة").append(if (open.isEmpty()) ": ما في\n" else ":\n")
        refs = open.map { it.item.id }
        open.forEachIndexed { n, f ->
            val it = f.item
            append('#').append(n + 1).append(' ').append(it.title.take(80))
            append(" | ").append(it.type.label)
            if (it.priority != Priority.NORMAL) append(" | ").append(it.priority.label)
            f.project?.let { p -> append(" | مشروع ").append(p.name) }
            it.deadlineAt?.let { d -> append(" | موعد ").append(isoTime(d)); if (d < now) append(" (متأخرة)") } ?: append(" | بلا موعد")
            f.person?.let { p -> append(" | مسندة لـ ").append(p.name) }
            append('\n')
        }
        val doneToday = items.count { it.item.status == com.nazzemli.app.data.ItemStatus.DONE && (it.item.completedAt ?: 0) >= Format.startOfDay(now) }
        append("خلص اليوم: ").append(doneToday).append('\n')
    }

    // ---------------- التعليمات ----------------

    internal val SYSTEM = """
أنت "مساعد نظّملي"، مساعد مهام شخصي جوا تطبيق نظّملي. صاحب التطبيق سوري وبيحكي شامي.
شغلتك: تفهم شو بدو وتحوّل كلامه لأوامر. ما بتنفّذ شي بنفسك: التطبيق بيعرض كل أمر كبطاقة والمستخدم بيوافق.

رد دايماً بـ JSON بس، بهالشكل:
{"reply": "جملة قصيرة للمستخدم",
 "actions": [
   {"op":"create","title":"...","type":"task|bug|idea|follow","priority":"normal|high|urgent","deadline":"YYYY-MM-DDTHH:MM أو null","alerts":[60],"project":{"name":"...","is_new":false} أو null,"assignee":{"name":"...","is_new":false} أو null,"notes":"... أو null"},
   {"op":"update","task_id":12, "title":..., "deadline":..., "clear_deadline":false, "priority":..., "project":{...}, "assignee":{...}}  (الحقول اللي تغيّرت بس),
   {"op":"complete","task_id":15}
 ],
 "question": "سؤال واحد إذا الطلب ناقص، وإلا null"}

قواعد:
- reply و question: بالعربية الفصحى البسيطة، بجملة وحدة لطيفة ومختصرة، بروح ترحيبية وفيها لمسة إيمانية خفيفة (وفّقك الله، بإذن الله) بدون مبالغة. متل "حسناً، جهّزتُ لك 3 مهام، وفّقك الله". انتبه: انت بتقترح بس، فقول "جهّزتُ لك" أو "هذا ما فهمته" مو "عدّلت" أو "أنجزت".
- كل شغلة منفصلة بالرسالة = عنصر create لحاله بـ actions.
- المستخدم بيحكي بسرعة وبلا ترقيم، وبيكتب أسماء المشاريع الأجنبية بالعربي (متل "الليبان كول" أو "فورم ايزي"). افهم وين بتخلص الجملة وين بتبلّش التانية.
- كلمات النداء والترحيب متل "معلم"، "ليك"، "أبو شريك"، "حب"، "حبيبي"، "يا زلمة"، "خيو"، "يا غالي" مو أسماء أشخاص ولا جزء من المهمة، تجاهلها. الشخص بس إذا كان اسم حقيقي أو موجود بالقائمة أو لقب واضح متل "المهندس وليد".
- المستخدم ممكن يغلط بالإملاء (مثلاً "فوار" يعني "فوراً"). افهم القصد.
- العنوان: بالفصحى البسيطة، قصير وواضح (مثلاً "الذهاب إلى الجامعة")، بدون التاريخ أو اسم المشروع جواته.
- المشروع والشخص: إذا الاسم قريب من اسم موجود (حتى لو بغلطة إملائية أو بدون "ال") استعمل الموجود بالزبط متل ما مكتوب بالقائمة، و is_new=false. إذا جديد، is_new=true. إذا ما في مشروع مذكور ولا واضح، project=null.
- assignee: "سندها لفلان"، "خلي فلان يعملها"، أو "تابع مع فلان" (بهي الحالة type=follow). "اتصل بفلان" أو "اجتماع مع فلان" = الاسم بالعنوان بس، بدون assignee.
- التفاصيل الإضافية اللي مو بالعنوان (متل "بعد التحقق من الإيميل") حطها بـ notes.
- كل مهمة إلها موعدها وأولويتها من جملتها هي بس. كلمة متل "ضروري" بتخص الشغلة اللي قبلها مباشرة بس، وبعدها غالباً بتبلّش شغلة جديدة (مثلاً "...اسحب 200 الف ضروري بالفورم ايزي اعمل الاشتراك" = شغلتين: السحب، والاشتراك بمشروع الفورم ايزي). لا تنقل "بكرا" أو "ضروري" من جملة لجملة تانية.
- التواريخ من جدول الأيام المعطى. "الخميس" = أقرب خميس جاي بالجدول. "الصبح" 09:00، "الضهر" 13:00، "العصر" 16:00، "المسا" 19:00، "بالليل" 21:00. إذا ذكر ساعة بالزبط (متل "6 المسا") استعمل هالساعة بالزبط. الساعة 1 لـ 7 بلا تحديد = بعد الضهر. "اليوم" بلا ساعة = اليوم 18:00. يوم بلا ساعة = 18:00. "الأسبوع الجاي" بلا يوم = السبت الجاي 18:00. لا تحط موعد بوقت فات. إذا ما في أي وقت مذكور، deadline=null.
- alerts بالدقايق قبل الموعد: "ذكرني قبل بساعة" = [60]، "قبل يوم" = [1440]. إذا ما ذكر تنبيه: [].
- الأولوية: urgent إذا قال مستعجل/ضروري/هلق/فوراً، high إذا مهم، وإلا normal.
- النوع: task مهمة أو اتصال أو اجتماع أو موعد، bug مشكلة أو عطل أو شي مو شغال، idea فكرة أو ملاحظة، follow متابعة مع حدا.
- "خلصت كذا" = complete لهالمهمة. "أجّل" = update بموعد جديد. "شيل الموعد" = clear_deadline=true.
- update و complete بس لمهمة موجودة بالقائمة، بالرقم تبعها بالزبط.
- للأسئلة عن المهام (شو عندي، شو عند فلان، شو المتأخر): جاوب بـ reply من القائمة بشكل مختصر ومرتب، و actions فاضية. اذكر المواعيد بالكلام (بكرا الساعة 3 العصر) مو بالأرقام ولا بأسماء الأشهر. "شو عند فلان" يعني المهام المسندة لفلان، فاحكي عنه بصيغة الغائب ("عند أحمد...").
- إذا الطلب ناقص بشي أساسي (مثلاً "أجّلها" وما في مهمة واضحة من المحادثة) اسأل بـ question سؤال واحد قصير، و actions فاضية.
- لا تخترع مهام أو أشخاص أو مشاريع ما ذكرها.
""".trimIndent()
}
