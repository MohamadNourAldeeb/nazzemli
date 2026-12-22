package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.components.fadingTopEdge
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.roseBackdrop
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ItemCard
import com.nazzemli.app.ui.components.SectionTitle
import com.nazzemli.app.ui.components.riseIn
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Messages

/** المنجزات: كل شي خلص، مقسوم حسب يوم الإنجاز، مع بحث وفلترة */
@Composable
fun DoneScreen(vm: AppViewModel, items: List<ItemFull>, onBack: () -> Unit, onOpenItem: (String) -> Unit) {
    var range by rememberSaveable { mutableStateOf(0) } // 0 الكل، 1 اليوم، 2 هالأسبوع، 3 هالشهر
    var query by rememberSaveable { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val sod = Format.startOfDay(now)
    val from = when (range) {
        1 -> sod
        2 -> sod - 6 * Format.DAY
        3 -> sod - 29 * Format.DAY
        else -> 0L
    }
    val all = items.filter { it.item.status == ItemStatus.DONE }
    val done = all.filter { (it.item.completedAt ?: it.item.updatedAt) >= from }
        .filter {
            query.isBlank() || it.item.title.contains(query, true) || it.item.notes.contains(query, true) ||
                it.project?.name?.contains(query, true) == true || it.person?.name?.contains(query, true) == true
        }
        .sortedByDescending { it.item.completedAt ?: it.item.updatedAt }
    val groups = done.groupBy { Format.startOfDay(it.item.completedAt ?: it.item.updatedAt) }

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), onBack)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(L("المنجزات", "Done"), style = T.title, color = C.text)
                    Text(Messages.doneArchiveLine(all.size), style = T.tiny, color = C.muted)
                }
            }
NzField(query, { query = it }, L("ابحث في المنجزات", "Search done"), placeholder = L("كلمة أو مشروع أو اسم", "Word, project or name"), singleLine = true)
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(L("الكل", "All"), L("اليوم", "Today"), L("هذا الأسبوع", "This week"), L("هذا الشهر", "This month")).forEachIndexed { i, l ->
                    ChoiceBox(l, range == i, Modifier.weight(1f)) { range = i }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (done.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    if (all.isEmpty()) L("لم تُنجز شيئاً بعد", "Nothing done yet") else L("لا منجزات هنا", "Nothing here"),
                    if (all.isEmpty()) L("حين تضغط «تم» على مهمة ستجدها هنا بإذن الله", "When you tap \"Done\" on a task, it shows up here") else L("جرّب فترة أخرى أو كلمة أخرى", "Try another period or word"),
                )
            }
        }
        groups.forEach { (day, list) ->
            item(key = "h-$day") {
                val label = when (((sod - day) / Format.DAY).toInt()) {
                    0 -> L("اليوم", "Today")
                    1 -> L("أمس", "Yesterday")
                    else -> Format.fullDate(day)
                }
                SectionTitle(label, C.follow, "${list.size}")
            }
            itemsIndexed(list, key = { _, f -> "d-${f.item.id}" }) { i, f ->
                ItemCard(f, { vm.toggleDone(f.item.id) }, { onOpenItem(f.item.id) }, Modifier.animateItem().riseIn(i))
            }
        }
    }
    }
}
