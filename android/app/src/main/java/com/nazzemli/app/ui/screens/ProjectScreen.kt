package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.components.fadingTopEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FiberNew
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemLink
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Project
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ItemCard
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.roseBackdrop
import com.nazzemli.app.util.Format

enum class ProjectView { LIST, STATUS, DEPS }

class ProjectActions(
    val onBack: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onToggle: (String) -> Unit = {},
    val onArchive: () -> Unit = {},
)

/** صفحة المشروع: بطاقة التقدّم، والعرض كقائمة أو حسب الحالة أو كسلاسل اعتماديات */
@Composable
fun ProjectPane(
    project: Project?,
    all: List<ItemFull>,
    links: List<ItemLink>,
    now: Long,
    a: ProjectActions,
    initialView: ProjectView = ProjectView.STATUS,
) {
    var view by rememberSaveable { mutableStateOf(initialView) }
    var type by rememberSaveable { mutableStateOf<ItemType?>(null) }
    var filterMenu by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val mine = all.filter { it.item.projectId == project?.id && (type == null || it.item.type == type) }
    val open = mine.filter { it.item.isOpen }
    val done = mine.filter { it.item.status == ItemStatus.DONE }
    val sorted = open.sortedWith(compareBy({ it.item.deadlineAt ?: Long.MAX_VALUE }, { -it.item.priority.ordinal }))

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), a.onBack)
                Spacer(Modifier.weight(1f))
                Box {
                    IconBtn(Icons.Rounded.FilterList, L("تصفية حسب النوع", "Filter by type"), { filterMenu = true }, tint = if (type != null) C.gold else C.textSoft)
                    DropdownMenu(filterMenu, { filterMenu = false }, containerColor = C.surfaceHi) {
                        DropdownMenuItem(text = { Text(L("كل الأنواع", "All types"), style = T.small) }, onClick = { type = null; filterMenu = false })
                        ItemType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.label, style = T.smallBold, color = C.type(t)) }, onClick = { type = t; filterMenu = false }) }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    IconBtn(Icons.Rounded.MoreHoriz, L("خيارات المشروع", "Project options"), { more = true })
                    DropdownMenu(more, { more = false }, containerColor = C.surfaceHi) {
                        DropdownMenuItem(text = { Text(L("أرشفة المشروع", "Archive project"), style = T.small) }, onClick = { more = false; a.onArchive() })
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "hero") { Hero(project, mine, now) }
        item(key = "seg") {
            Box(Modifier.padding(vertical = 6.dp)) {
                Segmented(ProjectView.entries.toList(), view, {
                    when (it) { ProjectView.LIST -> L("قائمة", "List"); ProjectView.STATUS -> L("حسب الحالة", "By status"); ProjectView.DEPS -> L("الاعتماديات", "Dependencies") }
                }) { view = it }
            }
        }
        when (view) {
            ProjectView.LIST -> {
                if (sorted.isEmpty()) item(key = "empty") { Empty() }
                items(sorted, key = { "l-" + it.item.id }) { f -> ItemCard(f, { a.onToggle(f.item.id) }, { a.onOpen(f.item.id) }, Modifier.animateItem(), showProject = false) }
            }
            ProjectView.STATUS -> {
                val prog = sorted.filter { it.item.status == ItemStatus.IN_PROGRESS }
                val new = sorted.filter { it.item.status == ItemStatus.NEW }
                if (prog.isEmpty() && new.isEmpty()) item(key = "empty") { Empty() }
                if (prog.isNotEmpty()) {
                    item(key = "hp") { Head(L("قيد التنفيذ", "In progress"), prog.size, Icons.Rounded.Autorenew, C.gold) }
                    items(prog, key = { "p-" + it.item.id }) { f -> ItemCard(f, { a.onToggle(f.item.id) }, { a.onOpen(f.item.id) }, Modifier.animateItem(), showProject = false) }
                }
                if (new.isNotEmpty()) {
                    item(key = "hn") { Head(L("جديد", "New"), new.size, Icons.Rounded.FiberNew, C.text) }
                    items(new, key = { "n-" + it.item.id }) { f -> ItemCard(f, { a.onToggle(f.item.id) }, { a.onOpen(f.item.id) }, Modifier.animateItem(), showProject = false) }
                }
            }
            ProjectView.DEPS -> deps(sorted, links, a)
        }
        if (done.isNotEmpty()) {
            item(key = "hd") { Head(L("مُنجز، الحمد لله", "Done"), done.size, Icons.Rounded.CheckCircle, C.follow) }
            item(key = "fold") { DoneList(done, a) }
        }
    }
    }
}

@Composable
private fun Hero(project: Project?, mine: List<ItemFull>, now: Long) {
    val color = project?.let { Color(it.color) } ?: C.gold
    val total = mine.count { it.item.status != ItemStatus.CANCELLED }
    val doneN = mine.count { it.item.status == ItemStatus.DONE }
    val pct = if (total == 0) 0f else doneN / total.toFloat()
    val open = mine.filter { it.item.isOpen }
    val next = open.mapNotNull { it.item.deadlineAt }.filter { it >= now }.minOrNull()
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(24.dp)),
    ) {
        // دوائر خفيفة بالزاوية للزينة
        Canvas(Modifier.size(150.dp).align(Alignment.TopEnd)) {
            listOf(0.55f, 0.8f, 1.05f).forEach { r -> drawCircle(Color.White.copy(alpha = 0.05f), size.width * r, Offset(size.width, 0f), style = Stroke(1.dp.toPx())) }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(15.dp)).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Text((project?.name ?: "").take(1), style = T.h2, color = color)
                }
                Column(Modifier.weight(1f)) {
                    Text(project?.name ?: "", style = T.h2.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold), color = C.text, modifier = Modifier.semantics { heading() })
                    Text(
                        next?.let { L("أقرب تسليم ", "Next due ") + Format.dayName(it) + " " + Format.time(it) } ?: L("لا مواعيد قادمة", "Nothing due"),
                        style = T.caption, color = C.textSoft,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(L("التقدّم", "Progress"), style = T.tiny, color = C.muted, modifier = Modifier.weight(1f))
                    Text("${(pct * 100).toInt()}%", style = T.tinyBold, color = C.text)
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(C.chip)) {
                    Box(Modifier.fillMaxWidth(pct).height(8.dp).clip(CircleShape).background(color))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat(L("قيد التنفيذ", "In progress"), open.count { it.item.status == ItemStatus.IN_PROGRESS }, C.gold, Modifier.weight(1f))
                Stat(L("جديد", "New"), open.count { it.item.status == ItemStatus.NEW }, C.text, Modifier.weight(1f))
                Stat(L("متأخر", "Overdue"), open.count { (it.item.deadlineAt ?: Long.MAX_VALUE) < now }, C.bug, Modifier.weight(1f))
                Stat(L("مُنجز", "Done"), doneN, C.follow, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, n: Int, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(C.surfaceHi).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$n", style = T.h3, color = color)
        Text(label, style = T.tiny, color = C.textSoft, maxLines = 1)
    }
}

@Composable
private fun Head(text: String, n: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, style = T.h3.copy(fontWeight = FontWeight.ExtraBold), color = color, modifier = Modifier.semantics { heading() })
        Text("$n", style = T.tinyBold, color = C.muted, modifier = Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 8.dp))
    }
}

@Composable
private fun Empty() {
    Text(
        L("لا مهام مفتوحة هنا. أضف مهمة واكتب #اسم_المشروع", "No open tasks. Add one and type #project"), style = T.small, color = C.muted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(vertical = 18.dp, horizontal = 12.dp),
    )
}

@Composable
private fun DoneList(done: List<ItemFull>, a: ProjectActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, C.lineHi, RoundedCornerShape(18.dp))
                .pressClick { open = !open }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Text(if (open) L("أخفِ المُنجز", "Hide done") else L("اعرض المُنجز (${done.size})", "Show done (${done.size})"), style = T.smallBold, color = C.textSoft)
            Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = C.muted, modifier = Modifier.size(18.dp))
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                done.forEach { f -> ItemCard(f, { a.onToggle(f.item.id) }, { a.onOpen(f.item.id) }, showProject = false) }
            }
        }
    }
}

/** الاعتماديات: كل سلسلة تبدأ بمهمة ما بتنتظر شي، وتحتها اللي بتنتظرها بإزاحة */
private fun LazyListScope.deps(open: List<ItemFull>, links: List<ItemLink>, a: ProjectActions) {
    val ids = open.map { it.item.id }.toSet()
    val byId = open.associateBy { it.item.id }
    val inProject = links.filter { it.blockerId in ids && it.blockedId in ids }
    val children = inProject.groupBy({ it.blockerId }, { it.blockedId })
    val hasParent = inProject.map { it.blockedId }.toSet()
    val roots = open.filter { it.item.id in children && it.item.id !in hasParent }
    val free = open.filter { it.item.id !in children && it.item.id !in hasParent }
    if (roots.isEmpty()) item(key = "nodeps") {
        Text(
            L("لا مهام مرتبطة في هذا المشروع. من صفحة المهمة اختر «اربط» لتحدد ما يجب إنجازه أولاً.", "No linked tasks yet. Use “Link” on a task to set what comes first."),
            style = T.small, color = C.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(18.dp),
        )
    }
    roots.forEachIndexed { n, r ->
        item(key = "ch-$n") { Head(L("سلسلة ${n + 1}", "Chain ${n + 1}"), chainSize(r.item.id, children), Icons.Rounded.SouthWest, C.task) }
        val seen = mutableSetOf<String>()
        fun walk(id: String, depth: Int) {
            if (!seen.add(id)) return
            val f = byId[id] ?: return
            item(key = "c-$n-$id") {
                Row(Modifier.fillMaxWidth().animateItem()) {
                    if (depth > 0) {
                        Spacer(Modifier.width(((depth - 1) * 18).dp))
                        Box(Modifier.width(18.dp).padding(top = 22.dp), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(C.task.copy(alpha = 0.6f)))
                        }
                    }
                    Box(Modifier.weight(1f)) { ItemCard(f, { a.onToggle(id) }, { a.onOpen(id) }, showProject = false) }
                }
            }
            children[id].orEmpty().forEach { walk(it, depth + 1) }
        }
        walk(r.item.id, 0)
    }
    if (free.isNotEmpty()) {
        item(key = "hfree") { Head(L("مستقلة", "Independent"), free.size, Icons.Rounded.CheckCircle, C.textSoft) }
        items(free, key = { "f-" + it.item.id }) { f -> ItemCard(f, { a.onToggle(f.item.id) }, { a.onOpen(f.item.id) }, Modifier.animateItem(), showProject = false) }
    }
}

private fun chainSize(root: String, children: Map<String, List<String>>): Int {
    val seen = mutableSetOf(root); val q = ArrayDeque(listOf(root))
    while (q.isNotEmpty()) children[q.removeFirst()].orEmpty().forEach { if (seen.add(it)) q.add(it) }
    return seen.size
}
