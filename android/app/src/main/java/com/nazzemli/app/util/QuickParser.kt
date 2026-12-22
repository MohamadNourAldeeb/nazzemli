package com.nazzemli.app.util

import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Project

/**
 * بيفهم الكتابة السريعة:
 *  #اسم_المشروع  ->  المشروع
 *  @اسم_الشخص    ->  المسند إله
 *  !              ->  أولوية عالية،  !!  -> عاجلة
 *  كلمة بأول السطر: فكرة / بغ / خطأ / متابعة / مهمة -> النوع
 */
data class ParsedCapture(
    val title: String,
    val project: Project?,
    val projectQuery: String?,
    val person: Person?,
    val personQuery: String?,
    val priority: Priority,
    val type: ItemType?,
)

object QuickParser {
    private val tag = Regex("""#([\p{L}\p{N}_]+)""")
    private val mention = Regex("""@([\p{L}\p{N}_]+)""")
    private val bang = Regex("""(^|\s)(!{1,2})(?=\s|$)""")

    private fun norm(s: String) = s.replace('_', ' ').replace("ـ", "").trim()
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ة', 'ه').replace('ى', 'ي')

    fun parse(raw: String, projects: List<Project>, people: List<Person>): ParsedCapture {
        var text = raw
        val pq = tag.find(text)?.groupValues?.get(1)
        val mq = mention.find(text)?.groupValues?.get(1)
        val bangs = bang.find(text)?.groupValues?.get(2)

        val project = pq?.let { q ->
            val n = norm(q)
            projects.firstOrNull { norm(it.name) == n }
                ?: projects.firstOrNull { norm(it.name).contains(n) || n.contains(norm(it.name)) }
        }
        val person = mq?.let { q ->
            val n = norm(q)
            people.firstOrNull { norm(it.name) == n } ?: people.firstOrNull { norm(it.name).startsWith(n) }
        }
        val priority = when (bangs) {
            "!!" -> Priority.URGENT
            "!" -> Priority.HIGH
            else -> Priority.NORMAL
        }

        text = text.replace(tag, "").replace(mention, "").replace(bang, " ")
        val words = text.trim().split(Regex("\\s+"))
        val first = words.firstOrNull()?.let { norm(it) }
        val type = when (first) {
            "فكره" -> ItemType.IDEA
            "بغ", "خطا", "مشكله" -> ItemType.BUG
            "متابعه", "تابع", "اسال", "ذكر" -> ItemType.FOLLOW_UP
            "مهمه" -> ItemType.TASK
            else -> null
        }
        // إذا الكلمة الأولى نوع صريح (فكرة/بغ/مهمة) منشيلها من العنوان، أما الأفعال (تابع/اسأل) منخليها
        val dropFirst = first in setOf("فكره", "بغ", "خطا", "متابعه", "مهمه")
        val title = (if (dropFirst) words.drop(1) else words).joinToString(" ").trim()
            .trimStart(':', '-', '،').trim()

        return ParsedCapture(
            title = title.ifBlank { raw.trim() },
            project = project,
            projectQuery = pq?.replace('_', ' '),
            person = person,
            personQuery = mq?.replace('_', ' '),
            priority = priority,
            type = type,
        )
    }
}
