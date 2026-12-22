package com.nazzemli.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.io.File
import java.util.UUID

/*
 * كل سطر بقاعدة البيانات إله معرّف عشوائي (UUID) ووقت آخر تعديل وعلامة حذف،
 * لحتى الجوال والحاسوب يقدروا يدمجوا تغييراتهم بدون ما تتضارب المعرّفات.
 * نفس الأشكال المستعملة بنسخة الحاسوب (sync-spec/kotlin/Model.kt).
 */

fun newId(): String = UUID.randomUUID().toString()
fun nowMs(): Long = System.currentTimeMillis()

enum class ItemType(val ar: String, private val en: String) {
    IDEA("فكرة", "Idea"), TASK("مهمة", "Task"), BUG("خطأ", "Bug"), FOLLOW_UP("متابعة", "Follow-up");
    val label: String get() = if (com.nazzemli.app.util.Messages.english) en else ar
}

enum class ItemStatus(val ar: String, private val en: String) {
    NEW("جديدة", "New"), IN_PROGRESS("قيد التنفيذ", "In progress"), DONE("منجزة", "Done"), CANCELLED("ملغاة", "Cancelled");
    val label: String get() = if (com.nazzemli.app.util.Messages.english) en else ar
}

enum class Priority(val ar: String, private val en: String) {
    NORMAL("عادية", "Normal"), HIGH("عالية", "High"), URGENT("عاجلة", "Urgent");
    val label: String get() = if (com.nazzemli.app.util.Messages.english) en else ar
}

enum class ReminderKind { BEFORE_DEADLINE, AT_TIME, OVERDUE }

enum class AttachmentKind { IMAGE, VIDEO, AUDIO }

@Serializable
@Entity(tableName = "projects")
data class Project(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val color: Long,
    val isArchived: Boolean = false,
    val createdAt: Long = nowMs(),
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Serializable
@Entity(tableName = "people")
data class Person(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val role: String? = null,
    val phone: String? = null,
    val color: Long,
    val isActive: Boolean = true,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
    /** اسم الفريق (فريق التطوير، فريق التصميم...)، أو null */
    val team: String? = null,
)

@Serializable
@Entity(
    tableName = "items",
    indices = [Index("projectId"), Index("assigneeId"), Index("status"), Index("deadlineAt"), Index("updatedAt")],
)
data class Item(
    @PrimaryKey val id: String = newId(),
    val title: String,
    val notes: String = "",
    val type: ItemType = ItemType.TASK,
    val status: ItemStatus = ItemStatus.NEW,
    val priority: Priority = Priority.NORMAL,
    val projectId: String? = null,
    val assigneeId: String? = null,
    val deadlineAt: Long? = null,
    val source: String = "كتابة سريعة",
    val createdAt: Long = nowMs(),
    val updatedAt: Long = nowMs(),
    val completedAt: Long? = null,
    val deleted: Boolean = false,
    /** التكرار: DAILY أو WEEKLY:SU,MO أو MONTHLY:15 أو YEARLY:03-21، أو null */
    val recurrence: String? = null,
) {
    val isOpen: Boolean get() = !deleted && (status == ItemStatus.NEW || status == ItemStatus.IN_PROGRESS)
}

@Serializable
@Entity(tableName = "reminders", indices = [Index("itemId")])
data class Reminder(
    @PrimaryKey val id: String = newId(),
    val itemId: String,
    val kind: ReminderKind,
    val offsetMinutes: Int? = null,
    val remindAt: Long,
    val isFired: Boolean = false,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

@Serializable
@Entity(tableName = "attachments", indices = [Index("itemId")])
data class Attachment(
    @PrimaryKey val id: String = newId(),
    val itemId: String,
    val kind: AttachmentKind,
    /** اسم الملف داخل مجلد attachments تبع التطبيق (مو مسار كامل، لحتى ينقل بين الأجهزة) */
    val fileName: String,
    val annotatedName: String? = null,
    val sha256: String = "",
    val createdAt: Long = nowMs(),
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
) {
    val filePath: String get() = File(Files.attachDir, fileName).absolutePath
    val annotatedPath: String? get() = annotatedName?.let { File(Files.attachDir, it).absolutePath }
    val displayPath: String get() = annotatedPath ?: filePath
}

@Serializable
@Entity(tableName = "activity", indices = [Index("itemId")])
data class Activity(
    @PrimaryKey val id: String = newId(),
    val itemId: String,
    val text: String,
    val at: Long = nowMs(),
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

/** خطوات المهمة (قائمة تحقق صغيرة جوّا المهمة) */
@Serializable
@Entity(tableName = "steps", indices = [Index("itemId")])
data class Step(
    @PrimaryKey val id: String = newId(),
    val itemId: String,
    val text: String,
    val done: Boolean = false,
    val position: Int = 0,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

/** ربط المهام: المهمة [blockedId] ما بتبلّش قبل ما تخلص [blockerId] */
@Serializable
@Entity(tableName = "item_links", indices = [Index("blockerId"), Index("blockedId")])
data class ItemLink(
    @PrimaryKey val id: String = newId(),
    val blockerId: String,
    val blockedId: String,
    val updatedAt: Long = nowMs(),
    val deleted: Boolean = false,
)

/** مفتاح وقيمة: معرّف الجهاز، مؤشرات المزامنة، آخر ملخص... */
@Entity(tableName = "meta")
data class Meta(@PrimaryKey val key: String, val value: String)

data class ItemFull(
    @Embedded val item: Item,
    @Relation(parentColumn = "projectId", entityColumn = "id")
    val project: Project?,
    @Relation(parentColumn = "assigneeId", entityColumn = "id")
    val person: Person?,
)

/** مكان ملفات المرفقات، بيتحدد مرة وحدة لما يقلع التطبيق */
object Files {
    @Volatile var attachDir: File = File("attachments")
}
