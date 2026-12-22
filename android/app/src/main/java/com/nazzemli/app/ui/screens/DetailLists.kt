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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.Avatar
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ItemCard
import com.nazzemli.app.ui.components.SectionTitle
import com.nazzemli.app.ui.components.riseIn
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Share

@Composable
private fun GroupedList(
    vm: AppViewModel,
    list: List<ItemFull>,
    onOpenItem: (String) -> Unit,
    showProject: Boolean,
    header: @Composable () -> Unit,
) {
    var type by rememberSaveable { mutableStateOf<ItemType?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val filtered = list.filter { type == null || it.item.type == type }
    val open = filtered.filter { it.item.isOpen }
    val done = filtered.filter { it.item.status == ItemStatus.DONE }

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            header()
Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                ChoiceBox(L("الكل", "All"), type == null, Modifier.weight(1f)) { type = null }
                ItemType.entries.forEach { t -> ChoiceBox(t.label, type == t, Modifier.weight(1f)) { type = if (type == t) null else t } }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "oh") { SectionTitle(L("مفتوحة", "Open"), trailing = "${open.size}") }
        itemsIndexed(open, key = { _, f -> "o-${f.item.id}" }) { i, f ->
            ItemCard(f, { vm.toggleDone(f.item.id) }, { onOpenItem(f.item.id) }, Modifier.animateItem().riseIn(i), showProject = showProject)
        }
        if (done.isNotEmpty()) {
            item(key = "dh") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(L("منجزة، الحمد لله", "Done"), C.follow, "${done.size}")
                }
            }
            item(key = "dt") {
                ChoiceBox(if (showDone) L("أخفِ المنجز", "Hide done") else L("اعرض المنجز", "Show done"), showDone, Modifier.fillMaxWidth(), Icons.Rounded.Inventory2) { showDone = !showDone }
            }
            if (showDone) itemsIndexed(done, key = { _, f -> "d-${f.item.id}" }) { i, f ->
                ItemCard(f, { vm.toggleDone(f.item.id) }, { onOpenItem(f.item.id) }, Modifier.animateItem().riseIn(i), showProject = showProject)
            }
        }
    }
    }
}

@Composable
fun ProjectScreen(vm: AppViewModel, projectId: String, items: List<ItemFull>, onBack: () -> Unit, onOpenItem: (String) -> Unit) {
    val project by androidx.compose.runtime.remember(projectId) { vm.repo.project(projectId) }.collectAsStateWithLifecycle(null)
    val links by vm.links.collectAsStateWithLifecycle()
    ProjectPane(
        project, items, links, System.currentTimeMillis(),
        ProjectActions(onBack = onBack, onOpen = onOpenItem, onToggle = { vm.toggleDone(it) },
            onArchive = { project?.let { vm.updateProject(it.copy(isArchived = true)) }; onBack() }),
    )
}

@Composable
fun PersonScreen(vm: AppViewModel, personId: String, items: List<ItemFull>, onBack: () -> Unit, onOpenItem: (String) -> Unit) {
    val person by androidx.compose.runtime.remember(personId) { vm.repo.person(personId) }.collectAsStateWithLifecycle(null)
    val ctx = LocalContext.current
    val mine = items.filter { it.item.assigneeId == personId }
    GroupedList(vm, mine, onOpenItem, showProject = true) {
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), onBack)
                Spacer(Modifier.width(12.dp))
                person?.let { Avatar(it, 44.dp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(person?.name ?: "", style = T.h2, color = C.text)
                    Text(person?.role ?: L("عضو في الفريق", "Team member"), style = T.tiny, color = C.muted)
                }
            }
            val open = mine.filter { it.item.isOpen }
            if (open.isNotEmpty()) {
                com.nazzemli.app.ui.components.GhostButton(
                    L("أرسل له كل المفتوح عبر واتساب", "Send all open tasks on WhatsApp"),
                    {
                        val text = buildString {
                            append(L("السلام عليكم ${person?.name ?: ""}،\nهذه المهام التي لديك:\n", "Hi ${person?.name ?: ""},\nHere's what you have:\n"))
                            open.forEachIndexed { i, f -> append("${i + 1}. ${f.item.title}\n") }
                            append(L("\nبارك الله فيك", "\nThanks!"))
                        }
                        Share.whatsapp(ctx, person?.phone, text)
                    },
                    Modifier.fillMaxWidth(), Icons.AutoMirrored.Rounded.Send, C.follow,
                )
            }
        }
    }
}
