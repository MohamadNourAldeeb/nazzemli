package com.nazzemli.app.util

import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Profile
import com.nazzemli.app.data.Project
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * من كلام طويل (فويس أو إملاء) لعدة مهام.
 * مع مفتاح Groq: المساعد بيقسم ويفهم المواعيد والأشخاص. بدونه: تقسيم محلي على أدوات الربط + SmartParser.
 */
object VoiceSplit {

    data class Draft(
        val title: String,
        val type: ItemType = ItemType.TASK,
        val priority: Priority = Priority.NORMAL,
        val deadline: Long? = null,
        val alertsBefore: List<Int> = emptyList(),
        val project: String? = null,
        val person: String? = null,
        /** هل بتستنى المهمة اللي قبلها */
        val afterPrevious: Boolean = false,
        val include: Boolean = true,
    )

    // كلمات بتفصل بين طلب وطلب بالحكي
    private val joiners = listOf(
        "وكمان", "كمان شي", "وكمان شي", "وبعدين", "بعدين", "وبعد هيك", "وبعدها", "ومشان", "ومن جهة تانية", "ولا تنسى", "وما تنسى", "ما تنسى",
        "وأيضاً", "وأيضا", "أيضاً", "كذلك", "ثم", "وثانياً", "ثانياً", "وثالثاً", "ثالثاً", "وأخيراً", "أخيراً",
    )
    private val afterWords = listOf("وبعدين", "بعدين", "وبعد هيك", "وبعدها", "ثم", "بعد ما")

    /** تقسيم محلي بدون إنترنت */
    fun splitLocal(text: String, projects: List<String>, people: List<String>, now: Long = System.currentTimeMillis()): List<Draft> {
        val joinRe = Regex("(?:[.!؟?\\n]+|،?\\s+(?:" + joiners.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } + ")\\s+)")
        val parts = mutableListOf<Pair<String, Boolean>>()
        var last = 0
        var after = false
        joinRe.findAll(text).forEach { m ->
            parts += text.substring(last, m.range.first) to after
            after = afterWords.any { m.value.contains(it) }
            last = m.range.last + 1
        }
        parts += text.substring(last) to after
        return parts.map { (s, a) -> s.trim().trim('،', ',', '.', ' ') to a }
            .filter { (s, _) -> s.split(Regex("\\s+")).count { it.length > 1 } >= 2 }
            .map { (s, a) ->
                val r = SmartParser.parse(s, projects, people, now)
                Draft(
                    title = r.title.ifBlank { s },
                    type = when (r.kind) { SmartParser.Kind.BUG -> ItemType.BUG; SmartParser.Kind.IDEA -> ItemType.IDEA; SmartParser.Kind.FOLLOW_UP -> ItemType.FOLLOW_UP; else -> firstWordType(s) },
                    priority = when (r.priority) { SmartParser.Prio.URGENT -> Priority.URGENT; SmartParser.Prio.HIGH -> Priority.HIGH; else -> Priority.NORMAL },
                    deadline = r.deadline,
                    alertsBefore = r.alerts.filterIsInstance<SmartParser.Alert.Before>().map { it.minutes },
                    project = r.projectName, person = r.personName, afterPrevious = a,
                )
            }
    }

    private fun firstWordType(s: String): ItemType = when (TextMatch.norm(s.trim().split(Regex("\\s+")).first().trim(':', '،', ',', '-'))) {
        "فكره" -> ItemType.IDEA
        "خطا", "مشكله", "بغ" -> ItemType.BUG
        "متابعه", "تابع", "اسال" -> ItemType.FOLLOW_UP
        else -> ItemType.TASK
    }

    /** تقسيم بالمساعد (بدو نت ومفتاح). إذا فشل، منرجع للمحلي */
    suspend fun split(
        key: String, text: String, from: String?, profile: Profile, projects: List<Project>, people: List<Person>, now: Long = System.currentTimeMillis(),
    ): List<Draft> {
        val local = { splitLocal(text, projects.map { it.name }, people.map { it.name }, now) }
        if (key.isBlank()) return local()
        val msg = buildString {
            append("هاد كلام ")
            append(if (from != null) "وصلني برسالة صوتية من $from" else "حكيته أنا")
            append(". طلّع منه كل المهام المنفصلة، وحدة create لكل مهمة، بدون ما تسأل. ")
            append("إذا مهمة لازم تستنى اللي قبلها حط بالـ notes كلمة AFTER_PREVIOUS. ")
            if (from != null) append("إذا الطلب إلي من $from فالمسند إله أنا (ما تحط assignee)، وإذا قال ابعتلي/خبرني فهي متابعة مع $from. ")
            append("الكلام: «").append(text).append("»")
        }
        return runCatching {
            Assistant.ask(key, msg, emptyList(), profile, emptyList(), projects, people, now).actions
                .filterIsInstance<Assistant.Action.Create>()
                .map { c ->
                    Draft(
                        c.title, c.type, c.priority, c.deadline, c.alerts, c.project?.name, c.assignee?.name,
                        afterPrevious = c.notes?.contains("AFTER_PREVIOUS") == true,
                    )
                }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: local()
    }

    // ---------------- تحويل الصوت لنص (Groq Whisper) ----------------

    private const val URL_STT = "https://api.groq.com/openai/v1/audio/transcriptions"

    class SttError(msg: String) : Exception(msg)

    /** بيرجع النص. [wavFallback] بيحوّل الملف لـ WAV إذا Groq رفض الصيغة (opus من واتساب مثلاً) */
    suspend fun transcribe(key: String, audio: File, english: Boolean, wavFallback: (suspend (File) -> File?)? = null): String = withContext(Dispatchers.IO) {
        if (key.isBlank()) throw SttError(if (english) "Add a Groq key in settings to transcribe voice notes" else "أضف مفتاح Groq من الإعدادات لتحويل الرسائل الصوتية إلى نص")
        val first = runCatching { upload(key, audio, english) }
        first.getOrNull()?.let { return@withContext it }
        val e = first.exceptionOrNull()
        if (e is BadFormat && wavFallback != null) {
            val wav = wavFallback(audio) ?: throw SttError(if (english) "Couldn't read this audio file" else "تعذّرت قراءة الملف الصوتي")
            return@withContext upload(key, wav, english)
        }
        throw (e as? SttError) ?: SttError(if (english) "No internet, or Groq didn't answer" else "لا يوجد اتصال بالإنترنت أو لم يردّ Groq")
    }

    private class BadFormat : Exception()

    private fun upload(key: String, file: File, english: Boolean): String {
        val boundary = "nz" + System.nanoTime()
        val c = (URL(URL_STT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15_000; readTimeout = 120_000; doOutput = true
            setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        try {
            c.outputStream.buffered().use { o ->
                fun field(name: String, v: String) {
                    o.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$v\r\n".toByteArray())
                }
                field("model", "whisper-large-v3")
                field("language", if (english) "en" else "ar")
                field("response_format", "json")
                field("temperature", "0")
                o.write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"${file.name}\"\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray())
                file.inputStream().use { it.copyTo(o) }
                o.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val code = c.responseCode
            if (code == 400 || code == 415) throw BadFormat()
            if (code == 401 || code == 403) throw SttError(if (english) "The Groq key isn't working" else "مفتاح Groq لا يعمل، تأكّد منه في الإعدادات")
            if (code == 413) throw SttError(if (english) "The voice note is too long" else "الرسالة الصوتية أطول من المسموح")
            if (code == 429) throw SttError(if (english) "Groq is busy, try in a minute" else "Groq مشغول، جرّب بعد دقيقة")
            if (code !in 200..299) throw SttError("Groq ($code)")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("text").trim()
        } finally { c.disconnect() }
    }
}
