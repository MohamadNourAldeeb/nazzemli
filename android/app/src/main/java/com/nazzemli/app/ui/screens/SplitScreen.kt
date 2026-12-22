package com.nazzemli.app.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Priority
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.GhostButton
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.roseBackdrop
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.VoiceSplit
import kotlinx.coroutines.delay
import java.io.File

class SplitActions(
    val onClose: () -> Unit = {},
    val onToggle: (Int) -> Unit = {},
    val onRename: (Int, String) -> Unit = { _, _ -> },
    val onAccept: () -> Unit = {},
    val onSecondary: () -> Unit = {},
)

/** مراجعة المهام اللي طلعت من فويس أو حديث طويل */
@Composable
fun SplitPane(s: AppViewModel.SplitSession, a: SplitActions) {
    val chosen = s.drafts.count { it.include }
    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("إغلاق", "Close"), a.onClose)
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        s.from != null -> L("رسالة صوتية من ${s.from}", "Voice note from ${s.from}")
                        s.loading -> L("أفهم حديثك...", "Understanding...")
                        else -> L("استخرجتُ ${s.drafts.size} من حديثك", "Found ${s.drafts.size} in what you said")
                    },
                    style = T.h2, color = C.text,
                )
                Text(
                    if (s.loading) L("لحظة، أحوّل الكلام إلى مهام", "One moment") else if (s.from != null) L("استخرجتُ منها ${s.drafts.size} مهام", "${s.drafts.size} tasks found") else L("راجعها، واحذف ما لا تريده", "Review and untick what you don't want"),
                    style = T.caption, color = C.muted,
                )
            }
        }
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            s.audio?.let { f -> item(key = "audio") { AudioRow(f, s.from) } }
            if (s.transcript.isNotBlank() && s.audio != null) item(key = "text") { Transcript(s.transcript) }
            if (s.loading) item(key = "load") {
                Row(Modifier.fillMaxWidth().padding(30.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(color = C.gold, strokeWidth = 3.dp, modifier = Modifier.size(32.dp)) }
            }
            s.error?.let { e -> item(key = "err") {
                Text(e, style = T.small, color = C.bug, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.bug.copy(alpha = 0.08f)).padding(16.dp))
            } }
            itemsIndexed(s.drafts, key = { i, _ -> "d$i" }) { i, d -> DraftCard(d, i, a) }
            if (s.audio != null && s.drafts.isNotEmpty()) item(key = "note") {
                Text(L("يبقى التسجيل مرفقاً بكل مهمة، لتعود إليه إن نسيت شيئاً", "The recording stays attached to each task"), style = T.tiny, color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                if (s.audio != null) L("احفظ الرسالة الصوتية فقط", "Save voice note only") else L("كلها إلى الوارد", "All to inbox"),
                a.onSecondary, Modifier.weight(1f).heightIn(min = 54.dp), if (s.audio != null) null else Icons.Rounded.Inbox,
            )
            PrimaryButton(
                when (chosen) { 0 -> L("اختر مهمة", "Pick one"); 1 -> L("أضفها", "Add it"); 2 -> L("أضف الاثنتين", "Add both"); 3 -> L("أضف الثلاث", "Add all 3"); else -> L("أضف الـ$chosen", "Add $chosen") },
                a.onAccept, Modifier.weight(1.3f), Icons.Rounded.DoneAll, enabled = chosen > 0 && !s.loading,
            )
        }
    }
}

@Composable
private fun DraftCard(d: VoiceSplit.Draft, i: Int, a: SplitActions) {
    var editing by remember { mutableStateOf(false) }
    var title by remember(d.title) { mutableStateOf(d.title) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface)
            .border(1.dp, if (d.include) C.lineHi else C.line, RoundedCornerShape(18.dp)).padding(12.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).pressClick(role = Role.Checkbox) { a.onToggle(i) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (d.include) C.gold else Color.Transparent)
                    .border(1.5.dp, if (d.include) C.gold else C.lineHi, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) { if (d.include) Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(16.dp)) }
        }
        Column(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(d.type.label, style = T.tinyBold, color = C.type(d.type),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.type(d.type).copy(alpha = 0.13f)).padding(horizontal = 8.dp, vertical = 2.dp))
                if (editing) BasicTextField(
                    title, { title = it }, textStyle = T.bodyBold.copy(color = C.text), cursorBrush = SolidColor(C.gold), modifier = Modifier.weight(1f),
                ) else Text(d.title, style = T.bodyBold, color = if (d.include) C.text else C.muted, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                d.deadline?.let { Meta(Icons.Rounded.CalendarMonth, Format.relative(it), C.gold) }
                if (d.priority == Priority.URGENT) Meta(Icons.Rounded.Flag, Priority.URGENT.label, C.bug)
                d.person?.let { Meta(Icons.Rounded.Person, it, C.follow) }
                d.project?.let { Meta(Icons.Rounded.Folder, it, C.idea) }
                if (d.afterPrevious) Meta(Icons.Rounded.Link, L("بعد المهمة السابقة", "After the previous one"), C.task)
            }
        }
        Icon(
            if (editing) Icons.Rounded.Check else Icons.Rounded.Edit, if (editing) L("حفظ", "Save") else L("تعديل", "Edit"), tint = C.muted,
            modifier = Modifier.size(40.dp).clip(CircleShape).pressClick {
                if (editing && title.isNotBlank()) a.onRename(i, title.trim())
                editing = !editing
            }.padding(10.dp),
        )
    }
}

@Composable
private fun Meta(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, style = T.tinyBold, color = color)
    }
}

@Composable
private fun Transcript(text: String) {
    var full by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row {
            Text(L("ماذا قال", "What was said"), style = T.smallBold, color = C.textSoft, modifier = Modifier.weight(1f))
            Text(L("حُوِّل إلى نص", "Transcribed"), style = T.tiny, color = C.muted)
        }
        Text(text, style = T.body, color = C.text, maxLines = if (full) Int.MAX_VALUE else 5, overflow = TextOverflow.Ellipsis)
        if (!full && text.length > 180) Text(L("اعرض النص كاملاً", "Show full text"), style = T.smallBold, color = C.gold, modifier = Modifier.pressClick { full = true }.padding(vertical = 4.dp))
    }
}

/** مشغّل صغير مع موجة شكلية */
@Composable
private fun AudioRow(f: File, from: String?) {
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableFloatStateOf(0f) }
    val player = remember(f) { runCatching { MediaPlayer().apply { setDataSource(f.absolutePath); prepare() } }.getOrNull() }
    DisposableEffect(player) { onDispose { player?.release() } }
    LaunchedEffect(playing) {
        while (playing && player != null) {
            pos = player.currentPosition / player.duration.coerceAtLeast(1).toFloat()
            if (!player.isPlaying) { playing = false; pos = 0f }
            delay(120)
        }
    }
    val dur = player?.duration ?: 0
    val bars = remember(f) { val r = java.util.Random(f.length()); List(34) { 0.25f + r.nextFloat() * 0.75f } }
    val gold = C.gold; val dim = C.lineHi
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (from != null) Box(Modifier.size(36.dp).clip(CircleShape).background(C.follow.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
            Text(from.take(1), style = T.smallBold, color = Color(0xFF10131B))
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.15f)).pressClick {
                player ?: return@pressClick
                if (player.isPlaying) { player.pause(); playing = false } else { player.start(); playing = true }
            },
            contentAlignment = Alignment.Center,
        ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) L("إيقاف", "Pause") else L("تشغيل", "Play"), tint = C.gold) }
        Canvas(Modifier.weight(1f).height(30.dp)) {
            val w = size.width / bars.size
            bars.forEachIndexed { i, h ->
                // من اليمين لليسار
                val x = size.width - (i + 1) * w
                val on = (i + 0.5f) / bars.size <= pos
                drawRoundRect(if (on) gold else dim, Offset(x + w * 0.25f, size.height * (1 - h) / 2), Size(w * 0.5f, size.height * h), CornerRadius(w))
            }
        }
        Text("%d:%02d".format(dur / 60000, dur / 1000 % 60), style = T.tiny, color = C.muted)
    }
}
