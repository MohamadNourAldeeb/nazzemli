package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.components.fadingTopEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.Person
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ItemCard
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.roseBackdrop
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.TextMatch

class SearchActions(
    val onBack: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onToggle: (String) -> Unit = {},
    val onRemember: (String) -> Unit = {},
    val onForget: (String) -> Unit = {},
)

private enum class SFilter { OVERDUE, WEEK, DONE }

/** البحث بكل المهام: بالعنوان، وبالملاحظات والوارد، مع فلاتر سريعة وآخر عمليات بحث */
@Composable
fun SearchPane(
    all: List<ItemFull>,
    people: List<Person>,
    recent: List<String>,
    now: Long,
    a: SearchActions,
    initialQuery: String = "",
    autoFocus: Boolean = true,
) {
    var q by rememberSaveable { mutableStateOf(initialQuery) }
    var person by rememberSaveable { mutableStateOf<String?>(null) }
    var filters by rememberSaveable { mutableStateOf(setOf<SFilter>()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { focus.requestFocus() } }

    val weekEnd = Format.startOfDay(now) + 7 * Format.DAY
    val pool = all.filter { f ->
        val i = f.item
        i.status != ItemStatus.CANCELLED &&
            (person == null || i.assigneeId == person) &&
            (SFilter.OVERDUE !in filters || (i.isOpen && (i.deadlineAt ?: Long.MAX_VALUE) < now)) &&
            (SFilter.WEEK !in filters || (i.deadlineAt != null && i.deadlineAt in Format.startOfDay(now)..weekEnd)) &&
            (SFilter.DONE !in filters || i.status == ItemStatus.DONE)
    }
    val active = q.isNotBlank() || person != null || filters.isNotEmpty()
    val byTitle = if (q.isBlank()) pool else pool.filter { TextMatch.contains(it.item.title, q) || (it.project?.name?.let { n -> TextMatch.contains(n, q) } ?: false) || (it.person?.name?.let { n -> TextMatch.contains(n, q) } ?: false) }
    val inNotes = if (q.isBlank()) emptyList() else pool.filter { it !in byTitle && TextMatch.contains(it.item.notes, q) }
    // المفتوح أول، وبعدين الأقرب موعداً
    val order = compareBy<ItemFull>({ !it.item.isOpen }, { it.item.deadlineAt ?: Long.MAX_VALUE })
    // الأشخاص اللي إلهم نتايج أول
    val chipsPeople = people.sortedByDescending { p -> byTitle.count { it.item.assigneeId == p.id } }.take(4)

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), a.onBack)
                Box(Modifier.weight(1f)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp)).background(C.surface)
                            .border(1.5.dp, C.gold, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = C.gold, modifier = Modifier.size(20.dp))
                        Box(Modifier.weight(1f)) {
                            if (q.isEmpty()) Text(L("مهمة، مشروع، أو اسم", "Task, project or name"), style = T.body, color = C.muted)
                            BasicTextField(
                                q, { q = it }, singleLine = true, textStyle = T.body.copy(color = C.text), cursorBrush = SolidColor(C.gold),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { a.onRemember(q) }),
                                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            )
                        }
                        if (q.isNotEmpty()) Icon(Icons.Rounded.Close, L("مسح", "Clear"), tint = C.muted, modifier = Modifier.size(36.dp).clip(CircleShape).pressClick { q = "" }.padding(8.dp))
                    }
                    Text(
                        L("بحث بكل المهام", "Search all tasks"), style = T.tiny, color = C.gold,
                        modifier = Modifier.align(Alignment.TopStart).offset(x = 14.dp, y = (-8).dp).background(C.bg).padding(horizontal = 4.dp),
                    )
                }
            }
Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chipsPeople.forEach { p -> FChip(p.name, Icons.Rounded.Person, person == p.id) { person = if (person == p.id) null else p.id } }
                FChip(L("متأخر", "Overdue"), Icons.Rounded.Schedule, SFilter.OVERDUE in filters) { filters = filters.toggle(SFilter.OVERDUE) }
                FChip(L("هذا الأسبوع", "This week"), Icons.Rounded.CalendarMonth, SFilter.WEEK in filters) { filters = filters.toggle(SFilter.WEEK) }
                FChip(L("مُنجزة", "Done"), Icons.Rounded.CheckCircle, SFilter.DONE in filters) { filters = filters.toggle(SFilter.DONE) }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (active) {
            val titles = byTitle.sortedWith(order)
            item(key = "h1") { Head(L("مهام", "Tasks"), titles.size) }
            if (titles.isEmpty() && inNotes.isEmpty()) item(key = "none") {
                Text(
                    L("لا نتائج. جرّب كلمة أقصر أو أزل الفلاتر.", "No results. Try a shorter word or clear filters."),
                    style = T.small, color = C.muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(18.dp),
                )
            }
            items(titles.take(60), key = { "t-" + it.item.id }) { f ->
                ItemCard(f, { a.onToggle(f.item.id) }, { a.onRemember(q); a.onOpen(f.item.id) }, Modifier.animateItem(), highlight = q)
            }
            if (inNotes.isNotEmpty()) {
                item(key = "h2") { Head(L("في الملاحظات", "In notes"), inNotes.size) }
                items(inNotes.sortedWith(order).take(30), key = { "n-" + it.item.id }) { f ->
                    ItemCard(f, { a.onToggle(f.item.id) }, { a.onRemember(q); a.onOpen(f.item.id) }, Modifier.animateItem(), highlight = q,
                        footer = { NoteSnippet(f.item.notes, q) })
                }
            }
        }
        if (recent.isNotEmpty()) {
            item(key = "h3") { Head(L("عمليات بحث سابقة", "Recent searches"), recent.size) }
            items(recent, key = { "r-$it" }) { r ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).pressClick { q = r }.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.History, null, tint = C.muted, modifier = Modifier.size(18.dp))
                    Text(r, style = T.body, color = C.textSoft, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.Close, L("احذف من السجل", "Remove"), tint = C.faint, modifier = Modifier.size(36.dp).clip(CircleShape).pressClick { a.onForget(r) }.padding(9.dp))
                    Icon(Icons.Rounded.NorthWest, null, tint = C.faint, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (!active && recent.isEmpty()) item(key = "hint") {
            Text(
                L("ابحث في العناوين والملاحظات وأسماء المشاريع والأشخاص. لا يهم الهمزة ولا التشكيل.", "Search titles, notes, projects and people."),
                style = T.small, color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 30.dp, start = 20.dp, end = 20.dp),
            )
        }
    }
    }
}

private fun <T> Set<T>.toggle(t: T) = if (t in this) this - t else this + t

@Composable
private fun FChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(if (on) C.gold.copy(alpha = 0.14f) else C.surface)
            .border(1.dp, if (on) C.gold else C.lineHi, RoundedCornerShape(14.dp)).pressClick(role = Role.Checkbox, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (on) C.gold else C.textSoft, modifier = Modifier.size(16.dp))
        Text(text, style = T.smallBold, color = if (on) C.gold else C.textSoft)
    }
}

@Composable
private fun Head(text: String, n: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = T.h3.copy(fontWeight = FontWeight.ExtraBold), color = C.text, modifier = Modifier.semantics { heading() })
        Text("$n", style = T.tinyBold, color = C.muted, modifier = Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 8.dp))
    }
}

/** سطر من الملاحظة حول الكلمة */
@Composable
private fun NoteSnippet(notes: String, q: String) {
    val r = TextMatch.ranges(notes, q).firstOrNull() ?: return
    val start = (r.first - 30).coerceAtLeast(0); val end = (r.last + 40).coerceAtMost(notes.length)
    val snip = (if (start > 0) "…" else "") + notes.substring(start, end).replace('\n', ' ') + (if (end < notes.length) "…" else "")
    Text(com.nazzemli.app.ui.components.highlighted(snip, q), style = T.caption, color = C.textSoft, maxLines = 2,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 10.dp))
}
