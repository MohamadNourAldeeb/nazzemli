package com.nazzemli.app.util

import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Priority
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * مشاركة مهمة بين جوالين بدون إنترنت: رمز QR أو ملف نظّملي.
 * الرمز فيه نص قصير "NZT1:" + JSON مضغوط بـ base64url. الملف zip فيه task.json والصور.
 */
object TaskShare {
    const val PREFIX = "NZT1:"
    const val FILE_EXT = "nazzemli"

    @Serializable
    data class Payload(
        val v: Int = 1,
        /** اسم المرسل */
        val from: String = "",
        val title: String,
        val notes: String? = null,
        val type: String = ItemType.TASK.name,
        val priority: String = Priority.NORMAL.name,
        val deadlineAt: Long? = null,
        val recurrence: String? = null,
        val project: String? = null,
        val steps: List<String>? = null,
        /** اسم الشخص اللي انبعتت إله (إذا كانت مسندة لحدا) */
        val assignee: String? = null,
        /** أسماء ملفات الصور داخل ملف المشاركة (مع الملف بس) */
        val images: List<String>? = null,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun payload(item: Item, from: String, project: String?, steps: List<String>, assignee: String?, withNotes: Boolean, withSteps: Boolean) = Payload(
        from = from, title = item.title, notes = item.notes.takeIf { withNotes && it.isNotBlank() },
        type = item.type.name, priority = item.priority.name, deadlineAt = item.deadlineAt, recurrence = item.recurrence,
        project = project, steps = steps.takeIf { withSteps && it.isNotEmpty() }, assignee = assignee,
    )

    fun toJson(p: Payload): String = json.encodeToString(Payload.serializer(), p)
    fun fromJson(s: String): Payload? = runCatching { json.decodeFromString(Payload.serializer(), s) }.getOrNull()?.takeIf { it.title.isNotBlank() }

    /** النص اللي بينحط بالرمز */
    fun encode(p: Payload): String {
        val raw = toJson(p).toByteArray()
        val d = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(raw); finish() }
        val out = ByteArrayOutputStream(); val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** بيقرا نص الرمز. بيرجع null إذا مو رمز مهمة من نظّملي */
    fun decode(text: String): Payload? {
        val t = text.trim()
        if (!t.startsWith(PREFIX)) return null
        return runCatching {
            val bytes = Base64.getUrlDecoder().decode(t.removePrefix(PREFIX))
            val inf = Inflater().apply { setInput(bytes) }
            val out = ByteArrayOutputStream(); val buf = ByteArray(1024)
            while (!inf.finished()) { val n = inf.inflate(buf); if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break; out.write(buf, 0, n) }
            inf.end()
            fromJson(out.toString(Charsets.UTF_8.name()))
        }.getOrNull()
    }

    fun typeOf(p: Payload) = runCatching { ItemType.valueOf(p.type) }.getOrDefault(ItemType.TASK)
    fun priorityOf(p: Payload) = runCatching { Priority.valueOf(p.priority) }.getOrDefault(Priority.NORMAL)
}
