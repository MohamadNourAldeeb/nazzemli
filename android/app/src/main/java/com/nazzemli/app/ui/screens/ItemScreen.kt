package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.theme.L
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import com.nazzemli.app.ui.components.Urgency
import com.nazzemli.app.ui.components.urgencyOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nazzemli.app.data.Attachment
import com.nazzemli.app.data.AttachmentKind
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Project
import com.nazzemli.app.data.ReminderKind
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.Avatar
import com.nazzemli.app.ui.components.Dot
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.components.riseIn
import com.nazzemli.app.ui.components.sharedCard
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Share
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun ItemScreen(
    vm: AppViewModel,
    itemId: String,
    projects: List<Project>,
    people: List<Person>,
    onBack: () -> Unit,
    onAnnotate: (String) -> Unit,
    onOpenItem: (String) -> Unit = {},
    onAddMember: () -> Unit = {},
) {
    val full by remember(itemId) { vm.repo.item(itemId) }.collectAsStateWithLifecycle(null)
    val reminders by remember(itemId) { vm.repo.reminders(itemId) }.collectAsStateWithLifecycle(emptyList())
    val attachments by remember(itemId) { vm.repo.attachments(itemId) }.collectAsStateWithLifecycle(emptyList())
    val log by remember(itemId) { vm.repo.activity(itemId) }.collectAsStateWithLifecycle(emptyList())
    val ctx = LocalContext.current

    var pickProject by remember { mutableStateOf(false) }
    var pickPerson by remember { mutableStateOf(false) }
    var editDeadline by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleteAtt by remember { mutableStateOf<Attachment?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var pickLink by remember { mutableStateOf(false) }
    var editRepeat by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var askAllDone by remember { mutableStateOf(false) }
    val steps by remember(itemId) { vm.steps(itemId) }.collectAsStateWithLifecycle(emptyList())
    val allLinks by vm.links.collectAsStateWithLifecycle()
    val allItems by vm.items.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { vm.addAttachments(itemId, it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUri
        if (ok && u != null) vm.addAttachments(itemId, listOf(u))
    }

    val f = full
    if (f == null) {
        Box(Modifier.fillMaxSize().background(C.bg))
        return
    }
    val item = f.item
    var title by remember(item.id) { mutableStateOf(item.title) }
    var notes by remember(item.id) { mutableStateOf(item.notes) }
    LaunchedEffect(title, notes) {
        delay(600)
        if (title.isNotBlank() && (title != item.title || notes != item.notes)) vm.update(item.copy(title = title.trim(), notes = notes))
    }
    val done = item.status == ItemStatus.DONE
    val now = System.currentTimeMillis()

    Box(Modifier.fillMaxSize().background(C.bg).sharedCard("item-${item.id}")) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), onBack)
                Text(
                    L("من ", "From ") + Format.source(item.source) + " · " + Format.ago(item.createdAt), style = T.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = C.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                IconBtn(Icons.Rounded.QrCode2, com.nazzemli.app.ui.theme.L("أرسل المهمة", "Send task"), { sharing = true })
                Spacer(Modifier.width(8.dp))
                Box {
                    IconBtn(Icons.Rounded.MoreHoriz, L("خيارات إضافية", "More options"), { menu = true })
                    DropdownMenu(menu, { menu = false }, containerColor = C.surfaceHi) {
                        DropdownMenuItem(text = { Text(L("إلغاء المهمة (تبقى في السجل)", "Cancel task (stays in history)"), style = T.small) }, onClick = { menu = false; vm.setStatus(item.id, ItemStatus.CANCELLED); onBack() })
                        DropdownMenuItem(text = { Text(L("حذف نهائي", "Delete forever"), style = T.small, color = C.bug) }, onClick = { menu = false; confirmDelete = true })
                    }
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // ---- النوع والأولوية كحبّات، وتحتهن العنوان كبير ----
                Column(Modifier.riseIn(0), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        var typeMenu by remember { mutableStateOf(false) }
                        var prioMenu by remember { mutableStateOf(false) }
                        Box {
                            val tc = C.type(item.type)
                            MenuPill(L("النوع: ", "Type: ") + item.type.label, item.type.label, tc, tc.copy(alpha = 0.13f), null, dot = true) { typeMenu = true }
                            DropdownMenu(typeMenu, { typeMenu = false }, containerColor = C.surfaceHi) {
                                ItemType.entries.forEach { t ->
                                    DropdownMenuItem(text = { Text(t.label, style = T.smallBold, color = C.type(t)) }, onClick = { typeMenu = false; vm.update(item.copy(type = t)) })
                                }
                            }
                        }
                        Box {
                            val (fg, bg) = when (item.priority) {
                                Priority.NORMAL -> C.textSoft to C.surfaceHi
                                Priority.HIGH -> C.gold to C.gold.copy(alpha = 0.12f)
                                Priority.URGENT -> C.bug to C.bug.copy(alpha = 0.12f)
                            }
                            MenuPill(L("الأولوية: ", "Priority: ") + item.priority.label, L("أولوية ", "") + item.priority.label, fg, bg, if (item.priority == Priority.NORMAL) C.lineHi else fg.copy(alpha = 0.45f), icon = Icons.Rounded.Flag) { prioMenu = true }
                            DropdownMenu(prioMenu, { prioMenu = false }, containerColor = C.surfaceHi) {
                                Priority.entries.forEach { p ->
                                    DropdownMenuItem(text = { Text(L("أولوية ", "") + p.label, style = T.smallBold, color = if (p == Priority.NORMAL) C.text else if (p == Priority.HIGH) C.gold else C.bug) }, onClick = { prioMenu = false; vm.update(item.copy(priority = p)) })
                                }
                            }
                        }
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        title, { title = it },
                        textStyle = T.h2.copy(fontSize = 22.sp, lineHeight = 34.sp, color = C.text),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(C.gold),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = L("العنوان، اضغط للتعديل", "Title, tap to edit") },
                    )
                }

                val byId = remember(allItems) { allItems.associateBy { it.item.id } }
                val waitingFor = allLinks.filter { it.blockedId == item.id }.mapNotNull { l -> byId[l.blockerId]?.let { l to it } }
                val blocking = allLinks.filter { it.blockerId == item.id }.mapNotNull { l -> byId[l.blockedId]?.let { l to it } }
                if (!done) BlockedBanner(waitingFor.map { it.second }.filter { it.item.isOpen })

                // ---- الحالة: خط من 3 خطوات ----
                StatusSteps(item.status) { vm.setStatus(item.id, it) }

                // ---- التفاصيل ----
                val urgency = urgencyOf(item, now)
                Column(
                    Modifier.riseIn(2).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface)
                        .border(1.dp, urgency.border, RoundedCornerShape(20.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    PropRow(L("المشروع", "Project"), Icons.Rounded.Folder, f.project?.let { Color(it.color) }, { pickProject = true }) {
                        if (f.project != null) Text(f.project.name, style = T.bodyBold.copy(fontSize = 15.sp), color = C.text)
                        else Text(L("في الوارد", "In Inbox"), style = T.bodyBold.copy(fontSize = 15.sp), color = C.muted)
                    }
                    Divider()
                    PropRow(L("مُسندة إلى", "Assigned to"), Icons.Rounded.Person, f.person?.let { Color(it.color) }, { pickPerson = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (f.person != null) { Avatar(f.person, 22.dp); Spacer(Modifier.width(8.dp)) }
                            Text(f.person?.name ?: L("أنا", "Me"), style = T.bodyBold.copy(fontSize = 15.sp), color = C.text)
                        }
                    }
                    Divider()
                    val d = item.deadlineAt
                    val dColor = when (urgency) { Urgency.OVERDUE -> C.bug; Urgency.SOON -> C.gold; else -> null }
                    PropRow(L("الموعد", "Due"), Icons.Rounded.Schedule, dColor, { editDeadline = true }, note = when {
                        done || d == null -> null
                        urgency == Urgency.OVERDUE -> L("فات موعدها", "Overdue") to C.bug
                        urgency == Urgency.SOON -> L("اقترب، ", "Soon, ") + untilShort(d - now) to C.gold
                        else -> null
                    }) {
                        when {
                            d == null -> Text(L("حدّد موعداً", "Set due date"), style = T.bodyBold.copy(fontSize = 15.sp), color = C.gold)
                            else -> Text(Format.relative(d), style = T.bodyBold.copy(fontSize = 15.sp), color = dColor ?: C.text)
                        }
                    }
                    val upcoming = reminders.filter { !it.isFired && it.remindAt > now && it.kind != ReminderKind.OVERDUE }
                    if (upcoming.isNotEmpty() && !done) {
                        Divider()
                        upcoming.forEachIndexed { i, r ->
                            PropRow(if (i == 0) L("التنبيهات", "Alerts") else "", Icons.Rounded.NotificationsActive, null, { editDeadline = true },
                                note = (r.offsetMinutes?.let { L("قبل ${Format.duration(it)}", "${Format.duration(it)} before") } ?: L("تذكير", "Reminder")) to C.muted) {
                                Text(Format.relative(r.remindAt), style = T.bodyBold.copy(fontSize = 15.sp), color = C.text)
                            }
                        }
                    }
                    Divider()
                    val rule = com.nazzemli.app.util.Recurrence.parse(item.recurrence)
                    PropRow(com.nazzemli.app.ui.theme.L("التكرار", "Repeat"), Icons.Rounded.Repeat, rule?.let { C.gold }, { editRepeat = true }) {
                        Text(rule?.label(com.nazzemli.app.util.Messages.english) ?: com.nazzemli.app.ui.theme.L("لا تتكرر", "Doesn't repeat"),
                            style = T.bodyBold.copy(fontSize = 15.sp), color = if (rule != null) C.text else C.muted)
                    }
                }

                // ---- الخطوات ----
                StepsSection(
                    steps,
                    onToggle = { id ->
                        val s0 = steps.firstOrNull { it.id == id }
                        vm.toggleStep(id)
                        if (s0 != null && !s0.done && !done && steps.count { !it.done } == 1) askAllDone = true
                    },
                    onAdd = { vm.addStep(item.id, it) },
                    onRename = { id, t -> vm.renameStep(id, t) },
                    onDelete = { vm.deleteStep(it) },
                    onMove = { id, up -> vm.moveStep(id, up) },
                )

                // ---- الربط ----
                LinksSection(waitingFor, blocking, onAdd = { pickLink = true }, onOpen = onOpenItem, onRemove = { vm.removeLink(it) })

                // ---- المرفقات ----
                Column(Modifier.riseIn(2), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        Text(L("المرفقات · ", "Attachments · ") + attachments.size, style = T.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = C.muted, modifier = Modifier.weight(1f))
                        Text(L("محفوظة على جهازك", "Saved on your device"), style = T.tiny, color = C.muted)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(attachments, key = { it.id }) { a ->
                            Thumb(a, onOpen = {
                                when (a.kind) {
                                    AttachmentKind.VIDEO -> Share.openVideo(ctx, a.filePath)
                                    AttachmentKind.AUDIO -> Share.openMedia(ctx, a.filePath, "audio/*")
                                    else -> onAnnotate(a.id)
                                }
                            }, onLongPress = { deleteAtt = a })
                        }
                        item {
                            AddTile(Icons.Rounded.PhotoLibrary, L("من المعرض", "Gallery")) {
                                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            }
                        }
                        item {
                            AddTile(Icons.Rounded.CameraAlt, L("الكاميرا", "Camera")) {
                                val (_, uri) = Share.newCameraFile(ctx)
                                cameraUri = uri
                                camera.launch(uri)
                            }
                        }
                    }
                    if (attachments.isNotEmpty()) Text(L("اضغط على الصورة لتحديد موضع الخطأ، واضغط مطوّلاً للحذف", "Tap a photo to mark the problem, long-press to delete"), style = T.tiny, color = C.faint)
                }

                NzField(notes, { notes = it }, L("ملاحظات", "Notes"), placeholder = L("تفاصيل، خطوات تكرار المشكلة...", "Details, steps to reproduce..."), minLines = 3)

                if (log.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(L("السجل", "History"), style = T.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = C.muted)
                        log.take(12).forEach { l ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).border(2.dp, C.gold.copy(alpha = 0.7f), CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text(l.text, style = T.caption, color = C.textSoft, modifier = Modifier.weight(1f))
                                Text(Format.ago(l.at), style = T.tiny, color = C.muted)
                            }
                        }
                    }
                }
            }
            // ---- الشريط السفلي ----
            Row(
                Modifier.fillMaxWidth().background(C.bg).navigationBarsPadding().padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(16.dp)).background(C.follow.copy(alpha = 0.08f))
                        .border(1.dp, C.pick(0xFF2B3A38, 0xFFBFE6DF), RoundedCornerShape(16.dp)).pressClick { Share.whatsapp(ctx, f.person?.phone, Share.taskText(f)) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, null, tint = C.follow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(f.person?.let { L("ذكّر ${it.name} بلطف", "Nudge ${it.name}") } ?: L("شارك عبر واتساب", "Share on WhatsApp"), style = T.smallBold, color = C.follow)
                }
                Box(
                    Modifier.heightIn(min = 54.dp).width(132.dp).clip(RoundedCornerShape(16.dp)).background(C.gold)
                        .pressClick { if (done) onBack() else vm.toggleDone(item.id) }.semantics { contentDescription = if (done) L("الحمد لله، رجوع", "Done, back") else L("تم", "Done") },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        done,
                        transitionSpec = { (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.6f) + fadeIn()) togetherWith fadeOut() },
                        label = "done",
                    ) { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (d) L("الحمد لله", "Done") else L("تم", "Done"), style = T.bodyBold, color = C.onGold)
                        }
                    }
                }
            }
        }
    }

    if (pickProject) PickerSheet(L("لأي مشروع؟", "Which project?"), projects, item.projectId, { it.id }, { it.name }, { Dot(Color(it.color), 10.dp) }, L("في الوارد", "In Inbox"),
        onDismiss = { pickProject = false }, onPick = { vm.moveToProject(item.id, it); pickProject = false })
    if (pickPerson) PersonPickerSheet(people, allItems, f, onDismiss = { pickPerson = false }, onPick = { vm.assign(item.id, it); pickPerson = false }, onAddMember = { pickPerson = false; onAddMember() })
    if (editDeadline) DeadlineSheet(
        item.title, item.deadlineAt,
        reminders.filter { it.kind == ReminderKind.BEFORE_DEADLINE }.mapNotNull { it.offsetMinutes }.toSet(),
        onDismiss = { editDeadline = false },
        onSave = { d, a -> vm.setDeadline(item.id, d, a); editDeadline = false },
        onClear = { vm.setDeadline(item.id, null, emptyList()); editDeadline = false },
        initialCustom = reminders.firstOrNull { it.kind == ReminderKind.AT_TIME && !it.isFired && it.remindAt > now }?.remindAt,
    )
    if (pickLink) LinkPickerSheet(
        f, allItems.filter { it.item.isOpen || it.item.id in allLinks.flatMap { l -> listOf(l.blockerId, l.blockedId) } },
        impossible = { w -> cycleIds(item.id, allLinks, w) },
        onDismiss = { pickLink = false },
        onPick = { other, waits -> if (waits) vm.addLink(other, item.id) else vm.addLink(item.id, other); pickLink = false },
    )
    if (editRepeat) RecurrenceSheet(item.recurrence, item.deadlineAt, item.title, onDismiss = { editRepeat = false }, onSave = { vm.setRecurrence(item.id, it); editRepeat = false })
    if (sharing) {
        var code by remember { mutableStateOf(mapOf<Pair<Boolean, Boolean>, String>()) }
        LaunchedEffect(item, steps) {
            code = listOf(true to true, true to false, false to true, false to false).associateWith { (n, st) -> com.nazzemli.app.util.TaskShare.encode(vm.sharePayload(f, n, st)) }
        }
        val images = attachments.count { it.kind == com.nazzemli.app.data.AttachmentKind.IMAGE }
        ShareTaskSheet(
            f, steps.size, images,
            code = { o -> code[o.notes to o.steps] ?: com.nazzemli.app.util.TaskShare.PREFIX },
            onDismiss = { sharing = false },
            onFile = { o -> vm.shareFile(ctx, f, o.notes, o.steps, o.images, bluetooth = false) },
            onBluetooth = { o -> vm.shareFile(ctx, f, o.notes, o.steps, o.images, bluetooth = true) },
            onShare = { o -> Share.text(ctx, Share.taskText(f) + "\n\n" + (code[o.notes to o.steps] ?: "")) },
        )
    }
    if (askAllDone) AlertDialog(
        onDismissRequest = { askAllDone = false },
        containerColor = C.surface,
        title = { Text(com.nazzemli.app.ui.theme.L("أنجزت كل الخطوات", "All steps done"), style = T.h3) },
        text = { Text(com.nazzemli.app.ui.theme.L("هل أُنجزت المهمة كاملة؟", "Is the whole task done?"), style = T.small, color = C.textSoft) },
        confirmButton = { TextButton(onClick = { askAllDone = false; vm.setStatus(item.id, ItemStatus.DONE) }) { Text(com.nazzemli.app.ui.theme.L("نعم، أُنجزت", "Yes, done"), color = C.gold) } },
        dismissButton = { TextButton(onClick = { askAllDone = false }) { Text(com.nazzemli.app.ui.theme.L("ليس بعد", "Not yet"), color = C.muted) } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        containerColor = C.surface,
        title = { Text(L("حذف نهائي؟", "Delete forever?"), style = T.h3) },
        text = { Text(L("ستُحذف المهمة ومرفقاتها وسجلّها ولا يمكن استرجاعها. إن أردت إبقاءها في السجل، فاختر «إلغاء المهمة».", "The task, its attachments and history will be deleted for good. To keep it in history, choose \"Cancel task\"."), style = T.small, color = C.textSoft) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(item.id); onBack() }) { Text(L("احذف", "Delete"), color = C.bug) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L("لا، أبقِها", "No, keep it"), color = C.muted) } },
    )
    deleteAtt?.let { a ->
        AlertDialog(
            onDismissRequest = { deleteAtt = null },
            containerColor = C.surface,
            title = { Text(L("حذف المرفق؟", "Delete attachment?"), style = T.h3) },
            confirmButton = { TextButton(onClick = { vm.deleteAttachment(a); deleteAtt = null }) { Text(L("احذف", "Delete"), color = C.bug) } },
            dismissButton = { TextButton(onClick = { deleteAtt = null }) { Text(L("لا", "No"), color = C.muted) } },
        )
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(1.dp).background(C.line))
}

@Composable
private fun PropRow(
    label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color?, onClick: () -> Unit,
    note: Pair<String, Color>? = null, value: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(14.dp)).pressClick(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accent?.copy(alpha = 0.13f) ?: C.surfaceHi),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = accent ?: C.textSoft, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (label.isNotEmpty()) Text(label, style = T.tiny, color = C.muted)
            value()
        }
        if (note != null) {
            Text(
                note.first, style = T.tinyBold, color = note.second, maxLines = 1,
                modifier = Modifier.clip(CircleShape).background(if (note.second == C.muted) C.surfaceHi else note.second.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = C.faint, modifier = Modifier.size(18.dp))
    }
}

/** حبّة بتفتح قائمة (النوع أو الأولوية) */
@Composable
private fun MenuPill(
    a11y: String, text: String, fg: Color, bg: Color, border: Color?, dot: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit,
) {
    Row(
        Modifier.heightIn(min = 40.dp).clip(CircleShape).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .pressClick(onClick = onClick).semantics { contentDescription = L("$a11y، اضغط للتغيير", "$a11y, tap to change") }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot) Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
        Text(text, style = T.smallBold, color = fg)
        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg, modifier = Modifier.size(16.dp))
    }
}

/** الحالة كخط من 3 خطوات: جديد ← قيد التنفيذ ← منجز */
@Composable
private fun StatusSteps(status: ItemStatus, onPick: (ItemStatus) -> Unit) {
    val steps = listOf(ItemStatus.NEW, ItemStatus.IN_PROGRESS, ItemStatus.DONE)
    val cur = steps.indexOf(status).let { if (it < 0) 0 else it }
    val cancelled = status == ItemStatus.CANCELLED
    val fill by androidx.compose.animation.core.animateFloatAsState(cur / 2f, androidx.compose.animation.core.tween(320, easing = com.nazzemli.app.ui.theme.Motion.emphasized), label = "steps")
    Column(
        Modifier.riseIn(1).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.line, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("الحالة", "Status"), style = T.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = C.muted, modifier = Modifier.weight(1f))
            Text(
                status.label, style = T.smallBold.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold),
                color = when { cancelled -> C.muted; cur == 2 -> C.gold; cur == 1 -> C.task; else -> C.textSoft },
            )
        }
        Box(Modifier.fillMaxWidth()) {
            // الخط تحت الدواير: من نص الخطوة الأولى لنص الأخيرة
            Box(Modifier.fillMaxWidth().padding(top = 11.dp).height(3.dp).drawBehind {
                val start = size.width / 6f
                val len = size.width * 4f / 6f
                val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                fun x(f: Float) = if (rtl) size.width - (start + len * f) else start + len * f
                drawLine(C.chip, androidx.compose.ui.geometry.Offset(x(0f), size.height / 2), androidx.compose.ui.geometry.Offset(x(1f), size.height / 2), size.height, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                if (fill > 0f && !cancelled) drawLine(C.gold, androidx.compose.ui.geometry.Offset(x(0f), size.height / 2), androidx.compose.ui.geometry.Offset(x(fill), size.height / 2), size.height, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            })
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                steps.forEachIndexed { i, st ->
                    val reached = !cancelled && (i < cur || (i == cur && cur == 2))
                    val isCur = !cancelled && i == cur
                    Column(
                        Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                            .pressClick(role = androidx.compose.ui.semantics.Role.RadioButton) { onPick(st) }
                            .semantics { selected = isCur },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier.size(25.dp).clip(CircleShape).background(if (reached) C.gold else C.bg)
                                .border(2.5.dp, if (!cancelled && i <= cur) C.gold else C.pick(0xFF3A4050, 0xFFD9C6CE), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.animation.AnimatedVisibility(reached, enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(), exit = fadeOut()) {
                                Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            st.label,
                            style = if (isCur) T.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold) else T.caption,
                            color = if (isCur) C.text else if (!cancelled && i < cur) C.textSoft else C.muted,
                        )
                    }
                }
            }
        }
    }
}

private fun untilShort(ms: Long): String {
    val min = (ms / Format.MINUTE).toInt().coerceAtLeast(0)
    val h = min / 60
    return when {
        min < 1 -> L("الآن", "now")
        h == 0 -> L("بعد $min دقيقة", "in $min min")
        h == 1 -> L("بعد ساعة", "in 1 h")
        h == 2 -> L("بعد ساعتين", "in 2 h")
        else -> L("بعد $h ساعات", "in $h h")
    }
}

@Composable
private fun Thumb(a: Attachment, onOpen: () -> Unit, onLongPress: () -> Unit) {
    Box(
        Modifier.size(width = 104.dp, height = 104.dp).clip(RoundedCornerShape(16.dp)).background(C.surfaceLow)
            .border(1.dp, C.lineHi, RoundedCornerShape(16.dp))
            .pointerInput(a.id) { detectTapGestures(onTap = { onOpen() }, onLongPress = { onLongPress() }) }
            .semantics { contentDescription = when (a.kind) { AttachmentKind.VIDEO -> L("فيديو مرفق", "Attached video"); AttachmentKind.AUDIO -> L("تسجيل صوتي مرفق", "Attached voice note"); else -> L("صورة مرفقة", "Attached photo") } },
    ) {
        if (a.kind == AttachmentKind.AUDIO) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.GraphicEq, null, tint = C.gold, modifier = Modifier.size(32.dp))
                Text(com.nazzemli.app.ui.theme.L("تسجيل صوتي", "Voice note"), style = T.tinyBold, color = C.textSoft)
            }
        } else AsyncImage(model = File(a.displayPath), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (a.kind == AttachmentKind.VIDEO || a.kind == AttachmentKind.AUDIO) {
            Box(
                Modifier.align(Alignment.Center).size(38.dp).clip(CircleShape).background(C.bg.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.PlayArrow, null, tint = C.text, modifier = Modifier.size(22.dp)) }
        }
        if (a.annotatedPath != null) {
            Text(
                L("معلَّمة", "Marked"), style = T.tinyBold, color = C.bug,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CircleShape).background(C.bg.copy(alpha = 0.85f)).padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun AddTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.size(104.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, C.pick(0xFF3A4050, 0xFFD9C6CE), RoundedCornerShape(16.dp)).pressClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = C.gold, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, style = T.tinyBold, color = C.gold)
    }
}
