package com.nazzemli.app.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/** خلفية النسخة الوردية: توهج ناعم فوق ولمسة ليلكي تحت، ودواير ووردة خطية بزوايا الشاشة من تحت بعيد عن الكتابة */
private val roseLines = listOf(
    "M0 0c6-6 15-4 15 4s-9 12-16 8-8-16 1-21 22-3 23 9-9 22-22 21-22-11-19-24 16-21 29-16",
    "M-27 -2c-8 8-6 22 4 29s28 8 38 0",
    "M2 30c-6 10-6 22 0 34",
    "M1 48c-10-4-20-2-26 6 8 4 18 3 26-6z",
    "M2 58c8-6 18-6 24 0-8 5-17 5-24 0z",
).map { PathParser().parsePathString(it).toPath() }

private val petal = PathParser().parsePathString("M0 0c10-14 28-14 34-2-8 12-24 14-34 2z").toPath()

fun Modifier.roseBackdrop(): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    val s = w / 390f
    if (!C.rose) {
        // كحلي لأغمق: تدرّج خفيف من فوق، وبعد نص الشاشة لون الخلفية العادي
        val d = density
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF171C28), (250f * d / h).coerceAtMost(0.99f) to Color(0xFF10131B),
                (500f * d / h).coerceAtMost(1f) to C.bg, 1f to C.bg,
            ),
        )
        return@drawBehind
    }
    drawRect(C.bg)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x8CE9A9C0), Color(0x40F3D3DF), Color.Transparent),
            center = Offset(w, 0f), radius = w * 1.1f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x80D9C8EE), Color.Transparent),
            center = Offset(0f, h), radius = w * 0.9f,
        ),
    )
    val accent = C.gold
    val ring = Offset(w + 20f * s, h - 74f * s)
    drawCircle(accent.copy(alpha = 0.16f), 60f * s, ring, style = Stroke(1f * s))
    drawCircle(accent.copy(alpha = 0.16f), 96f * s, ring, style = Stroke(1f * s))
    drawCircle(
        accent.copy(alpha = 0.16f), 136f * s, ring,
        style = Stroke(1f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * s, 6f * s))),
    )
    translate(14f * s, h - 144f * s) {
        rotate(-18f, pivot = Offset.Zero) {
            scale(s, s, pivot = Offset.Zero) {
                roseLines.forEach {
                    drawPath(it, accent.copy(alpha = 0.24f), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
    translate(62f * s, h - 54f * s) { scale(s, s, pivot = Offset.Zero) { drawPath(petal, accent.copy(alpha = 0.14f)) } }
    translate(352f * s, h - 194f * s) { scale(s * 0.65f, s * 0.65f, pivot = Offset.Zero) { drawPath(petal, accent.copy(alpha = 0.14f)) } }
}
