package com.nazzemli.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.util.Format
import com.nazzemli.desktop.util.Messages
import java.util.Calendar

data class Group(val key: String, val title: String, val icon: ImageVector, val color: Color?, val rows: List<ItemFull>, val action: (Pair<String, () -> Unit>)? = null)

@Composable
fun typeColor(t: ItemType) = when (t) { ItemType.BUG -> C.coral; ItemType.IDEA -> C.accent; ItemType.FOLLOW_UP -> C.teal; ItemType.TASK -> C.blue }

/** Data snapshot the list screens read; reloaded whenever the repo's version ticks. */
class Snapshot(val items: List<Item>, val full: List<ItemFull>, val projects: List<Project>, val people: List<Person>, val steps: Map<String, Pair<Int, Int>>, val blocked: Set<String> = emptySet())

@Composable
fun rememberSnapshot(state: AppState): Snapshot {
    val v by state.repo.version.collectAsState()
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); tick++ } } // keeps "overdue" fresh
    return remember(v, tick) {
        val items = state.repo.items()
        val byId = items.associateBy { it.id }
        val blocked = state.repo.db.links().filter { !it.deleted && byId[it.blockerId]?.isOpen == true }.map { it.blockedId }.toSet()
        Snapshot(items, state.repo.full(items), state.repo.projects(), state.repo.people(), state.repo.db.stepCounts(), blocked)
    }
}

/** Which rows the current section shows, in order. Shared with keyboard navigation. */
fun groupsFor(state: AppState, snap: Snapshot, filter: Int, byTime: Boolean, query: String = ""): List<Group> {
    val now = System.currentTimeMillis()
    val sod = Format.startOfDay(now); val eod = Format.endOfDay(now)
    fun f(l: List<ItemFull>) = when (filter) { 1 -> l.filter { it.item.assigneeId == null }; 2 -> l.filter { it.item.assigneeId != null }; else -> l }
    val byDeadline = compareBy<ItemFull>({ it.item.deadlineAt ?: Long.MAX_VALUE }, { -it.item.priority.ordinal })
    return when (val s = state.section) {
        Section.Today -> {
            val open = snap.full.filter { it.item.isOpen }
            val overdue = f(open.filter { (it.item.deadlineAt ?: Long.MAX_VALUE) < now }).sortedWith(byDeadline)
            val today = f(snap.full.filter { val d = it.item.deadlineAt; d != null && d in sod..eod && (it.item.isOpen && d >= now || it.item.status == ItemStatus.DONE && (it.item.completedAt ?: 0) >= sod) }).sortedWith(byDeadline)
            fun hour(i: ItemFull) = Format.cal(i.item.deadlineAt!!).get(Calendar.HOUR_OF_DAY)
            buildList {
                if (overdue.isNotEmpty()) add(Group("late", tr("متأخر", "Overdue"), Icons.Rounded.ErrorOutline, Color(0xFFF2937A), overdue,
                    tr("أجّل إلى اليوم", "Move to today") to { state.repo.postponeToToday(overdue.map { it.item.id }) }))
                if (byTime) {
                    today.filter { hour(it) < 12 }.takeIf { it.isNotEmpty() }?.let { add(Group("m", tr("الصباح", "Morning"), Icons.Rounded.WbSunny, null, it)) }
                    today.filter { hour(it) in 12..16 }.takeIf { it.isNotEmpty() }?.let { add(Group("a", tr("بعد الظهر", "Afternoon"), Icons.Rounded.WbTwilight, null, it)) }
                    today.filter { hour(it) >= 17 }.takeIf { it.isNotEmpty() }?.let { add(Group("e", tr("المساء", "Evening"), Icons.Rounded.NightsStay, null, it)) }
                } else if (today.isNotEmpty()) add(Group("t", tr("اليوم", "Today"), Icons.Rounded.Today, null, today))
            }
        }
        Section.Upcoming -> f(snap.full.filter { it.item.isOpen && (it.item.deadlineAt ?: 0) > eod }).sortedWith(byDeadline)
            .groupBy { Format.startOfDay(it.item.deadlineAt!!) }.map { (day, rows) ->
                val d = Format.dayDiff(day, now)
                val title = when { d == 1 -> S.cur.tomorrow; d < 7 -> Format.dayName(day); else -> Format.fullDate(day) }
                Group("u$day", title, Icons.Rounded.CalendarMonth, null, rows)
            }
        Section.Inbox -> {
            val rows = f(snap.full.filter { it.item.isOpen && it.item.projectId == null }).sortedByDescending { it.item.createdAt }
            if (rows.isEmpty()) emptyList() else listOf(Group("in", tr("بانتظار الفرز", "Waiting to be sorted"), Icons.Rounded.Inbox, null, rows))
        }
        Section.Done -> snap.full.filter { it.item.status == ItemStatus.DONE && (query.isBlank() || it.item.title.contains(query, true)) }
            .sortedByDescending { it.item.completedAt ?: it.item.updatedAt }
            .groupBy { Format.startOfDay(it.item.completedAt ?: it.item.updatedAt) }.map { (day, rows) ->
                val d = Format.dayDiff(day, now)
                Group("d$day", when (d) { 0 -> S.cur.today; -1 -> S.cur.yesterday; else -> Format.fullDate(day) }, Icons.Rounded.TaskAlt, null, rows)
            }
        is Section.Project -> statusGroups(f(snap.full.filter { it.item.projectId == s.id }), byDeadline)
        is Section.Person -> statusGroups(snap.full.filter { it.item.assigneeId == s.id }, byDeadline)
        else -> emptyList()
    }
}

private fun statusGroups(rows: List<ItemFull>, cmp: Comparator<ItemFull>): List<Group> = buildList {
    rows.filter { it.item.status == ItemStatus.IN_PROGRESS }.sortedWith(cmp).takeIf { it.isNotEmpty() }?.let { add(Group("p", tr("قيد التنفيذ", "In progress"), Icons.Rounded.Autorenew, null, it)) }
    rows.filter { it.item.status == ItemStatus.NEW }.sortedWith(cmp).takeIf { it.isNotEmpty() }?.let { add(Group("n", tr("لم تبدأ", "Not started"), Icons.Rounded.RadioButtonUnchecked, null, it)) }
    rows.filter { it.item.status == ItemStatus.DONE }.sortedByDescending { it.item.completedAt }.takeIf { it.isNotEmpty() }?.let { add(Group("d", tr("مُنجزة", "Done"), Icons.Rounded.TaskAlt, null, it)) }
}

@Composable
fun ListScreen(state: AppState, snap: Snapshot, listState: LazyListState, visible: (List<String>) -> Unit) {
    var filter by remember(state.section) { mutableStateOf(0) }
    var byTime by remember { mutableStateOf(true) }
    var query by remember(state.section) { mutableStateOf("") }
    val groups = groupsFor(state, snap, filter, byTime, query)
    LaunchedEffect(groups) { visible(groups.flatMap { g -> g.rows.map { it.item.id } }) }
    val profile by state.repo.profile.collectAsState()

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp)) {
            item(key = "header") {
                Header(state, snap, profile, filter, { filter = it }, byTime, { byTime = it }, query, { query = it })
                Spacer(Modifier.height(14.dp))
            }
            if (groups.isEmpty()) item(key = "empty") { EmptyFor(state) }
            groups.forEach { g ->
                item(key = "g_${g.key}") { GroupHeader(g) }
                items(g.rows, key = { "${g.key}_${it.item.id}" }) { row ->
                    TaskRow(state, row, snap.steps[row.item.id], selected = state.selected == row.item.id, late = g.key == "late", blocked = snap.blocked)
                }
            }
            item(key = "end") { Spacer(Modifier.height(30.dp)) }
        }
        HLine()
        Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            KeyLegend("↑ ↓", tr("تنقّل", "Move")); KeyLegend("Space", tr("إنجاز", "Done")); KeyLegend("Enter", tr("فتح", "Open")); KeyLegend("T", tr("إلى الغد", "To tomorrow")); KeyLegend("Del", tr("حذف", "Delete"))
        }
    }
}

@Composable
private fun KeyLegend(k: String, label: String) = Row(verticalAlignment = Alignment.CenterVertically) { KeyHint(k); Spacer(Modifier.width(6.dp)); Txt(label, T.small, C.muted) }

@Composable
private fun Header(state: AppState, snap: Snapshot, profile: Profile, filter: Int, setFilter: (Int) -> Unit, byTime: Boolean, setByTime: (Boolean) -> Unit, query: String, setQuery: (String) -> Unit) {
    val now = System.currentTimeMillis()
    val s = state.section
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                when (s) {
                    Section.Today -> {
                        val hij = if (S.isAr) Format.hijri(now) else null
                        Txt(Format.fullDate(now) + (hij?.let { " · $it" } ?: ""), T.small, C.muted)
                        Txt(Messages.greeting(profile), T.h1)
                    }
                    Section.Upcoming -> { Txt(tr("ما ينتظرك في الأيام القادمة", "What's coming up"), T.small, C.muted); Txt(tr("القادم", "Upcoming"), T.h1) }
                    Section.Inbox -> { Txt(tr("كل ما لم يُفرز إلى مشروع بعد", "Everything not in a project yet"), T.small, C.muted); Txt(tr("الوارد", "Inbox"), T.h1) }
                    Section.Done -> { Txt(Messages.doneLine(snap.items.count { it.status == ItemStatus.DONE }), T.small, C.muted); Txt(tr("المُنجزات", "Done"), T.h1) }
                    is Section.Project -> {
                        val p = snap.projects.firstOrNull { it.id == s.id }
                        Row(verticalAlignment = Alignment.CenterVertically) { p?.let { Dot(it.color.color(), 12.dp) }; Spacer(Modifier.width(10.dp)); Txt(p?.name ?: "", T.h1) }
                        val rows = snap.items.filter { it.projectId == s.id }
                        val done = rows.count { it.status == ItemStatus.DONE }
                        Txt(tr("${rows.size} عنصر · أُنجز $done", "${rows.size} items · $done done"), T.small, C.muted)
                    }
                    is Section.Person -> {
                        val p = snap.people.firstOrNull { it.id == s.id }
                        Row(verticalAlignment = Alignment.CenterVertically) { p?.let { Avatar(it.name, it.color.color(), 40.dp) }; Spacer(Modifier.width(12.dp))
                            Column { Txt(p?.name ?: "", T.h1); p?.role?.let { Txt(it, T.small, C.muted) } } }
                    }
                    else -> {}
                }
            }
            if (s == Section.Today) TodayProgress(snap)
            if (s is Section.Project || s is Section.Person) EntityActions(state, snap)
        }
        if (s == Section.Today || s == Section.Upcoming || s == Section.Inbox || s is Section.Project) {
            val open = snap.full.filter { it.item.isOpen }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val counts = (0..2).map { f -> groupsFor(state, snap, f, true).sumOf { g -> g.rows.count { it.item.isOpen } } }
                SegTabs(listOf(tr("الكل", "All") to counts[0], tr("مهامي", "Mine") to counts[1], tr("الفريق", "Team") to counts[2]), filter, setFilter)
                Spacer(Modifier.weight(1f))
                if (s == Section.Today) {
                    Row(Modifier.clip(RoundedCornerShape(8.dp)).clickableHand { setByTime(!byTime) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (byTime) Icons.Rounded.Sort else Icons.Rounded.ViewAgenda, null, tint = C.text2, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Txt(if (byTime) tr("حسب الوقت", "By time") else tr("قائمة", "List"), T.small, C.text2)
                    }
                }
            }
            InlineAdd(state)
        }
        if (s == Section.Done) Field(query, setQuery, tr("ابحث في المُنجزات…", "Search done tasks…"), Modifier.fillMaxWidth(), leading = { Icon(Icons.Rounded.Search, null, tint = C.muted, modifier = Modifier.size(18.dp)) })
    }
}

@Composable
private fun EntityActions(state: AppState, snap: Snapshot) {
    val s = state.section
    var editing by remember { mutableStateOf(false) }
    MenuButton(buildList {
        add(MenuOption(tr("تعديل", "Edit"), Icons.Rounded.Edit) { editing = true })
        if (s is Section.Person) snap.people.firstOrNull { it.id == s.id }?.phone?.let { ph -> add(MenuOption(tr("مراسلة على واتساب", "Message on WhatsApp"), Icons.Rounded.Chat) { com.nazzemli.desktop.system.Desktop.whatsapp(ph, "") }) }
        add(MenuOption(tr("حذف", "Delete"), Icons.Rounded.Delete, Color(0xFFF2937A)) {
            when (s) {
                is Section.Project -> snap.projects.firstOrNull { it.id == s.id }?.let { state.repo.deleteProject(it) }
                is Section.Person -> snap.people.firstOrNull { it.id == s.id }?.let { state.repo.deletePerson(it) }
                else -> {}
            }
            state.go(Section.Today)
        })
    }) { open -> IconBtn(Icons.Rounded.MoreHoriz, tr("المزيد", "More"), onClick = open) }
    if (editing) when (s) {
        is Section.Project -> snap.projects.firstOrNull { it.id == s.id }?.let { ProjectDialog(state, it) { editing = false } }
        is Section.Person -> snap.people.firstOrNull { it.id == s.id }?.let { PersonDialog(state, it) { editing = false } }
        else -> editing = false
    }
}

@Composable
private fun TodayProgress(snap: Snapshot) {
    val now = System.currentTimeMillis(); val sod = Format.startOfDay(now); val eod = Format.endOfDay(now)
    val todays = snap.items.filter { val d = it.deadlineAt; d != null && d in sod..eod && it.status != ItemStatus.CANCELLED }
    val done = todays.count { it.status == ItemStatus.DONE }
    val total = todays.size
    Row(Modifier.clip(RoundedCornerShape(16.dp)).background(C.card).border(1.dp, C.line, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column {
            Txt(tr("أنجزتَ $done من $total", "$done of $total done"), T.bodyB)
            Txt(if (total - done > 0) tr("بقي ${total - done} لليوم", "${total - done} left today") else tr("أتممتَ يومك", "Day complete"), T.small, C.muted)
        }
        Spacer(Modifier.width(14.dp))
        ProgressRing(if (total == 0) 0f else done / total.toFloat(), 44.dp, 5.dp)
    }
}

@Composable
private fun InlineAdd(state: AppState) {
    var text by remember { mutableStateOf("") }
    Field(
        text, { text = it }, tr("أضف مهمة… اكتب # للمشروع و@ للشخص", "Add a task… type # for project, @ for person"), Modifier.fillMaxWidth(),
        leading = { Icon(Icons.Rounded.Add, null, tint = C.accent, modifier = Modifier.size(20.dp)) },
        trailing = { KeyHint("N") },
        onDone = {
            if (state.importCode(text)) text = ""
            else if (text.isNotBlank()) {
                val sec = state.section
                val r = com.nazzemli.desktop.util.SmartParser.parse(text, state.repo.projects().map { it.name }, state.repo.people().map { it.name })
                val deadline = r.deadline ?: if (sec == Section.Today) Format.endOfDay() - 59 * Format.MINUTE else null
                val id = state.repo.capture(r.toQuickText(), forcedType = r.kind?.let { ItemType.valueOf(it.name) }, deadline = deadline,
                    alerts = r.alerts.map { if (it is com.nazzemli.desktop.util.SmartParser.Alert.Before) AlertSpec.Before(it.minutes) else AlertSpec.At((it as com.nazzemli.desktop.util.SmartParser.Alert.At).millis) },
                    projectId = (sec as? Section.Project)?.id, assigneeId = (sec as? Section.Person)?.id)
                state.selected = id; text = ""
            }
        },
    )
}

@Composable
private fun GroupHeader(g: Group) {
    Column {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(g.icon, null, tint = g.color ?: C.text2, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Txt(g.title, T.h3, g.color ?: C.text); Spacer(Modifier.width(8.dp)); Txt("${g.rows.size}", T.small, C.muted)
            Spacer(Modifier.weight(1f))
            g.action?.let { (label, act) ->
                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(C.coral.copy(alpha = 0.12f)).clickableHand(onClick = act).padding(horizontal = 10.dp, vertical = 4.dp)) { Txt(label, T.smallB, C.coral) }
            }
        }
        HLine()
    }
}

@Composable
fun TaskRow(state: AppState, row: ItemFull, steps: Pair<Int, Int>?, selected: Boolean, late: Boolean, blocked: Set<String> = emptySet()) {
    val i = row.item
    val done = i.status == ItemStatus.DONE
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val wide = maxWidth > 680.dp
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) C.raised else if (hovered) C.card else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, C.border, RoundedCornerShape(12.dp)) else Modifier)
            .hoverable(src).clickableHand { state.selected = i.id }.padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBox(done, ring = if (late) C.coral else C.faint) {
            val nowDone = state.repo.toggleDone(i.id)
            if (nowDone) state.showToast(Messages.doneToast(state.repo.profile.value))
        }
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Txt(i.title, if (done) T.body.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough) else T.body, if (done) C.muted else C.text, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            if (i.priority != Priority.NORMAL) { Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.Flag, null, tint = if (i.priority == Priority.URGENT) C.coral else C.orange, modifier = Modifier.size(15.dp)) }
            if (!done && i.id in blocked) { Spacer(Modifier.width(10.dp)); Icon(Icons.Rounded.Lock, null, tint = C.muted, modifier = Modifier.size(13.dp)); Spacer(Modifier.width(3.dp)); if (wide) Txt(tr("بانتظار غيرها", "Waiting"), T.small, C.muted) }
            steps?.let { (d, t) -> Spacer(Modifier.width(10.dp)); Icon(Icons.Rounded.Checklist, null, tint = C.muted, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(3.dp)); Txt("$d/$t", T.small, C.muted) }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(70.dp)) { Txt(S.cur.type(i.type), T.smallB, typeColor(i.type), maxLines = 1) }
        if (wide) Box(Modifier.width(130.dp)) { row.project?.let { p -> Row(verticalAlignment = Alignment.CenterVertically) { Dot(p.color.color(), 7.dp); Spacer(Modifier.width(6.dp)); Txt(p.name, T.small, C.muted, maxLines = 1) } } }
        Box(Modifier.width(110.dp)) {
            i.deadlineAt?.let { d ->
                val overdue = i.isOpen && d < System.currentTimeMillis()
                Txt(if (state.section == Section.Today && !overdue) Format.time(d) else Format.relative(d), T.small, if (overdue) C.coral else C.muted, maxLines = 1)
            }
        }
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) { row.person?.let { Avatar(it.name, it.color.color(), 26.dp) } }
    }
    }
}

@Composable
private fun EmptyFor(state: AppState) = when (state.section) {
    Section.Today -> EmptyState(Icons.Rounded.WbSunny, tr("لا شيء لليوم", "Nothing for today"), tr("أضف مهمة أو استمتع بيومك", "Add a task or enjoy your day"))
    Section.Upcoming -> EmptyState(Icons.Rounded.CalendarMonth, tr("لا مواعيد قادمة", "Nothing coming up"), tr("المهام ذات المواعيد اللاحقة تظهر هنا", "Tasks with later dates show here"))
    Section.Inbox -> EmptyState(Icons.Rounded.Inbox, tr("الوارد فارغ، ما شاء الله", "Inbox zero"), tr("كل شيء مفروز. كل جديد تكتبه يصل إلى هنا", "Everything is sorted. New items land here"))
    Section.Done -> EmptyState(Icons.Rounded.TaskAlt, tr("لا مُنجزات بعد", "Nothing done yet"), tr("كل مهمة تنجزها تُحفظ هنا", "Every finished task is kept here"))
    else -> EmptyState(Icons.Rounded.Checklist, tr("لا مهام هنا", "No tasks here"), tr("أضف أول مهمة من الحقل أعلاه", "Add the first one above"))
}
