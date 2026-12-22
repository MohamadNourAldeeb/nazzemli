package com.nazzemli.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LaptopChromebook
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.Profile
import com.nazzemli.app.ui.components.fadingTopEdge
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ItemCard
import com.nazzemli.app.ui.components.ProgressRing
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.Urgency
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.components.urgencyOf
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Messages
import kotlinx.coroutines.launch
import java.util.Calendar

/** كل اللي بتحتاجه شاشة اليوم، بدون ViewModel، لحتى تنرسم وتنفحص لحالها */
class TodayActions(
    val onToggle: (String) -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onAbout: () -> Unit = {},
    val onSearch: () -> Unit = {},
    val onTeam: () -> Unit = {},
    val onDone: () -> Unit = {},
    val onAssistant: () -> Unit = {},
    val onSync: () -> Unit = {},
    val onPostponeOverdue: (List<String>) -> Unit = {},
    /** زر القراءة الصوتية (مخفي بالإنجليزي) */
    val speak: (() -> Unit)? = null,
    val speaking: Boolean = false,
    val speakingLine: String? = null,
)

/** شارة المزامنة جنب الصورة الشخصية: آخر مرة اتزامن فيها مع الحاسوب */
data class SyncBadge(val lastSync: Long)

enum class DayView { TODAY, UPCOMING }

@Composable
fun TodayPane(
    items: List<ItemFull>,
    profile: Profile,
    actions: TodayActions,
    now: Long = System.currentTimeMillis(),
    sync: SyncBadge? = null,
    initialView: DayView = DayView.TODAY,
    /** مواقيت صلاة اليوم إذا مفعّلة (ومدينتها للملاحظة) */
    prayers: Map<com.nazzemli.app.util.Prayer.Name, Long>? = null,
    prayerCity: String? = null,
) {
    var view by rememberSaveable { mutableStateOf(initialView) }
    val eod = Format.endOfDay(now)
    val sod = Format.startOfDay(now)
    val open = items.filter { it.item.isOpen }
    val overdue = open.filter { it.item.deadlineAt != null && it.item.deadlineAt < now }.sortedBy { it.item.deadlineAt }
    val today = open.filter { val d = it.item.deadlineAt; d != null && d in now..eod }.sortedBy { it.item.deadlineAt }
    val upcoming = open.filter { val d = it.item.deadlineAt; d != null && d > eod }.sortedBy { it.item.deadlineAt }
    val doneToday = items.filter { it.item.status == ItemStatus.DONE && (it.item.completedAt ?: 0) >= sod }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // الهيدر ثابت (الأزرار والتحية والتبويب)، والمحتوى وحده يتحرّك تحته
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar(profile, actions, sync)
        Greeting(profile, now, view)
        Segmented(
            options = listOf(DayView.TODAY, DayView.UPCOMING),
            selected = view,
            label = { if (it == DayView.TODAY) L("اليوم", "Today") else L("القادم", "Upcoming") },
            count = { if (it == DayView.TODAY) today.size + overdue.size else upcoming.size },
            onSelect = { view = it },
        )
    }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f).fadingTopEdge(),
        state = listState,
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        actions.speakingLine?.let { l ->
            item(key = "speaking") {
                Text(
                    l, style = T.small, color = C.text,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface)
                        .border(1.dp, C.gold.copy(alpha = 0.45f), RoundedCornerShape(18.dp)).padding(14.dp),
                )
            }
        }
        if (view == DayView.TODAY) todayList(items, overdue, today, upcoming, doneToday, now, actions, prayers, prayerCity)
        else {
            // رقم أول عنصر بالقائمة قبل شريط الأيام، لحتى الضغط على يوم ينقلنا لعنوانه
            val head = (if (actions.speakingLine != null) 1 else 0) + 1
            upcomingList(upcoming, now, actions) { idx -> scope.launch { listState.animateScrollToItem(head + idx) } }
        }
    }
    }
}

@Composable
private fun TopBar(profile: Profile, a: TodayActions, sync: SyncBadge?) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.12f))
                .border(1.dp, C.gold.copy(alpha = 0.45f), CircleShape).pressClick(onClick = a.onAbout)
                .semantics { contentDescription = L("حسابي والإعدادات", "Account and settings") },
            contentAlignment = Alignment.Center,
        ) { Text(profile.name.take(1).ifBlank { L("ن", "N") }, style = T.h3.copy(fontWeight = FontWeight.ExtraBold), color = C.gold) }
        if (sync != null) {
            Row(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.10f))
                    .border(1.dp, C.gold.copy(alpha = 0.35f), CircleShape).pressClick(onClick = a.onSync).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column {
                    Text(L("مزامنة", "Synced"), style = T.tinyBold, color = C.gold)
                    Text(Format.time(sync.lastSync), style = T.tiny.copy(fontSize = 10.sp, lineHeight = 13.sp), color = C.muted)
                }
                Icon(Icons.Rounded.LaptopChromebook, null, tint = C.gold, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        a.speak?.let { sp ->
            IconBtn(if (a.speaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp, if (a.speaking) L("أوقف القراءة", "Stop reading") else L("اقرأ لي مهامي", "Read my tasks"), sp, tint = if (a.speaking) C.gold else C.textSoft)
        }
        IconBtn(Icons.Rounded.AutoAwesome, L("المساعد", "Assistant"), a.onAssistant, tint = C.gold)
        IconBtn(Icons.Rounded.Search, L("بحث", "Search"), a.onSearch)
    }
}

@Composable
private fun Greeting(profile: Profile, now: Long, view: DayView) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val hijri = Messages.hijriDate(now)
        Text(
            buildAnnotatedString {
                append(Format.fullDate(now))
                if (hijri != null && !Messages.english) { append(" · "); pushStyle(SpanStyle(color = C.gold)); append(hijri); pop() }
            },
            style = T.caption, color = C.muted,
        )
        if (view == DayView.TODAY) {
            val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
            Text(Messages.greeting(hour, if (profile.isTala) "" else profile.title), style = T.body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = C.textSoft)
            Text(
                if (profile.isTala) "تالا" else profile.name.ifBlank { L("صديقي", "friend") },
                style = T.title.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black), color = C.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(L("القادم", "Upcoming"), style = T.title.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black), color = C.text, modifier = Modifier.semantics { heading() })
        }
    }
}

// ---------------- اليوم ----------------

private enum class Slot(val ar: String, val en: String, val icon: ImageVector) {
    MORNING("الصباح", "Morning", Icons.Rounded.WbSunny),
    AFTERNOON("بعد الظهر", "Afternoon", Icons.Rounded.WbTwilight),
    EVENING("المساء", "Evening", Icons.Rounded.NightsStay),
}

private fun slotOf(t: Long): Slot = when (Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.HOUR_OF_DAY)) {
    in 0..11 -> Slot.MORNING
    in 12..16 -> Slot.AFTERNOON
    else -> Slot.EVENING
}

private fun LazyListScope.todayList(
    all: List<ItemFull>, overdue: List<ItemFull>, today: List<ItemFull>, upcoming: List<ItemFull>, doneToday: List<ItemFull>, now: Long, a: TodayActions,
    prayers: Map<com.nazzemli.app.util.Prayer.Name, Long>? = null, prayerCity: String? = null,
) {
    val total = doneToday.size + overdue.size + today.size
    val atTeam = all.count { it.item.isOpen && it.item.assigneeId != null }
    item(key = "hero") { Hero(doneToday.size, total, overdue.size, atTeam, a) }
    val next = today.firstOrNull() ?: upcoming.firstOrNull()
    next?.let { n -> item(key = "next") { NextCard(n, now, a) } }

    if (overdue.isNotEmpty()) {
        item(key = "h-late") {
            SlotHeader(L("متأخرة", "Overdue"), Icons.Rounded.ErrorOutline, overdue.size, C.bug) {
                Text(
                    L("أجّل إلى اليوم", "Move to today"), style = T.tinyBold, color = C.bug,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(C.bug.copy(alpha = 0.12f))
                        .pressClick { a.onPostponeOverdue(overdue.map { it.item.id }) }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        itemsIndexed(overdue, key = { _, f -> "o-${f.item.id}" }) { i, f -> TimelineRow(f, i == 0, i == overdue.lastIndex, now, a, Modifier.animateItem()) }
    }
    if (prayers != null && prayers.isNotEmpty()) {
        // اليوم مقسوم على أوقات الصلاة بدل صباح/ظهر/مساء
        val ps = prayers.entries.sortedBy { it.value }
        val before = today.filter { it.item.deadlineAt!! < ps.first().value }
        if (before.isNotEmpty()) itemsIndexed(before, key = { _, f -> "t-${f.item.id}" }) { i, f -> TimelineRow(f, i == 0, i == before.lastIndex, now, a, Modifier.animateItem()) }
        val cur = ps.lastOrNull { it.value <= now }?.key
        ps.forEachIndexed { idx, (name, t) ->
            val end = ps.getOrNull(idx + 1)?.value ?: Long.MAX_VALUE
            val list = today.filter { it.item.deadlineAt!! in t until end }
            item(key = "p-${name.name}") { PrayerDivider(L(name.ar, name.en), t, name == cur) }
            itemsIndexed(list, key = { _, f -> "t-${f.item.id}" }) { i, f -> TimelineRow(f, i == 0, i == list.lastIndex, now, a, Modifier.animateItem()) }
        }
        if (prayerCity != null) item(key = "p-note") {
            Text(
                L("مواقيت الصلاة محسوبة على جهازك لمدينة $prayerCity. يمكنك إخفاؤها من الإعدادات.", "Prayer times are computed on your phone for $prayerCity. Hide them in settings."),
                style = T.tiny, color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, start = 16.dp, end = 16.dp),
            )
        }
    } else Slot.entries.forEach { slot ->
        val list = today.filter { slotOf(it.item.deadlineAt!!) == slot }
        if (list.isEmpty()) return@forEach
        item(key = "h-${slot.name}") { SlotHeader(L(slot.ar, slot.en), slot.icon, list.size, C.text) }
        itemsIndexed(list, key = { _, f -> "t-${f.item.id}" }) { i, f -> TimelineRow(f, i == 0, i == list.lastIndex, now, a, Modifier.animateItem()) }
    }
    if (overdue.isEmpty() && today.isEmpty()) {
        item(key = "empty") { EmptyState(L("يومك خالٍ، الحمد لله", "Your day is clear"), L("اضغط + واكتب أي فكرة أو مهمة في بالك", "Tap + to add anything on your mind")) }
    }
    if (doneToday.isNotEmpty()) item(key = "done") { DoneFold(doneToday, a) }
}

@Composable
private fun Hero(done: Int, total: Int, late: Int, atTeam: Int, a: TodayActions) {
    val pct = if (total == 0) 0f else done / total.toFloat()
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(24.dp)).background(C.surface)
            .border(1.dp, C.lineHi, RoundedCornerShape(24.dp))
            .drawBehind {
                val c = Offset(size.width - 20.dp.toPx(), 20.dp.toPx())
                val col = C.gold.copy(alpha = 0.22f)
                drawCircle(col, 60.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                drawCircle(col, 84.dp.toPx(), c, style = Stroke(0.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 7.dp.toPx()))))
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (total == 0) L("لا مهام لليوم", "Nothing due today") else L("أنجزت $done من $total", "$done of $total done"),
                    style = T.h3.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold), color = C.text,
                )
                Text(Messages.heroLine(total - done), style = T.caption, color = C.muted)
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(76.dp).semantics(mergeDescendants = true) {}, contentAlignment = Alignment.Center) {
                ProgressRing(pct, Modifier.size(76.dp), stroke = 6.dp)
                Text(if (total == 0) "—" else "${(pct * 100).toInt()}%", style = T.h3.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold), color = C.text)
            }
        }
        if (total > 0) {
            val segs = total.coerceAtMost(12)
            val doneSegs = ((done.toFloat() / total) * segs).toInt()
            val lateSegs = ((late.toFloat() / total) * segs).toInt().coerceAtLeast(if (late > 0) 1 else 0).coerceAtMost(segs - doneSegs)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(segs) { k ->
                    val col = when { k < doneSegs -> C.gold; k < doneSegs + lateSegs -> C.bug.copy(alpha = 0.55f); else -> C.chip }
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(col))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (late > 0) Pill(L("$late متأخرة", "$late overdue"), C.bug, C.bug.copy(alpha = 0.13f))
            Pill(L("$atTeam عند الفريق", "$atTeam with team"), C.follow, C.follow.copy(alpha = 0.13f), a.onTeam)
            Pill(if (done > 0) L("المنجزات: $done اليوم", "Done: $done today") else L("المنجزات", "Done"), C.textSoft, C.surfaceHi, a.onDone, chevron = true)
        }
    }
}

@Composable
private fun Pill(text: String, fg: Color, bg: Color, onClick: (() -> Unit)? = null, chevron: Boolean = false) {
    val base = Modifier.heightIn(min = 40.dp).clip(CircleShape).background(bg)
    Row(
        (if (onClick != null) base.pressClick(onClick = onClick) else base).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = T.tinyBold, color = fg)
        if (chevron) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = fg, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun NextCard(n: ItemFull, now: Long, a: TodayActions) {
    val d = n.item.deadlineAt!!
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.gold.copy(alpha = 0.08f))
            .border(1.dp, C.gold.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).pressClick { a.onOpen(n.item.id) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(C.gold))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(L("التالي، ", "Next, ") + until(d - now), style = T.tinyBold, color = C.gold)
            Text(n.item.title, style = T.body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = C.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Text(if (d <= Format.endOfDay(now)) Format.time(d) else Format.compact(d, now), style = T.smallBold.copy(fontWeight = FontWeight.ExtraBold), color = C.gold)
    }
}

/** "بعد 20 دقيقة"، "بعد ساعة و20 دقيقة"، "بعد 3 ساعات" */
internal fun until(ms: Long): String {
    val min = (ms / Format.MINUTE).toInt().coerceAtLeast(0)
    val h = min / 60; val m = min % 60
    if (Messages.english) return when {
        min < 1 -> "now"; h == 0 -> "in $m min"; h >= 24 -> "in ${h / 24} d"; m == 0 -> "in $h h"; else -> "in $h h $m min"
    }
    fun hours(n: Int) = when (n) { 1 -> "ساعة"; 2 -> "ساعتين"; in 3..10 -> "$n ساعات"; else -> "$n ساعة" }
    return when {
        min < 1 -> "الآن"
        h == 0 -> "بعد $m دقيقة"
        h >= 24 -> "بعد ${h / 24} ${if (h / 24 == 1) "يوم" else "أيام"}"
        m == 0 || h >= 3 -> "بعد ${hours(h)}"
        else -> "بعد ${hours(h)} و$m دقيقة"
    }
}

@Composable
private fun SlotHeader(title: String, icon: ImageVector, count: Int, color: Color, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Text(title, style = T.h3.copy(fontWeight = FontWeight.ExtraBold), color = color, modifier = Modifier.semantics { heading() })
        Text("$count", style = T.tinyBold, color = C.muted, modifier = Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 8.dp))
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** فاصل وقت الصلاة: الاسم والوقت وخط منقّط، و"الآن" على الصلاة الحالية */
@Composable
private fun PrayerDivider(name: String, time: Long, isNow: Boolean) {
    val color = if (isNow) C.gold else C.muted
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Mosque, null, tint = color, modifier = Modifier.size(17.dp))
        Text(name, style = T.smallBold, color = if (isNow) C.gold else C.textSoft, modifier = Modifier.semantics { heading() })
        Text(Format.time(time), style = T.tiny, color = color)
        Canvas(Modifier.weight(1f).height(2.dp)) {
            val dash = if (isNow) floatArrayOf(1f, 0f) else floatArrayOf(6.dp.toPx(), 5.dp.toPx())
            drawLine(color.copy(alpha = if (isNow) 0.7f else 0.4f), androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2), 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(dash))
        }
        if (isNow) Text(L("الآن", "Now"), style = T.tinyBold, color = C.gold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.gold.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/** سطر بجدول اليوم: البطاقة، وعلى الطرف التاني الوقت والنقطة على خط زمني */
@Composable
private fun TimelineRow(f: ItemFull, first: Boolean, last: Boolean, now: Long, a: TodayActions, modifier: Modifier) {
    val u = urgencyOf(f.item, now)
    val d = f.item.deadlineAt
    val dot = when (u) { Urgency.OVERDUE -> C.bug; Urgency.SOON -> C.gold; else -> C.pick(0xFF3A4050, 0xFFD9C6CE) }
    val timeColor = when (u) { Urgency.OVERDUE -> C.bug; Urgency.SOON -> C.gold; else -> C.textSoft }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ItemCard(f, onToggle = { a.onToggle(f.item.id) }, onOpen = { a.onOpen(f.item.id) }, modifier = Modifier.weight(1f), showTime = false)
        Column(
            Modifier.width(52.dp).fillMaxHeight().drawBehind {
                val x = size.width / 2
                val top = if (first) 22.dp.toPx() else -10.dp.toPx()
                val bottom = if (last) 22.dp.toPx() else size.height + 10.dp.toPx()
                if (bottom > top) drawLine(C.pick(0xFF232836, 0xFFEFE4E8), Offset(x, top), Offset(x, bottom), 2.dp.toPx(), cap = StrokeCap.Round)
            }.padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(C.bg).border(2.5.dp, dot, CircleShape))
            Text(
                if (d == null) "" else if (d < Format.startOfDay(now)) Format.compact(d, now) else Format.time(d),
                style = T.tinyBold.copy(lineHeight = 16.sp), color = timeColor, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DoneFold(done: List<ItemFull>, a: TodayActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
                .border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).pressClick { open = !open }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = C.gold, modifier = Modifier.size(18.dp))
            Text(L("أنجزت ${done.size} اليوم، الحمد لله", "${done.size} done today"), style = T.smallBold, color = C.textSoft)
            Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = C.muted, modifier = Modifier.size(18.dp))
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                done.forEach { f -> ItemCard(f, onToggle = { a.onToggle(f.item.id) }, onOpen = { a.onOpen(f.item.id) }) }
            }
        }
    }
}

// ---------------- القادم ----------------

private fun LazyListScope.upcomingList(upcoming: List<ItemFull>, now: Long, a: TodayActions, scrollTo: (Int) -> Unit) {
    val days = (1..7).map { Format.startOfDay(now) + it * Format.DAY + Format.HOUR } // +ساعة احتياط لتغيير التوقيت
    val offsets = days.runningFold(0) { acc, d -> acc + 1 + upcoming.count { Format.startOfDay(it.item.deadlineAt!!) == Format.startOfDay(d) }.coerceAtLeast(1) }
    item(key = "strip") { DayStrip(days, upcoming) { i -> scrollTo(offsets[i]) } }
    days.forEach { day ->
        val sod = Format.startOfDay(day)
        val list = upcoming.filter { Format.startOfDay(it.item.deadlineAt!!) == sod }
        item(key = "d-$sod") {
            val diff = ((sod - Format.startOfDay(now)) / Format.DAY).toInt()
            val c = Calendar.getInstance().apply { timeInMillis = sod }
            val title = (if (diff == 1) L("غداً، ", "Tomorrow, ") else "") + Format.dayName(sod) + " " + c.get(Calendar.DAY_OF_MONTH)
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = T.h3.copy(fontWeight = FontWeight.ExtraBold), color = C.text, modifier = Modifier.semantics { heading() })
                Text("${list.size}", style = T.tinyBold, color = C.muted, modifier = Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 8.dp))
            }
        }
        if (list.isEmpty()) {
            item(key = "e-$sod") {
                Text(
                    L("لا شيء، يوم راحة إن شاء الله", "Nothing planned"), style = T.small, color = C.muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(vertical = 16.dp),
                )
            }
        } else items(list, key = { "u-${it.item.id}" }) { f ->
            ItemCard(f, onToggle = { a.onToggle(f.item.id) }, onOpen = { a.onOpen(f.item.id) }, modifier = Modifier.animateItem())
        }
    }
    val later = upcoming.filter { it.item.deadlineAt!! > Format.endOfDay(days.last()) }
    if (later.isNotEmpty()) {
        item(key = "h-later") { SlotHeader(L("لاحقاً", "Later"), Icons.Rounded.Schedule, later.size, C.text) }
        items(later, key = { "l-${it.item.id}" }) { f -> ItemCard(f, onToggle = { a.onToggle(f.item.id) }, onOpen = { a.onOpen(f.item.id) }) }
    }
}

@Composable
private fun DayStrip(days: List<Long>, upcoming: List<ItemFull>, onPick: (Int) -> Unit) {
    var selected by remember { mutableStateOf(Format.startOfDay(days.first())) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        days.forEachIndexed { i, d ->
            val sod = Format.startOfDay(d)
            val n = upcoming.count { Format.startOfDay(it.item.deadlineAt!!) == sod }
            val on = sod == selected
            val c = Calendar.getInstance().apply { timeInMillis = d }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) C.gold else Color.Transparent)
                    .pressClick { selected = sod; onPick(i) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(dayLetter(c.get(Calendar.DAY_OF_WEEK)), style = T.tiny, color = if (on) C.onGold else C.muted)
                Text("${c.get(Calendar.DAY_OF_MONTH)}", style = T.bodyBold.copy(fontWeight = FontWeight.ExtraBold), color = if (on) C.onGold else C.text)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(5.dp)) {
                    repeat(n.coerceAtMost(3)) { Box(Modifier.size(4.dp).clip(CircleShape).background(if (on) C.onGold else C.gold)) }
                }
            }
        }
    }
}

/** حرف اليوم للشريط: ح ن ث ر خ ج س */
private fun dayLetter(dow: Int): String =
    if (Messages.english) listOf("S", "M", "T", "W", "T", "F", "S")[dow - 1] else listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")[dow - 1]
