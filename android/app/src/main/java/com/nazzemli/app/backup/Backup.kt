package com.nazzemli.app.backup

import com.nazzemli.app.ui.theme.L
import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.nazzemli.app.data.Activity
import com.nazzemli.app.data.AppDatabase
import com.nazzemli.app.data.Attachment
import com.nazzemli.app.data.AttachmentKind
import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Project
import com.nazzemli.app.data.Reminder
import com.nazzemli.app.data.ReminderKind
import com.nazzemli.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable data class PProject(val id: String, val name: String, val color: Long, val isArchived: Boolean, val createdAt: Long, val updatedAt: Long = 0)
@Serializable data class PPerson(val id: String, val name: String, val role: String?, val phone: String?, val color: Long, val isActive: Boolean, val updatedAt: Long = 0)
@Serializable data class PItem(
    val id: String, val title: String, val notes: String, val type: String, val status: String, val priority: String,
    val projectId: String?, val assigneeId: String?, val deadlineAt: Long?, val source: String,
    val createdAt: Long, val updatedAt: Long, val completedAt: Long?, val recurrence: String? = null,
)
@Serializable data class PReminder(val id: String, val itemId: String, val kind: String, val offsetMinutes: Int?, val remindAt: Long, val isFired: Boolean)
@Serializable data class PAttachment(val id: String, val itemId: String, val kind: String, val file: String, val annotated: String?, val createdAt: Long, val sha256: String = "")
@Serializable data class PActivity(val id: String, val itemId: String, val text: String, val at: Long)
@Serializable data class PStep(val id: String, val itemId: String, val text: String, val done: Boolean, val position: Int)
@Serializable data class PLink(val id: String, val blockerId: String, val blockedId: String)
@Serializable data class PProfile(val name: String, val profession: String)

@Serializable
data class BackupFile(
    val version: Int = 2,
    val exportedAt: Long,
    val profile: PProfile,
    val projects: List<PProject>,
    val people: List<PPerson>,
    val items: List<PItem>,
    val reminders: List<PReminder>,
    val attachments: List<PAttachment>,
    val activity: List<PActivity>,
    val steps: List<PStep> = emptyList(),
    val links: List<PLink> = emptyList(),
)

/** نسخة احتياطية محلية: ملف zip فيه البيانات والمرفقات، بتحفظه انت وين ما بدك */
object Backup {
    /** بيترجم معرّفات النسخة 1 (أرقام) لمعرّفات UUID جديدة، مع الحفاظ على الروابط */
    internal fun remap(d: BackupFile): BackupFile {
        val m = HashMap<String, String>()
        fun id(kind: String, old: String) = m.getOrPut("$kind:$old") { com.nazzemli.app.data.newId() }
        fun ref(kind: String, old: String?) = old?.let { o -> m["$kind:$o"] }
        val projects = d.projects.map { it.copy(id = id("p", it.id)) }
        val people = d.people.map { it.copy(id = id("u", it.id)) }
        val items = d.items.map { it.copy(id = id("i", it.id), projectId = ref("p", it.projectId), assigneeId = ref("u", it.assigneeId)) }
        fun item(old: String) = ref("i", old)
        return d.copy(
            version = 2, projects = projects, people = people, items = items,
            reminders = d.reminders.mapNotNull { r -> item(r.itemId)?.let { r.copy(id = id("r", r.id), itemId = it) } },
            attachments = d.attachments.mapNotNull { a -> item(a.itemId)?.let { a.copy(id = id("a", a.id), itemId = it) } },
            activity = d.activity.mapNotNull { a -> item(a.itemId)?.let { a.copy(id = id("l", a.id), itemId = it) } },
            steps = d.steps.mapNotNull { st -> item(st.itemId)?.let { st.copy(id = id("s", st.id), itemId = it) } },
            links = emptyList(),
        )
    }

    // isLenient: نسخ النسخة 1 فيها المعرّفات أرقام، بتنقرا كنصوص وبتاخد معرّفات جديدة
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false; isLenient = true }

    suspend fun export(context: Context, target: Uri): Int = withContext(Dispatchers.IO) {
        val db = AppDatabase.get(context)
        val profile = Repository.get(context).profiles.current()
        val atts = db.attachments().all()
        val data = BackupFile(
            exportedAt = System.currentTimeMillis(),
            profile = PProfile(profile.name, profile.profession.name),
            projects = db.projects().all().map { PProject(it.id, it.name, it.color, it.isArchived, it.createdAt, it.updatedAt) },
            people = db.people().all().map { PPerson(it.id, it.name, it.role, it.phone, it.color, it.isActive, it.updatedAt) },
            items = db.items().all().map {
                PItem(it.id, it.title, it.notes, it.type.name, it.status.name, it.priority.name, it.projectId, it.assigneeId,
                    it.deadlineAt, it.source, it.createdAt, it.updatedAt, it.completedAt, it.recurrence)
            },
            reminders = db.reminders().all().map { PReminder(it.id, it.itemId, it.kind.name, it.offsetMinutes, it.remindAt, it.isFired) },
            attachments = atts.map { PAttachment(it.id, it.itemId, it.kind.name, it.fileName, it.annotatedName, it.createdAt, it.sha256) },
            activity = db.activity().all().map { PActivity(it.id, it.itemId, it.text, it.at) },
            steps = db.steps().all().map { PStep(it.id, it.itemId, it.text, it.done, it.position) },
            links = db.links().all().map { PLink(it.id, it.blockerId, it.blockedId) },
        )
        context.contentResolver.openOutputStream(target)?.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(json.encodeToString(data).toByteArray())
                zip.closeEntry()
                val files = atts.flatMap { listOfNotNull(it.filePath, it.annotatedPath) }.map(::File).filter { it.exists() }
                files.forEach { f ->
                    zip.putNextEntry(ZipEntry("attachments/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: error(L("تعذّر فتح الملف", "Couldn't open the file"))
        data.items.size
    }

    suspend fun import(context: Context, source: Uri): Int = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        var data: BackupFile? = null
        context.contentResolver.openInputStream(source)?.use { input ->
            ZipInputStream(input).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    when {
                        e.name == "backup.json" -> data = json.decodeFromString<BackupFile>(zip.readBytes().decodeToString())
                        e.name.startsWith("attachments/") && !e.isDirectory -> {
                            val name = File(e.name).name
                            FileOutputStream(File(dir, name)).use { zip.copyTo(it) }
                        }
                    }
                    zip.closeEntry()
                    e = zip.nextEntry
                }
            }
        } ?: error(L("تعذّر فتح الملف", "Couldn't open the file"))
        val d0 = data ?: error(L("الملف ليس نسخة احتياطية من نظّملي", "This isn't a Nazzemli backup"))
        // نسخة 1: معرّفات أرقام. منعطي كل سطر معرّف جديد ومنترجم الروابط
        val d = if (d0.version >= 2) d0 else remap(d0)
        val db = AppDatabase.get(context)
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.activity().clear(); db.attachments().clear(); db.reminders().clear()
            db.steps().clear(); db.links().clear()
            db.items().clear(); db.people().clear(); db.projects().clear()
            db.projects().putAll(d.projects.map { Project(it.id, it.name, it.color, it.isArchived, it.createdAt, maxOf(it.updatedAt, now)) })
            db.people().putAll(d.people.map { Person(it.id, it.name, it.role, it.phone, it.color, it.isActive, maxOf(it.updatedAt, now)) })
            db.items().putAll(d.items.map {
                Item(it.id, it.title, it.notes, ItemType.valueOf(it.type), ItemStatus.valueOf(it.status), Priority.valueOf(it.priority),
                    it.projectId, it.assigneeId, it.deadlineAt, it.source, it.createdAt, maxOf(it.updatedAt, now), it.completedAt,
                    recurrence = it.recurrence)
            })
            db.reminders().putAll(d.reminders.map { Reminder(it.id, it.itemId, ReminderKind.valueOf(it.kind), it.offsetMinutes, it.remindAt, it.isFired, now) })
            db.attachments().putAll(d.attachments.map {
                Attachment(it.id, it.itemId, AttachmentKind.valueOf(it.kind), File(it.file).name, it.annotated?.let { a -> File(a).name }, it.sha256, it.createdAt, now)
            })
            db.activity().putAll(d.activity.map { Activity(it.id, it.itemId, it.text, it.at, now) })
            db.steps().putAll(d.steps.map { com.nazzemli.app.data.Step(it.id, it.itemId, it.text, it.done, it.position, now) })
            db.links().putAll(d.links.map { com.nazzemli.app.data.ItemLink(it.id, it.blockerId, it.blockedId, now) })
        }
        val repo = Repository.get(context)
        if (d.profile.name.isNotBlank()) {
            val prof = runCatching { com.nazzemli.app.data.Profession.valueOf(d.profile.profession) }.getOrDefault(com.nazzemli.app.data.Profession.OTHER)
            repo.profiles.save(d.profile.name, prof)
        }
        repo.rescheduleAll()
        d.items.size
    }
}
