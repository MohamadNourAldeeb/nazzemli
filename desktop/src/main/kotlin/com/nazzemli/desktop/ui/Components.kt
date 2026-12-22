package com.nazzemli.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.clickableHand(enabled: Boolean = true, onClick: () -> Unit) =
    this.pointerHoverIcon(PointerIcon.Hand).clickable(enabled = enabled, onClick = onClick)

@Composable
fun Txt(text: String, style: TextStyle = T.body, color: Color = C.text, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) =
    Text(text, style = style, color = color, modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, hint: String? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(12.dp))
            .background(if (!enabled) C.raised else if (hovered) C.accent.copy(alpha = 0.9f) else C.accent)
            .hoverable(src).clickableHand(enabled, onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        icon?.let { Icon(it, null, tint = C.accentInk, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Txt(text, T.bodyB, if (enabled) C.accentInk else C.muted)
        hint?.let { Spacer(Modifier.width(10.dp)); KeyHint(it, dark = true) }
    }
}

@Composable
fun GhostButton(text: String, icon: ImageVector? = null, color: Color = C.text, hint: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Row(
        modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(if (hovered) C.raised else Color.Transparent)
            .border(1.dp, C.border, RoundedCornerShape(12.dp)).hoverable(src).clickableHand(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        icon?.let { Icon(it, null, tint = color, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Txt(text, T.bodyB, color)
        hint?.let { Spacer(Modifier.width(10.dp)); KeyHint(it) }
    }
}

@Composable
fun IconBtn(icon: ImageVector, label: String, tint: Color = C.text2, size: Dp = 36.dp, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Box(
        Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(if (hovered) C.raised else Color.Transparent)
            .hoverable(src).clickableHand(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp)) }
}

@Composable
fun KeyHint(text: String, dark: Boolean = false) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(if (dark) Color.Black.copy(alpha = 0.12f) else C.raised)
            .border(1.dp, if (dark) Color.Black.copy(alpha = 0.18f) else C.border, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
    ) { Txt(text, T.tiny, if (dark) C.accentInk.copy(alpha = 0.75f) else C.muted) }
}

@Composable
fun Pill(text: String, color: Color, filled: Boolean = true, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(999.dp)).background(if (filled) color.copy(alpha = 0.13f) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, tint = color, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
        Txt(text, T.smallB, color, maxLines = 1)
    }
}

@Composable
fun CountBadge(n: Int, color: Color = C.muted) {
    if (n > 0) Box(Modifier.clip(RoundedCornerShape(999.dp)).background(C.raised).padding(horizontal = 8.dp)) { Txt("$n", T.smallB, color) }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))

@Composable
fun Avatar(name: String, color: Color, size: Dp = 28.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Txt(name.trim().take(1), if (size > 32.dp) T.h3 else T.smallB, C.bg)
    }
}

@Composable
fun CheckBox(checked: Boolean, color: Color = C.accent, ring: Color = C.faint, onToggle: () -> Unit) {
    val bg by animateColorAsState(if (checked) color else Color.Transparent)
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).clickableHand(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(7.dp)).background(bg).border(1.5.dp, if (checked) color else ring, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
            if (checked) Icon(Icons.Rounded.Check, null, tint = C.accentInk, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
fun ProgressRing(fraction: Float, size: Dp = 56.dp, stroke: Dp = 6.dp, color: Color = C.accent, track: Color = C.selected) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f))
    Canvas(Modifier.size(size)) {
        val s = stroke.toPx()
        drawArc(track, 0f, 360f, false, style = Stroke(s), topLeft = Offset(s / 2, s / 2), size = androidx.compose.ui.geometry.Size(this.size.width - s, this.size.height - s))
        drawArc(color, -90f, 360f * f, false, style = Stroke(s, cap = StrokeCap.Round), topLeft = Offset(s / 2, s / 2), size = androidx.compose.ui.geometry.Size(this.size.width - s, this.size.height - s))
    }
}

@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (on) 22.dp else 2.dp)
    Box(
        Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(999.dp)).background(if (on) C.accent else C.selected)
            .border(1.dp, if (on) C.accent else C.border, RoundedCornerShape(999.dp)).clickableHand { onChange(!on) },
    ) {
        Box(Modifier.align(androidx.compose.ui.Alignment.CenterStart).offset(x = x).size(26.dp).clip(CircleShape).background(if (on) C.accentInk else C.faint))
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(C.card).border(1.dp, C.line, RoundedCornerShape(18.dp)).padding(padding), content = content)
}

@Composable
fun HLine(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(C.line))

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, style: TextStyle = T.body, minHeight: Dp = 44.dp, focus: FocusRequester? = null,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, onDone: (() -> Unit)? = null,
) {
    Row(
        modifier.heightIn(min = minHeight).clip(RoundedCornerShape(12.dp)).background(C.panel).border(1.dp, C.border, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        leading?.let { it(); Spacer(Modifier.width(8.dp)) }
        Box(Modifier.weight(1f).padding(vertical = if (singleLine) 0.dp else 10.dp)) {
            if (value.isEmpty()) Txt(placeholder, style, C.faint, maxLines = 1)
            BasicTextField(
                value, onChange, singleLine = singleLine, textStyle = style.copy(color = C.text), cursorBrush = SolidColor(C.accent),
                keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
                modifier = Modifier.fillMaxWidth().let { m -> focus?.let { m.focusRequester(it) } ?: m },
            )
        }
        trailing?.let { Spacer(Modifier.width(8.dp)); it() }
    }
}

data class MenuOption(val label: String, val icon: ImageVector? = null, val color: Color? = null, val onClick: () -> Unit)

@Composable
fun MenuButton(options: List<MenuOption>, anchor: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        anchor { open = true }
        DropdownMenu(open, { open = false }, modifier = Modifier.background(C.raised).border(1.dp, C.border, RoundedCornerShape(8.dp))) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Txt(o.label, T.body, o.color ?: C.text) },
                    leadingIcon = o.icon?.let { { Icon(it, null, tint = o.color ?: C.text2, modifier = Modifier.size(18.dp)) } },
                    onClick = { open = false; o.onClick() },
                )
            }
        }
    }
}

@Composable
fun SegTabs(options: List<Pair<String, Int?>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, (label, n) ->
            val on = i == selected
            Row(
                Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.accent.copy(alpha = 0.12f) else Color.Transparent)
                    .border(1.dp, if (on) C.accent.copy(alpha = 0.6f) else C.border, RoundedCornerShape(10.dp)).clickableHand { onSelect(i) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(label, T.bodyB, if (on) C.accent else C.text2)
                n?.let { Spacer(Modifier.width(6.dp)); Txt("$it", T.bodyB, if (on) C.accent else C.muted) }
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(C.accent.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = C.accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp)); Txt(title, T.h3); Spacer(Modifier.height(4.dp)); Txt(body, T.body, C.muted)
    }
}

fun Long.color() = Color(this.toInt())
