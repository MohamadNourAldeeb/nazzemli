package com.nazzemli.app.ui

import com.nazzemli.app.ui.theme.L
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nazzemli.app.backup.Backup
import com.nazzemli.app.data.AlertSpec
import com.nazzemli.app.data.Attachment
import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Profession
import com.nazzemli.app.data.Profile
import com.nazzemli.app.data.Project
import com.nazzemli.app.data.Repository
import com.nazzemli.app.reminders.Scheduler
import com.nazzemli.app.util.Messages
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = Repository.get(app)

    val profile: StateFlow<Profile?> = repo.profiles.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val items: StateFlow<List<ItemFull>> = repo.items.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val projects: StateFlow<List<Project>> = repo.projects.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val people: StateFlow<List<Person>> = repo.people.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    /** عدد الخطوات المنجزة/الكلية لكل مهمة */
    val stepCounts: StateFlow<Map<String, com.nazzemli.app.data.StepCount>> =
        repo.stepCounts.map { l -> l.associateBy { it.itemId } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val links: StateFlow<List<com.nazzemli.app.data.ItemLink>> = repo.links.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** آخر مزامنة مع الحاسوب (أو null إذا ما في جهاز مربوط) */
    /** آخر عمليات البحث (محلية، ما بتتزامن) */
    val recentSearches: StateFlow<List<String>> = repo.database.meta().observe("recentSearches")
        .map { v -> v?.split('\n')?.filter { it.isNotBlank() }.orEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun rememberSearch(q: String) = viewModelScope.launch {
        val t = q.trim(); if (t.length < 2) return@launch
        val list = (listOf(t) + recentSearches.value.filter { it != t }).take(6)
        repo.database.meta().set(com.nazzemli.app.data.Meta("recentSearches", list.joinToString("\n")))
    }

    fun forgetSearch(q: String) = viewModelScope.launch {
        repo.database.meta().set(com.nazzemli.app.data.Meta("recentSearches", recentSearches.value.filter { it != q }.joinToString("\n")))
    }

    val lastSync: StateFlow<Long?> = repo.database.meta().observe("lastSync").map { it?.toLongOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repo.unblocked.collect { toast(Messages.unblockedToast(it)) } }
        // أهداف المشاركة المباشرة بتتحدث مع تغيّر الفريق والمهام (بهدوء)
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(people, items) { p, i -> p to i }
                .kotlinx_debounce()
                .collect { pair: Pair<List<Person>, List<ItemFull>> -> com.nazzemli.app.util.ShareTargets.update(getApplication(), pair.first, pair.second, Messages.english) }
        }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun <T> kotlinx.coroutines.flow.Flow<T>.kotlinx_debounce(): kotlinx.coroutines.flow.Flow<T> = debounce(3_000)

    // ---------------- كلام طويل أو فويس -> عدة مهام ----------------

    data class SplitSession(
        val from: String? = null,
        val audio: java.io.File? = null,
        val transcript: String = "",
        val drafts: List<com.nazzemli.app.util.VoiceSplit.Draft> = emptyList(),
        val loading: Boolean = true,
        val error: String? = null,
    )
    val split = MutableStateFlow<SplitSession?>(null)

    /** فويس وصل بالمشاركة (من واتساب مثلاً) */
    fun startVoiceNote(uri: Uri, from: String?) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        val dir = java.io.File(ctx.cacheDir, "voice").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(ctx.contentResolver.getType(uri) ?: "") ?: "ogg"
        val f = java.io.File(dir, "voice_${System.currentTimeMillis()}.$ext")
        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } } != null }.getOrDefault(false)
        }
        if (!ok) { toast(com.nazzemli.app.ui.theme.L("تعذّرت قراءة الرسالة الصوتية", "Couldn't read the voice note")); return@launch }
        split.value = SplitSession(from = from, audio = f)
        val text = runCatching {
            com.nazzemli.app.util.VoiceSplit.transcribe(groqKey.value, f, Messages.english) { src ->
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.nazzemli.app.util.AudioDecode.toWav(src, java.io.File(dir, "voice.wav")) }
            }
        }
        text.onFailure { e -> split.value = split.value?.copy(loading = false, error = e.message) }
        text.onSuccess { t -> runSplit(t) }
    }

    /** كلام طويل من المايك أو مكتوب: منقسمه لمهام */
    fun startSplitText(text: String) {
        split.value = SplitSession(transcript = text)
        viewModelScope.launch { runSplit(text) }
    }

    private suspend fun runSplit(text: String) {
        val s = split.value ?: return
        split.value = s.copy(transcript = text, loading = true, error = null)
        val drafts = com.nazzemli.app.util.VoiceSplit.split(
            groqKey.value, text, s.from, profile.value ?: com.nazzemli.app.data.Profile(), projects.value, people.value,
        )
        split.value = split.value?.copy(drafts = drafts, loading = false)
    }

    fun updateDraft(i: Int, d: com.nazzemli.app.util.VoiceSplit.Draft) {
        val s = split.value ?: return
        split.value = s.copy(drafts = s.drafts.toMutableList().also { if (i in it.indices) it[i] = d })
    }

    fun acceptSplit(toInbox: Boolean) = viewModelScope.launch {
        val s = split.value ?: return@launch
        val chosen = s.drafts.filter { it.include }
        split.value = null
        if (chosen.isEmpty()) return@launch
        val source = s.from?.let { com.nazzemli.app.ui.theme.L("رسالة صوتية من $it", "Voice note from $it") }
            ?: if (s.audio != null) com.nazzemli.app.ui.theme.L("رسالة صوتية", "Voice note") else com.nazzemli.app.ui.theme.L("إدخال صوتي", "Voice")
        repo.addDrafts(chosen, source, s.audio, toInbox)
        toast(com.nazzemli.app.ui.theme.L(if (chosen.size == 1) L("أُضيفت مهمة", "Task added") else "أُضيفت ${chosen.size} مهام", "Added ${chosen.size}"))
    }

    /** احفظ الفويس فقط كمهمة بالوارد (لما ما بدنا تقسيم) */
    fun saveVoiceOnly() = viewModelScope.launch {
        val s = split.value ?: return@launch
        split.value = null
        val title = s.from?.let { com.nazzemli.app.ui.theme.L("رسالة صوتية من $it", "Voice note from $it") } ?: com.nazzemli.app.ui.theme.L("رسالة صوتية", "Voice note")
        val id = repo.capture(title, null, null, emptyList(), emptyList(), title)
        s.audio?.let { repo.addAudio(id, it) }
        if (s.transcript.isNotBlank()) repo.setNotes(id, s.transcript)
        toast(com.nazzemli.app.ui.theme.L("حُفظت في الوارد", "Saved to inbox"))
    }

    private val _toasts = Channel<String>(Channel.BUFFERED)
    val toasts = _toasts.receiveAsFlow()
    fun toast(msg: String) { _toasts.trySend(msg) }

    /** نص أو ملفات جايين من مشاركة تطبيق تاني، أو فتح الكتابة السريعة من الويدجت */
    val captureRequest = MutableStateFlow<CaptureRequest?>(null)
    val openItemRequest = MutableStateFlow<String?>(null)
    /** طلب فتح تبويب بالرئيسية (مثلاً الفريق لإضافة عضو) */
    val homeTabRequest = MutableStateFlow<String?>(null)

    data class CaptureRequest(val text: String = "", val media: List<Uri> = emptyList(), val voice: Boolean = false)

    fun saveProfile(name: String, profession: Profession) = viewModelScope.launch {
        repo.profiles.save(name, profession)
        val p = repo.profiles.current()
        if (p.morningEnabled) Scheduler.scheduleMorning(getApplication(), p.morningHour)
    }

    // ---------------- المساعد ----------------

    val groqKey: StateFlow<String> = repo.profiles.groqKey.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    fun setGroqKey(key: String) = viewModelScope.launch { repo.profiles.setGroqKey(key) }

    /** رسالة بالمحادثة: من المستخدم أو من المساعد، ومع اقتراحات إذا في */
    data class ChatMsg(
        val id: Long,
        val user: Boolean,
        val text: String,
        val actions: List<com.nazzemli.app.util.Assistant.Action> = emptyList(),
        val state: ActionsState = ActionsState.NONE,
        val error: Boolean = false,
    )
    enum class ActionsState { NONE, PENDING, APPLIED, DISMISSED }

    val chat = MutableStateFlow<List<ChatMsg>>(emptyList())
    val thinking = MutableStateFlow(false)
    private var msgSeq = 0L

    fun ask(text: String) {
        val t = text.trim()
        if (t.isEmpty() || thinking.value) return
        val key = groqKey.value
        if (key.isBlank()) { toast(L("أضف مفتاح Groq أولاً", "Add a Groq key first")); return }
        val history = chat.value.filter { !it.error }.map { com.nazzemli.app.util.Assistant.Turn(it.user, it.text) }
        chat.value = chat.value + ChatMsg(++msgSeq, true, t)
        thinking.value = true
        viewModelScope.launch {
            try {
                val r = com.nazzemli.app.util.Assistant.ask(
                    key, t, history, profile.value ?: Profile(), items.value, projects.value, people.value,
                )
                val text2 = listOfNotNull(r.text.takeIf { it.isNotBlank() }, r.question).joinToString("\n").ifBlank {
                    if (r.actions.isEmpty()) L("لم أفهمك جيداً، هل يمكنك إعادة صياغتها؟", "I didn't quite get that. Could you rephrase?") else L("هذا ما فهمته، راجعه", "Here's what I understood, check it")
                }
                chat.value = chat.value + ChatMsg(++msgSeq, false, text2, r.actions, if (r.actions.isEmpty()) ActionsState.NONE else ActionsState.PENDING)
            } catch (e: com.nazzemli.app.util.Assistant.AssistantError) {
                chat.value = chat.value + ChatMsg(++msgSeq, false, e.userMessage, error = true)
            } catch (e: Exception) {
                chat.value = chat.value + ChatMsg(++msgSeq, false, L("لم ينجح، حاول مرة أخرى", "That didn't work, try again"), error = true)
            } finally {
                thinking.value = false
            }
        }
    }

    /** بينفّذ الاقتراحات اللي وافق عليها المستخدم بس */
    fun applyActions(msgId: Long, chosen: List<com.nazzemli.app.util.Assistant.Action>) = viewModelScope.launch {
        var created = 0; var changed = 0; var done = 0
        chosen.forEach { a ->
            runCatching {
                when (a) {
                    is com.nazzemli.app.util.Assistant.Action.Create -> { repo.createFromAssistant(a); created++ }
                    is com.nazzemli.app.util.Assistant.Action.Update -> if (repo.updateFromAssistant(a)) changed++
                    is com.nazzemli.app.util.Assistant.Action.Complete -> { repo.setStatus(a.taskId, ItemStatus.DONE); done++ }
                }
            }
        }
        chat.value = chat.value.map { if (it.id == msgId) it.copy(state = ActionsState.APPLIED) else it }
        if (done > 0) profile.value?.let { doneSound(it) }
        val parts = listOfNotNull(
            created.takeIf { it > 0 }?.let { if (it == 1) L("أُضيفت مهمة", "1 task added") else L("أُضيفت $it مهام", "$it tasks added") },
            changed.takeIf { it > 0 }?.let { if (it == 1) L("عُدّلت مهمة", "1 edited") else L("عُدّلت $it", "$it edited") },
            done.takeIf { it > 0 }?.let { if (it == 1) L("أُنجزت مهمة، الحمد لله", "1 done") else L("أُنجزت $it، الحمد لله", "$it done") },
        )
        toast(if (parts.isEmpty()) L("لم يتغيّر شيء", "Nothing changed") else parts.joinToString(L("، ", ", ")))
    }

    /** تعديل بطاقة قبل الموافقة (مثلاً شيل المشروع أو الموعد) */
    fun editAction(msgId: Long, index: Int, a: com.nazzemli.app.util.Assistant.Action) {
        chat.value = chat.value.map { m ->
            if (m.id != msgId || index !in m.actions.indices) m else m.copy(actions = m.actions.toMutableList().also { it[index] = a })
        }
    }

    fun dismissActions(msgId: Long) {
        chat.value = chat.value.map { if (it.id == msgId) it.copy(state = ActionsState.DISMISSED) else it }
    }

    fun clearChat() { if (!thinking.value) chat.value = emptyList() }

    fun setNaturalVoice(enabled: Boolean) = viewModelScope.launch { repo.profiles.setNaturalVoice(enabled) }

    fun setGender(g: com.nazzemli.app.data.Gender) = viewModelScope.launch { repo.profiles.setGender(g) }
    fun setLanguage(english: Boolean, then: () -> Unit) = viewModelScope.launch { repo.profiles.setLanguage(if (english) "en" else "ar"); then() }
    fun setRose(on: Boolean) = viewModelScope.launch { repo.profiles.setRose(on) }

    /** بيرجع true إذا الكود فتح نسخة خاصة */
    fun setSpecialCode(code: String) = viewModelScope.launch {
        repo.profiles.setSpecialCode(code)
        if (code.trim().equals(com.nazzemli.app.data.TALA_CODE, true)) toast(L("أهلاً تالا، فُتحت نسختكِ الخاصة", "Hi Tala, your edition is on"))
        else if (code.isBlank()) toast(L("عادت النسخة العادية", "Back to the regular edition"))
        else toast(L("الرمز غير صحيح", "Wrong code"))
    }

    fun setNudges(enabled: Boolean) = viewModelScope.launch {
        repo.profiles.setNudges(enabled)
        if (enabled) Scheduler.scheduleNudges(getApplication()) else Scheduler.cancelNudges(getApplication())
    }

    fun setMorning(enabled: Boolean, hour: Int) = viewModelScope.launch {
        repo.profiles.setMorning(enabled, hour)
        if (enabled) Scheduler.scheduleMorning(getApplication(), hour) else Scheduler.cancelMorning(getApplication())
    }

    fun capture(raw: String, type: ItemType?, deadline: Long?, alerts: List<AlertSpec>, media: List<Uri>, source: String = L("إدخال سريع", "Quick capture"), recurrence: String? = null) =
        viewModelScope.launch {
            if (raw.isBlank() && media.isEmpty()) return@launch
            repo.capture(raw.ifBlank { L("مرفق جديد", "New attachment") }, type, deadline, alerts, media, source, recurrence)
            toast(L("حُفظت في الوارد", "Saved to Inbox"))
        }

    fun toggleDone(itemId: String) = viewModelScope.launch {
        val done = repo.toggleDone(itemId)
        if (done) profile.value?.let { toast(Messages.doneToast(it)); doneSound(it) }
    }

    fun setStatus(itemId: String, s: ItemStatus) = viewModelScope.launch {
        repo.setStatus(itemId, s)
        if (s == ItemStatus.DONE) profile.value?.let { toast(Messages.doneToast(it)); doneSound(it) }
    }

    private fun doneSound(p: Profile) {
        if (!p.naturalVoice || p.english) return
        viewModelScope.launch {
            val left = runCatching { repo.countDueToday() }.getOrDefault(-1)
            com.nazzemli.app.util.Speaker.playDone(getApplication(), left)
        }
    }

    fun update(item: Item) = viewModelScope.launch { repo.update(item) }
    fun assign(itemId: String, personId: String?) = viewModelScope.launch { repo.assign(itemId, personId) }
    fun moveToProject(itemId: String, projectId: String?) = viewModelScope.launch { repo.moveToProject(itemId, projectId) }
    fun delete(itemId: String) = viewModelScope.launch { repo.delete(itemId); toast(L("حُذفت", "Deleted")) }
    fun setDeadline(itemId: String, deadline: Long?, alerts: List<AlertSpec>) = viewModelScope.launch {
        repo.setDeadline(itemId, deadline, alerts)
        toast(if (deadline != null) L("حُفظ الموعد والتنبيهات", "Due date and alerts saved") else L("أُزيل الموعد", "Due date removed"))
    }

    fun addAttachments(itemId: String, uris: List<Uri>) = viewModelScope.launch {
        uris.forEach { repo.addAttachment(itemId, it) }
    }
    // ---- الخطوات ----
    fun steps(itemId: String) = repo.steps(itemId)
    fun addStep(itemId: String, text: String) = viewModelScope.launch { repo.addStep(itemId, text) }
    fun toggleStep(id: String) = viewModelScope.launch { repo.toggleStep(id) }
    fun renameStep(id: String, text: String) = viewModelScope.launch { repo.renameStep(id, text) }
    fun deleteStep(id: String) = viewModelScope.launch { repo.deleteStep(id) }
    fun moveStep(id: String, up: Boolean) = viewModelScope.launch { repo.moveStep(id, up) }

    // ---- ربط المهام ----
    fun addLink(blockerId: String, blockedId: String) = viewModelScope.launch {
        if (!repo.addLink(blockerId, blockedId)) toast(Messages.linkLoop)
    }
    fun removeLink(id: String) = viewModelScope.launch { repo.removeLink(id) }

    /** "أجّل إلى اليوم": المتأخر بيصير موعده اليوم بنفس الساعة (أو بعد ساعة إذا الساعة فاتت) */
    fun postponeToToday(ids: List<String>) = viewModelScope.launch {
        ids.forEach { repo.moveDeadlineToToday(it) }
        toast(com.nazzemli.app.ui.theme.L(if (ids.size == 1) L("نُقلت إلى اليوم", "Moved to today") else "نُقلت ${ids.size} مهام إلى اليوم", "Moved to today"))
    }

    // ---- التكرار ----
    fun setRecurrence(itemId: String, rule: String?) = viewModelScope.launch {
        repo.setRecurrence(itemId, rule)
        toast(if (rule == null) com.nazzemli.app.ui.theme.L("أُلغي التكرار", "Repeat turned off") else com.nazzemli.app.ui.theme.L("ستتكرر: ", "Repeats: ") + (com.nazzemli.app.util.Recurrence.parse(rule)?.label(Messages.english) ?: ""))
    }

    // ---------------- مشاركة مهمة ----------------

    suspend fun sharePayload(f: ItemFull, notes: Boolean, steps: Boolean): com.nazzemli.app.util.TaskShare.Payload {
        val st = repo.stepsOnce(f.item.id).map { it.text }
        return com.nazzemli.app.util.TaskShare.payload(f.item, profile.value?.name.orEmpty(), f.project?.name, st, f.person?.name, notes, steps)
    }

    fun shareFile(ctx: android.content.Context, f: ItemFull, notes: Boolean, steps: Boolean, images: Boolean, bluetooth: Boolean) = viewModelScope.launch {
        runCatching {
            val file = repo.exportSharedFile(f.item.id, sharePayload(f, notes, steps), images)
            com.nazzemli.app.util.Share.file(ctx, file, bluetooth)
        }.onFailure { toast(com.nazzemli.app.ui.theme.L("تعذّر تجهيز الملف", "Couldn't prepare the file")) }
    }

    /** مهمة وصلت برمز أو ملف: بتنضاف وبيرجع رقمها لنفتحها */
    /** مهمة وصلت وناطرة المستخدم يوافق عليها */
    data class Incoming(val payload: com.nazzemli.app.util.TaskShare.Payload, val images: List<java.io.File>, val projectExists: Boolean)
    val incoming = MutableStateFlow<Incoming?>(null)

    fun offerIncoming(p: com.nazzemli.app.util.TaskShare.Payload, images: List<java.io.File> = emptyList()) = viewModelScope.launch {
        incoming.value = Incoming(p, images, p.project?.let { repo.hasProject(it) } ?: false)
    }

    /** نص فيه رمز مهمة (من المسح أو من مشاركة نص) */
    fun offerCode(text: String): Boolean {
        com.nazzemli.app.util.PersonCard.decode(text)?.let { c -> addMembers(listOf(Triple(c.name, c.phone, c.role)), null); return true }
        val code = Regex("NZT1:[A-Za-z0-9_-]+").find(text)?.value ?: return false
        val p = com.nazzemli.app.util.TaskShare.decode(code) ?: return false
        offerIncoming(p); return true
    }

    fun offerFile(uri: Uri) = viewModelScope.launch {
        val r = repo.readSharedFile(uri)
        if (r == null) toast(com.nazzemli.app.ui.theme.L("هذا ليس ملف مهمة من نظّملي", "This isn't a Nazzemli task file"))
        else offerIncoming(r.first, r.second)
    }

    fun importShared(p: com.nazzemli.app.util.TaskShare.Payload, images: List<java.io.File> = emptyList(), intoProject: Boolean = true, open: (String) -> Unit = {}) = viewModelScope.launch {
        incoming.value = null
        val id = repo.importShared(p, images, intoProject)
        toast(com.nazzemli.app.ui.theme.L("وصلت المهمة: ${p.title}", "Task received: ${p.title}"))
        open(id)
    }

    fun deleteAttachment(a: Attachment) = viewModelScope.launch { repo.deleteAttachment(a) }

    fun addProject(name: String, color: Long) = viewModelScope.launch { if (name.isNotBlank()) repo.addProject(name, color) }
    fun updateProject(p: Project) = viewModelScope.launch { repo.updateProject(p) }
    /** مواقيت الصلاة: مفعّلة افتراضياً بالعربي، والمدينة دمشق */
    val prayerOn: StateFlow<Boolean> = repo.database.meta().observe("prayer.on").map { it != "0" }.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val prayerCity: StateFlow<com.nazzemli.app.util.Prayer.City> = repo.database.meta().observe("prayer.city")
        .map { n -> com.nazzemli.app.util.Prayer.CITIES.firstOrNull { it.en == n } ?: com.nazzemli.app.util.Prayer.DAMASCUS }
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.nazzemli.app.util.Prayer.DAMASCUS)
    fun setPrayer(on: Boolean, city: com.nazzemli.app.util.Prayer.City? = null) = viewModelScope.launch {
        repo.database.meta().set(com.nazzemli.app.data.Meta("prayer.on", if (on) "1" else "0"))
        city?.let { repo.database.meta().set(com.nazzemli.app.data.Meta("prayer.city", it.en)) }
    }

    // ---------------- المزامنة مع الحاسوب ----------------
    val sync = com.nazzemli.app.sync.SyncManager(app, repo)
    val lastSummary: StateFlow<com.nazzemli.app.sync.SyncSummary?> = repo.database.meta().observe("lastSummary")
        .map { v -> v?.let { runCatching { com.nazzemli.app.sync.SyncJson.decodeFromString(com.nazzemli.app.sync.SyncSummary.serializer(), it) }.getOrNull() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val lastPeer: StateFlow<String?> = repo.database.meta().observe("lastPeer").stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun startSync(code: String) = sync.start(code, profile.value?.name.orEmpty(), Messages.english)
    val driveOn: StateFlow<Boolean> = repo.database.meta().observe("drive:on").map { it == "1" }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val driveHasKey: StateFlow<Boolean> = repo.database.meta().observe("driveKey").map { it != null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val driveLast: StateFlow<Long?> = repo.database.meta().observe("drive:lastSync").map { it?.toLongOrNull() }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val driveNeedsAuth: StateFlow<Boolean> = repo.database.meta().observe("drive:needsAuth").map { it == "1" }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** شاشة "أضف إلى الفريق" فوق كل شي */
    val addingMember = MutableStateFlow(false)

    fun addMembers(list: List<Triple<String, String?, String?>>, team: String?) = viewModelScope.launch {
        list.forEach { (n, ph, role) -> repo.addOrUpdatePerson(n, ph, role, team) }
        toast(com.nazzemli.app.ui.theme.L(if (list.size == 1) L("أُضيف ${list[0].first} إلى الفريق", "${list[0].first} added to the team") else "أُضيف ${list.size} إلى الفريق", "Added ${list.size} to the team"))
    }

    /** رقمي (لبطاقتي بالرمز)، محلي فقط */
    val myPhone: StateFlow<String> = repo.database.meta().observe("myPhone").map { it.orEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    fun setMyPhone(p: String) = viewModelScope.launch { repo.database.meta().set(com.nazzemli.app.data.Meta("myPhone", p)) }

    fun addPerson(name: String, role: String?, phone: String?, color: Long) =
        viewModelScope.launch { if (name.isNotBlank()) repo.addPerson(name, role, phone, color) }
    fun updatePerson(p: Person) = viewModelScope.launch { repo.updatePerson(p) }

    fun exportBackup(uri: Uri) = viewModelScope.launch {
        runCatching { Backup.export(getApplication(), uri) }
            .onSuccess { toast(L("حُفظت النسخة الاحتياطية ($it عنصراً)", "Backup saved ($it items)")) }
            .onFailure { toast(L("تعذّر الحفظ: ", "Couldn't save: ") + it.message) }
    }

    fun importBackup(uri: Uri) = viewModelScope.launch {
        runCatching { Backup.import(getApplication(), uri) }
            .onSuccess { toast(L("استُرجعت البيانات ($it عنصراً)", "Data restored ($it items)")) }
            .onFailure { toast(L("تعذّر الاسترجاع: ", "Couldn't restore: ") + it.message) }
    }
}
