package com.nazzemli.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemLink
import com.nazzemli.app.data.Step
import com.nazzemli.app.ui.components.Logo
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Recurrence

// ======================= الخطوات =======================

@Composable
fun StepsSection(
    steps: List<Step>,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onMove: (String, Boolean) -> Unit,
) {
    val done = steps.count { it.done }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Checklist, null, tint = C.gold, modifier = Modifier.size(18.dp))
            Text(L("الخطوات", "Steps"), style = T.smallBold, color = C.text)
            if (steps.isNotEmpty()) {
                Text(L("$done من ${steps.size}", "$done of ${steps.size}"), style = T.tinyBold, color = C.gold,
                    modifier = Modifier.clip(CircleShape).background(C.gold.copy(alpha = 0.12f)).padding(horizontal = 8.dp))
                Spacer(Modifier.weight(1f))
                Box(Modifier.width(70.dp).height(5.dp).clip(CircleShape).background(C.chip)) {
                    Box(Modifier.fillMaxWidth(done / steps.size.toFloat()).height(5.dp).clip(CircleShape).background(C.gold))
                }
            }
        }
        steps.forEachIndexed { i, s ->
            StepRow(s, first = i == 0, last = i == steps.lastIndex, onToggle, onRename, onDelete, onMove)
            Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(1.dp).background(C.line))
        }
        var draft by remember { mutableStateOf("") }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, tint = C.gold, modifier = Modifier.size(20.dp).clip(CircleShape).pressClick { if (draft.isNotBlank()) { onAdd(draft); draft = "" } })
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (draft.isEmpty()) Text(L("أضف خطوة...", "Add a step..."), style = T.body, color = C.muted)
                BasicTextField(
                    draft, { draft = it }, singleLine = true,
                    textStyle = T.body.copy(color = C.text), cursorBrush = SolidColor(C.gold),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) { onAdd(draft); draft = "" } }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = L("أضف خطوة", "Add a step") },
                )
            }
        }
    }
}

@Composable
private fun StepRow(
    s: Step, first: Boolean, last: Boolean,
    onToggle: (String) -> Unit, onRename: (String, String) -> Unit, onDelete: (String) -> Unit, onMove: (String, Boolean) -> Unit,
) {
    var text by remember(s.id) { mutableStateOf(s.text) }
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).pressClick(role = Role.Checkbox) { onToggle(s.id) }
                .semantics { contentDescription = if (s.done) L("إلغاء إنجاز الخطوة", "Mark step not done") else L("إنجاز الخطوة", "Mark step done") },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (s.done) C.gold else Color.Transparent)
                    .border(1.5.dp, if (s.done) C.gold else C.pick(0xFF3A4050, 0xFFD9C6CE), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) { if (s.done) Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(15.dp)) }
        }
        Spacer(Modifier.width(6.dp))
        BasicTextField(
            text, { text = it },
            textStyle = T.body.copy(color = if (s.done) C.muted else C.text, textDecoration = if (s.done) TextDecoration.LineThrough else TextDecoration.None),
            cursorBrush = SolidColor(C.gold), singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (text != s.text) onRename(s.id, text) }),
            modifier = Modifier.weight(1f).onFocusLost { if (text != s.text) onRename(s.id, text) },
        )
        Box {
            Icon(
                Icons.Rounded.DragIndicator, L("ترتيب الخطوة", "Reorder step"), tint = C.faint,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).pressClick { menu = true }.padding(12.dp),
            )
            DropdownMenu(menu, { menu = false }, containerColor = C.surfaceHi) {
                if (!first) DropdownMenuItem(text = { Text(L("انقل إلى الأعلى", "Move up"), style = T.small) }, onClick = { menu = false; onMove(s.id, true) })
                if (!last) DropdownMenuItem(text = { Text(L("انقل إلى الأسفل", "Move down"), style = T.small) }, onClick = { menu = false; onMove(s.id, false) })
                DropdownMenuItem(text = { Text(L("احذف الخطوة", "Delete step"), style = T.small, color = C.bug) }, onClick = { menu = false; onDelete(s.id) })
            }
        }
    }
}

private fun Modifier.onFocusLost(block: () -> Unit): Modifier {
    var had = false
    return this.onFocusChanged { if (it.isFocused) had = true else if (had) { had = false; block() } }
}

// ======================= الربط =======================

/** شريط بأعلى المهمة إذا كانت ناطرة غيرها */
@Composable
fun BlockedBanner(blockers: List<ItemFull>) {
    if (blockers.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.gold.copy(alpha = 0.08f))
            .border(1.dp, C.gold.copy(alpha = 0.4f), RoundedCornerShape(18.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.LockClock, null, tint = C.gold, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(L("هذه المهمة بانتظار غيرها", "This task is waiting on another"), style = T.smallBold, color = C.gold)
            val b = blockers.first()
            val who = b.person?.name
            Text(
                if (who != null) L("عندما يُنجز $who «${b.item.title}» يصلك تنبيه بأنه يمكنك البدء.", "When $who finishes “${b.item.title}”, you'll be told you can start.")
                else L("عندما تُنجز «${b.item.title}» يصلك تنبيه بأنه يمكنك البدء.", "When “${b.item.title}” is done, you'll be told you can start."),
                style = T.caption, color = C.textSoft,
            )
        }
    }
}

/** "مرتبطة بـ": المهام اللي هي ناطرتها، واللي ناطرينها */
@Composable
fun LinksSection(
    waitingFor: List<Pair<ItemLink, ItemFull>>,
    blocking: List<Pair<ItemLink, ItemFull>>,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Link, null, tint = C.gold, modifier = Modifier.size(18.dp))
            Text(L("مرتبطة بـ", "Linked to"), style = T.smallBold, color = C.text, modifier = Modifier.weight(1f))
            Row(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).pressClick(onClick = onAdd).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Add, null, tint = C.gold, modifier = Modifier.size(18.dp))
                Text(L("اربط", "Link"), style = T.smallBold, color = C.gold)
            }
        }
        if (waitingFor.isEmpty() && blocking.isEmpty()) {
            Text(
                L("اربطها بمهمة يجب أن تُنجز قبلها، أو بمهمة تنتظرها.", "Link it to a task that must finish first, or one that waits on it."),
                style = T.caption, color = C.muted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
        waitingFor.forEach { (l, f) ->
            LinkRow(L("لا تبدأ قبل إنجاز", "Can't start before"), f, Icons.Rounded.HourglassTop, C.task,
                tag = if (f.item.isOpen) L("تعطّلها", "Blocking") to C.bug else L("أُنجزت", "Done") to C.follow,
                sub = f.person?.let { p -> L("يعمل عليها ${p.name}", "${p.name} is on it") }, onOpen = { onOpen(f.item.id) }, onRemove = { onRemove(l.id) })
        }
        blocking.forEach { (l, f) ->
            LinkRow(L("هذه تُعطّل", "This blocks"), f, Icons.Rounded.Block, C.bug,
                tag = L("بانتظارها", "Waiting") to C.muted,
                sub = f.person?.let { p -> L("${p.name} ينتظر إنجازها", "${p.name} is waiting") }, onOpen = { onOpen(f.item.id) }, onRemove = { onRemove(l.id) })
        }
    }
}

@Composable
private fun LinkRow(
    label: String, f: ItemFull, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color,
    tag: Pair<String, Color>, sub: String?, onOpen: () -> Unit, onRemove: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).pressClick(onClick = onOpen).padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = T.tiny, color = C.muted)
                Text(f.item.title, style = T.smallBold.copy(fontSize = 15.sp), color = C.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, style = T.tiny, color = if (accent == C.bug) C.bug else C.task)
            }
            Text(tag.first, style = T.tinyBold, color = tag.second,
                modifier = Modifier.clip(CircleShape).background(tag.second.copy(alpha = 0.13f)).pressClick { menu = true }.padding(horizontal = 10.dp, vertical = 3.dp))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = C.faint, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(menu, { menu = false }, containerColor = C.surfaceHi) {
            DropdownMenuItem(text = { Text(L("فكّ الربط", "Unlink"), style = T.small, color = C.bug) }, onClick = { menu = false; onRemove() })
        }
    }
}

/** اختيار المهمة اللي بدنا نربطها: "بانتظار غيرها" (هي بتوقفني) أو "تُعطّل" (أنا بوقفها) */
@Composable
fun LinkPickerSheet(
    self: ItemFull, candidates: List<ItemFull>, impossible: (selfWaits: Boolean) -> Set<String>,
    onDismiss: () -> Unit, onPick: (otherId: String, selfWaits: Boolean) -> Unit,
) {
    var waits by remember { mutableStateOf(true) }
    var q by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<String?>(null) }
    NzSheet(onDismiss) {
        Text(if (waits) L("لا تبدأ هذه المهمة قبل...", "This can't start before...") else L("هذه المهمة تُعطّل...", "This task blocks..."), style = T.h2, color = C.text)
        Text(if (waits) L("اختر المهمة التي يجب أن تُنجز أولاً", "Pick the task that must finish first") else L("اختر المهمة التي تنتظر هذه", "Pick the task that waits on this one"), style = T.caption, color = C.muted)
        Spacer(Modifier.height(12.dp))
        Segmented(listOf(true, false), waits, { if (it) L("بانتظار غيرها", "Waits on") else L("تُعطّل", "Blocks") }) { waits = it; chosen = null }
        Spacer(Modifier.height(10.dp))
        NzField(q, { q = it }, L("ابحث عن مهمة", "Search tasks"), singleLine = true)
        val blocked = remember(waits, candidates) { impossible(waits) }
        val list = candidates.filter { it.item.id != self.item.id && (q.isBlank() || it.item.title.contains(q.trim(), true)) }
        val same = list.filter { it.item.projectId != null && it.item.projectId == self.item.projectId }
        val other = list - same.toSet()
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(top = 8.dp)) {
            if (same.isNotEmpty()) item { Text(L("من نفس المشروع · ", "Same project · ") + (self.project?.name ?: ""), style = T.tinyBold, color = C.muted, modifier = Modifier.padding(vertical = 8.dp)) }
            items(same, key = { "s" + it.item.id }) { f -> PickTaskRow(f, chosen == f.item.id, f.item.id in blocked) { chosen = f.item.id } }
            if (other.isNotEmpty()) item { Text(L("من مشاريع أخرى", "Other projects"), style = T.tinyBold, color = C.muted, modifier = Modifier.padding(vertical = 8.dp)) }
            items(other.take(40), key = { "o" + it.item.id }) { f -> PickTaskRow(f, chosen == f.item.id, f.item.id in blocked) { chosen = f.item.id } }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(L("اربطها", "Link them"), { chosen?.let { onPick(it, waits) } }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Link, enabled = chosen != null)
    }
}

@Composable
private fun PickTaskRow(f: ItemFull, on: Boolean, impossible: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(if (on) C.surfaceHi else Color.Transparent)
            .pressClick(enabled = !impossible, role = Role.RadioButton, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(f.item.title, style = T.smallBold, color = if (impossible) C.faint else C.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (impossible) L("غير ممكن: هذه تنتظر المهمة الحالية، فيتكوّن ارتباط دائري", "Not possible: it already waits on this task")
                else listOfNotNull(f.person?.name, f.item.status.label).joinToString(" · "),
                style = T.tiny, color = if (impossible) C.faint else C.muted, maxLines = 1,
            )
        }
        Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (on) C.gold else C.lineHi, CircleShape), contentAlignment = Alignment.Center) {
            if (on) Box(Modifier.size(11.dp).clip(CircleShape).background(C.gold))
        }
    }
}

// ======================= التكرار =======================

@Composable
fun RecurrenceSheet(current: String?, deadline: Long?, title: String, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    val parsed = Recurrence.parse(current)
    val base = java.util.Calendar.getInstance().apply { if (deadline != null) timeInMillis = deadline }
    // 0 مرة واحدة، 1 كل يوم، 2 كل أسبوع، 3 أيام العمل، 4 كل شهر، 5 كل سنة
    var kind by remember {
        mutableStateOf(when (parsed) {
            null -> 0; Recurrence.Daily -> 1
            is Recurrence.Weekly -> if (parsed.days == Recurrence.WORKDAYS) 3 else 2
            is Recurrence.Monthly -> 4; is Recurrence.Yearly -> 5
        })
    }
    var days by remember { mutableStateOf((parsed as? Recurrence.Weekly)?.days ?: setOf(base.get(java.util.Calendar.DAY_OF_WEEK))) }
    val en = com.nazzemli.app.util.Messages.english
    val rule: Recurrence? = when (kind) {
        1 -> Recurrence.Daily
        2 -> Recurrence.Weekly(days)
        3 -> Recurrence.Weekly(Recurrence.WORKDAYS)
        4 -> Recurrence.Monthly((parsed as? Recurrence.Monthly)?.day ?: base.get(java.util.Calendar.DAY_OF_MONTH))
        5 -> (parsed as? Recurrence.Yearly) ?: Recurrence.Yearly(base.get(java.util.Calendar.MONTH) + 1, base.get(java.util.Calendar.DAY_OF_MONTH))
        else -> null
    }
    NzSheet(onDismiss) {
        Text(L("التكرار", "Repeat"), style = T.h2, color = C.text)
        Text(title, style = T.caption, color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(16.dp))
        val labels = listOf(L("مرة واحدة", "Once"), L("كل يوم", "Daily"), L("كل أسبوع", "Weekly"), L("أيام العمل", "Workdays"), L("كل شهر", "Monthly"), L("كل سنة", "Yearly"))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..2) { val k = row * 3 + col; ChoiceBox(labels[k], kind == k, Modifier.weight(1f)) { kind = k } }
            }
        }
        if (kind == 2) {
            Spacer(Modifier.height(16.dp))
            Text(L("في أي أيام؟", "Which days?"), style = T.smallBold, color = C.textSoft)
            Spacer(Modifier.height(10.dp))
            val letters = if (en) listOf("S", "M", "T", "W", "T", "F", "S") else listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(7, 1, 2, 3, 4, 5, 6).forEach { d ->
                    val on = d in days
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (on) C.gold else C.surfaceHi)
                            .border(1.dp, if (on) C.gold else C.lineHi, CircleShape)
                            .pressClick(role = Role.Checkbox) { days = if (on && days.size > 1) days - d else days + d }
                            .semantics { contentDescription = Recurrence.AR_DAYS[d - 1] },
                        contentAlignment = Alignment.Center,
                    ) { Text(letters[d - 1], style = T.bodyBold, color = if (on) C.onGold else C.textSoft) }
                }
            }
        }
        if (rule != null) {
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Repeat, null, tint = C.gold, modifier = Modifier.size(18.dp))
                    Text(rule.label(en) + (deadline?.let { " · " + com.nazzemli.app.util.Format.time(it) } ?: ""), style = T.smallBold, color = C.gold)
                }
                var t = deadline ?: System.currentTimeMillis()
                val now = System.currentTimeMillis()
                repeat(3) { i ->
                    t = if (i == 0 && deadline != null && deadline > now) deadline else rule.next(t, maxOf(t, now))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(com.nazzemli.app.util.Format.fullDate(t) + if (i == 0) L(" (المرة القادمة)", " (next)") else "", style = T.small, color = C.text, modifier = Modifier.weight(1f))
                        Text(com.nazzemli.app.util.Format.time(t), style = T.tiny, color = C.muted)
                    }
                }
                if (deadline == null) Text(L("لا موعد لها، فتُنشأ النسخة التالية الساعة 9 صباحاً", "No deadline, so the next one is set for 9 AM"), style = T.tiny, color = C.muted)
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(if (rule == null) L("حفظ بلا تكرار", "Save, no repeat") else L("حفظ التكرار", "Save repeat"), { onSave(rule?.encode()) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Repeat)
    }
}

// ======================= المشاركة =======================

/** رمز QR كصورة، مع الشعار بالنص (تصحيح أخطاء عالي، فالشعار ما بيخرب القراءة) */
@Composable
fun QrImage(text: String, size: Dp, modifier: Modifier = Modifier, logo: Boolean = true) {
    val bmp = remember(text) { qrBitmap(text, 600) }
    Box(modifier.size(size).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp), contentAlignment = Alignment.Center) {
        Image(bmp.asImageBitmap(), L("رمز المهمة", "Task code"), Modifier.fillMaxWidth().aspectRatioSquare())
        if (logo) Box(Modifier.size(size * 0.17f).clip(RoundedCornerShape(12.dp)).background(Color(0xFF13161D)).padding(6.dp)) { Logo(Modifier.fillMaxSize(), animate = false) }
    }
}

private fun Modifier.aspectRatioSquare() = this.aspectRatio(1f)

fun qrBitmap(text: String, px: Int): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, px, px, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.Q, EncodeHintType.MARGIN to 0, EncodeHintType.CHARACTER_SET to "UTF-8"))
    val pixels = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(pixels, m.width, m.height, Bitmap.Config.ARGB_8888)
}

class ShareOpts(val notes: Boolean, val steps: Boolean, val images: Boolean)

@Composable
fun ShareTaskSheet(
    f: ItemFull, stepCount: Int, imageCount: Int,
    code: (ShareOpts) -> String,
    onDismiss: () -> Unit,
    onFile: (ShareOpts) -> Unit, onBluetooth: (ShareOpts) -> Unit, onShare: (ShareOpts) -> Unit,
) {
    var asFile by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(f.item.notes.isNotBlank()) }
    var steps by remember { mutableStateOf(stepCount > 0) }
    var images by remember { mutableStateOf(false) }
    val opts = ShareOpts(notes, steps, images && asFile)
    NzSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("أرسل المهمة", "Send task"), style = T.h2, color = C.text, modifier = Modifier.weight(1f))
            Box(Modifier.width(150.dp)) { Segmented(listOf(false, true), asFile, { if (it) L("ملف", "File") else L("رمز", "Code") }) { asFile = it } }
        }
        Spacer(Modifier.height(12.dp))
        if (!asFile) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(22.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QrImage(code(opts), 240.dp)
                Text(L("اطلب من الآخر فتح «نظّملي» ومسح الرمز", "Ask them to open Nazzemli and scan"), style = T.smallBold, color = C.text, textAlign = TextAlign.Center)
                Text(L("تنتقل المهمة مع خطواتها وملاحظاتها، دون إنترنت", "The task moves with its steps and notes, offline"), style = T.caption, color = C.muted, textAlign = TextAlign.Center)
            }
        } else {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(22.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Description, null, tint = C.gold, modifier = Modifier.size(40.dp))
                Text(L("ملف نظّملي", "Nazzemli file"), style = T.bodyBold, color = C.text)
                Text(L("أرسله بواتساب أو بلوتوث، ويفتحه الآخر بنظّملي", "Send it by WhatsApp or Bluetooth; they open it in Nazzemli"), style = T.caption, color = C.muted, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Toggle(L("العنوان والنوع", "Title and type"), true) {}
            if (stepCount > 0) Toggle(L("الخطوات $stepCount", "$stepCount steps"), steps) { steps = !steps }
            if (f.item.notes.isNotBlank()) Toggle(L("الملاحظات", "Notes"), notes) { notes = !notes }
            if (imageCount > 0) Toggle(L("الصور", "Photos"), images && asFile, enabled = asFile) { images = !images }
        }
        if (imageCount > 0 && !asFile) Text(L("الصور أكبر من سعة الرمز، تُرسل مع الملف فقط", "Photos don't fit in a code; send a file"), style = T.tiny, color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShareBtn(Icons.Rounded.Description, L("ملف نظّملي", "Nazzemli file"), L("مع الصور", "with photos"), Modifier.weight(1f)) { onFile(ShareOpts(notes, steps, images)) }
            ShareBtn(Icons.Rounded.Bluetooth, L("بلوتوث", "Bluetooth"), L("لجهاز قريب", "nearby device"), Modifier.weight(1f)) { onBluetooth(ShareOpts(notes, steps, images)) }
            ShareBtn(Icons.Rounded.Share, L("مشاركة", "Share"), L("واتساب، بريد...", "WhatsApp, email..."), Modifier.weight(1f)) { onShare(opts) }
        }
    }
}

@Composable
private fun Toggle(text: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 36.dp).clip(CircleShape).background(if (on) C.gold.copy(alpha = 0.12f) else C.surfaceHi)
            .pressClick(enabled = enabled, role = Role.Checkbox, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(if (on) Icons.Rounded.Check else Icons.Rounded.Close, null, tint = if (on) C.gold else C.muted, modifier = Modifier.size(14.dp))
        Text(text, style = T.tinyBold, color = if (on) C.gold else if (enabled) C.textSoft else C.faint)
    }
}

@Composable
private fun ShareBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(16.dp))
            .pressClick(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, null, tint = C.gold, modifier = Modifier.size(20.dp))
        Text(title, style = T.smallBold, color = C.text)
        Text(sub, style = T.tiny, color = C.muted, maxLines = 1)
    }
}

/** المهام اللي ربطها بيعمل حلقة. waits=true: الحالية بتستنى X، فممنوع X يكون أصلاً ناطر الحالية (مباشرة أو بالسلسلة) */
fun cycleIds(selfId: String, links: List<ItemLink>, selfWaits: Boolean): Set<String> {
    val next = if (selfWaits) links.groupBy({ it.blockerId }, { it.blockedId }) else links.groupBy({ it.blockedId }, { it.blockerId })
    val seen = mutableSetOf<String>(); val q = ArrayDeque(listOf(selfId))
    while (q.isNotEmpty()) { val n = q.removeFirst(); next[n].orEmpty().forEach { if (seen.add(it)) q.add(it) } }
    // والمرتبطة أصلاً بنفس الاتجاه ما في داعي نعرضها كخيار
    val already = if (selfWaits) links.filter { it.blockedId == selfId }.map { it.blockerId } else links.filter { it.blockerId == selfId }.map { it.blockedId }
    return seen + already
}
