package com.nazzemli.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.util.Format
import com.nazzemli.desktop.util.SmartParser
import java.util.Calendar

/** A centered card over a dimmed app, closed by Esc or a click outside. */
@Composable
fun Modal(onDismiss: () -> Unit, width: Dp = 620.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
            .onPreviewKeyEvent { if (it.key == Key.Escape && it.type == KeyEventType.KeyDown) { onDismiss(); true } else false },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(width).heightIn(max = 760.dp).clip(RoundedCornerShape(22.dp)).background(C.card).border(1.dp, C.border, RoundedCornerShape(22.dp))
                .clickable(remember { MutableInteractionSource() }, null) {},
            content = content,
        )
    }
}

@Composable
fun ModalHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?, onClose: () -> Unit, extra: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = C.accent, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Txt(title, T.h3); sub?.let { Txt(it, T.small, C.muted) } }
        extra?.invoke()
        Spacer(Modifier.width(8.dp))
        IconBtn(Icons.Rounded.Close, tr("إغلاق", "Close"), onClick = onClose)
    }
    HLine()
}

// ---------------- Quick add ----------------

@Composable
fun QuickAddDialog(state: AppState) {
    val repo = state.repo
    var text by remember { mutableStateOf(state.quickAddText) }
    val projects = remember { repo.projects() }
    val people = remember { repo.people() }
    val parsed = remember(text) { SmartParser.parse(text, projects.map { it.name }, people.map { it.name }) }
    var forcedType by remember { mutableStateOf<ItemType?>(null) }
    var deadline by remember { mutableStateOf<Long?>(null) }
    var deadlineTouched by remember { mutableStateOf(false) }
    var alerts by remember { mutableStateOf<List<AlertSpec>?>(null) }
    var picking by remember { mutableStateOf(false) }
    val effectiveDeadline = if (deadlineTouched) deadline else parsed.deadline
    val effectiveAlerts = alerts ?: parsed.alerts.map { if (it is SmartParser.Alert.Before) AlertSpec.Before(it.minutes) else AlertSpec.At((it as SmartParser.Alert.At).millis) }
    val type = forcedType ?: parsed.kind?.let { ItemType.valueOf(it.name) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun close() { state.quickAdd = false; state.quickAddText = "" }
    fun save() {
        if (text.isBlank()) return
        if (state.importCode(text)) { close(); return }
        val id = repo.capture(parsed.toQuickText(), forcedType = type, deadline = effectiveDeadline, alerts = effectiveAlerts,
            projectId = (state.section as? Section.Project)?.id.takeIf { parsed.projectName == null })
        state.selected = id; close()
        state.showToast(tr("أُضيفت", "Added"))
    }

    Modal(::close, 680.dp) {
        ModalHeader(Icons.Rounded.Add, tr("مهمة جديدة", "New task"), tr("اكتب كما تتكلم: «غداً الساعة 5 اتصل بسامر #المتجر !»", "Type naturally: \"call Sam tomorrow 5pm #store !\""), ::close)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(text, { text = it }, tr("ماذا يدور في بالك؟", "What's on your mind?"), Modifier.fillMaxWidth().onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Enter && !it.isShiftPressed) { save(); true } else false
            }, singleLine = false, style = T.h3, minHeight = 96.dp, focus = focus)

            // what the parser understood
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                type?.let { Pill(S.cur.type(it), typeColor(it)) }
                parsed.projectName?.let { Pill("#$it" + if (parsed.projectIsNew) tr(" (جديد)", " (new)") else "", C.violet) }
                parsed.personName?.let { Pill("@$it", C.teal) }
                if (parsed.priority != SmartParser.Prio.NORMAL) Pill(S.cur.priority(Priority.valueOf(parsed.priority.name)), C.coral, icon = Icons.Rounded.Flag)
                effectiveDeadline?.let { Pill(Format.relative(it), C.accent, icon = Icons.Rounded.Event) }
                if (effectiveAlerts.isNotEmpty()) Pill(tr("${effectiveAlerts.size} تنبيه", "${effectiveAlerts.size} alerts"), C.blue, icon = Icons.Rounded.NotificationsActive)
            }

            Txt(tr("النوع", "Type"), T.smallB, C.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ItemType.entries.forEach { t ->
                    val on = type == t
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) typeColor(t).copy(alpha = 0.15f) else Color.Transparent)
                        .border(1.dp, if (on) typeColor(t) else C.border, RoundedCornerShape(10.dp)).clickableHand { forcedType = if (on) null else t }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        Txt(S.cur.type(t), T.bodyB, if (on) typeColor(t) else C.text2)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickDate(tr("اليوم", "Today")) { deadlineTouched = true; deadline = Format.endOfDay() - 59 * Format.MINUTE }
                QuickDate(tr("غداً 9 ص", "Tomorrow 9 AM")) { deadlineTouched = true; deadline = Format.startOfDay() + Format.DAY + 9 * Format.HOUR }
                QuickDate(tr("موعد وتنبيهات…", "Date & alerts…")) { picking = true }
                if (effectiveDeadline != null) QuickDate(tr("بلا موعد", "No date")) { deadlineTouched = true; deadline = null; alerts = emptyList() }
            }
        }
        HLine()
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(tr("Shift+Enter لسطر جديد", "Shift+Enter for a new line"), T.small, C.faint, modifier = Modifier.weight(1f))
            GhostButton(tr("إلغاء", "Cancel"), hint = "Esc") { close() }
            PrimaryButton(tr("أضف", "Add"), Icons.Rounded.Check, hint = "Enter", enabled = text.isNotBlank()) { save() }
        }
    }
    if (picking) DeadlinePicker(effectiveDeadline, effectiveAlerts, onDismiss = { picking = false }) { d, a -> deadlineTouched = true; deadline = d; alerts = a; picking = false }
}

@Composable
private fun QuickDate(label: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(C.raised).clickableHand(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)) { Txt(label, T.small, C.text2) }
}

// ---------------- Deadline & alerts ----------------

@Composable
fun DeadlineDialog(state: AppState, itemId: String) {
    val item = remember { state.repo.item(itemId) } ?: run { state.deadlineFor = null; return }
    DeadlinePicker(item.deadlineAt, state.repo.alertsFor(itemId), onDismiss = { state.deadlineFor = null }) { d, a ->
        state.repo.setDeadline(itemId, d, a); state.deadlineFor = null
    }
}

@Composable
fun DeadlinePicker(initial: Long?, initialAlerts: List<AlertSpec>, onDismiss: () -> Unit, onSave: (Long?, List<AlertSpec>) -> Unit) {
    val base = initial ?: (Format.startOfDay() + Format.DAY + 9 * Format.HOUR)
    var day by remember { mutableStateOf(Format.startOfDay(base)) }
    var hour by remember { mutableStateOf(Format.cal(base).get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableStateOf(Format.cal(base).get(Calendar.MINUTE)) }
    var month by remember { mutableStateOf(Format.cal(day).apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis) }
    val offsets = listOf(60, 180, 1440, 2880, 10080)
    var picked by remember { mutableStateOf(initialAlerts.filterIsInstance<AlertSpec.Before>().map { it.minutes }.toSet().ifEmpty { if (initial == null) setOf(60) else emptySet() }) }
    val atAlerts = initialAlerts.filterIsInstance<AlertSpec.At>()
    val result = day + hour * Format.HOUR + minute * Format.MINUTE

    Modal(onDismiss, 640.dp) {
        ModalHeader(Icons.Rounded.Event, tr("الموعد والتنبيهات", "Due date & alerts"), Format.relative(result), onDismiss)
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            // calendar
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBtn(if (S.isAr) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft, "") { month = Format.cal(month).apply { add(Calendar.MONTH, -1) }.timeInMillis }
                    Txt(Format.shortDate(month).substringAfter(' ').let { m -> "$m ${Format.cal(month).get(Calendar.YEAR)}" }, T.bodyB, modifier = Modifier.weight(1f), maxLines = 1)
                    IconBtn(if (S.isAr) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight, "") { month = Format.cal(month).apply { add(Calendar.MONTH, 1) }.timeInMillis }
                }
                val first = Format.cal(month)
                val lead = (first.get(Calendar.DAY_OF_WEEK) - Calendar.SATURDAY + 7) % 7
                val days = first.getActualMaximum(Calendar.DAY_OF_MONTH)
                val today = Format.startOfDay()
                Row { listOf(tr("س", "Sa"), tr("ح", "Su"), tr("ن", "Mo"), tr("ث", "Tu"), tr("ر", "We"), tr("خ", "Th"), tr("ج", "Fr")).forEach { Box(Modifier.weight(1f).height(28.dp), contentAlignment = Alignment.Center) { Txt(it, T.tiny, C.muted) } } }
                (0 until 6).forEach { w ->
                    Row {
                        (0 until 7).forEach { d ->
                            val n = w * 7 + d - lead + 1
                            Box(Modifier.weight(1f).height(34.dp), contentAlignment = Alignment.Center) {
                                if (n in 1..days) {
                                    val ms = Format.cal(month).apply { set(Calendar.DAY_OF_MONTH, n) }.timeInMillis.let { Format.startOfDay(it) }
                                    val sel = ms == day
                                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (sel) C.accent else Color.Transparent)
                                        .border(1.dp, if (ms == today && !sel) C.accent.copy(alpha = 0.5f) else Color.Transparent, CircleShape)
                                        .clickableHand(enabled = ms >= today) { day = ms }, contentAlignment = Alignment.Center) {
                                        Txt("$n", T.small, if (sel) C.accentInk else if (ms < today) C.faint else C.text)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // time & alerts
            Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt(tr("الوقت", "Time"), T.smallB, C.muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stepper("%02d".format(hour), { hour = (hour + 1) % 24 }, { hour = (hour + 23) % 24 })
                    Txt(":", T.h2, modifier = Modifier.padding(horizontal = 6.dp))
                    Stepper("%02d".format(minute), { minute = (minute + 5) % 60 }, { minute = (minute + 55) % 60 })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(9, 13, 17, 20).forEach { h -> Box(Modifier.clip(RoundedCornerShape(8.dp)).background(C.raised).clickableHand { hour = h; minute = 0 }.padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(Format.time(Format.startOfDay() + h * Format.HOUR), T.tiny, C.text2) } }
                }
                Spacer(Modifier.height(6.dp))
                Txt(tr("ذكّرني قبل", "Remind me before"), T.smallB, C.muted)
                offsets.forEach { m ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickableHand { picked = if (m in picked) picked - m else picked + m }, verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(m in picked) { picked = if (m in picked) picked - m else picked + m }
                        Txt(S.cur.duration(m), T.body)
                    }
                }
            }
        }
        HLine()
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(tr("إزالة الموعد", "Clear date"), Icons.Rounded.EventBusy, C.coral) { onSave(null, atAlerts) }
            Spacer(Modifier.weight(1f))
            GhostButton(tr("إلغاء", "Cancel")) { onDismiss() }
            PrimaryButton(tr("حفظ", "Save"), Icons.Rounded.Check) { onSave(result, picked.sorted().map { AlertSpec.Before(it) } + atAlerts) }
        }
    }
}

@Composable
private fun Stepper(value: String, up: () -> Unit, down: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconBtn(Icons.Rounded.KeyboardArrowUp, "", size = 28.dp, onClick = up)
        Box(Modifier.width(56.dp).clip(RoundedCornerShape(10.dp)).background(C.panel).border(1.dp, C.border, RoundedCornerShape(10.dp)).padding(vertical = 4.dp), contentAlignment = Alignment.Center) { Txt(value, T.h2) }
        IconBtn(Icons.Rounded.KeyboardArrowDown, "", size = 28.dp, onClick = down)
    }
}

// ---------------- Project & person ----------------

@Composable
fun ColorPicker(selected: Long, onPick: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PALETTE.forEach { c -> Box(Modifier.size(28.dp).clip(CircleShape).background(c.color()).border(2.dp, if (c == selected) C.text else Color.Transparent, CircleShape).clickableHand { onPick(c) }) }
    }
}

@Composable
fun ProjectDialog(state: AppState, project: Project?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(project?.name ?: "") }
    var color by remember { mutableStateOf(project?.color ?: PALETTE[state.repo.projects().size % PALETTE.size]) }
    Modal(onDismiss, 460.dp) {
        ModalHeader(Icons.Rounded.Folder, if (project == null) tr("مشروع جديد", "New project") else tr("تعديل المشروع", "Edit project"), null, onDismiss)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(name, { name = it }, tr("اسم المشروع", "Project name"), Modifier.fillMaxWidth())
            ColorPicker(color) { color = it }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            GhostButton(tr("إلغاء", "Cancel")) { onDismiss() }
            PrimaryButton(tr("حفظ", "Save"), enabled = name.isNotBlank()) {
                if (project == null) state.repo.addProject(name, color).also { state.go(Section.Project(it.id)) } else state.repo.updateProject(project.copy(name = name.trim(), color = color))
                onDismiss()
            }
        }
    }
}

@Composable
fun PersonDialog(state: AppState, person: Person?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(person?.name ?: "") }
    var role by remember { mutableStateOf(person?.role ?: "") }
    var phone by remember { mutableStateOf(person?.phone ?: "") }
    var team by remember { mutableStateOf(person?.team ?: "") }
    var color by remember { mutableStateOf(person?.color ?: PALETTE[state.repo.people().size % PALETTE.size]) }
    Modal(onDismiss, 460.dp) {
        ModalHeader(Icons.Rounded.PersonAdd, if (person == null) tr("عضو جديد", "New member") else tr("تعديل العضو", "Edit member"), tr("رقم الهاتف لإرسال تذكير لطيف على واتساب", "Phone number for gentle WhatsApp reminders"), onDismiss)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(name, { name = it }, tr("الاسم", "Name"), Modifier.fillMaxWidth())
            Field(role, { role = it }, tr("الدور (اختياري)", "Role (optional)"), Modifier.fillMaxWidth())
            Field(team, { team = it }, tr("الفريق (اختياري)، مثل: فريق التصميم", "Team (optional), e.g. Design team"), Modifier.fillMaxWidth())
            Field(phone, { phone = it }, tr("رقم الهاتف (اختياري)", "Phone (optional)"), Modifier.fillMaxWidth())
            ColorPicker(color) { color = it }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            GhostButton(tr("إلغاء", "Cancel")) { onDismiss() }
            PrimaryButton(tr("حفظ", "Save"), enabled = name.isNotBlank()) {
                if (person == null) state.repo.addPerson(name, role, phone, color, team).also { state.go(Section.Person(it.id)) }
                else state.repo.updatePerson(person.copy(name = name.trim(), role = role.ifBlank { null }, phone = phone.ifBlank { null }, color = color, team = team.trim().ifBlank { null }))
                onDismiss()
            }
        }
    }
}

// ---------------- Search / command palette ----------------

@Composable
fun SearchDialog(state: AppState) {
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val all = remember { state.repo.full(state.repo.items()) }
    val projects = remember { state.repo.projects() }
    val people = remember { state.repo.people() }
    data class Hit(val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val sub: String, val go: () -> Unit)
    val commands = listOf(
        Hit(Icons.Rounded.Add, tr("مهمة جديدة", "New task"), "Ctrl N") { state.quickAddText = q; state.quickAdd = true },
        Hit(Icons.Rounded.Today, tr("اليوم", "Today"), "Ctrl 1") { state.go(Section.Today) },
        Hit(Icons.Rounded.CalendarMonth, tr("القادم", "Upcoming"), "Ctrl 2") { state.go(Section.Upcoming) },
        Hit(Icons.Rounded.Inbox, tr("الوارد", "Inbox"), "Ctrl 3") { state.go(Section.Inbox) },
        Hit(Icons.Rounded.TaskAlt, tr("المُنجزات", "Done"), "Ctrl 4") { state.go(Section.Done) },
        Hit(Icons.Rounded.QrCode2, tr("مزامنة مع الهاتف", "Sync with phone"), "Ctrl Shift S") { state.syncOpen = true },
        Hit(Icons.Rounded.Settings, tr("الإعدادات", "Settings"), "Ctrl ,") { state.openSettings(SettingsPage.ACCOUNT) },
    )
    val hits = if (q.isBlank()) commands else buildList {
        val n = q.trim()
        commands.filter { it.title.contains(n, true) }.forEach(::add)
        projects.filter { it.name.contains(n, true) }.forEach { p -> add(Hit(Icons.Rounded.Folder, p.name, tr("مشروع", "Project")) { state.go(Section.Project(p.id)) }) }
        people.filter { it.name.contains(n, true) }.forEach { p -> add(Hit(Icons.Rounded.Person, p.name, tr("عضو", "Member")) { state.go(Section.Person(p.id)) }) }
        all.filter { it.item.title.contains(n, true) || it.item.notes.contains(n, true) }.sortedByDescending { it.item.updatedAt }.take(30).forEach { r ->
            add(Hit(if (r.item.status == ItemStatus.DONE) Icons.Rounded.TaskAlt else Icons.Rounded.RadioButtonUnchecked, r.item.title,
                listOfNotNull(S.cur.type(r.item.type), r.project?.name, r.item.deadlineAt?.let { Format.relative(it) }).joinToString(" · ")) {
                state.go(when { r.item.projectId != null -> Section.Project(r.item.projectId); r.item.status == ItemStatus.DONE -> Section.Done; else -> Section.Inbox })
                state.selected = r.item.id
            })
        }
        add(Hit(Icons.Rounded.Add, tr("أضف «$n» كمهمة", "Add \"$n\" as a task"), "Enter") { state.quickAddText = n; state.quickAdd = true })
    }
    var sel by remember(q) { mutableStateOf(0) }
    fun pick(i: Int) { hits.getOrNull(i)?.let { state.search = false; it.go() } }
    Modal({ state.search = false }, 640.dp) {
        Field(q, { q = it }, tr("ابحث في المهام والمشاريع والأعضاء، أو اكتب أمراً", "Search tasks, projects and people, or type a command"),
            Modifier.fillMaxWidth().padding(14.dp).onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) false else when (it.key) {
                    Key.DirectionDown -> { sel = (sel + 1).coerceAtMost(hits.size - 1); true }
                    Key.DirectionUp -> { sel = (sel - 1).coerceAtLeast(0); true }
                    Key.Enter -> { pick(sel); true }
                    else -> false
                }
            }, focus = focus, leading = { Icon(Icons.Rounded.Search, null, tint = C.muted, modifier = Modifier.size(18.dp)) })
        HLine()
        LazyColumn(Modifier.heightIn(max = 460.dp).padding(8.dp)) {
            items(hits.size) { i ->
                val h = hits[i]
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (i == sel) C.raised else Color.Transparent).clickableHand { pick(i) }.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(h.icon, null, tint = if (i == sel) C.accent else C.text2, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(12.dp))
                    Txt(h.title, T.body, maxLines = 1, modifier = Modifier.weight(1f)); Txt(h.sub, T.small, C.muted, maxLines = 1)
                }
            }
        }
    }
}

// ---------------- First run ----------------

@Composable
fun Onboarding(state: AppState) {
    val repo = state.repo
    val p0 by repo.profile.collectAsState()
    var name by remember { mutableStateOf(p0.name) }
    var prof by remember { mutableStateOf(p0.profession) }
    var gender by remember { mutableStateOf(p0.gender) }
    Box(Modifier.fillMaxSize().background(C.bg), contentAlignment = Alignment.Center) {
        Column(Modifier.width(520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Logo(56.dp)
            Txt(tr("أهلاً بك في نظّملي", "Welcome to Nazzemli"), T.h1)
            Txt(tr("أفكارك ومهامك وأخطاؤك ومتابعة فريقك، في مكان واحد ومتزامن مع هاتفك.", "Ideas, tasks, bugs and your team, in one place and in sync with your phone."), T.body, C.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SegTabs(listOf("العربية" to null, "English" to null), if (p0.language == "en") 1 else 0) { repo.saveProfile(repo.profile.value.copy(language = if (it == 1) "en" else "ar")) }
            }
            Field(name, { name = it }, tr("ما اسمك؟", "What's your name?"), Modifier.fillMaxWidth())
            SegTabs(listOf(tr("ذكر", "He") to null, tr("أنثى", "She") to null), gender.ordinal) { gender = Gender.entries[it] }
            Txt(tr("ما مهنتك؟", "What do you do?"), T.smallB, C.muted)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Profession.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { p ->
                            val on = p == prof
                            Box(Modifier.width(150.dp).clip(RoundedCornerShape(12.dp)).background(if (on) C.accent.copy(alpha = 0.12f) else C.card)
                                .border(1.dp, if (on) C.accent else C.border, RoundedCornerShape(12.dp)).clickableHand { prof = p }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Txt(S.cur.profession(p, gender == Gender.FEMALE), T.bodyB, if (on) C.accent else C.text2)
                            }
                        }
                    }
                }
            }
            PrimaryButton(tr("لنبدأ", "Let's start"), Icons.Rounded.ArrowForward, modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                repo.saveProfile(repo.profile.value.copy(name = name.trim(), profession = prof, gender = gender, onboarded = true))
            }
        }
    }
}
