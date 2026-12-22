@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.components.fadingTopEdge
import com.nazzemli.app.ui.theme.roseBackdrop
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Profile
import com.nazzemli.app.data.Project
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.Avatar
import com.nazzemli.app.ui.components.Card
import com.nazzemli.app.ui.components.Dot
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ItemCard
import com.nazzemli.app.ui.components.Orbits
import com.nazzemli.app.ui.components.ProgressRing
import com.nazzemli.app.ui.components.SectionTitle
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.StatPill
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.components.riseIn
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.Motion
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.L
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.semantics.selected
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Messages
import com.nazzemli.app.util.Share
import java.util.Calendar

enum class Tab(private val ar: String, private val en: String, val icon: ImageVector) {
    TODAY("اليوم", "Today", Icons.Rounded.Today),
    INBOX("الوارد", "Inbox", Icons.Rounded.Inbox),
    PROJECTS("المشاريع", "Projects", Icons.Rounded.Folder),
    TEAM("الفريق", "Team", Icons.Rounded.Groups),
    ;
    val label: String get() = L(ar, en)
}

@Composable
fun HomeScreen(
    vm: AppViewModel,
    items: List<ItemFull>,
    projects: List<Project>,
    people: List<Person>,
    profile: Profile,
    onOpenItem: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onAbout: () -> Unit,
    onCapture: () -> Unit,
    onVoiceCapture: () -> Unit = onCapture,
    onDone: () -> Unit = {},
    onAssistant: () -> Unit = {},
    onSearch: () -> Unit = {},
    onSync: () -> Unit = {},
    onScan: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    val tabReq by vm.homeTabRequest.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(tabReq) { tabReq?.let { r -> Tab.entries.firstOrNull { it.name == r }?.let { tab = it }; vm.homeTabRequest.value = null } }

    Box(Modifier.fillMaxSize().roseBackdrop()) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(Motion.tab()) + scaleIn(Motion.tab(), initialScale = 0.985f)) togetherWith fadeOut(tween(160))
            },
            label = "tabs",
            modifier = Modifier.fillMaxSize(),
        ) { t ->
            when (t) {
                Tab.TODAY -> TodayHost(vm, items, profile, onOpenItem, onAbout, onSearch = onSearch, onTeam = { tab = Tab.TEAM }, onDone = onDone, onAssistant = onAssistant, onSync = onSync)
                Tab.INBOX -> InboxTab(vm, items, projects, people, onOpenItem, onTeam = { tab = Tab.TEAM }, onScan = onScan)
                Tab.PROJECTS -> ProjectsTab(vm, items, projects, onOpenProject)
                Tab.TEAM -> TeamTab(vm, items, people, onOpenItem, onOpenPerson)
            }
        }
        BottomBar(tab, inboxCount = items.count { it.item.projectId == null && it.item.isOpen }, onTab = { tab = it }, onCapture = onCapture, onVoice = onVoiceCapture, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * الشريط العائم مع الأسماء: كبسولة فيها الأقسام الأربعة، وجنبها زر الإضافة الدهبي.
 * فوقه تلاشي خفيف لحتى القائمة ما تنقطع فجأة تحته.
 */
@Composable
internal fun BottomBar(tab: Tab, inboxCount: Int, onTab: (Tab) -> Unit, onCapture: () -> Unit, onVoice: () -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier.matchParentSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, C.bg.copy(alpha = 0.92f), C.bg)),
            ),
        )
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.weight(1f).height(68.dp)
                    .shadow(16.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(26.dp)).background(C.surfaceHi)
                    .border(1.dp, C.lineHi, RoundedCornerShape(26.dp)).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NavItem(Tab.TODAY, tab, onTab)
                NavItem(Tab.INBOX, tab, onTab, badge = inboxCount)
                NavItem(Tab.PROJECTS, tab, onTab)
                NavItem(Tab.TEAM, tab, onTab)
            }
            Box(
                Modifier.shadow(18.dp, RoundedCornerShape(24.dp), ambientColor = C.gold, spotColor = if (C.rose) C.gold else Color.Black)
                    .size(68.dp).clip(RoundedCornerShape(24.dp)).background(C.gold)
                    .combinedClickable(onClick = onCapture, onLongClick = onVoice)
                    .semantics { contentDescription = L("إضافة سريعة، اضغط مطوّلاً للإدخال الصوتي", "Quick add, long-press to speak") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, null, tint = C.onGold, modifier = Modifier.size(30.dp)) }
        }
    }
}

@Composable
private fun RowScope.NavItem(t: Tab, current: Tab, onTab: (Tab) -> Unit, badge: Int = 0) {
    val on = t == current
    val color by animateColorAsState(if (on) C.gold else C.muted, tween(200), label = "nav")
    val bg by animateColorAsState(if (on) C.gold.copy(alpha = 0.13f) else Color.Transparent, tween(200), label = "navbg")
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(bg).pressClick { onTab(t) }
            .semantics { if (on) selected = true },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Icon(t.icon, null, tint = color, modifier = Modifier.size(22.dp))
            if (badge > 0) {
                Box(
                    Modifier.align(Alignment.TopStart).offset(x = (-9).dp, y = (-5).dp).size(17.dp).clip(CircleShape)
                        .background(C.bug).border(2.dp, C.surfaceHi, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(if (badge > 9) "9+" else "$badge", style = T.tinyBold.copy(fontSize = 9.sp, lineHeight = 12.sp), color = Color.White) }
            }
        }
        Text(t.label, style = if (on) T.tinyBold else T.tiny, color = color, maxLines = 1)
    }
}

private val listPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 130.dp)

@Composable
fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Orbits(Modifier.size(150.dp), alpha = 0.4f)
            com.nazzemli.app.ui.components.Logo(Modifier.size(54.dp), animate = false)
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = T.h3, color = C.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = T.small, color = C.muted, textAlign = TextAlign.Center)
    }
}

// =============== اليوم ===============

@Composable
private fun TodayHost(
    vm: AppViewModel, items: List<ItemFull>, profile: Profile, onOpenItem: (String) -> Unit, onAbout: () -> Unit,
    onSearch: () -> Unit, onTeam: () -> Unit, onDone: () -> Unit, onAssistant: () -> Unit, onSync: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var line by remember { mutableStateOf<com.nazzemli.app.util.Speaker.Line?>(null) }
    val speaker = remember { com.nazzemli.app.util.Speaker(ctx) { line = it } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { speaker.shutdown() } }
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    TodayPane(
        items, profile,
        TodayActions(
            onToggle = { vm.toggleDone(it) }, onOpen = onOpenItem, onAbout = onAbout, onSearch = onSearch, onTeam = onTeam,
            onDone = onDone, onAssistant = onAssistant, onSync = onSync,
            onPostponeOverdue = { vm.postponeToToday(it) },
            speak = if (profile.english) null else ({ if (line != null) speaker.stop() else speaker.play(com.nazzemli.app.util.Speaker.briefing(ctx, profile, items)) }),
            speaking = line != null,
            speakingLine = line?.text,
        ),
        sync = lastSync?.let { SyncBadge(it) },
        prayers = LocalPrayerCity.current?.let { com.nazzemli.app.util.Prayer.times(System.currentTimeMillis(), it) },
        prayerCity = LocalPrayerCity.current?.let { if (profile.english) it.en else it.ar },
    )
}

private fun LazyListScope.section(
    title: String, color: Color, list: List<ItemFull>, vm: AppViewModel, onOpen: (String) -> Unit, prefix: String, trailing: String? = null,
) {
    if (list.isEmpty()) return
    item(key = "h-$prefix") { SectionTitle(title, color, trailing) }
    itemsIndexed(list, key = { _, f -> "$prefix-${f.item.id}" }) { i, f ->
        ItemCard(f, onToggle = { vm.toggleDone(f.item.id) }, onOpen = { onOpen(f.item.id) }, modifier = Modifier.animateItem().riseIn(i))
    }
}

// =============== الوارد ===============

@Composable
private fun InboxTab(vm: AppViewModel, items: List<ItemFull>, projects: List<Project>, people: List<Person>, onOpenItem: (String) -> Unit, onTeam: () -> Unit = {}, onScan: () -> Unit = {}) {
    var query by rememberSaveable { mutableStateOf("") }
    var pickProjectFor by remember { mutableStateOf<String?>(null) }
    var pickPersonFor by remember { mutableStateOf<String?>(null) }
    var deadlineFor by remember { mutableStateOf<ItemFull?>(null) }
    var typeFilter by rememberSaveable { mutableStateOf<ItemType?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }

    val inbox = items.filter { it.item.projectId == null && it.item.isOpen }
    val results = if (query.isBlank()) inbox else items.filter {
        it.item.title.contains(query, true) || it.item.notes.contains(query, true) ||
            (it.project?.name?.contains(query, true) == true) || (it.person?.name?.contains(query, true) == true)
    }
    val shown = results.filter { typeFilter == null || it.item.type == typeFilter }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(L("الوارد", "Inbox"), style = T.title, color = C.text)
                    val lateIn = inbox.count { it.item.deadlineAt != null && it.item.deadlineAt!! < System.currentTimeMillis() }
                    Text(if (inbox.isEmpty()) L("لا شيء بانتظار الفرز", "Nothing waiting to sort") else L("${inbox.size} عناصر بانتظار الفرز", "${inbox.size} waiting to sort") + (if (lateIn > 0) L(" · $lateIn متأخر", " · $lateIn late") else ""), style = T.caption, color = C.muted)
                }
                IconBtn(Icons.Rounded.QrCodeScanner, L("امسح رمز مهمة", "Scan a task code"), onScan)
                }
                NzField(query, { query = it }, L("ابحث في كل المهام", "Search all tasks"), placeholder = L("اكتب كلمة أو مشروعاً أو اسماً", "Type a word, project or name"), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceBox(L("الكل", "All"), typeFilter == null, Modifier.weight(1f)) { typeFilter = null }
                    ItemType.entries.forEach { t -> ChoiceBox(t.label, typeFilter == t, Modifier.weight(1f)) { typeFilter = if (typeFilter == t) null else t } }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (query.isNotBlank()) item(key = "rh") { SectionTitle(L("نتائج البحث", "Search results"), trailing = "${shown.size}") }
        itemsIndexed(shown, key = { _, f -> "i-${f.item.id}" }) { i, f ->
            val sortable = f.item.projectId == null && f.item.isOpen
            InboxCard(
                f, expanded = openId == f.item.id, modifier = Modifier.animateItem().riseIn(i),
                onTap = { if (sortable) openId = if (openId == f.item.id) null else f.item.id else onOpenItem(f.item.id) },
                onProject = { pickProjectFor = f.item.id }, onPerson = { pickPersonFor = f.item.id },
                onDeadline = { deadlineFor = f }, onOpen = { onOpenItem(f.item.id) },
            )
        }
        if (shown.isEmpty()) item(key = "empty") {
            if (query.isBlank()) EmptyState(L("الوارد فارغ، ما شاء الله", "Inbox is empty, nice work"), L("كل شيء مفروز. أي شيء جديد تكتبه يصل إلى هنا", "Everything is sorted. Anything new you write lands here"))
            else EmptyState(L("لم أجد شيئاً", "Nothing found"), L("جرّب كلمة أخرى", "Try another word"))
        }
    }
    }

    pickProjectFor?.let { id ->
        PickerSheet(L("لأي مشروع؟", "Which project?"), projects, null, { it.id }, { it.name }, { Dot(Color(it.color), 10.dp) }, L("أبقِها في الوارد", "Keep in Inbox"),
            onDismiss = { pickProjectFor = null }, onPick = { vm.moveToProject(id, it); pickProjectFor = null })
    }
    pickPersonFor?.let { id ->
        PersonPickerSheet(people, items, items.firstOrNull { it.item.id == id }, onDismiss = { pickPersonFor = null },
            onPick = { vm.assign(id, it); pickPersonFor = null }, onAddMember = { pickPersonFor = null; vm.addingMember.value = true })
    }
    deadlineFor?.let { f ->
        DeadlineSheet(f.item.title, f.item.deadlineAt, emptySet(), onDismiss = { deadlineFor = null },
            onSave = { d, a -> vm.setDeadline(f.item.id, d, a); deadlineFor = null },
            onClear = { vm.setDeadline(f.item.id, null, emptyList()); deadlineFor = null })
    }
}

/** بطاقة بالوارد: مسكّرة ومرتبة، وبالكبس بتنفتح وبتطلع أزرار الفرز وL("افتح", "Open") */
@Composable
private fun InboxCard(
    f: ItemFull, expanded: Boolean, modifier: Modifier,
    onTap: () -> Unit, onProject: () -> Unit, onPerson: () -> Unit, onDeadline: () -> Unit, onOpen: () -> Unit,
) {
    val item = f.item
    val u = com.nazzemli.app.ui.components.urgencyOf(item)
    val border by animateColorAsState(
        if (u == com.nazzemli.app.ui.components.Urgency.NORMAL && expanded) C.pick(0xFF3A4050, 0xFFD9C6CE) else u.border, tween(220), label = "ib",
    )
    val chev by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, tween(220, easing = Motion.emphasized), label = "chev")
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, border, RoundedCornerShape(20.dp)),
    ) {
        Column(
            Modifier.fillMaxWidth().pressClick(onClick = onTap)
                .semantics { stateDescription = if (expanded) L("مفتوحة", "Expanded") else L("مطويّة", "Collapsed") }
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = if (expanded) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.nazzemli.app.ui.components.TypeChip(item.type)
                Text(item.source, style = T.tiny, color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (u != com.nazzemli.app.ui.components.Urgency.NORMAL) Text("· ${u.flag}", style = T.tinyBold, color = u.flagColor, maxLines = 1)
                if (!item.isOpen) Text("· ${item.status.label}", style = T.tinyBold, color = C.muted, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text(item.deadlineAt?.let { Format.compact(it) } ?: Format.ago(item.createdAt), style = T.tiny, color = if (u == com.nazzemli.app.ui.components.Urgency.OVERDUE) C.bug else C.muted)
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = C.muted, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chev })
            }
            Text(item.title, style = T.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = C.text, maxLines = if (expanded) 6 else 3, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.animation.AnimatedVisibility(
            expanded,
            enter = androidx.compose.animation.expandVertically(tween(240, easing = Motion.emphasized)) + fadeIn(tween(200)),
            exit = androidx.compose.animation.shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            val dColor = when (u) {
                com.nazzemli.app.ui.components.Urgency.OVERDUE -> C.bug
                com.nazzemli.app.ui.components.Urgency.SOON -> C.gold
                else -> item.deadlineAt?.let { C.textSoft }
            }
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SortButton(f.project?.name ?: L("مشروع", "Project"), Icons.Rounded.Folder, Modifier.weight(1f), f.project?.let { Color(it.color) }, onProject)
                    SortButton(f.person?.name ?: L("أسند إلى", "Assign to"), Icons.Rounded.Person, Modifier.weight(1f), f.person?.let { Color(it.color) }, onPerson)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SortButton(item.deadlineAt?.let { Format.compact(it) } ?: L("موعد", "Due"), Icons.Rounded.Schedule, Modifier.weight(1f), dColor, onDeadline)
                    Row(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(C.gold.copy(alpha = 0.12f))
                            .border(1.dp, C.gold.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).pressClick(onClick = onOpen),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(L("افتح", "Open"), style = T.smallBold, color = C.gold)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = C.gold, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SortButton(text: String, icon: ImageVector, modifier: Modifier, set: Color?, onClick: () -> Unit) {
    val fg = set ?: C.textSoft
    val borderC = set?.copy(alpha = 0.6f) ?: C.pick(0xFF3A4050, 0xFFD9C6CE)
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(set?.copy(alpha = 0.10f) ?: Color.Transparent)
            .drawBehind {
                val w = 1.dp.toPx()
                drawRoundRect(
                    borderC, topLeft = Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
                    style = Stroke(w, pathEffect = if (set == null) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null),
                )
            }
            .pressClick(onClick = onClick).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, style = T.tinyBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// =============== المشاريع ===============

@Composable
private fun ProjectsTab(vm: AppViewModel, items: List<ItemFull>, projects: List<Project>, onOpenProject: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(L("المشاريع", "Projects"), style = T.title, color = C.text)
                    Text(L("${projects.size} مشاريع قائمة", "${projects.size} active projects"), style = T.caption, color = C.muted)
                }
                IconBtn(Icons.Rounded.Add, L("مشروع جديد", "New project"), { adding = true }, tint = C.gold)
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(projects, key = { _, p -> "p-${p.id}" }) { i, p ->
            val mine = items.filter { it.item.projectId == p.id }
            ProjectCard(p, mine, Modifier.animateItem().riseIn(i)) { onOpenProject(p.id) }
        }
        if (projects.isEmpty()) item(key = "empty") { EmptyState(L("لا مشاريع بعد", "No projects yet"), L("أضف أول مشروع، أو اكتب #اسم_المشروع في الإدخال السريع", "Add your first project, or type #project_name in quick capture")) }
    }
    }
    if (adding) AddProjectSheet({ adding = false }) { n, c -> vm.addProject(n, c); adding = false }
}

@Composable
fun ProjectCard(p: Project, mine: List<ItemFull>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val total = mine.count { it.item.status != ItemStatus.CANCELLED }
    val done = mine.count { it.item.status == ItemStatus.DONE }
    val pct = if (total == 0) 0f else done / total.toFloat()
    val open = mine.filter { it.item.isOpen }
    val nextDeadline = open.mapNotNull { it.item.deadlineAt }.minOrNull()
    val bar = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(pct) { bar.animateTo(pct, tween(1000, delayMillis = 300, easing = Motion.emphasized)) }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.line, RoundedCornerShape(22.dp))
            .pressClick(onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(p.color).copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Text(p.name.take(1), style = T.h3, color = Color(p.color))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = T.h3, color = C.text)
                Text(nextDeadline?.let { L("أقرب تسليم ${Format.relative(it)}", "Next due ${Format.relative(it)}") } ?: L("${open.size} مفتوحة", "${open.size} open"), style = T.tiny, color = C.muted)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row { Text(L("التقدّم", "Progress"), style = T.tiny, color = C.muted, modifier = Modifier.weight(1f)); Text("${(pct * 100).toInt()}%", style = T.tinyBold, color = C.text) }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(C.chip)) {
                Box(Modifier.fillMaxWidth(bar.value).height(6.dp).clip(CircleShape).background(Color(p.color)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ItemType.entries.forEach { t ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(C.surfaceLow).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${open.count { it.item.type == t }}", style = T.bodyBold, color = C.type(t))
                    Text(t.label, style = T.tiny, color = C.muted)
                }
            }
        }
    }
}

// =============== الفريق ===============

@Composable
private fun TeamTab(vm: AppViewModel, items: List<ItemFull>, people: List<Person>, onOpenItem: (String) -> Unit, onOpenPerson: (String) -> Unit) {
    var waiting by rememberSaveable { mutableStateOf(true) }
    var adding by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val delegated = items.filter { it.item.isOpen && it.item.assigneeId != null }
    val shownPeople = if (waiting) people.filter { p -> delegated.any { it.item.assigneeId == p.id } } else people

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(L("الفريق", "Team"), style = T.title, color = C.text)
                        Text(L("${delegated.size} عناصر بانتظار الفريق", "${delegated.size} waiting on team"), style = T.caption, color = C.muted)
                    }
                    IconBtn(Icons.Rounded.Add, L("إضافة عضو", "Add member"), { adding = true }, tint = C.gold)
                }
                Segmented(listOf(true, false), waiting, { if (it) L("بانتظار الفريق", "Waiting on team") else L("كل الأعضاء", "All members") }) { waiting = it }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(shownPeople, key = { _, p -> "m-${p.id}" }) { i, p ->
            val mine = delegated.filter { it.item.assigneeId == p.id }
            val late = mine.count { it.item.deadlineAt != null && it.item.deadlineAt!! < now }
            Column(
                Modifier.animateItem().riseIn(i).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface)
                    .border(1.dp, C.line, RoundedCornerShape(22.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.clip(RoundedCornerShape(14.dp)).pressClick { onOpenPerson(p.id) }, verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p, 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = T.h3, color = C.text)
                        Text(p.role ?: L("عضو في الفريق", "Team member"), style = T.tiny, color = C.muted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatPill(L("${mine.size} مفتوحة", "${mine.size} open"), C.text)
                        if (late > 0) StatPill(L("$late متأخرة", "$late late"), C.bug)
                    }
                }
                if (waiting) mine.take(3).forEach { f ->
                    val isLate = f.item.deadlineAt != null && f.item.deadlineAt!! < now
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.surfaceLow).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(f.project?.let { Color(it.color) } ?: C.faint)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).pressClick { onOpenItem(f.item.id) }.padding(vertical = 6.dp)) {
                            Text(f.item.title, style = T.small, color = C.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                when {
                                    isLate -> L("متأخرة ${Format.compact(f.item.deadlineAt!!)}", "Late ${Format.compact(f.item.deadlineAt!!)}")
                                    f.item.deadlineAt != null -> L("التسليم ${Format.relative(f.item.deadlineAt!!)}", "Due ${Format.relative(f.item.deadlineAt!!)}")
                                    else -> L("أُسندت ${Format.ago(f.item.updatedAt)}", "Assigned ${Format.ago(f.item.updatedAt)}")
                                },
                                style = T.tiny, color = if (isLate) C.bug else C.muted,
                            )
                        }
                        IconBtn(Icons.AutoMirrored.Rounded.Send, L("تابِع مع ${p.name} على واتساب", "Follow up with ${p.name} on WhatsApp"), { Share.whatsapp(ctx, p.phone, Share.taskText(f)) }, tint = C.follow)
                    }
                }
            }
        }
        if (shownPeople.isEmpty()) item(key = "empty") {
            if (people.isEmpty()) EmptyState(L("أضف فريقك", "Add your team"), L("أضف الأعضاء لتتمكّن من إسناد المهام إليهم ومتابعتهم", "Add members so you can assign tasks and follow up"))
            else EmptyState(L("الحمد لله، لا شيء معلّق", "Nothing pending"), L("كل ما أسندته للفريق قد أُنجز", "Everything you handed to the team is done"))
        }
    }
    }
    androidx.compose.runtime.LaunchedEffect(adding) { if (adding) { vm.addingMember.value = true; adding = false } }
}
