package com.nazzemli.app.data

import com.nazzemli.app.ui.theme.L
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.MimeTypeMap
import com.nazzemli.app.reminders.Notifier
import com.nazzemli.app.reminders.Scheduler
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.QuickParser
import com.nazzemli.app.widget.CaptureWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** طلب تنبيه قبل الديدلاين (بالدقايق) أو تنبيه بوقت محدد */
sealed interface AlertSpec {
    data class Before(val minutes: Int) : AlertSpec
    data class At(val millis: Long) : AlertSpec
}

class Repository(private val context: Context, private val db: AppDatabase, val profiles: ProfileStore) {

    val items: Flow<List<ItemFull>> = db.items().observeAll()
    val projects: Flow<List<Project>> = db.projects().observeActive()
    val people: Flow<List<Person>> = db.people().observeActive()

    fun item(id: String) = db.items().observe(id)
    fun reminders(itemId: String) = db.reminders().observeForItem(itemId)
    fun attachments(itemId: String) = db.attachments().observeForItem(itemId)
    fun activity(itemId: String) = db.activity().observeForItem(itemId)
    fun project(id: String) = db.projects().observe(id)
    fun person(id: String) = db.people().observe(id)
    fun steps(itemId: String) = db.steps().observeForItem(itemId)
    suspend fun stepsOnce(itemId: String) = db.steps().forItem(itemId)
    val stepCounts: Flow<List<StepCount>> = db.steps().observeCounts()
    val links: Flow<List<ItemLink>> = db.links().observeAll()
    val database: AppDatabase get() = db

    init {
        Files.attachDir = File(context.filesDir, "attachments").apply { mkdirs() }
    }

    private suspend fun log(itemId: String, text: String) = db.activity().put(Activity(itemId = itemId, text = text))

    suspend fun refreshWidget() {
        runCatching { CaptureWidget.refresh(context) }
        runCatching { com.nazzemli.app.widget.TodayWidget.refresh(context) }
    }

    // ---------------- الكتابة السريعة ----------------

    suspend fun capture(
        raw: String,
        forcedType: ItemType?,
        deadline: Long?,
        alerts: List<AlertSpec>,
        media: List<Uri>,
        source: String = "كتابة سريعة",
        recurrence: String? = null,
        steps: List<String> = emptyList(),
    ): String {
        // مهمة متكررة بلا موعد: موعدها أول مرة تحين فيها (الساعة 9 صباحاً)
        @Suppress("NAME_SHADOWING")
        val deadline = deadline ?: recurrence?.let { com.nazzemli.app.util.Recurrence.parse(it)?.first(nowMs()) }
        val projects = db.projects().all().filter { !it.isArchived }
        val people = db.people().all().filter { it.isActive }
        val parsed = QuickParser.parse(raw, projects, people)
        var projectId = parsed.project?.id
        // مشروع جديد إذا كتب #اسم ما موجود
        if (projectId == null && !parsed.projectQuery.isNullOrBlank()) {
            projectId = Project(name = parsed.projectQuery, color = Palette.projectColors[projects.size % Palette.projectColors.size]).also { db.projects().put(it) }.id
        }
        val type = forcedType ?: parsed.type ?: if (parsed.person != null) ItemType.FOLLOW_UP else ItemType.TASK
        val id = newId()
        db.items().put(
            Item(
                id = id,
                recurrence = recurrence,
                title = parsed.title,
                type = type,
                priority = parsed.priority,
                projectId = projectId,
                assigneeId = parsed.person?.id,
                deadlineAt = deadline,
                source = source,
            ),
        )
        log(id, L("أُنشئت من ", "Created from ") + Format.source(source))
        parsed.person?.let { log(id, L("أُسندت إلى ${it.name}", "Assigned to ${it.name}")) }
        if (deadline != null || alerts.isNotEmpty()) setDeadline(id, deadline, alerts, logIt = false)
        media.forEach { addAttachment(id, it) }
        steps.filter { it.isNotBlank() }.forEachIndexed { i, t -> db.steps().put(Step(itemId = id, text = t.trim(), position = i)) }
        refreshWidget()
        return id
    }

    // ---------------- تعديل العناصر ----------------

    suspend fun setNotes(id: String, notes: String) {
        val it = db.items().get(id) ?: return
        db.items().put(it.copy(notes = notes, updatedAt = nowMs()))
    }

    suspend fun update(item: Item) {
        db.items().put(item.copy(updatedAt = System.currentTimeMillis()))
        refreshWidget()
    }

    suspend fun setStatus(itemId: String, status: ItemStatus) {
        val item = db.items().get(itemId) ?: return
        if (item.status == status) return
        val now = System.currentTimeMillis()
        db.items().put(
            item.copy(
                status = status,
                updatedAt = now,
                completedAt = if (status == ItemStatus.DONE) now else null,
            ),
        )
        when (status) {
            ItemStatus.DONE -> {
                log(itemId, L("أُنجزت، الحمد لله", "Done"))
                cancelReminders(itemId)
                Notifier.cancel(context, itemId)
                spawnNextOccurrence(item)
                unblockedBy(itemId)
            }
            ItemStatus.CANCELLED -> {
                log(itemId, L("أُلغيت", "Cancelled"))
                cancelReminders(itemId)
            }
            else -> {
                log(itemId, L("صارت ", "Now ") + status.label)
                // رجعت مفتوحة: منرجع نجدول التنبيهات اللي لسا ما إجا وقتها
                if (item.status == ItemStatus.DONE || item.status == ItemStatus.CANCELLED) {
                    db.reminders().forItem(itemId).filter { !it.isFired && it.remindAt > now }
                        .forEach { Scheduler.schedule(context, it) }
                }
            }
        }
        refreshWidget()
    }

    suspend fun toggleDone(itemId: String): Boolean {
        val item = db.items().get(itemId) ?: return false
        val done = item.status != ItemStatus.DONE
        setStatus(itemId, if (done) ItemStatus.DONE else ItemStatus.IN_PROGRESS)
        return done
    }

    suspend fun assign(itemId: String, personId: String?) {
        val item = db.items().get(itemId) ?: return
        db.items().put(item.copy(assigneeId = personId, updatedAt = System.currentTimeMillis()))
        val name = personId?.let { db.people().get(it)?.name }
        log(itemId, if (name != null) L("أُسندت إلى $name", "Assigned to $name") else L("أُزيل الإسناد", "Unassigned"))
    }

    suspend fun moveToProject(itemId: String, projectId: String?) {
        val item = db.items().get(itemId) ?: return
        db.items().put(item.copy(projectId = projectId, updatedAt = System.currentTimeMillis()))
        log(itemId, if (projectId != null) L("فُرزت إلى مشروع", "Moved to a project") else L("أُعيدت إلى الوارد", "Back to Inbox"))
    }

    suspend fun delete(itemId: String) {
        val item = db.items().get(itemId) ?: return
        cancelReminders(itemId)
        Notifier.cancel(context, itemId)
        val now = nowMs()
        // حذف "بعلامة" لحتى يوصل للحاسوب بالمزامنة
        db.reminders().deleteForItem(itemId, now)
        db.attachments().forItem(itemId).forEach { deleteAttachmentFiles(it); db.attachments().put(it.copy(deleted = true, updatedAt = now)) }
        db.activity().deleteForItem(itemId, now)
        db.steps().deleteForItem(itemId, now)
        db.links().deleteForItem(itemId, now)
        db.items().put(item.copy(deleted = true, updatedAt = now))
        refreshWidget()
    }

    // ---------------- الديدلاين والتنبيهات ----------------

    private suspend fun cancelReminders(itemId: String) {
        db.reminders().forItem(itemId).forEach { Scheduler.cancel(context, it.id) }
    }

    /**
     * بيحط الديدلاين وبيعيد حساب كل التنبيهات:
     * تنبيه قبل كل مدة مختارة + تنبيه "متأخر" وقت الديدلاين نفسه.
     */
    suspend fun setDeadline(itemId: String, deadline: Long?, alerts: List<AlertSpec>, logIt: Boolean = true) {
        val item = db.items().get(itemId) ?: return
        cancelReminders(itemId)
        db.reminders().deleteForItem(itemId)
        db.items().put(item.copy(deadlineAt = deadline, updatedAt = System.currentTimeMillis()))
        val now = System.currentTimeMillis()
        val list = mutableListOf<Reminder>()
        alerts.forEach { a ->
            when (a) {
                is AlertSpec.Before -> if (deadline != null) {
                    val at = deadline - a.minutes * Format.MINUTE
                    if (at > now) list += Reminder(itemId = itemId, kind = ReminderKind.BEFORE_DEADLINE, offsetMinutes = a.minutes, remindAt = at)
                }
                is AlertSpec.At -> if (a.millis > now) list += Reminder(itemId = itemId, kind = ReminderKind.AT_TIME, remindAt = a.millis)
            }
        }
        if (deadline != null && deadline > now) {
            list += Reminder(itemId = itemId, kind = ReminderKind.OVERDUE, remindAt = deadline + Format.MINUTE)
        }
        list.forEach { r ->
            db.reminders().put(r)
            Scheduler.schedule(context, r)
        }
        if (logIt) log(itemId, if (deadline != null) L("الموعد: ", "Due: ") + Format.relative(deadline) else L("أُزيل الموعد", "Due date removed"))
        refreshWidget()
    }

    suspend fun snooze(itemId: String, minutes: Int = 60) {
        val at = System.currentTimeMillis() + minutes * Format.MINUTE
        val r = Reminder(itemId = itemId, kind = ReminderKind.AT_TIME, remindAt = at)
        db.reminders().put(r)
        Scheduler.schedule(context, r)
        log(itemId, L("أُجّلت ", "Snoozed ") + Format.duration(minutes))
    }

    /** تأجيل لبكرا الصبح (9:00) أو لساعة الصبح المختارة. بيرجع الوقت الجديد */
    suspend fun snoozeTomorrow(itemId: String, hour: Int = 9): Long {
        val c = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, hour); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        val r = Reminder(itemId = itemId, kind = ReminderKind.AT_TIME, remindAt = c.timeInMillis)
        db.reminders().put(r)
        Scheduler.schedule(context, r)
        log(itemId, L("أُجّلت إلى صباح الغد", "Snoozed to tomorrow morning"))
        return c.timeInMillis
    }

    /** مهام اليوم والمتأخر لرسالة الصبح: العنوان مع الوقت، المتأخر بالأول */
    suspend fun morningLines(max: Int = 5): Pair<List<String>, Int> {
        val now = System.currentTimeMillis()
        val eod = Format.endOfDay(now)
        val due = db.items().all().filter { it.isOpen && it.deadlineAt != null && it.deadlineAt <= eod }
            .sortedWith(compareByDescending<Item> { it.priority.ordinal }.thenBy { it.deadlineAt })
        val lines = due.take(max).map { i ->
            val t = i.title.replace(Regex("[#@!]"), " ").replace(Regex("\\s+"), " ").trim().take(60)
            val d = i.deadlineAt!!
            if (d < now) "$t · ${com.nazzemli.app.util.Messages.N.overdueTag}" else "$t · ${Format.time(d)}"
        }
        return lines to (due.size - lines.size).coerceAtLeast(0)
    }

    suspend fun projectName(id: String?): String? = id?.let { pid -> db.projects().all().firstOrNull { it.id == pid }?.name }

    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        db.reminders().pending().forEach { r ->
            val item = db.items().get(r.itemId)
            if (item != null && item.isOpen) {
                if (r.remindAt > now - Format.DAY) Scheduler.schedule(context, r)
            }
        }
        val p = profiles.current()
        if (p.morningEnabled) Scheduler.scheduleMorning(context, p.morningHour) else Scheduler.cancelMorning(context)
        if (p.nudgesEnabled) Scheduler.scheduleNudges(context) else Scheduler.cancelNudges(context)
    }

    data class DaySummary(val openToday: Int, val overdue: Int, val doneToday: Int, val newToday: Int, val nextTitle: String?)

    suspend fun daySummary(): DaySummary {
        val now = System.currentTimeMillis()
        val sod = Format.startOfDay(now)
        val eod = Format.endOfDay(now)
        val all = db.items().all()
        val open = all.filter { it.isOpen }
        val today = open.filter { it.deadlineAt != null && it.deadlineAt in now..eod }.sortedBy { it.deadlineAt }
        return DaySummary(
            openToday = today.size,
            overdue = open.count { it.deadlineAt != null && it.deadlineAt < now },
            doneToday = all.count { it.status == ItemStatus.DONE && (it.completedAt ?: 0) >= sod },
            newToday = all.count { it.createdAt >= sod },
            nextTitle = today.firstOrNull()?.title,
        )
    }

    suspend fun markFired(r: Reminder) = db.reminders().put(r.copy(isFired = true, updatedAt = nowMs()))
    suspend fun reminder(id: String) = db.reminders().get(id)
    suspend fun itemNow(id: String) = db.items().get(id)
    suspend fun countDueToday() = db.items().countDueBy(Format.endOfDay())

    // ---------------- المرفقات ----------------

    val attachDir: File get() = Files.attachDir.apply { mkdirs() }

    private fun sha256(f: File): String = runCatching {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins -> val buf = ByteArray(64 * 1024); while (true) { val n = ins.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    suspend fun addAttachment(itemId: String, uri: Uri): String? = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val mime = cr.getType(uri) ?: "image/jpeg"
        val kind = when { mime.startsWith("video") -> AttachmentKind.VIDEO; mime.startsWith("audio") -> AttachmentKind.AUDIO; else -> AttachmentKind.IMAGE }
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: when (kind) { AttachmentKind.VIDEO -> "mp4"; AttachmentKind.AUDIO -> "ogg"; else -> "jpg" }
        val file = File(attachDir, "a_${System.currentTimeMillis()}_${(0..9999).random()}.$ext")
        val ok = runCatching {
            cr.openInputStream(uri)?.use { input -> FileOutputStream(file).use { input.copyTo(it) } } != null
        }.getOrDefault(false)
        if (!ok) return@withContext null
        val id = newId()
        db.attachments().put(Attachment(id = id, itemId = itemId, kind = kind, fileName = file.name, sha256 = sha256(file)))
        log(itemId, if (kind == AttachmentKind.VIDEO) L("أُضيف فيديو", "Video added") else L("أُضيفت صورة", "Photo added"))
        id
    }

    suspend fun attachment(id: String) = db.attachments().get(id)

    /** بيرفق تسجيل صوتي (نسخة لكل مهمة لحتى حذف وحدة ما يأثر على الباقي) */
    suspend fun addAudio(itemId: String, src: File) = withContext(Dispatchers.IO) {
        val f = File(attachDir, "a_${System.currentTimeMillis()}_${(0..9999).random()}.${src.extension.ifBlank { "ogg" }}")
        if (runCatching { src.copyTo(f, overwrite = true) }.isFailure) return@withContext
        db.attachments().put(Attachment(itemId = itemId, kind = AttachmentKind.AUDIO, fileName = f.name, sha256 = sha256(f)))
        log(itemId, L("أُرفق التسجيل الصوتي", "Voice note attached"))
    }

    /** بيضيف المهام اللي طلعت من كلام طويل. اللي "بعد اللي قبلها" بتنربط بالسابقة */
    suspend fun addDrafts(drafts: List<com.nazzemli.app.util.VoiceSplit.Draft>, source: String, audio: File?, toInbox: Boolean = false): List<String> {
        val ids = mutableListOf<String>()
        var prev: String? = null
        for (d in drafts) {
            val raw = buildString {
                append(d.title)
                if (!toInbox) {
                    d.project?.let { append(" #").append(it.trim().replace(Regex("\\s+"), "_")) }
                    d.person?.let { append(" @").append(it.trim().replace(Regex("\\s+"), "_")) }
                }
                when (d.priority) { Priority.URGENT -> append(" !!"); Priority.HIGH -> append(" !"); else -> {} }
            }
            val alerts = if (d.deadline == null) emptyList() else d.alertsBefore.ifEmpty { listOf(60) }.map { AlertSpec.Before(it) }
            val id = capture(raw, d.type, d.deadline, alerts, emptyList(), source)
            if (audio != null) addAudio(id, audio)
            if (d.afterPrevious && prev != null) addLink(prev, id)
            ids += id; prev = id
        }
        return ids
    }

    suspend fun saveAnnotated(attachmentId: String, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val a = db.attachments().get(attachmentId) ?: return@withContext
        a.annotatedPath?.let { File(it).delete() }
        val file = File(attachDir, "ann_${a.id}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        db.attachments().put(a.copy(annotatedName = file.name, updatedAt = nowMs()))
        log(a.itemId, L("حُدّد موضع الخطأ على الصورة", "Problem marked on photo"))
    }

    suspend fun clearAnnotated(attachmentId: String) = withContext(Dispatchers.IO) {
        val a = db.attachments().get(attachmentId) ?: return@withContext
        a.annotatedPath?.let { File(it).delete() }
        db.attachments().put(a.copy(annotatedName = null, updatedAt = nowMs()))
    }

    private fun deleteAttachmentFiles(a: Attachment) {
        File(a.filePath).delete()
        a.annotatedPath?.let { File(it).delete() }
    }

    suspend fun deleteAttachment(a: Attachment) {
        deleteAttachmentFiles(a)
        db.attachments().put(a.copy(deleted = true, updatedAt = nowMs()))
    }


    suspend fun moveDeadlineToToday(itemId: String) {
        val item = db.items().get(itemId) ?: return
        val old = item.deadlineAt ?: return
        val now = nowMs()
        val c = java.util.Calendar.getInstance().apply { timeInMillis = old }
        val h = c.get(java.util.Calendar.HOUR_OF_DAY); val m = c.get(java.util.Calendar.MINUTE)
        var at = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        if (at <= now) at = ((now / Format.HOUR) + 1) * Format.HOUR // الساعة الجاية تماماً
        val keep = db.reminders().forItem(itemId).filter { it.kind == ReminderKind.BEFORE_DEADLINE }
            .mapNotNull { it.offsetMinutes }.distinct().map { AlertSpec.Before(it) }
        setDeadline(itemId, at, keep)
    }

    // ---------------- الخطوات ----------------

    suspend fun addStep(itemId: String, text: String) {
        val t = text.trim(); if (t.isEmpty()) return
        val pos = (db.steps().forItem(itemId).maxOfOrNull { it.position } ?: -1) + 1
        db.steps().put(Step(itemId = itemId, text = t, position = pos))
        touch(itemId)
    }

    suspend fun toggleStep(stepId: String) {
        val s = db.steps().get(stepId) ?: return
        db.steps().put(s.copy(done = !s.done, updatedAt = nowMs()))
        // أول خطوة بتنعلّم: المهمة صارت قيد التنفيذ
        val item = db.items().get(s.itemId)
        if (!s.done && item?.status == ItemStatus.NEW) setStatus(item.id, ItemStatus.IN_PROGRESS)
        refreshWidget()
    }

    suspend fun renameStep(stepId: String, text: String) {
        val s = db.steps().get(stepId) ?: return
        val t = text.trim()
        if (t.isEmpty()) deleteStep(stepId) else db.steps().put(s.copy(text = t, updatedAt = nowMs()))
    }

    suspend fun deleteStep(stepId: String) {
        val s = db.steps().get(stepId) ?: return
        db.steps().put(s.copy(deleted = true, updatedAt = nowMs()))
    }

    suspend fun moveStep(stepId: String, up: Boolean) {
        val list = db.steps().forItem(db.steps().get(stepId)?.itemId ?: return).toMutableList()
        val i = list.indexOfFirst { it.id == stepId }
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in list.indices) return
        java.util.Collections.swap(list, i, j)
        val now = nowMs()
        list.forEachIndexed { k, st -> if (st.position != k) db.steps().put(st.copy(position = k, updatedAt = now)) }
    }

    private suspend fun touch(itemId: String) {
        db.items().get(itemId)?.let { db.items().put(it.copy(updatedAt = nowMs())) }
    }

    // ---------------- ربط المهام ----------------

    /** [blockedId] ما بتبلّش قبل ما تخلص [blockerId]. بيرفض الحلقات (أ بتوقف ب وب بتوقف أ) */
    suspend fun addLink(blockerId: String, blockedId: String): Boolean {
        if (blockerId == blockedId) return false
        if (db.links().find(blockerId, blockedId) != null) return true
        // ما منسمح بحلقة: إذا blocked أصلاً (مباشرة أو بشكل غير مباشر) بتوقف blocker
        val all = db.links().all()
        val seen = mutableSetOf<String>(); val queue = ArrayDeque(listOf(blockedId))
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == blockerId) return false
            if (seen.add(cur)) all.filter { it.blockerId == cur }.forEach { queue.add(it.blockedId) }
        }
        db.links().put(ItemLink(blockerId = blockerId, blockedId = blockedId))
        val blocker = db.items().get(blockerId)
        log(blockedId, L("صارت بانتظار «${blocker?.title?.take(40)}»", "Now waiting on \"${blocker?.title?.take(40)}\""))
        touch(blockedId)
        return true
    }

    suspend fun removeLink(linkId: String) {
        val l = db.links().get(linkId) ?: return
        db.links().put(l.copy(deleted = true, updatedAt = nowMs()))
        touch(l.blockedId)
    }

    /** لما تخلص مهمة: المهام اللي كانت بانتظارها وصار ما في شي بيوقفها، منعلن عنها */
    val unblocked = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    private suspend fun unblockedBy(itemId: String) {
        val all = db.links().all()
        all.filter { it.blockerId == itemId }.forEach { l ->
            val stillBlocked = all.filter { it.blockedId == l.blockedId && it.blockerId != itemId }
                .any { db.items().get(it.blockerId)?.isOpen == true }
            val blocked = db.items().get(l.blockedId)
            if (!stillBlocked && blocked != null && blocked.isOpen) {
                log(blocked.id, L("يمكن البدء الآن: أُنجزت المهمة التي كانت تعيقها", "Ready to start: the blocking task is done"))
                unblocked.tryEmit(blocked.title)
            }
        }
    }

    // ---------------- التكرار ----------------

    suspend fun setRecurrence(itemId: String, rule: String?) {
        val item = db.items().get(itemId) ?: return
        db.items().put(item.copy(recurrence = rule, updatedAt = nowMs()))
        val label = com.nazzemli.app.util.Recurrence.parse(rule)?.label()
        log(itemId, if (label != null) L("تتكرر: ", "Repeats: ") + label else L("أُلغي التكرار", "Repeat removed"))
        refreshWidget()
    }

    /** المهمة المتكررة لما تخلص: منعمل نسخة جديدة بموعدها الجاي، مع نفس الخطوات (غير منجزة) ونفس التنبيهات */
    private suspend fun spawnNextOccurrence(done: Item) {
        val rule = com.nazzemli.app.util.Recurrence.parse(done.recurrence) ?: return
        val now = nowMs()
        val next = rule.next(done.deadlineAt, now)
        val id = newId()
        db.items().put(
            done.copy(
                id = id, status = ItemStatus.NEW, deadlineAt = next, createdAt = now, updatedAt = now,
                completedAt = null, deleted = false,
            ),
        )
        // التكرار صار مسؤولية النسخة الجديدة
        db.items().get(done.id)?.let { db.items().put(it.copy(recurrence = null, updatedAt = now)) }
        db.steps().forItem(done.id).forEach { st -> db.steps().put(st.copy(id = newId(), itemId = id, done = false, updatedAt = now)) }
        val offsets = db.reminders().forItem(done.id).filter { it.kind == ReminderKind.BEFORE_DEADLINE }
            .mapNotNull { it.offsetMinutes }.distinct().map { AlertSpec.Before(it) }
        setDeadline(id, next, offsets, logIt = false)
        log(id, L("أُنشئت تلقائياً (${rule.label()})", "Created automatically (${rule.label(true)})"))
    }

    // ---------------- استلام مهمة من جهاز تاني ----------------

    /** هل عندي مشروع بهالاسم؟ (لنقول "موجود لديك" أو "سيُنشأ") */
    suspend fun hasProject(name: String): Boolean = projectByName(name, create = false) != null

    /** بيضيف مهمة وصلت برمز أو ملف. إذا في مشروع بنفس الاسم بتنحط فيه، وإلا بالوارد */
    suspend fun importShared(p: com.nazzemli.app.util.TaskShare.Payload, images: List<File> = emptyList(), intoProject: Boolean = true): String {
        val projectId = if (intoProject) p.project?.let { projectByName(it, create = true) } else null
        val id = newId()
        val from = p.from.ifBlank { null }
        db.items().put(
            Item(
                id = id, title = p.title, notes = p.notes.orEmpty(),
                type = com.nazzemli.app.util.TaskShare.typeOf(p), priority = com.nazzemli.app.util.TaskShare.priorityOf(p),
                projectId = projectId, recurrence = p.recurrence,
                source = from?.let { "مشاركة من $it" } ?: "مشاركة برمز",
            ),
        )
        log(id, from?.let { L("وصلت من $it", "Received from $it") } ?: L("وصلت برمز مهمة", "Received by task code"))
        p.steps.orEmpty().forEachIndexed { i, t -> db.steps().put(Step(itemId = id, text = t, position = i)) }
        if (p.deadlineAt != null && p.deadlineAt > nowMs()) setDeadline(id, p.deadlineAt, listOf(AlertSpec.Before(60)), logIt = false)
        images.forEach { f ->
            val name = "a_${nowMs()}_${(0..9999).random()}.${f.extension.ifBlank { "jpg" }}"
            val dst = File(attachDir, name)
            if (runCatching { f.copyTo(dst, overwrite = true) }.isSuccess) {
                db.attachments().put(Attachment(itemId = id, kind = AttachmentKind.IMAGE, fileName = name, sha256 = sha256(dst)))
            }
        }
        refreshWidget()
        return id
    }

    /** ملف المشاركة: zip فيه task.json والصور (إذا اختارها) */
    suspend fun exportSharedFile(itemId: String, p: com.nazzemli.app.util.TaskShare.Payload, withImages: Boolean): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val safe = p.title.replace(Regex("[\\/:*?\"<>|]"), " ").take(40).trim().ifBlank { "task" }
        val out = File(dir, "$safe.${com.nazzemli.app.util.TaskShare.FILE_EXT}")
        val atts = if (withImages) db.attachments().forItem(itemId).filter { it.kind == AttachmentKind.IMAGE } else emptyList()
        val withNames = p.copy(images = atts.map { File(it.displayPath).name }.ifEmpty { null })
        java.util.zip.ZipOutputStream(out.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("task.json")); zip.write(com.nazzemli.app.util.TaskShare.toJson(withNames).toByteArray()); zip.closeEntry()
            atts.forEach { a ->
                val f = File(a.displayPath)
                if (f.exists()) { zip.putNextEntry(java.util.zip.ZipEntry("images/${f.name}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
            }
        }
        out
    }

    /** بيقرا ملف مشاركة: المهمة والصور (بمجلد مؤقت) */
    suspend fun readSharedFile(uri: Uri): Pair<com.nazzemli.app.util.TaskShare.Payload, List<File>>? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "incoming").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        var payload: com.nazzemli.app.util.TaskShare.Payload? = null
        val imgs = mutableListOf<File>()
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { ins ->
                java.util.zip.ZipInputStream(ins).use { zip ->
                    var e = zip.nextEntry
                    while (e != null) {
                        when {
                            e.name == "task.json" -> payload = com.nazzemli.app.util.TaskShare.fromJson(zip.readBytes().decodeToString())
                            e.name.startsWith("images/") && !e.isDirectory -> {
                                val f = File(dir, File(e.name).name)
                                f.outputStream().use { zip.copyTo(it) }; imgs += f
                            }
                        }
                        zip.closeEntry(); e = zip.nextEntry
                    }
                }
            }
        }
        payload?.let { it to imgs }
    }

    // ---------------- المساعد ----------------

    private fun norm(s: String) = s.trim().removePrefix("ال").replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ة', 'ه').replace('ى', 'ي').replace(" ", "").lowercase()

    /** بيلاقي المشروع بالاسم (حتى لو مكتوب شوي غير)، أو بيعمله إذا جديد */
    suspend fun projectByName(name: String, create: Boolean): String? {
        val all = db.projects().all().filter { !it.isArchived }
        val n = norm(name)
        all.firstOrNull { norm(it.name) == n }?.let { return it.id }
        all.firstOrNull { norm(it.name).contains(n) || n.contains(norm(it.name)) }?.takeIf { n.length >= 3 }?.let { return it.id }
        if (!create || name.isBlank()) return null
        return Project(name = name.trim(), color = Palette.projectColors[all.size % Palette.projectColors.size]).also { db.projects().put(it) }.id
    }

    suspend fun personByName(name: String, create: Boolean): String? {
        val all = db.people().all().filter { it.isActive }
        val n = norm(name)
        all.firstOrNull { norm(it.name) == n }?.let { return it.id }
        all.firstOrNull { norm(it.name).contains(n) || n.contains(norm(it.name)) }?.takeIf { n.length >= 3 }?.let { return it.id }
        if (!create || name.isBlank()) return null
        return Person(name = name.trim(), color = Palette.personColors[all.size % Palette.personColors.size]).also { db.people().put(it) }.id
    }

    suspend fun createFromAssistant(a: com.nazzemli.app.util.Assistant.Action.Create): String {
        val projectId = a.project?.let { projectByName(it.name, create = true) }
        val personId = a.assignee?.let { personByName(it.name, create = true) }
        val id = newId()
        db.items().put(
            Item(
                id = id,
                title = a.title,
                notes = a.notes.orEmpty(),
                type = a.type,
                priority = a.priority,
                projectId = projectId,
                assigneeId = personId,
                deadlineAt = a.deadline,
                source = "المساعد",
            ),
        )
        log(id, L("أُنشئت من المساعد", "Created by the assistant"))
        if (personId != null) a.assignee?.let { log(id, L("أُسندت إلى ${it.name}", "Assigned to ${it.name}")) }
        if (a.deadline != null) setDeadline(id, a.deadline, a.alerts.map { AlertSpec.Before(it) }, logIt = false)
        refreshWidget()
        return id
    }

    suspend fun updateFromAssistant(a: com.nazzemli.app.util.Assistant.Action.Update): Boolean {
        var item = db.items().get(a.taskId) ?: return false
        a.title?.let { item = item.copy(title = it) }
        a.priority?.let { item = item.copy(priority = it) }
        a.project?.let { p -> projectByName(p.name, create = true)?.let { item = item.copy(projectId = it) } }
        val newPerson = a.assignee?.let { personByName(it.name, create = true) }
        if (newPerson != null) item = item.copy(assigneeId = newPerson)
        db.items().put(item.copy(updatedAt = System.currentTimeMillis()))
        if (newPerson != null) log(item.id, L("أُسندت إلى ${a.assignee?.name}", "Assigned to ${a.assignee?.name}"))
        if (a.deadline != null || a.clearDeadline) {
            // منحافظ على التنبيهات اللي كانت قبل الموعد
            val keep = db.reminders().forItem(item.id).filter { it.kind == ReminderKind.BEFORE_DEADLINE }
                .mapNotNull { it.offsetMinutes }.distinct().map { AlertSpec.Before(it) }
            setDeadline(item.id, if (a.clearDeadline) null else a.deadline, keep)
        }
        refreshWidget()
        return true
    }

    // ---------------- المشاريع والفريق ----------------

    suspend fun addProject(name: String, color: Long): String = Project(name = name.trim(), color = color).also { db.projects().put(it) }.id
    suspend fun updateProject(p: Project) = db.projects().put(p.copy(updatedAt = nowMs()))
    suspend fun addPerson(name: String, role: String?, phone: String?, color: Long) =
        Person(name = name.trim(), role = role?.trim()?.ifBlank { null }, phone = phone?.trim()?.ifBlank { null }, color = color).also { db.people().put(it) }.id
    /** إضافة من جهات الاتصال أو بطاقة: إذا الرقم موجود منحدّث بدل ما نكرر */
    suspend fun addOrUpdatePerson(name: String, phone: String?, role: String?, team: String?): String {
        val all = db.people().all().filter { it.isActive }
        val k = com.nazzemli.app.util.Contacts.key(phone)
        val same = all.firstOrNull { k != null && com.nazzemli.app.util.Contacts.key(it.phone) == k }
        if (same != null) {
            db.people().put(same.copy(team = team ?: same.team, role = role ?: same.role, updatedAt = nowMs()))
            return same.id
        }
        return Person(name = name.trim(), phone = phone?.trim(), role = role?.trim()?.ifBlank { null }, team = team?.trim()?.ifBlank { null },
            color = Palette.personColors[all.size % Palette.personColors.size]).also { db.people().put(it) }.id
    }

    suspend fun updatePerson(p: Person) = db.people().put(p.copy(updatedAt = nowMs()))

    companion object {
        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository = instance ?: synchronized(this) {
            instance ?: Repository(context.applicationContext, AppDatabase.get(context), ProfileStore(context.applicationContext))
                .also { instance = it }
        }
    }
}

object Palette {
    val projectColors = listOf(0xFFB49CF5, 0xFFF2A65A, 0xFF5FC7A8, 0xFF8FB3F7, 0xFFE6C37A, 0xFFF28AB4)
    val personColors = listOf(0xFF8FB3F7, 0xFFF2A65A, 0xFF74D4C4, 0xFFC9A0F2, 0xFFE6C37A, 0xFFF2937A)
}
