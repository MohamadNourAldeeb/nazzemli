package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.components.fadingTopEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nazzemli.app.sync.PeerInfo
import com.nazzemli.app.sync.Progress
import com.nazzemli.app.sync.SyncSummary
import com.nazzemli.app.ui.components.GhostButton
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.roseBackdrop
import com.nazzemli.app.util.Format

class SyncHomeActions(
    val onBack: () -> Unit = {},
    val onSyncNow: () -> Unit = {},
    val onForget: (String) -> Unit = {},
    val onDriveToggle: (Boolean) -> Unit = {},
    val onDriveSync: () -> Unit = {},
)

/** حالة Google Drive كما تظهر في شاشة المزامنة */
data class DriveState(val on: Boolean = false, val hasKey: Boolean = false, val last: Long? = null, val needsAuth: Boolean = false)

/** مزامنة مع الحاسوب: آخر مزامنة، زامن الآن، الأجهزة المربوطة، و Google Drive */
@Composable
fun SyncHomePane(lastSync: Long?, lastPeer: String?, peers: List<PeerInfo>, now: Long, a: SyncHomeActions, drive: DriveState = DriveState()) {
    var showPeers by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        // الهيدر ثابت، والمحتوى وحده يتحرّك تحته
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), a.onBack)
                Text(L("المزامنة", "Sync"), style = T.h2, color = C.text)
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).fadingTopEdge(),
        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(C.gold.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Laptop, null, tint = C.gold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(L("مزامنة مع الحاسوب", "Sync with computer"), style = T.bodyBold, color = C.text)
                        Text(
                            if (lastSync == null) L("لم تُزامن بعد", "Never synced")
                            else L("آخر مرة ", "Last ") + Format.relative(lastSync) + (lastPeer?.let { " · $it" } ?: ""),
                            style = T.tiny, color = C.muted,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(L("زامن الآن", "Sync now"), a.onSyncNow, Modifier.weight(1f), Icons.Rounded.QrCodeScanner)
                    GhostButton(L("الأجهزة المربوطة", "Linked devices"), { showPeers = !showPeers }, Modifier.weight(1f).heightIn(min = 54.dp), Icons.Rounded.Devices)
                }
                if (showPeers) {
                    if (peers.isEmpty()) Text(L("لا أجهزة بعد. امسح الرمز من الحاسوب لتربطه.", "No devices yet."), style = T.caption, color = C.muted)
                    peers.forEach { p ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.surfaceHi).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (p.platform == "android") Icons.Rounded.Smartphone else Icons.Rounded.Laptop, null, tint = C.textSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = T.smallBold, color = C.text)
                                Text(L("آخر مزامنة ", "Last ") + Format.relative(p.lastSync), style = T.tiny, color = C.muted)
                            }
                            Text(L("انسَ", "Forget"), style = T.tinyBold, color = C.bug, modifier = Modifier.clip(CircleShape).pressClick { a.onForget(p.id) }.padding(10.dp))
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                // Drive: حين لا يكون الجهازان على الشبكة نفسها. يحتاج مزامنة واي فاي واحدة قبلها (لتبادل المفتاح)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(C.task.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AddToDrive, null, tint = C.task)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(L("عبر Google Drive", "Via Google Drive"), style = T.bodyBold, color = C.text)
                        Text(
                            when {
                                !drive.hasKey -> L("زامن مرة عبر الواي فاي أولاً، ثم فعّله", "Sync once over Wi-Fi first, then turn it on")
                                drive.on && drive.needsAuth -> L("انتهى الإذن. اضغط «زامن عبر Drive»", "Access ended. Tap “Sync via Drive”")
                                drive.on && drive.last != null -> L("آخر مرة ", "Last ") + Format.relative(drive.last) + L(" · تلقائياً كل ربع ساعة", " · automatic every 15 min")
                                drive.on -> L("مفعّل · تلقائياً كل ربع ساعة", "On · automatic every 15 min")
                                else -> L("حين لا تكونان على الشبكة نفسها، مشفّرة بالكامل", "When not on the same network, fully encrypted")
                            },
                            style = T.tiny, color = if (drive.on && drive.needsAuth) C.bug else C.muted,
                        )
                    }
                    Switch(drive.on, { a.onDriveToggle(it) }, enabled = drive.hasKey || drive.on,
                        colors = SwitchDefaults.colors(checkedTrackColor = C.gold, checkedThumbColor = C.bg))
                }
                if (drive.on) GhostButton(L("زامن عبر Drive الآن", "Sync via Drive now"), a.onDriveSync, Modifier.fillMaxWidth().heightIn(min = 50.dp), Icons.Rounded.AddToDrive)
            }
        }
        val days = lastSync?.let { ((now - it) / Format.DAY).toInt() }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Schedule, null, tint = if ((days ?: 0) >= 1) C.gold else C.muted, modifier = Modifier.size(18.dp))
                Text(
                    if (days != null && days >= 1) L("مرّ ${if (days == 1) "يوم" else "$days أيام"} دون مزامنة. افتح «مزامنة مع الهاتف» في الحاسوب وامسح الرمز.", "$days day(s) without sync.")
                    else L("إذا مرّ يوم دون مزامنة، يظهر هنا تذكير صغير: «مزامنة مع الحاسوب؟»", "If a day passes without sync, a small reminder shows here."),
                    style = T.caption, color = C.textSoft,
                )
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Step(1, L("في الحاسوب افتح «مزامنة مع الهاتف»، فيظهر رمز.", "On the computer open “Sync with phone” to show a code."))
                Step(2, L("اضغط «زامن الآن» ووجّه الكاميرا نحو الرمز.", "Tap “Sync now” and point the camera at it."))
                Step(3, L("الجهازان على الواي فاي نفسه، والبيانات تنتقل مشفّرة بينهما مباشرة.", "Both on the same Wi-Fi; data moves encrypted, directly."))
            }
        }
    }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Text("$n", style = T.tinyBold, color = C.gold, textAlign = TextAlign.Center, modifier = Modifier.size(20.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.14f)))
        Text(text, style = T.caption, color = C.textSoft)
    }
}

/** شاشة "جارٍ التزامن" */
@Composable
fun SyncRunningPane(peer: String, p: Progress, onStop: () -> Unit) {
    val t by rememberInfiniteTransition(label = "dots").animateFloat(0f, 4f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "d")
    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding().navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Text(L("جارٍ التزامن", "Syncing"), style = T.h2, color = C.text)
        Text(L("أبقِ الجهازين متقاربين ومفتوحين", "Keep both devices close and awake"), style = T.caption, color = C.muted)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            DeviceBox(Icons.Rounded.Smartphone)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (i == t.toInt() % 4) C.gold else C.lineHi)) }
            }
            DeviceBox(Icons.Rounded.Laptop)
        }
        if (peer.isNotBlank()) Text(peer, style = T.tiny, color = C.muted, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val tasksDone = p.stage == Progress.Stage.FILES || p.stage == Progress.Stage.DONE
            Bar(Icons.Rounded.Checklist, L("المهام", "Tasks"),
                if (p.stage == Progress.Stage.CONNECTING) L("أتّصل...", "Connecting...") else if (tasksDone) L("اكتملت", "Done") else "${p.tasksDone} / ${p.tasksTotal}",
                when { tasksDone -> 1f; p.tasksTotal == 0 -> 0.1f; else -> p.tasksDone / p.tasksTotal.toFloat() }, C.follow)
            Bar(Icons.Rounded.PhotoLibrary, L("الصور والفيديو", "Photos & video"),
                if (p.stage == Progress.Stage.FILES) "${p.filesDone} / ${p.filesTotal}" else if (p.stage == Progress.Stage.DONE) L("اكتملت", "Done") else L("بالانتظار", "Waiting"),
                when { p.stage == Progress.Stage.DONE -> 1f; p.stage == Progress.Stage.FILES && p.filesTotal > 0 -> p.filesDone / p.filesTotal.toFloat(); p.stage == Progress.Stage.FILES -> 1f; else -> 0f }, C.gold)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.task.copy(alpha = 0.08f)).border(1.dp, C.task.copy(alpha = 0.3f), RoundedCornerShape(16.dp)).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Info, null, tint = C.task, modifier = Modifier.size(18.dp))
            Text(L("المزامنة الأولى أبطأ لأنها ترسل كل شيء. بعدها تُرسل التغييرات فقط خلال ثوانٍ.", "The first sync is slower; after that only changes are sent."), style = T.caption, color = C.textSoft)
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Wifi, null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(L("عبر الواي فاي · مباشرة بين الجهازين", "Over Wi-Fi · directly between devices"), style = T.tiny, color = C.muted)
        }
        Spacer(Modifier.weight(1f))
        GhostButton(L("أوقف المزامنة", "Stop sync"), onStop, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DeviceBox(icon: ImageVector) {
    Box(Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = C.text, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun Bar(icon: ImageVector, label: String, value: String, pct: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Text(label, style = T.smallBold, color = C.text, modifier = Modifier.weight(1f))
            Text(value, style = T.tinyBold, color = color)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(C.chip)) {
            Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(color))
        }
    }
}

/** "أصبح الجهازان متطابقين" */
@Composable
fun SyncSummaryPane(s: SyncSummary, onOk: () -> Unit) {
    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding().navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(C.follow.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, null, tint = C.follow, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(L("أصبح الجهازان متطابقين", "Both devices match"), style = T.h2, color = C.text)
        Text(L("الهاتف و\u2066${s.peerName}\u2069 · ", "Phone and ${s.peerName} · ") + Format.relative(s.at) + L(" · خلال ${(s.tookMs / 1000).coerceAtLeast(1)} ثوانٍ", " · ${(s.tookMs / 1000).coerceAtLeast(1)}s"),
            style = T.caption, color = C.muted, textAlign = TextAlign.Center)
        Row(
            Modifier.padding(top = 10.dp).clip(CircleShape).background(C.follow.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Wifi, null, tint = C.follow, modifier = Modifier.size(14.dp))
            Text(L("عبر الواي فاي", "Over Wi-Fi"), style = T.tinyBold, color = C.follow)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat4(Icons.Rounded.AddCircle, s.added, L("جديد", "New"), C.task, Modifier.weight(1f))
            Stat4(Icons.Rounded.CheckCircle, s.done, L("أُنجزت", "Done"), C.follow, Modifier.weight(1f))
            Stat4(Icons.Rounded.Delete, s.deleted, L("حُذفت", "Deleted"), C.bug, Modifier.weight(1f))
            Stat4(Icons.Rounded.Edit, s.edited, L("عُدّلت", "Edited"), C.gold, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        if (s.lines.isNotEmpty()) Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp)).padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Autorenew, null, tint = C.gold, modifier = Modifier.size(18.dp))
                Text(L("ما الذي تغيّر", "What changed"), style = T.smallBold, color = C.text, modifier = Modifier.weight(1f))
                Text(L("${s.total} تغيير", "${s.total} changes"), style = T.tinyBold, color = C.gold,
                    modifier = Modifier.clip(CircleShape).background(C.gold.copy(alpha = 0.12f)).padding(horizontal = 8.dp))
            }
            LazyColumn(Modifier.padding(top = 8.dp)) {
                items(s.lines) { l ->
                    val (icon, color, verb) = when (l.kind) {
                        "NEW" -> Triple(Icons.Rounded.AddCircle, C.task, L("جديدة", "New"))
                        "DONE" -> Triple(Icons.Rounded.CheckCircle, C.follow, L("أُنجزت", "Done"))
                        "DELETED" -> Triple(Icons.Rounded.Delete, C.bug, L("حُذفت", "Deleted"))
                        else -> Triple(Icons.Rounded.Edit, C.gold, L("عُدّلت", "Edited"))
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
                        Text("$verb: «${l.title}»", style = T.small, color = C.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(if (l.fromPeer) L("من الحاسوب", "from computer") else L("من الهاتف", "from phone"), style = T.tiny, color = C.muted)
                    }
                }
            }
            Text(L("إذا عُدّل الشيء نفسه على الجهازين، يُعتمد آخر تعديل.", "If the same thing changed on both, the latest edit wins."), style = T.tiny, color = C.muted, modifier = Modifier.padding(top = 6.dp))
        } else Text(L("لا تغييرات جديدة، كل شيء كان متطابقاً.", "Nothing new; everything already matched."), style = T.small, color = C.muted)
        Spacer(Modifier.weight(1f))
        PrimaryButton(L("حسناً", "OK"), onOk, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Stat4(icon: ImageVector, n: Int, label: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.1f)).border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(16.dp)).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text("$n", style = T.h3, color = C.text)
        Text(label, style = T.tiny, color = C.textSoft)
    }
}

/** فشل */
@Composable
fun SyncFailedPane(message: String, onRetry: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding().navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.ErrorOutline, null, tint = C.bug, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(L("لم تكتمل المزامنة", "Sync didn't finish"), style = T.h2, color = C.text)
        Text(message, style = T.small, color = C.textSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Text(L("لم يتغيّر شيء ناقص: ما وصل يبقى، والباقي يكتمل في المرة القادمة.", "Nothing is half-applied; the rest finishes next time."), style = T.tiny, color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.weight(1f))
        PrimaryButton(L("امسح الرمز مجدداً", "Scan again"), onRetry, Modifier.fillMaxWidth(), Icons.Rounded.QrCodeScanner)
        Spacer(Modifier.height(10.dp))
        GhostButton(L("إغلاق", "Close"), onClose, Modifier.fillMaxWidth())
    }
}

@Composable
fun SyncScanBottom(lastSync: Long?, lastPeer: String?) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(22.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.Laptop, null, tint = C.gold)
        Column(Modifier.weight(1f)) {
            Text(L("آخر مزامنة: ", "Last sync: ") + (lastSync?.let { Format.relative(it) } ?: L("لم تتم بعد", "never")) + (lastPeer?.let { " · $it" } ?: ""), style = T.smallBold, color = C.text)
            Text(L("الجهازان على الشبكة نفسها. وإن لم يكونا، فعبر Google Drive", "Both on the same network, or via Google Drive"), style = T.tiny, color = C.muted)
        }
    }
}
