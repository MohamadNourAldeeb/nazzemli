@file:OptIn(ExperimentalLayoutApi::class)

package com.nazzemli.app.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.roseBackdrop
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nazzemli.app.data.Profession
import com.nazzemli.app.data.Profile
import com.nazzemli.app.ui.components.Logo
import com.nazzemli.app.ui.components.Orbits
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.Motion
import com.nazzemli.app.ui.theme.T
import kotlinx.coroutines.delay

@Composable
private fun FadeUp(delayMs: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); a.animateTo(1f, tween(700, easing = Motion.emphasized)) }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 14.dp.toPx() }) { content() }
}

// =============== السبلاش ===============

@Composable
fun SplashScreen(onboarded: Boolean?, onContinue: () -> Unit) {
    // السبلاش المعتمد: القائمة تُكتب سطراً سطراً ثم يظهر الاسم والجملة والزر. المدة الكاملة 1.6 ثانية
    val still = com.nazzemli.app.ui.theme.reducedMotion()
    LaunchedEffect(onboarded) {
        if (onboarded == true) { delay(if (still) 600 else 1700); onContinue() }
    }
    val glow = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) { delay(700); glow.animateTo(1f, tween(900, easing = LinearOutSlowInEasing)) } }

    BoxWithConstraints(Modifier.fillMaxSize().background(C.bg)) {
        val h = maxHeight
        val centerY = h * (318f / 844f)
        val ruleColor = C.pick(0xFF2A2F3A, 0xFFEADCE2)
        val glowColor = C.gold
        // أسطر الدفتر الخفيفة حول الشعار، تتلاشى نحو الأطراف، مع توهّج ذهبي هادئ
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, centerY.toPx())
            val fade = 230.dp.toPx()
            val step = 36.dp.toPx()
            var y = c.y - step * 7
            while (y <= c.y + step * 7 + 1) {
                val dy = kotlin.math.abs(y - c.y)
                // كل سطر يُرسم بقطع صغيرة يخفت كل منها حسب بعده عن مركز الشعار
                var x = 0f
                val seg = 6.dp.toPx()
                while (x < size.width) {
                    val dx = x + seg / 2 - c.x
                    val d = kotlin.math.sqrt(dx * dx + dy * dy)
                    val a = (1f - d / fade).coerceIn(0f, 1f) * 0.7f
                    if (a > 0f) drawLine(ruleColor.copy(alpha = a), Offset(x, y), Offset(x + seg, y), 1.dp.toPx())
                    x += seg
                }
                y += step
            }
            drawCircle(
                androidx.compose.ui.graphics.Brush.radialGradient(listOf(glowColor.copy(alpha = 0.16f * glow.value), Color.Transparent), c, 190.dp.toPx()),
                190.dp.toPx(), c,
            )
        }
        Column(Modifier.fillMaxWidth().padding(top = centerY - 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Logo(Modifier.size(140.dp))
            Spacer(Modifier.height(26.dp))
            Rise(820, still) { Text(L("نظّملي", "Nazzemli"), style = T.display.copy(fontSize = 52.sp, lineHeight = 64.sp, fontWeight = FontWeight.Black), color = C.text) }
            Spacer(Modifier.height(16.dp))
            Rise(920, still) {
                Text(
                    L("كل أفكارك ومهامك وفريقك في مكان واحد", "All your ideas, tasks and team in one place"),
                    style = T.body, color = C.textSoft, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp),
                )
            }
        }
        if (onboarded == false) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, bottom = 44.dp)) {
                Rise(1080, still) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PrimaryButton(L("لنبدأ", "Let's start"), onContinue, Modifier.fillMaxWidth().height(56.dp))
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = C.muted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(L("كل شيء محفوظ على جهازك، دون إنترنت", "Everything stays on your device, offline"), style = T.tiny, color = C.muted)
                        }
                    }
                }
            }
        }
    }
}

/** ظهور من الأسفل بمقدار 12dp بمنحنى decel خلال 520ms بعد [delayMs] */
@Composable
private fun Rise(delayMs: Int, still: Boolean, content: @Composable () -> Unit) {
    val a = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) { delay(delayMs.toLong()); a.animateTo(1f, tween(Motion.LIST, easing = Motion.decel)) } }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 12.dp.toPx() }) { content() }
}

// =============== التعارف: الاسم والمهنة ===============

@Composable
fun WelcomeScreen(initial: Profile?, onDone: (String, Profession, com.nazzemli.app.data.Gender) -> Unit, onSkip: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var job by rememberSaveable { mutableStateOf(initial?.takeIf { it.onboarded }?.profession ?: Profession.ENGINEER) }
    var gender by rememberSaveable { mutableStateOf(initial?.takeIf { it.onboarded }?.gender ?: com.nazzemli.app.data.Gender.MALE) }
    val preview = Profile(name = name, profession = job, gender = gender)
    val fem = gender == com.nazzemli.app.data.Gender.FEMALE
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone(name, job, gender) }

    Box(Modifier.fillMaxSize().roseBackdrop()) {
        Orbits(Modifier.size(260.dp).offset(x = (-110).dp, y = (-110).dp), alpha = 0.3f)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(28.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(C.gold))
                Spacer(Modifier.weight(1f))
                if (initial?.onboarded != true) TextButton(onClick = onSkip) { Text(L("تخطَّ", "Skip"), style = T.small, color = C.muted) }
            }
            FadeUp(80) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (fem) L("أهلاً بكِ!\nلنتعرّف إليكِ", "Welcome!\nLet's get to know you") else L("أهلاً بك!\nلنتعرّف إليك", "Welcome!\nLet's get to know you"), style = T.title.copy(fontSize = 30.sp, lineHeight = 42.sp), color = C.text)
                    Text(L("لنخاطبك باسمك وبالطريقة الصحيحة، ونشجّعك بما يناسبك.", "So we can address you by name and cheer you on your way."), style = T.body, color = C.muted)
                }
            }
            FadeUp(160) { NzField(name, { name = it }, L("ما اسمك؟", "Your name"), placeholder = if (fem) L("مثلاً: سارة", "e.g. Sarah") else L("مثلاً: محمد", "e.g. Mohammad"), singleLine = true) }
            FadeUp(200) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(L("خاطبني بـ", "Address me as"), style = T.smallBold, color = C.text)
                    com.nazzemli.app.ui.components.Segmented(com.nazzemli.app.data.Gender.entries, gender, { it.label }, { C.gold }) { gender = it }
                }
            }
            FadeUp(240) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(L("ما مهنتك؟", "Your profession"), style = T.smallBold, color = C.text)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                        Profession.entries.forEach { p ->
                            ChoiceBox(if (fem) p.femaleLabel else p.label, job == p, Modifier.weight(1f)) { job = p }
                        }
                    }
                }
            }
            FadeUp(320) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(L("هكذا سنخاطبك", "This is how we'll greet you"), style = T.tiny, color = C.muted)
                    Column {
                        Text(if (preview.title.isBlank()) L("صباح الخير", "Good morning,") else L(if (preview.female) "صباح الخير أيتها" else "صباح الخير أيها", "Good morning,"), style = T.caption, color = C.muted)
                        Text(preview.fullTitle, style = T.h2.copy(fontSize = 22.sp, lineHeight = 30.sp), color = C.gold)
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.surfaceLow).padding(12.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = C.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(if (fem) L((if (preview.title.isBlank()) "يا " else "أيتها ") + "${preview.fullTitle}، لديكِ تسليم غداً بإذن الله. وفّقكِ الله ويسّر لكِ!", "${preview.fullTitle}, you have a delivery tomorrow. Good luck!") else L((if (preview.title.isBlank()) "يا " else "أيها ") + "${preview.fullTitle}، لديك تسليم غداً بإذن الله. وفّقك الله ويسّر لك!", "${preview.fullTitle}, you have a delivery tomorrow. Good luck!"), style = T.small, color = C.text)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            FadeUp(400) {
                PrimaryButton(if (fem) L("هيا، جاهزة", "I'm ready") else L("هيا، جاهز", "I'm ready"), {
                    if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) else onDone(name, job, gender)
                }, Modifier.fillMaxWidth().height(56.dp), enabled = name.isNotBlank())
            }
        }
    }
}
