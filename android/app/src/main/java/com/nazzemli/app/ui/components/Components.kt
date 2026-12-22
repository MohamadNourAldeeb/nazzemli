@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.nazzemli.app.ui.components

import com.nazzemli.app.ui.theme.L
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.Motion
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Format

// ------------- الانتقال المشترك (البطاقة بتتمدد لتصير صفحة) -------------

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun ProvideNavAnim(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimScope provides scope, content = content)
}

@Composable
fun Modifier.sharedCard(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalNavAnimScope.current ?: return this
    return with(shared) {
        this@sharedCard.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = anim,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}

// ------------- ضغطة ناعمة: تصغير 0.97 خلال 140ms -------------

@Composable
fun Modifier.pressClick(
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(Motion.PRESS, easing = Motion.emphasized), label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(color = C.gold), enabled = enabled, role = role, onClick = onClick)
}

/** دخول بالتتابع للبطاقات: بتطلع لفوق مع تلاشي */
@Composable
fun Modifier.riseIn(index: Int, enabled: Boolean = true): Modifier {
    if (!enabled || com.nazzemli.app.ui.theme.reducedMotion()) return this
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((60 + index.coerceAtMost(8) * Motion.STAGGER).toLong())
        a.animateTo(1f, tween(Motion.LIST, easing = Motion.emphasized))
    }
    return graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * 14.dp.toPx()
    }
}

// ------------- عناصر صغيرة -------------

@Composable
fun TypeChip(type: ItemType, modifier: Modifier = Modifier) {
    val c = C.type(type)
    Text(
        type.label,
        style = T.tinyBold,
        color = c,
        modifier = modifier.clip(CircleShape).background(c.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

@Composable
fun PriorityChip(p: Priority) {
    if (p == Priority.NORMAL) return
    Row(
        Modifier.clip(CircleShape).background(C.surfaceHi).padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Rounded.Flag, null, tint = C.bug, modifier = Modifier.size(13.dp))
        Text(L("أولوية ", "Priority: ") + p.label, style = T.tiny, color = C.text)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 7.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun Avatar(person: Person, size: Dp = 30.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Color(person.color)),
        contentAlignment = Alignment.Center,
    ) {
        Text(person.name.take(1), style = if (size > 36.dp) T.h3 else T.tinyBold, color = if (C.rose) Color.White else C.bg)
    }
}

@Composable
fun IconBtn(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = C.textSoft, modifier: Modifier = Modifier) {
    Box(
        modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(C.surface)
            .border(1.dp, C.lineHi, RoundedCornerShape(14.dp))
            .pressClick(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp)) }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Row(
        modifier.height(54.dp).clip(RoundedCornerShape(18.dp)).background(if (enabled) C.gold else C.chip)
            .pressClick(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = C.onGold, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = T.bodyBold, color = if (enabled) C.onGold else C.muted)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = C.textSoft) {
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(15.dp)).background(C.surfaceHi)
            .border(1.dp, C.lineHi, RoundedCornerShape(15.dp)).pressClick(onClick = onClick).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = T.smallBold, color = color)
    }
}

/** أزرار مجزأة (نوع، حالة...) */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, color: (T) -> Color = { C.text }, count: ((T) -> Int)? = null, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.surfaceLow)
            .border(1.dp, C.line, RoundedCornerShape(16.dp)).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            val bg by animateColorAsState(if (on) C.chip else Color.Transparent, tween(180), label = "seg")
            val fg by animateColorAsState(if (on) color(o) else C.muted, tween(180), label = "segfg")
            Box(
                Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                    .pressClick(role = Role.RadioButton) { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label(o), style = T.smallBold, color = fg)
                    count?.invoke(o)?.let { n ->
                        Text(
                            "$n", style = T.tinyBold.copy(fontSize = 11.sp), color = if (on) C.onGold else C.muted,
                            modifier = Modifier.clip(CircleShape).background(if (on) C.gold else C.chip).padding(horizontal = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, color: Color = C.text, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = T.smallBold, color = color, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = T.tiny, color = C.muted)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, border: Color = C.line, radius: Dp = 20.dp, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(radius)).background(C.surface).border(1.dp, border, RoundedCornerShape(radius)),
    ) { content() }
}

// ------------- حالة الموعد: لون البوردر وكلمة مكتوبة معه -------------

enum class Urgency(private val ar: String, private val en: String) {
    OVERDUE("متأخرة", "Late"), SOON("اقترب موعدها", "Due soon"), URGENT("عاجلة", "Urgent"), NORMAL("", "");

    val flag: String get() = L(ar, en)

    // الألوان بتنقرا وقتها لحتى تتبع الثيم (دهبي أو وردي)
    val border: Color
        get() = when (this) {
            OVERDUE -> C.pick(0x8CF2937A, 0x8CC9485B)
            SOON -> C.pick(0x8CD9B26A, 0x8CB8476F)
            URGENT -> C.pick(0x47F2937A, 0x47C9485B)
            NORMAL -> C.line
        }
    val flagColor: Color
        get() = when (this) {
            OVERDUE, URGENT -> C.bug
            SOON -> C.gold
            NORMAL -> C.muted
        }
}

/** متأخرة إذا فات موعدها، قرّبت إذا باقي أقل من ساعتين، مستعجلة إذا أولويتها عالية أو عاجلة */
fun urgencyOf(item: com.nazzemli.app.data.Item, now: Long = System.currentTimeMillis()): Urgency {
    if (!item.isOpen) return Urgency.NORMAL
    val d = item.deadlineAt
    return when {
        d != null && d < now -> Urgency.OVERDUE
        d != null && d - now <= 2 * Format.HOUR -> Urgency.SOON
        item.priority != Priority.NORMAL -> Urgency.URGENT
        else -> Urgency.NORMAL
    }
}

// ------------- معلومات إضافية للبطاقات (الخطوات، الانتظار) -------------

/** الخطوات المنجزة/الكلية، والمهام اللي ناطرة غيرها (معرّف المهمة -> عنوان اللي بتوقفها) */
data class ItemExtras(
    val steps: Map<String, com.nazzemli.app.data.StepCount> = emptyMap(),
    val waitingOn: Map<String, String> = emptyMap(),
)

val LocalItemExtras = androidx.compose.runtime.staticCompositionLocalOf { ItemExtras() }

/** بيحسب مين ناطر مين من الروابط: بس الروابط اللي المهمة اللي بتوقف فيها لسا مفتوحة */
fun waitingMap(links: List<com.nazzemli.app.data.ItemLink>, items: List<ItemFull>): Map<String, String> {
    val byId = items.associateBy { it.item.id }
    return links.mapNotNull { l ->
        val blocker = byId[l.blockerId]?.item ?: return@mapNotNull null
        if (!blocker.isOpen) null else l.blockedId to blocker.title
    }.toMap()
}

// ------------- بطاقة العنصر مع حركة "الحمدلله" -------------

@Composable
fun ItemCard(
    full: ItemFull,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    showProject: Boolean = true,
    showTime: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    highlight: String? = null,
) {
    val item = full.item
    val done = item.status == ItemStatus.DONE
    val now = System.currentTimeMillis()
    val overdue = !done && item.deadlineAt != null && item.deadlineAt < now
    val urgency = urgencyOf(item, now)
    val borderColor by animateColorAsState(urgency.border, tween(260), label = "ub")
    val boxBg by animateColorAsState(if (done) C.gold else Color.Transparent, tween(220), label = "box")
    val boxScale by animateFloatAsState(if (done) 1f else 0.9f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "boxs")
    val titleColor by animateColorAsState(if (done) C.muted else C.text, tween(220), label = "tc")

    Column(
        modifier.fillMaxWidth().sharedCard("item-${item.id}")
            .clip(RoundedCornerShape(18.dp)).background(C.surface)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                .pressClick(role = Role.Checkbox, onClick = onToggle)
                .semantics { contentDescription = if (done) com.nazzemli.app.ui.theme.L("إلغاء الإنجاز", "Mark not done") else com.nazzemli.app.ui.theme.L("تعليم كمنجزة", "Mark done") },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(22.dp).graphicsLayer { scaleX = boxScale; scaleY = boxScale }
                    .clip(RoundedCornerShape(8.dp)).background(boxBg)
                    .border(1.5.dp, if (done) C.gold else if (overdue) C.pick(0xFF4A3A3A, 0xFFECC6D2) else C.pick(0xFF3A4050, 0xFFD9C6CE), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(done, enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(), exit = fadeOut(tween(120))) {
                    Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(16.dp))
                }
            }
        }
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).pressClick(onClick = onOpen).padding(top = 10.dp, bottom = 10.dp, end = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    highlighted(item.title, highlight),
                    style = T.body,
                    color = titleColor,
                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(done, enter = scaleIn(spring(dampingRatio = 0.55f), initialScale = 0.6f) + fadeIn(), exit = scaleOut() + fadeOut()) {
                    Text(
                        com.nazzemli.app.ui.theme.L("أُنجزت، الحمد لله", "Done, alhamdulillah"),
                        style = T.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold),
                        color = C.onGold,
                        modifier = Modifier.clip(CircleShape).background(C.gold).padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                }
                val extras = LocalItemExtras.current
                extras.waitingOn[item.id]?.takeIf { !done }?.let { blocker ->
                    Row(
                        Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 9.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.HourglassTop, null, tint = C.muted, modifier = Modifier.size(12.dp))
                        Text(com.nazzemli.app.ui.theme.L("بانتظار: ", "Waiting on: ") + blocker, style = T.tinyBold, color = C.textSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TypeChip(item.type, Modifier.align(Alignment.CenterVertically))
                    if (urgency != Urgency.NORMAL) Text(urgency.flag, style = T.tinyBold, color = urgency.flagColor, maxLines = 1, modifier = Modifier.align(Alignment.CenterVertically))
                    extras.steps[item.id]?.takeIf { it.total > 0 }?.let { sc ->
                        Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Checklist, null, tint = if (sc.done == sc.total) C.follow else C.muted, modifier = Modifier.size(14.dp))
                            Text("${sc.done}/${sc.total}", style = T.tiny, color = if (sc.done == sc.total) C.follow else C.muted)
                        }
                    }
                    if (item.recurrence != null && !done) {
                        Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Repeat, null, tint = C.gold, modifier = Modifier.size(14.dp))
                            Text(com.nazzemli.app.ui.theme.L("متكررة", "Repeats"), style = T.tinyBold, color = C.gold)
                        }
                    }
                    if (showProject && full.project != null) {
                        Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Dot(Color(full.project.color))
                            Text(full.project.name, style = T.tiny, color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (showTime && item.deadlineAt != null && !done) {
                        Text(Format.compact(item.deadlineAt), style = T.tiny, color = if (overdue) C.bug else C.muted, modifier = Modifier.align(Alignment.CenterVertically))
                    }
                }
            }
            if (full.person != null) {
                Spacer(Modifier.width(8.dp))
                Avatar(full.person)
            }
        }
    }
    if (footer != null) Box(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp)) { footer() }
    }
}

// ------------- رسومات بسيطة -------------

/** دوائر ذهبية خفيفة للزوايا */
@Composable
fun Orbits(modifier: Modifier, color: Color = C.gold, alpha: Float = 0.35f) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(color.copy(alpha = alpha), r * 0.46f, c, style = Stroke(1.dp.toPx()))
        drawCircle(color.copy(alpha = alpha), r * 0.72f, c, style = Stroke(0.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()))))
        drawCircle(color.copy(alpha = alpha), r, c, style = Stroke(0.6.dp.toPx()))
    }
}

/** دائرة تقدم بتتعبى بحركة */
@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, stroke: Dp = 7.dp) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(progress) { a.animateTo(progress.coerceIn(0f, 1f), tween(1200, delayMillis = 250, easing = Motion.emphasized)) }
    Canvas(modifier) {
        val s = stroke.toPx()
        val tl = Offset(s / 2, s / 2)
        val sz = Size(size.width - s, size.height - s)
        drawArc(C.chip, 0f, 360f, false, tl, sz, style = Stroke(s))
        drawArc(C.gold, -90f, 360f * a.value, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
    }
}

/** الشعار: مربع ذهبي فيه ✓، بينرسم خط خط */
@Composable
fun Logo(modifier: Modifier = Modifier, animate: Boolean = true, color: Color = C.gold, startDelayMs: Int = 200) {
    // الشعار المعتمد: «القائمة التي تكتمل». ثلاثة أسطر تُرسم سطراً سطراً، والأخير يصير علامة صح
    val still = !animate || com.nazzemli.app.ui.theme.reducedMotion()
    val l1 = remember { Animatable(if (still) 1f else 0f) }
    val l2 = remember { Animatable(if (still) 1f else 0f) }
    val l3 = remember { Animatable(if (still) 1f else 0f) }
    if (!still) {
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(startDelayMs.toLong()); l1.animateTo(1f, tween(380, easing = Motion.emphasized)) }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(startDelayMs + 120L); l2.animateTo(1f, tween(380, easing = Motion.emphasized)) }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(startDelayMs + 320L); l3.animateTo(1f, tween(Motion.SHEET, easing = Motion.emphasized)) }
    }
    Canvas(modifier) {
        val u = size.minDimension / 96f
        val ox = (size.width - 96 * u) / 2; val oy = (size.height - 96 * u) / 2
        fun line(vararg pts: Float) = Path().apply {
            moveTo(ox + pts[0] * u, oy + pts[1] * u)
            var i = 2; while (i < pts.size) { lineTo(ox + pts[i] * u, oy + pts[i + 1] * u); i += 2 }
        }
        fun partial(src: Path, f: Float): Path {
            if (f >= 1f) return src
            val pm = PathMeasure(); pm.setPath(src, false)
            val out = Path(); pm.getSegment(0f, pm.length * f, out, true); return out
        }
        val stroke = Stroke(9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (l1.value > 0f) drawPath(partial(line(20f, 26f, 76f, 26f), l1.value), color.copy(alpha = color.alpha * 0.45f), style = stroke)
        if (l2.value > 0f) drawPath(partial(line(20f, 46f, 62f, 46f), l2.value), color.copy(alpha = color.alpha * 0.7f), style = stroke)
        if (l3.value > 0f) drawPath(partial(line(20f, 66f, 34f, 66f, 46f, 78f, 78f, 44f), l3.value), color, style = stroke)
    }
}

@Composable
fun RowScope.StatPill(text: String, color: Color, onClick: (() -> Unit)? = null) {
    val m = Modifier.clip(CircleShape).background(color.copy(alpha = 0.13f))
    Text(
        text, style = T.tinyBold, color = color,
        modifier = (if (onClick != null) m.pressClick(onClick = onClick) else m).padding(horizontal = 11.dp, vertical = 4.dp),
    )
}

/** النص مع تلوين خلفية الكلمة اللي عم ندوّر عليها */
@Composable
fun highlighted(text: String, query: String?): androidx.compose.ui.text.AnnotatedString {
    if (query.isNullOrBlank()) return androidx.compose.ui.text.AnnotatedString(text)
    val bg = C.gold.copy(alpha = 0.28f)
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        com.nazzemli.app.util.TextMatch.ranges(text, query).forEach { r ->
            addStyle(androidx.compose.ui.text.SpanStyle(background = bg), r.first, r.last + 1)
        }
    }
}

/** حافة علوية تتلاشى للمحتوى الذي يمرّ تحت هيدر ثابت، كي لا يُقطع فجأة */
fun Modifier.fadingTopEdge(height: androidx.compose.ui.unit.Dp = 14.dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = height.toPx()
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = h),
            size = androidx.compose.ui.geometry.Size(size.width, h),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }
