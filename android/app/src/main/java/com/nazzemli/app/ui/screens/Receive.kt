package com.nazzemli.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Priority
import com.nazzemli.app.ui.components.GhostButton
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Recurrence
import com.nazzemli.app.util.TaskShare
import java.util.concurrent.Executors

/**
 * شاشة مسح الرمز بالكاميرا (كله على الجهاز، ML Kit المضمّن بالتطبيق، بدون إنترنت).
 * [onCode] بيرجع true إذا الرمز مقبول ومنوقف المسح.
 */
@Composable
fun ScanScreen(
    title: String,
    hint: String,
    sub: String,
    onClose: () -> Unit,
    onCode: (String) -> Boolean,
    bottom: @Composable () -> Unit = {},
) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    var torch by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }

    Box(Modifier.fillMaxSize().background(Color(0xFF07090D))) {
        if (granted) CameraPreview(onCode) { camera = it }
        // تعتيم حول المربع
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color.Black.copy(alpha = 0.45f))
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Rounded.Close, L("إغلاق", "Close"), onClose)
                Text(title, style = T.h3, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconBtn(if (torch) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff, L("الضوء", "Torch"), {
                    torch = !torch; camera?.cameraControl?.enableTorch(torch)
                })
            }
            Spacer(Modifier.weight(0.6f))
            ScanFrame(Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(20.dp))
            Text(if (granted) hint else L("اسمح باستخدام الكاميرا لمسح الرمز", "Allow the camera to scan the code"), style = T.bodyBold, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(sub, style = T.caption, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            if (!granted) GhostButton(L("اسمح بالكاميرا", "Allow camera"), { ask.launch(Manifest.permission.CAMERA) }, Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp))
            Spacer(Modifier.weight(1f))
            bottom()
        }
    }
}

@Composable
fun ScanFrame(modifier: Modifier = Modifier) {
    val line by rememberInfiniteTransition(label = "scan").animateFloat(0.08f, 0.92f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "y")
    val gold = C.gold
    Canvas(modifier.size(260.dp)) {
        val l = size.width * 0.16f; val w = 4.dp.toPx(); val r = w / 2
        fun c(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(gold, Offset(x, y), Offset(x + dx * l, y), w, StrokeCap.Round)
            drawLine(gold, Offset(x, y), Offset(x, y + dy * l), w, StrokeCap.Round)
        }
        c(r, r, 1f, 1f); c(size.width - r, r, -1f, 1f); c(r, size.height - r, 1f, -1f); c(size.width - r, size.height - r, -1f, -1f)
        drawLine(gold.copy(alpha = 0.9f), Offset(size.width * 0.06f, size.height * line), Offset(size.width * 0.94f, size.height * line), 2.dp.toPx())
    }
}

@Composable
private fun CameraPreview(onCode: (String) -> Boolean, onCamera: (androidx.camera.core.Camera) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val exec = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()) }
    var done by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { scanner.close(); exec.shutdown() } }
    AndroidView(
        factory = { c ->
            val view = PreviewView(c).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val future = ProcessCameraProvider.getInstance(c)
            future.addListener({
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analysis.setAnalyzer(exec) { proxy ->
                    val media = proxy.image
                    if (media == null || done) { proxy.close(); return@setAnalyzer }
                    scanner.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                        .addOnSuccessListener { codes ->
                            val text = codes.firstNotNullOfOrNull { it.rawValue }
                            if (text != null && !done && onCode(text)) done = true
                        }
                        .addOnCompleteListener { proxy.close() }
                }
                runCatching {
                    provider.unbindAll()
                    onCamera(provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis))
                }
            }, ContextCompat.getMainExecutor(c))
            view
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/** بطاقة "أرسل لك فلان مهمة": معاينة قبل الاستلام */
@Composable
fun IncomingCard(
    p: TaskShare.Payload,
    projectExists: Boolean,
    imageCount: Int,
    onLater: () -> Unit,
    onAccept: (intoProject: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var intoProject by remember { mutableStateOf(p.project != null) }
    val type = TaskShare.typeOf(p); val prio = TaskShare.priorityOf(p)
    Column(
        modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(26.dp)).background(C.pick(0xFF12151C, 0xFFFCF9FA))
            .border(1.dp, C.lineHi, RoundedCornerShape(26.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val from = p.from.ifBlank { L("زميل", "A colleague") }
            Box(Modifier.size(34.dp).clip(CircleShape).background(C.task.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                Text(from.take(1), style = T.smallBold, color = Color(0xFF10131B))
            }
            Column(Modifier.weight(1f)) {
                Text(L("أرسل لك $from مهمة", "$from sent you a task"), style = T.smallBold, color = C.text)
                if (p.project != null) Text(L("من مشروع «${p.project}» لديه", "From their “${p.project}” project"), style = T.tiny, color = C.muted)
            }
            Row(
                Modifier.clip(CircleShape).background(C.follow.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = C.follow, modifier = Modifier.size(14.dp))
                Text(L("تمّت القراءة", "Read"), style = T.tinyBold, color = C.follow)
            }
        }
        // المهمة نفسها
        val urgent = prio == Priority.URGENT
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (urgent) C.bug.copy(alpha = 0.05f) else C.surface)
                .border(1.dp, if (urgent) C.bug.copy(alpha = 0.35f) else C.lineHi, RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(p.title, style = T.bodyBold, color = C.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (type != ItemType.TASK) Text(type.label, style = T.tinyBold, color = C.type(type),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.type(type).copy(alpha = 0.13f)).padding(horizontal = 8.dp, vertical = 2.dp))
                if (prio != Priority.NORMAL) Text(prio.label, style = T.tinyBold, color = if (urgent) C.bug else C.gold)
                p.deadlineAt?.let { Text(Format.relative(it), style = T.tiny, color = C.muted) }
                Recurrence.parse(p.recurrence)?.let { Text(it.label(com.nazzemli.app.util.Messages.english), style = T.tiny, color = C.gold) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            p.steps?.size?.let { Chip(Icons.Rounded.Checklist, L("$it خطوات", "$it steps"), C.textSoft) }
            if (!p.notes.isNullOrBlank()) Chip(Icons.Rounded.Notes, L("ملاحظات", "Notes"), C.textSoft)
            if (imageCount > 0) Chip(Icons.Rounded.Folder, L("$imageCount صور", "$imageCount photos"), C.textSoft)
            if (p.assignee != null) Chip(Icons.Rounded.Person, L("مسندة إليك", "Assigned to you"), C.gold)
            if (p.recurrence != null) Chip(Icons.Rounded.Repeat, L("متكررة", "Repeats"), C.textSoft)
        }
        // وين تنحط
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(16.dp))
                .pressClick(enabled = p.project != null) { intoProject = !intoProject }.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(if (intoProject) Icons.Rounded.Folder else Icons.Rounded.Inbox, null, tint = if (intoProject) C.idea else C.muted, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(if (intoProject) L("ضعها في مشروع", "Put it in project") else L("ضعها في", "Put it in"), style = T.tiny, color = C.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (intoProject) p.project.orEmpty() else L("الوارد", "Inbox"), style = T.smallBold, color = C.text)
                    if (intoProject) Text(if (projectExists) L("موجود لديك", "you have it") else L("سيُنشأ", "will be created"), style = T.tiny, color = if (projectExists) C.follow else C.gold)
                }
            }
            if (p.project != null) Text(L("تغيير", "Change"), style = T.tinyBold, color = C.gold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(L("ليس الآن", "Not now"), onLater, Modifier.weight(1f).height(54.dp))
            PrimaryButton(L("استلمها", "Receive"), { onAccept(intoProject && p.project != null) }, Modifier.weight(1.6f), icon = Icons.Rounded.Download)
        }
    }
}

@Composable
private fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(
        Modifier.clip(CircleShape).background(if (color == C.gold) C.gold.copy(alpha = 0.12f) else C.surfaceHi).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = T.tinyBold, color = color)
    }
}
