package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.theme.L
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private enum class Tool(private val ar: String, private val en: String, val icon: ImageVector) {
    PEN("قلم", "Pen", Icons.Rounded.Draw),
    OVAL("دائرة", "Circle", Icons.Rounded.RadioButtonUnchecked),
    ARROW("سهم", "Arrow", Icons.Rounded.NorthWest),
    TEXT("نص", "Text", Icons.Rounded.TextFields);
    val label: String get() = L(ar, en)
}

/** كل الإحداثيات بنظام بكسلات الصورة الأصلية */
private sealed interface Mark {
    val color: Color
    data class Pen(val points: List<Offset>, override val color: Color) : Mark
    data class Oval(val a: Offset, val b: Offset, override val color: Color) : Mark
    data class Arrow(val a: Offset, val b: Offset, override val color: Color) : Mark
    data class Label(val at: Offset, val text: String, override val color: Color) : Mark
}

private val COLORS: List<Pair<androidx.compose.ui.graphics.Color, String>>
    get() = listOf(C.bug to (if (C.rose) L("أحمر", "Red") else L("برتقالي", "Orange")), C.gold to (if (C.rose) L("وردي", "Pink") else L("ذهبي", "Gold")), androidx.compose.ui.graphics.Color.White to L("أبيض", "White"))

private fun loadBitmap(path: String, maxSide: Int = 2048): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
    val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val rotation = runCatching {
        when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
    return if (rotation == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
}

@Composable
fun AnnotateScreen(vm: AppViewModel, attachmentId: String, onBack: () -> Unit) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    val marks = remember { mutableStateListOf<Mark>() }
    var current by remember { mutableStateOf<Mark?>(null) }
    var tool by remember { mutableStateOf(Tool.OVAL) }
    var color by remember { mutableStateOf(C.bug) }
    var textAt by remember { mutableStateOf<Offset?>(null) }
    var textValue by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    // الرسمة القديمة بتضل محفوظة: منفتح الصورة المعلّمة إذا موجودة، وL("تراجع", "Undo") بيرجعك للأصلية
    var originalPath by remember { mutableStateOf<String?>(null) }
    var showingAnnotated by remember { mutableStateOf(false) }
    var clearedOld by remember { mutableStateOf(false) }
    LaunchedEffect(attachmentId) {
        val a = vm.repo.attachment(attachmentId)
        originalPath = a?.filePath
        val ann = a?.annotatedPath?.takeIf { java.io.File(it).exists() }
        bitmap = withContext(Dispatchers.IO) { (ann?.let { loadBitmap(it) }) ?: a?.let { loadBitmap(it.filePath) } }
        showingAnnotated = ann != null && bitmap != null
        failed = bitmap == null
    }

    val bmp = bitmap
    // تحويل بين إحداثيات الشاشة والصورة
    val scale = if (bmp == null || box.width == 0) 1f else min(box.width / bmp.width.toFloat(), box.height / bmp.height.toFloat())
    val ox = if (bmp == null) 0f else (box.width - bmp.width * scale) / 2f
    val oy = if (bmp == null) 0f else (box.height - bmp.height * scale) / 2f
    fun toImg(p: Offset) = Offset((p.x - ox) / scale, (p.y - oy) / scale)
    fun toView(p: Offset) = Offset(p.x * scale + ox, p.y * scale + oy)

    Column(Modifier.fillMaxSize().background(C.scrim).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.Rounded.Close, L("إغلاق", "Close"), onBack)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(L("حدّد موضع الخطأ", "Mark the problem"), style = T.bodyBold, color = C.text)
                Text(L("ارسم دائرة أو سهماً فوق المشكلة", "Draw a circle or arrow on it"), style = T.tiny, color = C.muted)
            }
            IconBtn(Icons.AutoMirrored.Rounded.Undo, L("تراجع", "Undo"), {
                if (marks.isNotEmpty()) marks.removeAt(marks.lastIndex)
                else if (showingAnnotated) originalPath?.let { path ->
                    scope.launch {
                        val b = withContext(Dispatchers.IO) { loadBitmap(path) }
                        if (b != null) { bitmap = b; showingAnnotated = false; clearedOld = true; vm.toast(L("عادت الصورة الأصلية، اضغط حفظ للتثبيت", "Original restored, tap Save to keep")) }
                    }
                }
            })
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp)).background(C.pick(0xFF10131A, 0xFF2B1B24))
                .border(1.dp, C.lineHi, RoundedCornerShape(24.dp)).onSizeChanged { box = it },
            contentAlignment = Alignment.Center,
        ) {
            when {
                bmp != null -> {
                    Image(bmp.asImageBitmap(), L("الصورة", "Photo"), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    Canvas(
                        Modifier.fillMaxSize()
                            .pointerInput(tool, color, scale, box) {
                                if (tool == Tool.TEXT) {
                                    detectTapGestures { p -> textAt = toImg(p); textValue = "" }
                                } else {
                                    detectDragGestures(
                                        onDragStart = { p ->
                                            val ip = toImg(p)
                                            current = when (tool) {
                                                Tool.PEN -> Mark.Pen(listOf(ip), color)
                                                Tool.OVAL -> Mark.Oval(ip, ip, color)
                                                else -> Mark.Arrow(ip, ip, color)
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            val ip = toImg(change.position)
                                            current = when (val c = current) {
                                                is Mark.Pen -> c.copy(points = c.points + ip)
                                                is Mark.Oval -> c.copy(b = ip)
                                                is Mark.Arrow -> c.copy(b = ip)
                                                else -> c
                                            }
                                        },
                                        onDragEnd = { current?.let { marks.add(it) }; current = null },
                                        onDragCancel = { current = null },
                                    )
                                }
                            },
                    ) {
                        val w = 4.dp.toPx()
                        (marks + listOfNotNull(current)).forEach { drawMark(it, w, ::toView, scale) }
                    }
                }
                failed -> Text(L("تعذّر فتح الصورة", "Couldn't open the photo"), style = T.small, color = C.muted)
                else -> CircularProgressIndicator(color = C.gold)
            }
        }

        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface)
                .border(1.dp, C.lineHi, RoundedCornerShape(20.dp)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tool.entries.forEach { t ->
                val on = t == tool
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) C.chip else Color.Transparent)
                        .pressClick { tool = t }.semantics { contentDescription = t.label },
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, null, tint = if (on) C.text else C.muted, modifier = Modifier.size(21.dp)) }
            }
            Spacer(Modifier.weight(1f))
            COLORS.forEach { (c, label) ->
                Box(Modifier.size(width = 40.dp, height = 48.dp).pressClick { color = c }.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(c)
                            .then(if (c == color) Modifier.border(2.dp, C.surface, CircleShape) else Modifier),
                    )
                    if (c == color) Box(Modifier.size(28.dp).border(2.dp, c, CircleShape))
                }
            }
        }

        PrimaryButton(
            if (saving) L("جارٍ الحفظ...", "Saving...") else L("حفظ في المرفقات", "Save to attachments"),
            {
                val b = bmp ?: return@PrimaryButton
                saving = true
                scope.launch {
                    if (marks.isEmpty() && clearedOld) {
                        vm.repo.clearAnnotated(attachmentId)
                        vm.toast(L("مُسح الرسم وعادت الصورة الأصلية", "Drawing cleared, original restored"))
                    } else {
                        val out = withContext(Dispatchers.Default) { render(b, marks.toList()) }
                        vm.repo.saveAnnotated(attachmentId, out)
                        vm.toast(L("حُفظت الصورة المعلَّمة", "Marked photo saved"))
                    }
                    onBack()
                }
            },
            Modifier.fillMaxWidth().padding(16.dp),
            enabled = bmp != null && (marks.isNotEmpty() || clearedOld) && !saving,
        )
    }

    textAt?.let { at ->
        AlertDialog(
            onDismissRequest = { textAt = null },
            containerColor = C.surface,
            title = { Text(L("اكتب ملاحظة على الصورة", "Write a note on the photo"), style = T.h3) },
            text = { NzField(textValue, { textValue = it }, L("النص", "Text"), singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (textValue.isNotBlank()) marks.add(Mark.Label(at, textValue.trim(), color))
                    textAt = null
                }) { Text(L("تم", "Done"), color = C.gold) }
            },
            dismissButton = { TextButton(onClick = { textAt = null }) { Text(L("إلغاء", "Cancel"), color = C.muted) } },
        )
    }
}

private fun DrawScope.drawMark(m: Mark, w: Float, toView: (Offset) -> Offset, scale: Float) {
    val stroke = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (m) {
        is Mark.Pen -> {
            if (m.points.size < 2) return
            val p = Path()
            m.points.forEachIndexed { i, pt -> val v = toView(pt); if (i == 0) p.moveTo(v.x, v.y) else p.lineTo(v.x, v.y) }
            drawPath(p, m.color, style = stroke)
        }
        is Mark.Oval -> {
            val a = toView(m.a); val b = toView(m.b)
            drawOval(m.color, Offset(min(a.x, b.x), min(a.y, b.y)), Size(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)), style = stroke)
        }
        is Mark.Arrow -> {
            val a = toView(m.a); val b = toView(m.b)
            drawLine(m.color, a, b, w, StrokeCap.Round)
            val ang = atan2(b.y - a.y, b.x - a.x)
            val head = w * 5
            listOf(ang + 2.6f, ang - 2.6f).forEach { t -> drawLine(m.color, b, Offset(b.x + head * cos(t), b.y + head * sin(t)), w, StrokeCap.Round) }
        }
        is Mark.Label -> {
            val v = toView(m.at)
            val paint = Paint().apply { color = m.color.toArgb(); textSize = 18.dp.toPx(); isAntiAlias = true; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
            drawContext.canvas.nativeCanvas.drawText(m.text, v.x, v.y, paint)
        }
    }
}

/** بيرسم العلامات فوق نسخة من الصورة بدقتها الكاملة */
private fun render(src: Bitmap, marks: List<Mark>): Bitmap {
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = android.graphics.Canvas(out)
    val unit = maxOf(out.width, out.height) / 400f
    val stroke = Paint().apply {
        style = Paint.Style.STROKE; strokeWidth = 2.6f * unit; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; isAntiAlias = true
    }
    marks.forEach { m ->
        stroke.color = m.color.toArgb()
        when (m) {
            is Mark.Pen -> {
                val p = android.graphics.Path()
                m.points.forEachIndexed { i, pt -> if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y) }
                canvas.drawPath(p, stroke)
            }
            is Mark.Oval -> canvas.drawOval(RectF(min(m.a.x, m.b.x), min(m.a.y, m.b.y), maxOf(m.a.x, m.b.x), maxOf(m.a.y, m.b.y)), stroke)
            is Mark.Arrow -> {
                canvas.drawLine(m.a.x, m.a.y, m.b.x, m.b.y, stroke)
                val ang = atan2(m.b.y - m.a.y, m.b.x - m.a.x)
                val head = stroke.strokeWidth * 5
                listOf(ang + 2.6f, ang - 2.6f).forEach { t -> canvas.drawLine(m.b.x, m.b.y, m.b.x + head * cos(t), m.b.y + head * sin(t), stroke) }
            }
            is Mark.Label -> {
                val tp = Paint().apply { color = m.color.toArgb(); textSize = 12f * unit; isAntiAlias = true; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
                canvas.drawText(m.text, m.at.x, m.at.y, tp)
            }
        }
    }
    return out
}
