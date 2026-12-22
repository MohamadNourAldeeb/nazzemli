package com.nazzemli.desktop

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.nazzemli.desktop.data.Repo
import com.nazzemli.desktop.system.*
import com.nazzemli.desktop.ui.*
import com.nazzemli.desktop.util.Format
import kotlinx.coroutines.delay
import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/** Everything the tray icon and second launches can ask the UI to do, from any thread. */
private object Bus {
    var show by mutableStateOf(0)
    var quickAdd by mutableStateOf(0)
    var trayPanel by mutableStateOf(false)
    /** Notices wait in line and show one at a time, so none is lost or overwritten. */
    val notices = androidx.compose.runtime.mutableStateListOf<Notice>()
    fun post(n: Notice) = javax.swing.SwingUtilities.invokeLater { if (notices.none { it == n }) notices += n }
}

private fun chime() = runCatching { (java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("win.sound.default") as? Runnable)?.run() }

fun main(args: Array<String>) {
    System.setProperty("skiko.renderApi", System.getProperty("skiko.renderApi") ?: "")
    if (!SingleInstance.claim { Bus.show++ }) Runtime.getRuntime().halt(0)
    val repo = Repo(Desktop.appDir)
    val state = AppState(repo, Desktop.computerName)
    S.set(repo.profile.value.language)
    if ("--demo" in args) Demo.seed(repo)
    val background = "--background" in args
    installTray()
    GlobalHotkey.start { Bus.quickAdd++ }
    if (System.getProperty("nazzemli.debugPopups") != null) { Bus.trayPanel = true; Bus.post(Notice.NoSync(com.nazzemli.desktop.util.Messages.noSyncTitle(), com.nazzemli.desktop.util.Messages.noSyncBody(12))) }

    application {
        val profile by repo.profile.collectAsState()
        LaunchedEffect(profile.language) { S.set(profile.language) }
        var visible by remember { mutableStateOf(!background) }
        LaunchedEffect(Unit) { Scheduler(repo) { n -> Bus.post(n); if (repo.profile.value.notifySound) chime() }.run() }
        val widget = remember { DesktopWidget(state) { Bus.show++ } }
        LaunchedEffect(profile.widgetEnabled, profile.widgetOnTop, profile.onboarded) {
            if (profile.widgetEnabled && profile.onboarded) widget.show(profile.widgetOnTop) else widget.hide()
        }
        // Drive: once at start, every 15 minutes, and a minute after local edits settle.
        LaunchedEffect(Unit) { while (true) { state.syncDrive(); delay(15 * 60_000L) } }
        val ver by repo.version.collectAsState()
        LaunchedEffect(ver) { delay(60_000); state.syncDrive() }
        LaunchedEffect(Bus.show) { if (Bus.show > 0) visible = true }
        LaunchedEffect(Bus.quickAdd) { if (Bus.quickAdd > 0) { visible = true; state.quickAdd = true } }

        val winState = rememberWindowState(size = DpSize(1320.dp, 820.dp), position = WindowPosition(Alignment.Center))
        val dir = if (profile.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl

        NazzemliTheme(rose = profile.rose) {
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                Window(
                    onCloseRequest = { visible = false },
                    visible = visible,
                    state = winState,
                    title = S.cur.appName,
                    icon = painterResource("icon.png"),
                    undecorated = true,
                    onPreviewKeyEvent = { e -> globalKeys(state, e) },
                    onKeyEvent = { e -> listKeys(state, e) },
                ) {
                    LaunchedEffect(visible, Bus.show) {
                        if (visible) { window.isVisible = true; if (winState.isMinimized) winState.isMinimized = false; window.toFront(); window.requestFocus() }
                    }
                    window.minimumSize = Dimension(980, 640)
                    MainContent(state, profile.onboarded,
                        onMin = { winState.isMinimized = true },
                        onMax = { winState.placement = if (winState.placement == WindowPlacement.Maximized) WindowPlacement.Floating else WindowPlacement.Maximized },
                        onClose = { visible = false })
                }

                if (Bus.trayPanel) TrayPanel(state, open = { Bus.trayPanel = false; visible = true; state.go(Section.Today) }, onQuit = { quit(state) })
                Bus.notices.firstOrNull()?.let { n -> key(n) { NoticeWindow(state, n, onOpen = { visible = true; Bus.show++ }) } }
            }
        }
    }
}

/** Ends the process for real. exitProcess() from the UI thread can hang in shutdown hooks that wait on that same thread, leaving a hidden process behind. */
private fun quit(state: AppState) {
    runCatching { state.lan.stop() }
    runCatching { SystemTray.getSystemTray().trayIcons.forEach { SystemTray.getSystemTray().remove(it) } }
    runCatching { state.repo.db.close() }
    Runtime.getRuntime().halt(0)
}

private fun installTray() {
    if (!SystemTray.isSupported()) return
    val img = ImageIO.read(Thread.currentThread().contextClassLoader.getResource("tray.png"))
    val icon = TrayIcon(img, "Nazzemli").apply { isImageAutoSize = true }
    icon.addMouseListener(object : MouseAdapter() {
        override fun mouseReleased(e: MouseEvent) { Bus.trayPanel = !Bus.trayPanel }
    })
    runCatching { SystemTray.getSystemTray().add(icon) }
}

private fun globalKeys(state: AppState, e: KeyEvent): Boolean {
    if (e.type != KeyEventType.KeyDown) return false
    if (e.key == Key.Escape) {
        when {
            state.deadlineFor != null -> state.deadlineFor = null
            state.quickAdd -> state.quickAdd = false
            state.search -> state.search = false
            state.syncOpen -> state.syncOpen = false
            state.selected != null -> state.selected = null
            else -> return false
        }
        return true
    }
    if (!e.isCtrlPressed) return false
    when {
        e.key == Key.N -> state.quickAdd = true
        e.key == Key.K -> state.search = true
        e.key == Key.S && e.isShiftPressed -> state.syncOpen = true
        e.key == Key.Comma -> state.openSettings(SettingsPage.ACCOUNT)
        e.key == Key.One -> state.go(Section.Today)
        e.key == Key.Two -> state.go(Section.Upcoming)
        e.key == Key.Three -> state.go(Section.Inbox)
        e.key == Key.Four -> state.go(Section.Done)
        else -> return false
    }
    return true
}

/** Visible task ids in list order, kept up to date by the list screen. */
private var visibleIds: List<String> = emptyList()

private fun listKeys(state: AppState, e: KeyEvent): Boolean {
    if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isAltPressed) return false
    if (state.quickAdd || state.search || state.syncOpen || state.deadlineFor != null || state.section is Section.Settings) return false
    val ids = visibleIds
    val cur = state.selected
    val i = ids.indexOf(cur)
    when (e.key) {
        Key.DirectionDown -> state.selected = ids.getOrNull(if (i < 0) 0 else minOf(i + 1, ids.lastIndex))
        Key.DirectionUp -> state.selected = ids.getOrNull(if (i < 0) 0 else maxOf(i - 1, 0))
        Key.Spacebar -> { cur?.let { id -> state.repo.toggleDone(id) } }
        Key.T -> cur?.let { id -> state.repo.item(id)?.let { moveToTomorrow(state, it) } }
        Key.D -> cur?.let { state.deadlineFor = it }
        Key.Delete -> cur?.let { id -> state.repo.delete(id); state.selected = ids.getOrNull(i + 1) ?: ids.getOrNull(i - 1); state.showToast(tr("حُذفت المهمة", "Task deleted")) }
        else -> return false
    }
    return true
}

@Composable
private fun FrameWindowScope.MainContent(state: AppState, onboarded: Boolean, onMin: () -> Unit, onMax: () -> Unit, onClose: () -> Unit) {
    val snap = rememberSnapshot(state)
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(C.bg).border(1.dp, C.line)) {
        Column(Modifier.fillMaxSize()) {
            WindowDraggableArea { TitleBarContent(state, onMin, onMax, onClose) }
            HLine()
            Row(Modifier.fillMaxSize()) {
                Sidebar(state, snap)
                Box(Modifier.width(1.dp).fillMaxHeight().background(C.line))
                if (state.section is Section.Settings) SettingsScreen(state)
                else {
                    Box(Modifier.weight(1f).fillMaxHeight()) { ListScreen(state, snap, listState) { visibleIds = it } }
                    val sel = state.selected
                    AnimatedVisibility(sel != null, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                        Row {
                            Box(Modifier.width(1.dp).fillMaxHeight().background(C.line))
                            Box(Modifier.width(420.dp).fillMaxHeight().background(C.panel)) {
                                var last by remember { mutableStateOf(sel) }
                                if (sel != null) last = sel
                                last?.let { key(it) { DetailPanel(state, it) } }
                            }
                        }
                    }
                }
            }
        }
        if (state.quickAdd) QuickAddDialog(state)
        if (state.search) SearchDialog(state)
        if (state.syncOpen) SyncDialog(state)
        state.deadlineFor?.let { DeadlineDialog(state, it) }
        if (!onboarded) Onboarding(state)
        Toast(state)
    }
}

@Composable
private fun BoxScope.Toast(state: AppState) {
    val t = state.toast
    LaunchedEffect(t) { if (t != null) { delay(2600); state.toast = null } }
    AnimatedVisibility(t != null, Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp), enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
        var last by remember { mutableStateOf(t ?: "") }
        if (t != null) last = t
        Row(Modifier.shadow(16.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(C.raised).border(1.dp, C.border, RoundedCornerShape(12.dp)).padding(horizontal = 18.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, null, tint = C.green, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)); Txt(last, T.bodyB)
        }
    }
}

// ---------------- tray panel and notices ----------------

private fun cornerPosition(w: Int, h: Int, left: Boolean = false): WindowPosition {
    val b = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    val x = if (left) b.x + 14 else b.x + b.width - w - 14
    return WindowPosition(x.dp, (b.y + b.height - h - 14).dp)
}

@Composable
private fun PopupWindow(w: Int, h: Int, left: Boolean, onDismiss: () -> Unit, focus: Boolean, content: @Composable () -> Unit) {
    val ws = rememberWindowState(size = DpSize(w.dp, h.dp), position = cornerPosition(w, h, left))
    Window(onCloseRequest = onDismiss, state = ws, undecorated = true, transparent = true, resizable = false, alwaysOnTop = true, focusable = focus, title = "Nazzemli",
        icon = painterResource("icon.png"), onPreviewKeyEvent = { if (it.key == Key.Escape) { onDismiss(); true } else false }) {
        if (focus) DisposableEffect(window) {
            val l = object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) {}
                override fun windowLostFocus(e: WindowEvent?) { onDismiss() }
            }
            window.addWindowFocusListener(l); window.toFront(); window.requestFocus()
            onDispose { window.removeWindowFocusListener(l) }
        }
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(C.panel).border(1.dp, C.border, RoundedCornerShape(16.dp))) { content() }
    }
}

@Composable
private fun TrayPanel(state: AppState, open: () -> Unit, onQuit: () -> Unit) {
    val snap = rememberSnapshot(state)
    val t = System.currentTimeMillis(); val eod = Format.endOfDay(t)
    val left = snap.items.count { it.isOpen && (it.deadlineAt ?: Long.MAX_VALUE) <= eod }
    val next = snap.items.filter { it.isOpen && (it.deadlineAt ?: 0) > t }.minByOrNull { it.deadlineAt!! }
    val last = state.repo.db.getMeta("lastSync")?.toLongOrNull()
    val stale = last == null || t - last > Format.DAY
    val close = { Bus.trayPanel = false }
    PopupWindow(330, if (next != null) 420 else 356, left = false, onDismiss = close, focus = true) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                Logo(24.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Txt(S.cur.appName, T.bodyB)
                    Txt(if (last == null) tr("لم تُزامن بعد", "Not synced yet") else tr("متزامن · آخر مرة ${Format.relative(last)}", "Synced · ${Format.relative(last)}"), T.small, if (stale) C.orange else C.teal)
                }
                Txt(tr("$left متبقية", "$left left"), T.smallB, C.muted)
            }
            Spacer(Modifier.height(10.dp))
            next?.let { n ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).clickableHand { close(); open(); state.selected = n.id }.padding(12.dp)) {
                    Txt(tr("القادم · ${Format.time(n.deadlineAt!!)}", "Next · ${Format.time(n.deadlineAt!!)}"), T.small, C.accent)
                    Txt(n.title, T.bodyB, maxLines = 1)
                }
                Spacer(Modifier.height(8.dp))
            }
            PrimaryButton(tr("مزامنة الآن", "Sync now"), Icons.Rounded.QrCode2, modifier = Modifier.fillMaxWidth()) { close(); open(); state.syncOpen = true }
            Spacer(Modifier.height(6.dp))
            TrayRow(Icons.Rounded.Add, tr("مهمة جديدة", "New task"), "Ctrl Alt N") { close(); open(); state.quickAdd = true }
            TrayRow(Icons.Rounded.Today, tr("افتح اليوم", "Open Today")) { close(); open() }
            val prof by state.repo.profile.collectAsState()
            TrayRow(Icons.Rounded.Widgets, if (prof.widgetEnabled) tr("إخفاء الويدجت", "Hide widget") else tr("إظهار الويدجت", "Show widget")) { state.repo.saveProfile(prof.copy(widgetEnabled = !prof.widgetEnabled)) }
            TrayRow(Icons.Rounded.Settings, tr("الإعدادات", "Settings")) { close(); open(); state.openSettings(SettingsPage.ACCOUNT) }
            HLine(Modifier.padding(vertical = 6.dp))
            TrayRow(Icons.Rounded.Logout, tr("إغلاق نظّملي", "Quit Nazzemli"), muted = true) { onQuit() }
        }
    }
}

@Composable
private fun TrayRow(icon: ImageVector, label: String, hint: String? = null, muted: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).clickableHand(onClick = onClick).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (muted) C.muted else C.text2, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(12.dp))
        Txt(label, T.body, if (muted) C.muted else C.text, modifier = Modifier.weight(1f)); hint?.let { KeyHint(it) }
    }
}

@Composable
private fun NoticeWindow(state: AppState, n: Notice, onOpen: () -> Unit) {
    val dismiss = { Bus.notices.remove(n); Unit }
    LaunchedEffect(n) { delay(if (n is Notice.Task) 30_000 else 15_000); dismiss() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    PopupWindow(370, 124, left = rtl, onDismiss = dismiss, focus = false) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Logo(20.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).clickableHand { if (n is Notice.Task) state.selected = n.itemId; onOpen(); dismiss() }) {
                    Txt(n.title + if (Bus.notices.size > 1) "  ·  +${Bus.notices.size - 1}" else "", T.bodyB, maxLines = 1); Txt(n.body, T.small, C.text2, maxLines = 2)
                }
                Icon(Icons.Rounded.Close, null, tint = C.muted, modifier = Modifier.size(16.dp).clickableHand(onClick = dismiss))
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val m = Modifier.weight(1f)
                when (n) {
                    is Notice.Task -> {
                        PrimaryButton(tr("أنجزت", "Done"), modifier = m) { state.repo.setStatus(n.itemId, com.nazzemli.desktop.data.ItemStatus.DONE); dismiss() }
                        GhostButton(tr("بعد ساعة", "In 1 hour"), modifier = m) { state.repo.snooze(n.itemId, 60); dismiss() }
                        GhostButton(tr("غداً", "Tomorrow"), modifier = m) { state.repo.item(n.itemId)?.let { moveToTomorrow(state, it) }; dismiss() }
                    }
                    is Notice.NoSync -> {
                        PrimaryButton(tr("اعرض الرمز", "Show code"), modifier = m) { onOpen(); state.syncOpen = true; dismiss() }
                        GhostButton(tr("لاحقاً", "Later"), modifier = m) { dismiss() }
                    }
                    is Notice.Morning -> PrimaryButton(tr("افتح اليوم", "Open Today"), modifier = m) { onOpen(); state.go(Section.Today); dismiss() }
                }
            }
        }
    }
}
