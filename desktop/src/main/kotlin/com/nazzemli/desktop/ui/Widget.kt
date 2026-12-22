package com.nazzemli.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nazzemli.desktop.data.ItemStatus
import com.nazzemli.desktop.util.Format
import com.nazzemli.desktop.util.Messages
import java.awt.MouseInfo
import java.awt.geom.RoundRectangle2D
import javax.swing.JWindow
import javax.swing.SwingUtilities

/**
 * The desktop widget: today's tasks, tick them off, add one. A JWindow so it has no taskbar button.
 * Position is kept in meta widget:x / widget:y.
 */
class DesktopWidget(private val state: AppState, private val openApp: () -> Unit) {
    private var win: JWindow? = null
    private val MIN_W = 220; private val MIN_H = 120; private val MAX_W = 640; private val MAX_H = 900

    private fun setSize(w: JWindow, width: Int, height: Int) {
        val ww = width.coerceIn(MIN_W, MAX_W); val hh = height.coerceIn(MIN_H, MAX_H)
        w.setSize(ww, hh)
        w.shape = RoundRectangle2D.Double(0.0, 0.0, ww.toDouble(), hh.toDouble(), 32.0, 32.0)
    }

    fun show(onTop: Boolean) = SwingUtilities.invokeLater {
        val w = win ?: JWindow().also { w ->
            win = w
            val W = state.repo.db.getMeta("widget:w")?.toIntOrNull() ?: 290
            val H = state.repo.db.getMeta("widget:h")?.toIntOrNull() ?: 320
            setSize(w, W, H)
            val b = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
            val x = state.repo.db.getMeta("widget:x")?.toIntOrNull() ?: (b.x + b.width - W - 24)
            val y = state.repo.db.getMeta("widget:y")?.toIntOrNull() ?: (b.y + 24)
            w.setLocation(x.coerceIn(b.x, b.x + b.width - 60), y.coerceIn(b.y, b.y + b.height - 60))
            w.contentPane.add(ComposePanel().apply { setContent { Content() } })
            w.focusableWindowState = true
        }
        w.isAlwaysOnTop = onTop
        if (!w.isVisible) w.isVisible = true
    }

    fun hide() = SwingUtilities.invokeLater { win?.isVisible = false }

    @Composable
    private fun Content() {
        val profile by state.repo.profile.collectAsState()
        NazzemliTheme(rose = profile.rose) {
            CompositionLocalProvider(LocalLayoutDirection provides if (profile.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Body()
            }
        }
    }

    @Composable
    private fun Body() {
        val snap = rememberSnapshot(state)
        val now = System.currentTimeMillis(); val sod = Format.startOfDay(now); val eod = Format.endOfDay(now)
        val today = snap.items.filter { val d = it.deadlineAt; it.isOpen && d != null && d <= eod || it.status == ItemStatus.DONE && (it.completedAt ?: 0) >= sod && it.deadlineAt != null && it.deadlineAt <= eod }
            .sortedWith(compareBy({ !it.isOpen }, { it.deadlineAt ?: Long.MAX_VALUE }))
        val done = today.count { !it.isOpen }; val total = today.size
        var text by remember { mutableStateOf("") }
        var dragFrom by remember { mutableStateOf<Pair<java.awt.Point, java.awt.Point>?>(null) }
        var resizeFrom by remember { mutableStateOf<Pair<java.awt.Point, java.awt.Dimension>?>(null) }

        BoxWithConstraints(Modifier.fillMaxSize().background(C.card)) {
        val compact = maxHeight < 200.dp
        val narrow = maxWidth < 270.dp
        Column(Modifier.fillMaxSize().padding(if (narrow) 12.dp else 16.dp)) {
            // header: drag to move
            Row(Modifier.fillMaxWidth().pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragFrom = MouseInfo.getPointerInfo().location to (win?.location ?: java.awt.Point()) },
                    onDragEnd = { win?.let { w -> state.repo.db.setMeta("widget:x", w.x.toString()); state.repo.db.setMeta("widget:y", w.y.toString()) } },
                ) { _, _ ->
                    val (m0, w0) = dragFrom ?: return@detectDragGestures
                    val m = MouseInfo.getPointerInfo().location
                    win?.setLocation(w0.x + m.x - m0.x, w0.y + m.y - m0.y)
                }
            }, verticalAlignment = Alignment.CenterVertically) {
                val ring = if (narrow) 38.dp else 46.dp
                Box(Modifier.size(ring), contentAlignment = Alignment.Center) {
                    ProgressRing(if (total == 0) 0f else done / total.toFloat(), ring, 5.dp)
                    Txt("$done/$total", T.tiny, C.text2)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Txt(if (narrow) S.cur.appName else Messages.greeting(state.repo.profile.value), T.bodyB, maxLines = 1)
                    val left = total - done
                    Txt(if (left == 0) tr("لا شيء متبقٍّ لليوم", "Nothing left for today") else tr("بقي $left لليوم", "$left left today"), T.small, C.muted)
                }
                IconBtn(Icons.Rounded.OpenInNew, tr("افتح نظّملي", "Open Nazzemli"), size = 30.dp) { openApp() }
            }
            if (!compact) { Spacer(Modifier.height(10.dp))
            // quick add
            Field(text, { text = it }, tr("أضف مهمة لليوم…", "Add a task for today…"), Modifier.fillMaxWidth(),
                leading = { Icon(Icons.Rounded.Add, null, tint = C.accent, modifier = Modifier.size(18.dp)) },
                onDone = {
                    if (state.importCode(text)) text = ""
                    else if (text.isNotBlank()) {
                        val r = com.nazzemli.desktop.util.SmartParser.parse(text, state.repo.projects().map { it.name }, state.repo.people().map { it.name })
                        state.repo.capture(r.toQuickText(), deadline = r.deadline ?: (Format.endOfDay() - 59 * Format.MINUTE))
                        text = ""
                    }
                })
            }
            Spacer(Modifier.height(8.dp))
            if (today.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.WbSunny, null, tint = C.accent, modifier = Modifier.size(30.dp)); Spacer(Modifier.height(6.dp))
                        Txt(tr("يومك فاضٍ، استمتع به", "Your day is clear"), T.small, C.muted)
                    }
                }
            } else LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(today, key = { it.id }) { i ->
                    val isDone = !i.isOpen
                    val late = i.isOpen && (i.deadlineAt ?: Long.MAX_VALUE) < now
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).padding(vertical = 5.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        CheckBox(isDone, ring = if (late) C.coral else C.faint) {
                            if (state.repo.toggleDone(i.id)) state.showToast(Messages.doneToast(state.repo.profile.value))
                        }
                        Spacer(Modifier.width(10.dp))
                        Txt(i.title, if (isDone) T.body.copy(textDecoration = TextDecoration.LineThrough) else T.body, if (isDone) C.muted else C.text, maxLines = 1,
                            modifier = Modifier.weight(1f).clickableHand { state.selected = i.id; openApp() })
                        Spacer(Modifier.width(8.dp))
                        Txt(i.deadlineAt?.let { if (it < sod) Format.relative(it) else Format.time(it) } ?: "", T.tiny, if (late) C.coral else C.muted, maxLines = 1)
                    }
                }
            }
        }
        // resize grip, always at the window's bottom-right corner on screen
        Box(Modifier.align(androidx.compose.ui.AbsoluteAlignment.BottomRight).size(22.dp).pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { resizeFrom = MouseInfo.getPointerInfo().location to (win?.size ?: java.awt.Dimension()) },
                onDragEnd = { win?.let { w -> state.repo.db.setMeta("widget:w", w.width.toString()); state.repo.db.setMeta("widget:h", w.height.toString()) } },
            ) { _, _ ->
                val (m0, s0) = resizeFrom ?: return@detectDragGestures
                val m = MouseInfo.getPointerInfo().location
                win?.let { setSize(it, s0.width + m.x - m0.x, s0.height + m.y - m0.y) }
            }
        }.pointerHoverIcon(androidx.compose.ui.input.pointer.PointerIcon(java.awt.Cursor(java.awt.Cursor.SE_RESIZE_CURSOR))), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SouthEast, tr("غيّر الحجم", "Resize"), tint = C.faint, modifier = Modifier.size(14.dp))
        }
        }
    }
}
