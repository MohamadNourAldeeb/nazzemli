package com.nazzemli.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.system.Desktop
import com.nazzemli.desktop.system.chooseFiles
import com.nazzemli.desktop.util.Format
import com.nazzemli.desktop.util.Messages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DetailPanel(state: AppState, itemId: String) {
    val v by state.repo.version.collectAsState()
    val repo = state.repo
    val item = remember(v, itemId) { repo.item(itemId) } ?: run { state.selected = null; return }
    val project = remember(v, item.projectId) { item.projectId?.let { repo.db.project(it) }?.takeIf { !it.deleted } }
    val person = remember(v, item.assigneeId) { item.assigneeId?.let { repo.db.person(it) }?.takeIf { !it.deleted } }
    val steps = remember(v, itemId) { repo.steps(itemId) }
    val atts = remember(v, itemId) { repo.db.attachmentsFor(itemId) }
    val log = remember(v, itemId) { repo.db.activityFor(itemId) }
    val alerts = remember(v, itemId) { repo.alertsFor(itemId) }
    val projects = remember(v) { repo.projects() }
    val people = remember(v) { repo.people() }

    Column(Modifier.fillMaxSize().background(C.panel)) {
        // top bar
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            MenuButton(ItemType.entries.map { t -> MenuOption(S.cur.type(t)) { repo.update(item.copy(type = t)) } }) { open ->
                Box(Modifier.clickableHand(onClick = open)) { Pill(S.cur.type(item.type), typeColor(item.type)) }
            }
            Spacer(Modifier.width(6.dp))
            MenuButton(Priority.entries.map { p -> MenuOption(S.cur.priority(p)) { repo.update(item.copy(priority = p)) } }) { open ->
                val col = when (item.priority) { Priority.URGENT -> C.coral; Priority.HIGH -> C.orange; else -> C.muted }
                Box(Modifier.clickableHand(onClick = open)) { Pill(S.cur.priority(item.priority), col, icon = Icons.Rounded.Flag) }
            }
            Spacer(Modifier.weight(1f))
            MenuButton(listOf(
                MenuOption(tr("تأجيل ساعة", "Snooze 1 hour"), Icons.Rounded.Snooze) { repo.snooze(itemId, 60); state.showToast(tr("سأذكّرك بعد ساعة", "I'll remind you in an hour")) },
                MenuOption(tr("إلى الغد", "Move to tomorrow"), Icons.Rounded.EventRepeat) { moveToTomorrow(state, item) },
                MenuOption(if (item.status == ItemStatus.CANCELLED) tr("إعادة فتح", "Reopen") else tr("إلغاء المهمة", "Cancel task"), Icons.Rounded.Block) {
                    repo.setStatus(itemId, if (item.status == ItemStatus.CANCELLED) ItemStatus.NEW else ItemStatus.CANCELLED) },
                MenuOption(tr("نسخ رمز المشاركة", "Copy share code"), Icons.Rounded.Share) {
                    val code = com.nazzemli.desktop.util.ShareCodes.encodeTask(repo, item, repo.profile.value.name.ifBlank { state.computerName })
                    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(code), null)
                    state.showToast(tr("نُسخ الرمز، الصقه في نظّملي على الهاتف", "Code copied. Paste it in Nazzemli on the phone"))
                },
                MenuOption(tr("حذف", "Delete"), Icons.Rounded.Delete, C.coral) { repo.delete(itemId); state.selected = null },
            )) { open -> IconBtn(Icons.Rounded.MoreHoriz, tr("المزيد", "More"), onClick = open) }
            IconBtn(Icons.Rounded.Close, tr("إغلاق", "Close")) { state.selected = null }
        }
        HLine()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // title
            EditableText(item.id + "t", item.title, T.h2, tr("عنوان المهمة", "Task title")) { if (it.isNotBlank() && it != item.title) repo.update(repo.item(itemId)!!.copy(title = it.trim())) }

            // properties
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card).padding(horizontal = 14.dp, vertical = 6.dp)) {
                Prop(tr("الحالة", "Status")) {
                    MenuButton(ItemStatus.entries.map { s -> MenuOption(S.cur.status(s).replaceFirstChar { it.uppercase() }) { repo.setStatus(itemId, s) } }) { open ->
                        val col = when (item.status) { ItemStatus.DONE -> C.green; ItemStatus.IN_PROGRESS -> C.blue; ItemStatus.CANCELLED -> C.muted; else -> C.text2 }
                        Txt(S.cur.status(item.status).replaceFirstChar { it.uppercase() }, T.bodyB, col, modifier = Modifier.clickableHand(onClick = open))
                    }
                }
                Prop(tr("المشروع", "Project")) {
                    MenuButton(listOf(MenuOption(tr("بلا مشروع (الوارد)", "No project (Inbox)")) { repo.moveToProject(itemId, null) }) +
                        projects.map { p -> MenuOption(p.name) { repo.moveToProject(itemId, p.id) } }) { open ->
                        Row(Modifier.clickableHand(onClick = open), verticalAlignment = Alignment.CenterVertically) {
                            project?.let { Dot(it.color.color()); Spacer(Modifier.width(8.dp)); Txt(it.name, T.body) } ?: Txt(tr("الوارد", "Inbox"), T.body, C.muted)
                        }
                    }
                }
                Prop(tr("مُسند إلى", "Assigned to")) {
                    MenuButton(listOf(MenuOption(tr("أنا", "Me")) { repo.assign(itemId, null) }) + people.map { p -> MenuOption(p.name) { repo.assign(itemId, p.id) } }) { open ->
                        Row(Modifier.clickableHand(onClick = open), verticalAlignment = Alignment.CenterVertically) {
                            person?.let { Avatar(it.name, it.color.color(), 22.dp); Spacer(Modifier.width(8.dp)); Txt(it.name, T.body) } ?: Txt(tr("أنا", "Me"), T.body, C.muted)
                        }
                    }
                }
                Prop(tr("الموعد", "Due")) {
                    val d = item.deadlineAt
                    val late = d != null && item.isOpen && d < System.currentTimeMillis()
                    Txt(d?.let { Format.relative(it) + if (late) tr(" · فات موعدها", " · overdue") else "" } ?: tr("بلا موعد", "No date"), T.body, if (late) C.coral else if (d == null) C.muted else C.text,
                        modifier = Modifier.clickableHand { state.deadlineFor = itemId })
                }
                Prop(tr("التكرار", "Repeat")) {
                    val rules = listOf(null to tr("لا يتكرر", "Doesn't repeat"), "DAILY" to tr("يومياً", "Daily"),
                        "WEEKLY:" + listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")[Format.cal(item.deadlineAt ?: System.currentTimeMillis()).get(java.util.Calendar.DAY_OF_WEEK) - 1] to tr("أسبوعياً", "Weekly"),
                        "MONTHLY:" + Format.cal(item.deadlineAt ?: System.currentTimeMillis()).get(java.util.Calendar.DAY_OF_MONTH) to tr("شهرياً", "Monthly"), "YEARLY" to tr("سنوياً", "Yearly"))
                    MenuButton(rules.map { (r, l) -> MenuOption(l) { repo.update(repo.item(itemId)!!.copy(recurrence = r)) } }) { open ->
                        val cur = rules.firstOrNull { it.first?.substringBefore(':') == item.recurrence?.substringBefore(':') }?.second ?: rules[0].second
                        Row(Modifier.clickableHand(onClick = open), verticalAlignment = Alignment.CenterVertically) {
                            if (item.recurrence != null) { Icon(Icons.Rounded.Repeat, null, tint = C.accent, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
                            Txt(cur, T.body, if (item.recurrence == null) C.muted else C.text)
                        }
                    }
                }
                Prop(tr("بانتظار", "Waiting on")) {
                    val blockers = remember(v, itemId) { repo.blockersOf(itemId) }
                    val candidates = remember(v, itemId) { repo.items().filter { it.isOpen && it.id != itemId && blockers.none { b -> b.id == it.id } }.sortedBy { it.deadlineAt ?: Long.MAX_VALUE }.take(25) }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        blockers.forEach { b ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (b.isOpen) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = if (b.isOpen) C.orange else C.green, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp))
                                Txt(b.title, T.body, if (b.isOpen) C.text else C.muted, maxLines = 1, modifier = Modifier.weight(1f).clickableHand { state.selected = b.id })
                                Icon(Icons.Rounded.Close, null, tint = C.faint, modifier = Modifier.size(15.dp).clickableHand { repo.removeBlocker(itemId, b.id) })
                            }
                        }
                        MenuButton(candidates.map { c -> MenuOption(c.title) { repo.addBlocker(itemId, c.id) } }) { open ->
                            Txt(if (blockers.isEmpty()) tr("لا شيء، يمكن البدء", "Nothing, ready to start") else tr("+ أضف", "+ Add"), T.body, C.muted, modifier = Modifier.clickableHand(onClick = open))
                        }
                    }
                }
                Prop(tr("التنبيهات", "Alerts"), last = true) {
                    val txt = alerts.joinToString("، ") { a -> when (a) { is AlertSpec.Before -> tr("قبل ${S.cur.duration(a.minutes)}", "${S.cur.duration(a.minutes)} before"); is AlertSpec.At -> Format.relative(a.millis) } }
                    Txt(txt.ifBlank { tr("لا تنبيهات", "None") }, T.body, if (txt.isBlank()) C.muted else C.text, maxLines = 2, modifier = Modifier.clickableHand { state.deadlineFor = itemId })
                }
            }

            // steps
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Checklist, null, tint = C.text2, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Txt(tr("الخطوات", "Steps"), T.h3); Spacer(Modifier.width(8.dp))
                    if (steps.isNotEmpty()) Txt(tr("${steps.count { it.done }} من ${steps.size}", "${steps.count { it.done }} of ${steps.size}"), T.small, C.muted)
                }
                steps.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(s.done) { repo.toggleStep(s) }
                        Spacer(Modifier.width(4.dp))
                        Txt(s.text, T.body.copy(textDecoration = if (s.done) TextDecoration.LineThrough else null), if (s.done) C.muted else C.text, modifier = Modifier.weight(1f))
                        IconBtn(Icons.Rounded.Close, tr("حذف الخطوة", "Remove step"), C.faint, 28.dp) { repo.deleteStep(s) }
                    }
                }
                var newStep by remember(itemId) { mutableStateOf("") }
                Field(newStep, { newStep = it }, tr("أضف خطوة…", "Add a step…"), Modifier.fillMaxWidth(), minHeight = 40.dp,
                    leading = { Icon(Icons.Rounded.Add, null, tint = C.muted, modifier = Modifier.size(18.dp)) },
                    onDone = { repo.addStep(itemId, newStep); newStep = "" })
            }

            // attachments
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                atts.take(6).forEach { a -> AttachmentThumb(state, a) }
                Column(
                    Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, C.border, RoundedCornerShape(12.dp))
                        .clickableHand { Desktop.chooseFiles(tr("اختر صورة أو فيديو", "Choose an image or video")).forEach { f -> repo.addAttachment(itemId, f) } },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, tint = C.accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.height(6.dp))
                    Txt(tr("أضف صورة", "Add image"), T.small, C.accent)
                }
            }

            // notes
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(tr("ملاحظات", "Notes"), T.smallB, C.muted)
                Box(Modifier.fillMaxWidth().heightIn(min = 90.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, C.border, RoundedCornerShape(14.dp)).padding(12.dp)) {
                    EditableText(item.id + "n", item.notes, T.body, tr("اكتب ملاحظة…", "Write a note…"), singleLine = false) { if (it != item.notes) repo.update(repo.item(itemId)!!.copy(notes = it)) }
                }
            }

            // activity
            if (log.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(tr("السجل", "History"), T.smallB, C.muted)
                log.take(12).forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(C.faint, 6.dp); Spacer(Modifier.width(10.dp)); Txt(a.text, T.small, C.text2, modifier = Modifier.weight(1f)); Txt(Format.ago(a.at), T.tiny, C.faint)
                    }
                }
            }
        }
        HLine()
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val ph = person?.phone
            if (person != null && ph != null && item.isOpen) GhostButton(tr("ذكّر ${person.name} بلطف", "Nudge ${person.name}"), Icons.Rounded.Send, C.teal, modifier = Modifier.weight(1f)) {
                Desktop.whatsapp(ph, tr("السلام عليكم ${person.name}، تذكير لطيف بخصوص: ${item.title}", "Hi ${person.name}, a gentle reminder about: ${item.title}"))
            }
            if (item.status == ItemStatus.DONE) GhostButton(tr("إعادة فتح", "Reopen"), Icons.Rounded.Undo, modifier = Modifier.weight(1f)) { repo.setStatus(itemId, ItemStatus.NEW) }
            else PrimaryButton(tr("أنجزت", "Done"), Icons.Rounded.Check, modifier = Modifier.weight(1f)) {
                repo.setStatus(itemId, ItemStatus.DONE); state.showToast(Messages.doneToast(repo.profile.value))
            }
        }
    }
}

fun moveToTomorrow(state: AppState, item: Item) {
    val base = item.deadlineAt ?: (Format.startOfDay() + 9 * Format.HOUR)
    val c = Format.cal(base)
    val t = Format.cal(System.currentTimeMillis()).apply {
        add(java.util.Calendar.DAY_OF_YEAR, 1)
        set(java.util.Calendar.HOUR_OF_DAY, c.get(java.util.Calendar.HOUR_OF_DAY)); set(java.util.Calendar.MINUTE, c.get(java.util.Calendar.MINUTE))
        set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    state.repo.setDeadline(item.id, t, state.repo.alertsFor(item.id).filterIsInstance<AlertSpec.Before>())
    state.showToast(tr("نُقلت إلى الغد", "Moved to tomorrow"))
}

@Composable
private fun Prop(label: String, last: Boolean = false, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, T.body, C.muted, modifier = Modifier.width(100.dp))
        Box(Modifier.weight(1f)) { content() }
    }
    if (!last) HLine()
}

/** Text that edits in place and saves shortly after typing stops, or when the panel changes. */
@Composable
fun EditableText(key: String, value: String, style: androidx.compose.ui.text.TextStyle, placeholder: String, singleLine: Boolean = true, onSave: (String) -> Unit) {
    var text by remember(key) { mutableStateOf(value) }
    LaunchedEffect(key, value) { if (value != text) text = value }
    LaunchedEffect(text) { delay(600); onSave(text) }
    DisposableEffect(key) { onDispose { onSave(text) } }
    Box {
        if (text.isEmpty()) Txt(placeholder, style, C.faint)
        BasicTextField(text, { text = it }, textStyle = style.copy(color = C.text), cursorBrush = SolidColor(C.accent), singleLine = singleLine, modifier = Modifier.fillMaxWidth())
    }
}

private val thumbCache = mutableMapOf<String, ImageBitmap?>()

@Composable
private fun AttachmentThumb(state: AppState, a: Attachment) {
    val f = state.repo.attachmentFile(a)
    var bmp by remember(a.displayName) { mutableStateOf(thumbCache[a.displayName]) }
    LaunchedEffect(a.displayName) {
        if (bmp == null && a.kind == AttachmentKind.IMAGE && f.exists()) bmp = withContext(Dispatchers.IO) {
            runCatching {
                val img = javax.imageio.ImageIO.read(f) ?: return@runCatching null
                val scale = 192.0 / maxOf(img.width, img.height)
                val w = (img.width * scale).toInt().coerceAtLeast(1); val h = (img.height * scale).toInt().coerceAtLeast(1)
                val out = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                out.createGraphics().apply { setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR); drawImage(img, 0, 0, w, h, null); dispose() }
                out.toComposeImageBitmap()
            }.getOrNull()
        }.also { thumbCache[a.displayName] = it }
    }
    MenuButton(listOf(
        MenuOption(if (a.kind == AttachmentKind.IMAGE) tr("فتح", "Open") else tr("تشغيل", "Play"), if (a.kind == AttachmentKind.IMAGE) Icons.Rounded.OpenInNew else Icons.Rounded.PlayArrow) { Desktop.open(f) },
        MenuOption(tr("حذف", "Delete"), Icons.Rounded.Delete, Color(0xFFF2937A)) { state.repo.deleteAttachment(a) },
    )) { open ->
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).background(C.card).border(1.dp, C.border, RoundedCornerShape(12.dp)).clickableHand(onClick = open), contentAlignment = Alignment.Center) {
            when {
                bmp != null -> Image(bmp!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                !f.exists() -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Rounded.CloudDownload, null, tint = C.muted); Txt(tr("في الهاتف", "On phone"), T.tiny, C.muted) }
                a.kind == AttachmentKind.VIDEO -> Icon(Icons.Rounded.PlayCircle, null, tint = C.text2, modifier = Modifier.size(32.dp))
                a.kind == AttachmentKind.AUDIO -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = C.accent, modifier = Modifier.size(30.dp)); Spacer(Modifier.height(4.dp))
                    Txt(tr("تسجيل صوتي", "Voice note"), T.tiny, C.text2); Txt(f.extension.uppercase(), T.tiny, C.muted)
                }
                else -> Icon(Icons.Rounded.Image, null, tint = C.muted)
            }
        }
    }
}
