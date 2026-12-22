package com.nazzemli.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.nazzemli.desktop.sync.*
import com.nazzemli.desktop.util.Format
import kotlinx.coroutines.delay

private sealed interface SyncUi {
    data class Showing(val session: LanServer.Session) : SyncUi
    data class Working(val p: Progress) : SyncUi
    data class Finished(val s: SyncSummary) : SyncUi
    data class Failed(val message: String) : SyncUi
    data object NoNetwork : SyncUi
}

@Composable
fun SyncDialog(state: AppState) {
    var ui by remember { mutableStateOf<SyncUi?>(null) }
    var generation by remember { mutableStateOf(0) }
    fun close() { state.lan.stop(); state.syncOpen = false }

    LaunchedEffect(generation) {
        if (LanServer.lanAddresses().isEmpty()) { ui = SyncUi.NoNetwork; return@LaunchedEffect }
        val session = state.lan.start(
            onProgress = { ui = SyncUi.Working(it) },
            onDone = { ui = SyncUi.Finished(it) },
            onError = { e -> if (e is LanServer.TimeoutException) generation++ else ui = SyncUi.Failed(e.message ?: e.javaClass.simpleName) },
        )
        ui = SyncUi.Showing(session)
    }
    DisposableEffect(Unit) { onDispose { state.lan.stop() } }

    val step = when (ui) { is SyncUi.Working -> 1; is SyncUi.Finished -> 2; else -> 0 }
    Modal(::close, 780.dp) {
        ModalHeader(Icons.Rounded.Devices, if (step == 2) tr("ما الذي تغيّر", "What changed") else tr("مزامنة مع الهاتف", "Sync with phone"),
            when (step) { 0 -> tr("امسح الرمز بهاتفك لتبدأ", "Scan the code with your phone"); 1 -> tr("لا تغلق التطبيق على أيّ من الجهازين", "Keep the app open on both"); else -> tr("المزامنة اكتملت", "Sync complete") }, ::close) {
            Stepper(step)
        }
        when (val u = ui) {
            null -> Box(Modifier.fillMaxWidth().height(300.dp))
            is SyncUi.Showing -> QrStep(u.session) { generation++ }
            is SyncUi.Working -> WorkingStep(u.p)
            is SyncUi.Finished -> SummaryStep(u.s)
            is SyncUi.Failed -> Message(Icons.Rounded.ErrorOutline, C.coral, tr("انقطعت المزامنة", "Sync stopped"), u.message)
            SyncUi.NoNetwork -> Message(Icons.Rounded.WifiOff, C.orange, tr("الحاسوب غير متصل بشبكة", "This computer isn't on a network"),
                tr("اتصل بالواي فاي نفسه الذي يتصل به الهاتف، ثم أعد المحاولة. أو فعّل Google Drive من الإعدادات.", "Join the same Wi-Fi as your phone and try again, or turn on Google Drive in Settings."))
        }
        HLine()
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (ui) {
                is SyncUi.Finished -> {
                    Txt(tr("إذا عُدّل الشيء نفسه على الجهازين، يُعتمد آخر تعديل.", "If the same thing changed on both, the latest edit wins."), T.small, C.muted, modifier = Modifier.weight(1f))
                    PrimaryButton(tr("تم", "Done"), hint = "Enter") { close() }
                }
                is SyncUi.Failed, SyncUi.NoNetwork -> { Spacer(Modifier.weight(1f)); GhostButton(tr("إغلاق", "Close")) { close() }; PrimaryButton(tr("حاول مجدداً", "Try again"), Icons.Rounded.Refresh) { ui = null; generation++ } }
                else -> {
                    Icon(Icons.Rounded.Wifi, null, tint = C.teal, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                    Txt(tr("متصل بالشبكة · ", "On the network · ") + (LanServer.lanAddresses().firstOrNull() ?: ""), T.small, C.muted, modifier = Modifier.weight(1f))
                    GhostButton(tr("إلغاء", "Cancel"), hint = "Esc") { close() }
                }
            }
        }
    }
}

@Composable
private fun Stepper(step: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        listOf(tr("الربط", "Pair"), tr("المزامنة", "Sync"), tr("الملخص", "Summary")).forEachIndexed { i, label ->
            if (i > 0) Box(Modifier.width(22.dp).height(1.dp).background(C.border).padding(horizontal = 4.dp))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (i < step) C.accent else if (i == step) C.accent.copy(alpha = 0.2f) else C.raised), contentAlignment = Alignment.Center) {
                if (i < step) Icon(Icons.Rounded.Check, null, tint = C.accentInk, modifier = Modifier.size(14.dp)) else Txt("${i + 1}", T.tiny, if (i == step) C.accent else C.muted)
            }
            Spacer(Modifier.width(6.dp)); Txt(label, T.small, if (i <= step) C.text else C.muted)
        }
    }
}

@Composable
private fun QrStep(session: LanServer.Session, refresh: () -> Unit) {
    var left by remember(session) { mutableStateOf(((session.code.x - System.currentTimeMillis()) / 1000).toInt()) }
    LaunchedEffect(session) { while (left > 0) { delay(1000); left = ((session.code.x - System.currentTimeMillis()) / 1000).toInt().coerceAtLeast(0) } }
    Row(Modifier.padding(28.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            StepLine(1, tr("افتح «نظّملي» في هاتفك", "Open Nazzemli on your phone"), tr("على الشبكة نفسها التي يتصل بها الحاسوب", "On the same Wi-Fi as this computer"))
            StepLine(2, tr("اضغط «مزامنة» بجانب صورتك", "Tap \"Sync\" next to your photo"), tr("تفتح الكاميرا مباشرة", "The camera opens"))
            StepLine(3, tr("وجّه الكاميرا نحو الرمز", "Point it at the code"), tr("تبدأ المزامنة فوراً", "Sync starts right away"))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.raised).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    val frac = left / 120f; val col = C.accent; val track = C.selected
                    Canvas(Modifier.size(42.dp)) { val s = 4.dp.toPx(); drawArc(track, 0f, 360f, false, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), style = Stroke(s)); drawArc(col, -90f, 360f * frac, false, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), style = Stroke(s, cap = StrokeCap.Round)) }
                    Txt("%d:%02d".format(left / 60, left % 60), T.tiny, C.accent)
                }
                Spacer(Modifier.width(12.dp))
                Txt(tr("الرمز صالح لدقيقتين ثم يتجدّد تلقائياً", "Valid for 2 minutes, then it renews"), T.small, C.text2, modifier = Modifier.weight(1f))
                Txt(tr("جدّده الآن", "Renew now"), T.smallB, C.accent, modifier = Modifier.clickableHand(onClick = refresh))
            }
        }
        Spacer(Modifier.width(28.dp))
        QrImage(session.qrText)
    }
}

@Composable
private fun StepLine(n: Int, title: String, sub: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(C.accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { Txt("$n", T.smallB, C.accent) }
        Spacer(Modifier.width(12.dp)); Column { Txt(title, T.bodyB); Txt(sub, T.small, C.muted) }
    }
}

@Composable
private fun QrImage(text: String) {
    val matrix = remember(text) {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.Q, EncodeHintType.MARGIN to 0, EncodeHintType.CHARACTER_SET to "UTF-8"))
    }
    val ink = Color(0xFF0B0D12)
    Box(Modifier.size(300.dp).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(20.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val n = matrix.width; val cell = size.minDimension / n
            for (y in 0 until n) for (x in 0 until n) if (matrix.get(x, y)) drawRect(ink, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(ink), contentAlignment = Alignment.Center) { Logo(30.dp) }
    }
}

@Composable
private fun WorkingStep(p: Progress) {
    Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Rounded.Sync, null, tint = C.accent, modifier = Modifier.size(44.dp))
        Txt(tr("جارٍ التزامن…", "Syncing…"), T.h2)
        ProgressLine(tr("المهام", "Tasks"), if (p.stage == Progress.Stage.CONNECTING) 0f else if (p.stage == Progress.Stage.TASKS && p.tasksTotal > 0) p.tasksDone / p.tasksTotal.toFloat() else if (p.stage == Progress.Stage.TASKS) 0.5f else 1f)
        ProgressLine(tr("الصور والفيديو", "Photos & videos") + if (p.filesTotal > 0) " · ${p.filesDone}/${p.filesTotal}" else "",
            if (p.stage == Progress.Stage.FILES) (if (p.filesTotal == 0) 1f else p.filesDone / p.filesTotal.toFloat()) else if (p.stage == Progress.Stage.DONE) 1f else 0f)
        Txt(tr("المزامنة الأولى أبطأ قليلاً لأنها ترسل كل شيء، وبعدها تُرسل التغييرات فقط.", "The first sync is slower because it sends everything; after that only changes travel."), T.small, C.muted)
    }
}

@Composable
private fun ProgressLine(label: String, f: Float) {
    Column(Modifier.width(460.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row { Txt(label, T.body, modifier = Modifier.weight(1f)); Txt("${(f * 100).toInt()}%", T.small, C.muted) }
        LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = C.accent, trackColor = C.selected)
    }
}

@Composable
private fun SummaryStep(s: SyncSummary) {
    Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(C.teal.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = C.teal, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Txt(tr("أصبح الجهازان متطابقين", "Both devices now match"), T.h2)
                Txt("${s.peerName} · ${Format.relative(s.at)} · " + tr("خلال ${maxOf(1, s.tookMs / 1000)} ثانية", "in ${maxOf(1, s.tookMs / 1000)} s"), T.small, C.muted)
            }
            Pill(if (s.route == Route.DRIVE.name) tr("عبر Google Drive", "Via Google Drive") else tr("عبر الواي فاي", "Via Wi-Fi"), C.teal, icon = if (s.route == Route.DRIVE.name) Icons.Rounded.AddToDrive else Icons.Rounded.Wifi)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(Icons.Rounded.AddCircle, s.added, tr("جديدة", "New"), C.blue, Modifier.weight(1f))
            Stat(Icons.Rounded.CheckCircle, s.done, tr("أُنجزت، الحمد لله", "Done"), C.teal, Modifier.weight(1f))
            Stat(Icons.Rounded.Edit, s.edited, tr("عُدّلت", "Edited"), C.accent, Modifier.weight(1f))
            Stat(Icons.Rounded.Delete, s.deleted, tr("حُذفت", "Deleted"), C.coral, Modifier.weight(1f))
        }
        if (s.lines.isEmpty()) Txt(tr("لم يتغيّر شيء منذ آخر مزامنة.", "Nothing changed since the last sync."), T.body, C.muted)
        s.lines.forEach { l ->
            val (icon, col, verb) = when (l.kind) {
                "NEW" -> Triple(Icons.Rounded.AddCircle, C.blue, tr("جديدة", "New"))
                "DONE" -> Triple(Icons.Rounded.CheckCircle, C.teal, tr("أُنجزت", "Done"))
                "DELETED" -> Triple(Icons.Rounded.Delete, C.coral, tr("حُذفت", "Deleted"))
                else -> Triple(Icons.Rounded.Edit, C.accent, tr("عُدّلت", "Edited"))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = col, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp))
                Txt("$verb: «${l.title}»", T.body, maxLines = 1, modifier = Modifier.weight(1f))
                Txt(if (l.fromPeer) tr("من الهاتف", "From phone") else tr("من الحاسوب", "From computer"), T.small, C.muted)
            }
            HLine()
        }
        if (s.filesReceived > 0) Txt(tr("وصلت ${s.filesReceived} صورة/فيديو من الهاتف", "${s.filesReceived} photos/videos arrived from the phone"), T.small, C.muted)
    }
}

@Composable
private fun Stat(icon: androidx.compose.ui.graphics.vector.ImageVector, n: Int, label: String, color: Color, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.08f)).border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp))
        Column { Txt("$n", T.h3, color); Txt(label, T.tiny, C.text2, maxLines = 1) }
    }
}

@Composable
private fun Message(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(44.dp)); Txt(title, T.h2); Txt(body, T.body, C.muted)
    }
}
