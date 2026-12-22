package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.roseBackdrop
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.Card
import com.nazzemli.app.ui.components.GhostButton
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.ListeningBar
import com.nazzemli.app.ui.components.MicButton
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.TypeChip
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.components.rememberVoiceInput
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Assistant
import com.nazzemli.app.util.Format

/**
 * المساعد: بتحكيله أو بتكتبله، بيجهزلك المهام كبطاقات، وانت بتختار شو بيتنفّذ.
 * ما بيغيّر ولا شي بدون موافقتك.
 */
@Composable
fun AssistantScreen(vm: AppViewModel, items: List<ItemFull>, onBack: () -> Unit, onOpenAbout: () -> Unit) {
    val key by vm.groqKey.collectAsState()
    val chat by vm.chat.collectAsState()
    val thinking by vm.thinking.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val voice = rememberVoiceInput { heard -> vm.ask(heard); input = "" }

    LaunchedEffect(chat.size, thinking) { if (chat.isNotEmpty()) list.animateScrollToItem(chat.size + (if (thinking) 1 else 0)) }

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), onBack)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(L("المساعد", "Assistant"), style = T.title, color = C.text)
                Text(L("يُجهّز لك، وأنت توافق قبل أي تنفيذ", "It prepares, you approve before anything happens"), style = T.tiny, color = C.muted)
            }
            if (chat.isNotEmpty()) IconBtn(Icons.Rounded.DeleteSweep, L("امسح المحادثة", "Clear chat"), { vm.clearChat() })
        }

        if (key.isBlank()) {
            KeySetup(vm, Modifier.weight(1f))
            return@Column
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "intro") { Intro(chat.isEmpty()) { vm.ask(it) } }
            items(chat, key = { it.id }) { m ->
                if (m.user) UserBubble(m.text) else AssistantBubble(vm, m, items)
            }
            if (thinking) item(key = "thinking") { Thinking() }
        }

        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (voice.listening) ListeningBar(voice)
            voice.error?.let { Text(it, style = T.tiny, color = C.bug) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NzField(input, { input = it }, L("أخبرني بما تريد", "Tell me what you need"), Modifier.weight(1f), placeholder = L("مثلاً: غداً عصراً سلّم التصميم لسامر", "e.g. Tomorrow afternoon, hand the design to Sam"))
                MicButton(voice)
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (input.isNotBlank() && !thinking) C.gold else C.chip)
                        .pressClick(enabled = input.isNotBlank() && !thinking) { vm.ask(input); input = "" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Rounded.Send, L("أرسل", "Send"), tint = if (input.isNotBlank() && !thinking) C.onGold else C.faint, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

@Composable
private fun KeySetup(vm: AppViewModel, modifier: Modifier) {
    val ctx = LocalContext.current
    var k by rememberSaveable { mutableStateOf("") }
    Column(modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(border = C.lineHi) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = C.gold, modifier = Modifier.size(28.dp))
                Text(L("أهلاً! يحتاج المساعد إلى مفتاح Groq المجاني ليعمل", "Hi! The assistant needs a free Groq key to work"), style = T.bodyBold, color = C.text)
                Text(
                    L("1. ادخل إلى console.groq.com وسجّل بحساب Google\n2. من API Keys اضغط Create API Key\n3. انسخ المفتاح والصقه هنا\n\nيُحفظ المفتاح على هاتفك فقط.", "1. Go to console.groq.com and sign in with Google\n2. Under API Keys tap Create API Key\n3. Copy the key and paste it here\n\nThe key is saved only on your phone."),
                    style = T.small, color = C.textSoft,
                )
                GhostButton(L("افتح console.groq.com", "Open console.groq.com"), {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) }
                }, color = C.gold)
            }
        }
        NzField(k, { k = it.trim() }, L("مفتاح Groq", "Groq key"), placeholder = "gsk_...", singleLine = true)
        PrimaryButton(L("احفظ المفتاح", "Save key"), { vm.setGroqKey(k) }, Modifier.fillMaxWidth(), enabled = k.startsWith("gsk_") && k.length > 20)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Intro(empty: Boolean, onPick: (String) -> Unit) {
    if (!empty) return
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(L("أهلاً وسهلاً. حدّثني بشكل طبيعي، وسأجهّز لك كل شيء.", "Hi! Talk to me naturally and I'll set everything up."), style = T.body, color = C.textSoft)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(L("ما مهامي اليوم؟", "What's on today?"), L("ما المتأخر لديّ؟", "What's overdue?"), L("ما الذي لدى الفريق؟", "What's the team on?")).forEach { s ->
                Text(
                    s, style = T.small, color = C.text,
                    modifier = Modifier.clip(CircleShape).background(C.surfaceHi).border(1.dp, C.lineHi, CircleShape)
                        .pressClick { onPick(s) }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            text, style = T.body, color = C.onGold,
            modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(C.gold).padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun Thinking() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Text(L("أفكّر...", "Thinking..."), style = T.small, color = C.muted, modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(C.surface).padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

@Composable
private fun AssistantBubble(vm: AppViewModel, m: AppViewModel.ChatMsg, items: List<ItemFull>) {
    val picked = remember(m.id) { mutableStateListOf<Boolean>().apply { repeat(m.actions.size) { add(true) } } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                m.text, style = T.body, color = if (m.error) C.bug else C.text,
                modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).background(C.surface)
                    .border(1.dp, C.line, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        m.actions.forEachIndexed { i, a ->
            ActionCard(a, items, checked = picked.getOrElse(i) { true }, enabled = m.state == AppViewModel.ActionsState.PENDING,
                onEdit = { vm.editAction(m.id, i, it) }) {
                if (i < picked.size) picked[i] = !picked[i]
            }
        }
        when (m.state) {
            AppViewModel.ActionsState.PENDING -> {
                val n = picked.count { it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        if (n == m.actions.size) L("نفّذ", "Apply") else L("نفّذ $n", "Apply $n"),
                        { vm.applyActions(m.id, m.actions.filterIndexed { i, _ -> picked.getOrElse(i) { true } }) },
                        Modifier.weight(1f), icon = Icons.Rounded.CheckCircle, enabled = n > 0,
                    )
                    GhostButton(L("لا", "No"), { vm.dismissActions(m.id) })
                }
            }
            AppViewModel.ActionsState.APPLIED -> Text(L("✓ تمّ، الحمد لله", "✓ Done"), style = T.smallBold, color = C.follow)
            AppViewModel.ActionsState.DISMISSED -> Text(L("لم يُنفَّذ شيء", "Nothing applied"), style = T.small, color = C.muted)
            AppViewModel.ActionsState.NONE -> {}
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionCard(a: Assistant.Action, items: List<ItemFull>, checked: Boolean, enabled: Boolean, onEdit: (Assistant.Action) -> Unit, onToggle: () -> Unit) {
    val rm: ((() -> Assistant.Action) -> (() -> Unit)?) = { make -> if (enabled) ({ onEdit(make()) }) else null }
    val dim = !checked && enabled
    Card(Modifier.fillMaxWidth().pressClick(enabled = enabled, onClick = onToggle), border = if (checked) C.gold.copy(alpha = 0.45f) else C.line, radius = 18.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            if (enabled) {
                Icon(if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (checked) C.gold else C.faint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val textColor = if (dim) C.faint else C.text
                when (a) {
                    is Assistant.Action.Create -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(L("جديد", "New"), style = T.tinyBold, color = C.gold)
                            TypeChip(a.type)
                        }
                        Text(a.title, style = T.bodyBold, color = textColor)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (a.priority != com.nazzemli.app.data.Priority.NORMAL) Tag("🚩 " + L("أولوية ", "") + a.priority.label, onRemove = rm { a.copy(priority = com.nazzemli.app.data.Priority.NORMAL) })
                            a.project?.let { Tag("📁 ${it.name}${if (it.isNew) L(" (مشروع جديد)", " (new project)") else ""}", onRemove = rm { a.copy(project = null) }) }
                            a.assignee?.let { Tag("👤 ${it.name}${if (it.isNew) L(" (شخص جديد)", " (new person)") else ""}", onRemove = rm { a.copy(assignee = null) }) }
                            a.deadline?.let { Tag("⏰ ${Format.relative(it)}", onRemove = rm { a.copy(deadline = null, alerts = emptyList()) }) }
                            a.alerts.forEach { m -> Tag("🔔 " + L("قبل ${Format.duration(m)}", "${Format.duration(m)} before"), onRemove = rm { a.copy(alerts = a.alerts - m) }) }
                        }
                        a.notes?.let { Text(it, style = T.small, color = C.muted) }
                    }
                    is Assistant.Action.Update -> {
                        val item = items.firstOrNull { it.item.id == a.taskId }
                        Text(L("تعديل", "Edit"), style = T.tinyBold, color = C.task)
                        Text(item?.item?.title ?: L("مهمة #", "Task #") + a.taskId, style = T.bodyBold, color = textColor)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            a.title?.let { Tag("✏️ $it") }
                            a.deadline?.let { Tag("⏰ ${Format.relative(it)}") }
                            if (a.clearDeadline) Tag(L("⏰ بلا موعد", "⏰ No due date"))
                            a.priority?.let { Tag(L("أولوية ", "") + it.label) }
                            a.project?.let { Tag("📁 ${it.name}${if (it.isNew) L(" (جديد)", " (new)") else ""}") }
                            a.assignee?.let { Tag("👤 ${it.name}${if (it.isNew) L(" (جديد)", " (new)") else ""}") }
                        }
                    }
                    is Assistant.Action.Complete -> {
                        val item = items.firstOrNull { it.item.id == a.taskId }
                        Text(L("أُنجزت", "Done"), style = T.tinyBold, color = C.follow)
                        Text(item?.item?.title ?: L("مهمة #", "Task #") + a.taskId, style = T.bodyBold, color = textColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color = C.textSoft, onRemove: (() -> Unit)? = null) {
    Row(
        Modifier.clip(CircleShape).background(C.surfaceHi).padding(start = 10.dp, end = if (onRemove != null) 4.dp else 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = T.tiny, color = color)
        if (onRemove != null) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Close, L("أزل", "Remove"), tint = C.muted, modifier = Modifier.size(22.dp).clip(CircleShape).pressClick(onClick = onRemove).padding(4.dp))
        }
    }
}
