package com.nazzemli.desktop.data

import com.nazzemli.desktop.util.Format
import com.nazzemli.desktop.util.QuickParser
import com.nazzemli.desktop.ui.S
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

sealed interface AlertSpec {
    data class Before(val minutes: Int) : AlertSpec
    data class At(val millis: Long) : AlertSpec
}

enum class Profession { ENGINEER, DOCTOR, TEACHER, LAWYER, MANAGER, DEVELOPER, DESIGNER, WORKER, OTHER }
enum class Gender { MALE, FEMALE }

@Serializable
data class Profile(
    val name: String = "",
    val profession: Profession = Profession.OTHER,
    val gender: Gender = Gender.MALE,
    val onboarded: Boolean = false,
    val language: String = "ar",
    val morningEnabled: Boolean = true,
    val morningHour: Int = 8,
    val nudgesEnabled: Boolean = true,
    val rose: Boolean = false,
    val remindNoSync: Boolean = true,
    val startWithWindows: Boolean = true,
    val widgetEnabled: Boolean = true,
    val widgetOnTop: Boolean = false,
    val notifySound: Boolean = true,
) {
    val female: Boolean get() = gender == Gender.FEMALE
}

/** The one place the screens read and write data. [version] ticks on every change so screens reload. */
class Repo(val dir: File) {
    val db = Db(File(dir, "nazzemli.db"))
    val attachDir = File(dir, "attachments").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version
    fun changed() { _version.value = _version.value + 1 }

    // ---------- device & profile ----------
    val deviceId: String = db.getMeta("deviceId") ?: newId().also { db.setMeta("deviceId", it) }

    private val _profile = MutableStateFlow(db.getMeta("profile")?.let { runCatching { json.decodeFromString<Profile>(it) }.getOrNull() } ?: Profile())
    val profile: StateFlow<Profile> = _profile
    fun saveProfile(p: Profile) { db.setMeta("profile", json.encodeToString(Profile.serializer(), p)); _profile.value = p; changed() }

    // ---------- reads ----------
    fun projects() = db.projects()
    fun people() = db.people()
    fun items() = db.items()
    fun item(id: String) = db.item(id)?.takeIf { !it.deleted }
    fun full(items: List<Item>): List<ItemFull> {
        val pr = db.projects().associateBy { it.id }
        val pe = db.people().associateBy { it.id }
        return items.map { ItemFull(it, it.projectId?.let(pr::get), it.assigneeId?.let(pe::get)) }
    }

    private fun log(itemId: String, text: String) = db.put(Activity(itemId = itemId, text = text))

    // ---------- writes ----------
    fun capture(raw: String, forcedType: ItemType? = null, deadline: Long? = null, alerts: List<AlertSpec> = emptyList(),
                projectId: String? = null, assigneeId: String? = null, source: String = "quick"): String {
        val projects = db.projects().filter { !it.isArchived }
        val people = db.people().filter { it.isActive }
        val parsed = QuickParser.parse(raw, projects, people)
        var pid = projectId ?: parsed.project?.id
        db.tx {
            if (pid == null && !parsed.projectQuery.isNullOrBlank()) {
                val p = Project(name = parsed.projectQuery, color = PALETTE[projects.size % PALETTE.size]); db.put(p); pid = p.id
            }
        }
        val aid = assigneeId ?: parsed.person?.id
        val type = forcedType ?: parsed.type ?: if (aid != null) ItemType.FOLLOW_UP else ItemType.TASK
        val item = Item(title = parsed.title, type = type, priority = parsed.priority, projectId = pid, assigneeId = aid, deadlineAt = deadline, source = source)
        db.tx {
            db.put(item)
            log(item.id, S.cur.logCreated)
            aid?.let { id -> db.person(id)?.let { log(item.id, S.cur.logAssigned(it.name)) } }
        }
        if (deadline != null || alerts.isNotEmpty()) setDeadline(item.id, deadline, alerts, logIt = false)
        changed()
        return item.id
    }

    fun update(item: Item) { db.put(item.copy(updatedAt = now())); changed() }

    fun setStatus(itemId: String, status: ItemStatus) {
        val item = db.item(itemId) ?: return
        val t = now()
        db.tx {
            db.put(item.copy(status = status, updatedAt = t, completedAt = if (status == ItemStatus.DONE) t else null))
            log(itemId, when (status) {
                ItemStatus.DONE -> S.cur.logDone
                ItemStatus.CANCELLED -> S.cur.logCancelled
                else -> S.cur.logStatus(S.cur.status(status))
            })
            if (status == ItemStatus.DONE || status == ItemStatus.CANCELLED) cancelReminders(itemId)
        }
        if (status == ItemStatus.DONE && item.status != ItemStatus.DONE) item.recurrence?.let { rule ->
            val base = item.deadlineAt ?: t
            Recurrence.next(rule, base)?.let { next ->
                val n = item.copy(id = newId(), status = ItemStatus.NEW, deadlineAt = next, createdAt = t, updatedAt = t, completedAt = null)
                db.put(n)
                db.stepsFor(itemId).forEach { st -> db.put(st.copy(id = newId(), itemId = n.id, done = false, updatedAt = t)) }
                val alerts = alertsFor(itemId).filterIsInstance<AlertSpec.Before>()
                if (alerts.isNotEmpty()) setDeadline(n.id, next, alerts, logIt = false)
            }
        }
        changed()
    }

    fun toggleDone(itemId: String): Boolean {
        val item = db.item(itemId) ?: return false
        val done = item.status != ItemStatus.DONE
        setStatus(itemId, if (done) ItemStatus.DONE else ItemStatus.NEW)
        return done
    }

    fun assign(itemId: String, personId: String?) {
        val item = db.item(itemId) ?: return
        db.tx {
            db.put(item.copy(assigneeId = personId, updatedAt = now()))
            val name = personId?.let { db.person(it)?.name }
            log(itemId, if (name != null) S.cur.logAssigned(name) else S.cur.logUnassigned)
        }
        changed()
    }

    fun moveToProject(itemId: String, projectId: String?) {
        val item = db.item(itemId) ?: return
        db.tx { db.put(item.copy(projectId = projectId, updatedAt = now())); log(itemId, if (projectId != null) S.cur.logMoved else S.cur.logToInbox) }
        changed()
    }

    fun delete(itemId: String) {
        val item = db.item(itemId) ?: return
        val t = now()
        db.tx {
            db.put(item.copy(deleted = true, updatedAt = t))
            db.remindersFor(itemId).forEach { db.put(it.copy(deleted = true, updatedAt = t)) }
            db.attachmentsFor(itemId).forEach { db.put(it.copy(deleted = true, updatedAt = t)) }
        }
        changed()
    }

    private fun cancelReminders(itemId: String) {
        val t = now()
        db.remindersFor(itemId).filter { !it.isFired }.forEach { db.put(it.copy(deleted = true, updatedAt = t)) }
    }

    fun setDeadline(itemId: String, deadline: Long?, alerts: List<AlertSpec>, logIt: Boolean = true) {
        val item = db.item(itemId) ?: return
        val t = now()
        db.tx {
            db.remindersFor(itemId).forEach { db.put(it.copy(deleted = true, updatedAt = t)) }
            db.put(item.copy(deadlineAt = deadline, updatedAt = t))
            alerts.forEach { a ->
                when (a) {
                    is AlertSpec.Before -> if (deadline != null) {
                        val at = deadline - a.minutes * Format.MINUTE
                        if (at > t) db.put(Reminder(itemId = itemId, kind = ReminderKind.BEFORE_DEADLINE, offsetMinutes = a.minutes, remindAt = at))
                    }
                    is AlertSpec.At -> if (a.millis > t) db.put(Reminder(itemId = itemId, kind = ReminderKind.AT_TIME, remindAt = a.millis))
                }
            }
            if (deadline != null && deadline > t) db.put(Reminder(itemId = itemId, kind = ReminderKind.OVERDUE, remindAt = deadline + Format.MINUTE))
            if (logIt) log(itemId, if (deadline != null) S.cur.logDeadline(Format.relative(deadline)) else S.cur.logDeadlineRemoved)
        }
        changed()
    }

    fun alertsFor(itemId: String): List<AlertSpec> = db.remindersFor(itemId).filter { !it.isFired }.mapNotNull {
        when (it.kind) {
            ReminderKind.BEFORE_DEADLINE -> it.offsetMinutes?.let { m -> AlertSpec.Before(m) }
            ReminderKind.AT_TIME -> AlertSpec.At(it.remindAt)
            ReminderKind.OVERDUE -> null
        }
    }

    fun snooze(itemId: String, minutes: Int = 60) {
        db.put(Reminder(itemId = itemId, kind = ReminderKind.AT_TIME, remindAt = now() + minutes * Format.MINUTE))
        log(itemId, S.cur.logSnoozed(Format.duration(minutes)))
        changed()
    }

    fun postponeToToday(itemIds: List<String>) {
        val t = now()
        db.tx {
            itemIds.forEach { id ->
                val i = db.item(id) ?: return@forEach
                val c = java.util.Calendar.getInstance().apply { timeInMillis = i.deadlineAt ?: t }
                val target = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, c.get(java.util.Calendar.HOUR_OF_DAY)); set(java.util.Calendar.MINUTE, c.get(java.util.Calendar.MINUTE))
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis.let { if (it < t) Format.endOfDay(t) - Format.MINUTE * 59 else it }
                db.put(i.copy(deadlineAt = target, updatedAt = t))
                log(id, S.cur.logDeadline(Format.relative(target)))
            }
        }
        changed()
    }

    fun markFired(r: Reminder) { db.put(r.copy(isFired = true, updatedAt = now())) }

    // ---------- dependencies ----------
    fun blockersOf(itemId: String): List<Item> = db.links().filter { it.blockedId == itemId }.mapNotNull { item(it.blockerId) }
    fun isBlocked(itemId: String, links: List<ItemLink> = db.links(), items: Map<String, Item>? = null): Boolean =
        links.any { it.blockedId == itemId && ((items?.get(it.blockerId) ?: item(it.blockerId))?.isOpen == true) }
    fun addBlocker(itemId: String, blockerId: String) { if (itemId != blockerId) { db.put(ItemLink(blockerId = blockerId, blockedId = itemId)); changed() } }
    fun removeBlocker(itemId: String, blockerId: String) {
        db.links().filter { it.blockedId == itemId && it.blockerId == blockerId }.forEach { db.put(it.copy(deleted = true, updatedAt = now())) }; changed()
    }

    // ---------- steps ----------
    fun steps(itemId: String) = db.stepsFor(itemId)
    fun addStep(itemId: String, text: String) {
        if (text.isBlank()) return
        val pos = (db.stepsFor(itemId).maxOfOrNull { it.position } ?: -1) + 1
        db.put(Step(itemId = itemId, text = text.trim(), position = pos)); touch(itemId); changed()
    }
    fun toggleStep(s: Step) { db.put(s.copy(done = !s.done, updatedAt = now())); changed() }
    fun renameStep(s: Step, text: String) { db.put(s.copy(text = text, updatedAt = now())); changed() }
    fun deleteStep(s: Step) { db.put(s.copy(deleted = true, updatedAt = now())); changed() }
    private fun touch(itemId: String) { db.item(itemId)?.let { db.put(it.copy(updatedAt = now())) } }

    // ---------- projects & people ----------
    fun addProject(name: String, color: Long = PALETTE[db.projects().size % PALETTE.size]): Project =
        Project(name = name.trim(), color = color).also { db.put(it); changed() }
    fun updateProject(p: Project) { db.put(p.copy(updatedAt = now())); changed() }
    fun deleteProject(p: Project) {
        val t = now()
        db.tx {
            db.put(p.copy(deleted = true, updatedAt = t))
            db.items().filter { it.projectId == p.id }.forEach { db.put(it.copy(projectId = null, updatedAt = t)) }
        }
        changed()
    }
    fun addPerson(name: String, role: String?, phone: String?, color: Long = PALETTE[db.people().size % PALETTE.size], team: String? = null): Person =
        Person(name = name.trim(), role = role?.ifBlank { null }, phone = phone?.ifBlank { null }, color = color, team = team?.trim()?.ifBlank { null }).also { db.put(it); changed() }
    fun updatePerson(p: Person) { db.put(p.copy(updatedAt = now())); changed() }
    fun deletePerson(p: Person) {
        val t = now()
        db.tx {
            db.put(p.copy(deleted = true, updatedAt = t))
            db.items().filter { it.assigneeId == p.id }.forEach { db.put(it.copy(assigneeId = null, updatedAt = t)) }
        }
        changed()
    }

    // ---------- attachments ----------
    fun addAttachment(itemId: String, src: File): Attachment? = runCatching {
        val ext = src.extension.lowercase().ifBlank { "jpg" }
        val kind = when (ext) {
            in setOf("mp4", "mov", "mkv", "webm", "avi", "3gp") -> AttachmentKind.VIDEO
            in setOf("ogg", "opus", "m4a", "wav", "mp3", "aac", "amr") -> AttachmentKind.AUDIO
            else -> AttachmentKind.IMAGE
        }
        val name = "a_${now()}_${(0..9999).random()}.$ext"
        val dst = File(attachDir, name)
        src.copyTo(dst)
        val a = Attachment(itemId = itemId, kind = kind, fileName = name, sha256 = sha256(dst))
        db.tx { db.put(a); log(itemId, when (kind) { AttachmentKind.VIDEO -> S.cur.logVideo; AttachmentKind.AUDIO -> com.nazzemli.desktop.ui.tr("أُضيف تسجيل صوتي", "Added a voice note"); else -> S.cur.logImage }) }
        changed(); a
    }.getOrNull()

    fun deleteAttachment(a: Attachment) { db.put(a.copy(deleted = true, updatedAt = now())); changed() }
    fun attachmentFile(a: Attachment) = File(attachDir, a.displayName)

    // ---------- summaries ----------
    data class DaySummary(val openToday: Int, val overdue: Int, val doneToday: Int, val newToday: Int, val nextTitle: String?)

    fun daySummary(): DaySummary {
        val t = now(); val sod = Format.startOfDay(t); val eod = Format.endOfDay(t)
        val all = db.items(); val open = all.filter { it.isOpen }
        val today = open.filter { it.deadlineAt != null && it.deadlineAt in t..eod }.sortedBy { it.deadlineAt }
        return DaySummary(today.size, open.count { it.deadlineAt != null && it.deadlineAt < t },
            all.count { it.status == ItemStatus.DONE && (it.completedAt ?: 0) >= sod }, all.count { it.createdAt >= sod }, today.firstOrNull()?.title)
    }

    companion object {
        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { ins -> val buf = ByteArray(64 * 1024); while (true) { val n = ins.read(buf); if (n <= 0) break; md.update(buf, 0, n) } }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

object Recurrence {
    private val days = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
    fun next(rule: String, from: Long): Long? {
        val c = java.util.Calendar.getInstance().apply { timeInMillis = from }
        val kind = rule.substringBefore(':'); val arg = rule.substringAfter(':', "")
        when (kind) {
            "DAILY" -> c.add(java.util.Calendar.DAY_OF_YEAR, 1)
            "WEEKLY" -> {
                val set = arg.split(',').mapNotNull { d -> days.indexOf(d.trim()).takeIf { it >= 0 } }.toSet().ifEmpty { setOf(c.get(java.util.Calendar.DAY_OF_WEEK) - 1) }
                do c.add(java.util.Calendar.DAY_OF_YEAR, 1) while ((c.get(java.util.Calendar.DAY_OF_WEEK) - 1) !in set)
            }
            "MONTHLY" -> { val d = arg.toIntOrNull() ?: c.get(java.util.Calendar.DAY_OF_MONTH); c.add(java.util.Calendar.MONTH, 1); c.set(java.util.Calendar.DAY_OF_MONTH, minOf(d, c.getActualMaximum(java.util.Calendar.DAY_OF_MONTH))) }
            "YEARLY" -> c.add(java.util.Calendar.YEAR, 1)
            else -> return null
        }
        return c.timeInMillis
    }
}
