package com.nazzemli.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.nazzemli.desktop.data.ItemStatus
import com.nazzemli.desktop.util.Format

@Composable
fun Logo(size: androidx.compose.ui.unit.Dp = 22.dp) = Icon(Icons.Rounded.PlaylistAddCheck, null, tint = C.accent, modifier = Modifier.size(size))

@Composable
fun TitleBarContent(state: AppState, onMin: () -> Unit, onMax: () -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(44.dp).background(C.bg).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Logo(); Spacer(Modifier.width(8.dp)); Txt(S.cur.appName, T.bodyB)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.width(440.dp).height(32.dp).clip(RoundedCornerShape(10.dp)).background(C.panel).border(1.dp, C.border, RoundedCornerShape(10.dp))
                .clickableHand { state.search = true }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = C.muted, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
            Txt(tr("ابحث أو اكتب أمراً…", "Search or type a command…"), T.small, C.muted, modifier = Modifier.weight(1f)); KeyHint("Ctrl K")
        }
        Spacer(Modifier.weight(1f))
        WinBtn(Icons.Rounded.Remove, onMin); WinBtn(Icons.Rounded.CropSquare, onMax); WinBtn(Icons.Rounded.Close, onClose, danger = true)
    }
}

@Composable
private fun WinBtn(icon: ImageVector, onClick: () -> Unit, danger: Boolean = false) {
    val src = remember { MutableInteractionSource() }
    val h by src.collectIsHoveredAsState()
    Box(Modifier.size(44.dp, 32.dp).clip(RoundedCornerShape(6.dp)).background(if (h) (if (danger) Color(0xFFC42B1C) else C.raised) else Color.Transparent).hoverable(src).clickableHand(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = C.text2, modifier = Modifier.size(16.dp))
    }
}

@Composable
fun Sidebar(state: AppState, snap: Snapshot) {
    val now = System.currentTimeMillis(); val eod = Format.endOfDay(now)
    val open = snap.items.filter { it.isOpen }
    var addProject by remember { mutableStateOf(false) }
    var addPerson by remember { mutableStateOf(false) }
    Column(Modifier.width(260.dp).fillMaxHeight().background(C.bg).padding(12.dp)) {
        PrimaryButton(tr("مهمة جديدة", "New task"), Icons.Rounded.Add, hint = "Ctrl N", modifier = Modifier.fillMaxWidth()) { state.quickAdd = true }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            NavRow(Icons.Rounded.Today, tr("اليوم", "Today"), open.count { (it.deadlineAt ?: Long.MAX_VALUE) <= eod }, state.section == Section.Today) { state.go(Section.Today) }
            NavRow(Icons.Rounded.CalendarMonth, tr("القادم", "Upcoming"), open.count { (it.deadlineAt ?: 0) > eod }, state.section == Section.Upcoming) { state.go(Section.Upcoming) }
            NavRow(Icons.Rounded.Inbox, tr("الوارد", "Inbox"), open.count { it.projectId == null }, state.section == Section.Inbox) { state.go(Section.Inbox) }
            NavRow(Icons.Rounded.TaskAlt, tr("المُنجزات", "Done"), 0, state.section == Section.Done) { state.go(Section.Done) }

            SectionLabel(tr("المشاريع", "Projects")) { addProject = true }
            snap.projects.filter { !it.isArchived }.forEach { p ->
                NavRow(null, p.name, open.count { it.projectId == p.id }, (state.section as? Section.Project)?.id == p.id, dot = p.color.color()) { state.go(Section.Project(p.id)) }
            }
            if (snap.projects.isEmpty()) Txt(tr("اكتب #اسم_المشروع في أي مهمة", "Type #project in any task"), T.small, C.faint, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))

            SectionLabel(tr("الفريق", "Team")) { addPerson = true }
            snap.people.filter { it.isActive }.forEach { p ->
                NavRow(null, p.name, open.count { it.assigneeId == p.id }, (state.section as? Section.Person)?.id == p.id, avatar = p) { state.go(Section.Person(p.id)) }
            }
            if (snap.people.isEmpty()) Txt(tr("اكتب @الاسم لإسناد مهمة", "Type @name to assign"), T.small, C.faint, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        NavRow(Icons.Rounded.Settings, tr("الإعدادات", "Settings"), 0, state.section == Section.Settings && state.settingsPage != SettingsPage.SYNC) { state.openSettings(SettingsPage.ACCOUNT) }
        Spacer(Modifier.height(8.dp))
        SyncCard(state)
    }
    if (addProject) ProjectDialog(state, null) { addProject = false }
    if (addPerson) PersonDialog(state, null) { addPerson = false }
}

@Composable
private fun SectionLabel(text: String, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(text, T.smallB, C.muted, modifier = Modifier.weight(1f))
        IconBtn(Icons.Rounded.Add, text, C.muted, 26.dp, onAdd)
    }
}

@Composable
private fun NavRow(icon: ImageVector?, label: String, count: Int, selected: Boolean, dot: Color? = null, avatar: com.nazzemli.desktop.data.Person? = null, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val h by src.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) C.raised else if (h) C.card else Color.Transparent)
            .hoverable(src).clickableHand(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            icon != null -> Icon(icon, null, tint = if (selected) C.accent else C.text2, modifier = Modifier.size(19.dp))
            avatar != null -> Avatar(avatar.name, avatar.color.color(), 20.dp)
            dot != null -> Box(Modifier.size(19.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(dot)) }
        }
        Spacer(Modifier.width(12.dp))
        Txt(label, if (selected) T.bodyB else T.body, if (selected) C.text else C.text2, maxLines = 1, modifier = Modifier.weight(1f))
        if (count > 0) Txt("$count", T.smallB, if (selected) C.accent else C.muted)
    }
}

@Composable
fun SyncCard(state: AppState) {
    val v by state.repo.version.collectAsState()
    val last = remember(v, state.syncOpen) { state.repo.db.getMeta("lastSync")?.toLongOrNull() }
    val peer = remember(v, state.syncOpen) { state.repo.db.getMeta("lastPeer") }
    val stale = last == null || System.currentTimeMillis() - last > Format.DAY
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card).border(1.dp, C.line, RoundedCornerShape(14.dp))
            .clickableHand { state.syncOpen = true }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Smartphone, null, tint = C.text2, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Txt(if (last == null) tr("لم يُربط بهاتف بعد", "No phone linked yet") else if (stale) tr("مرّ يوم دون مزامنة", "Not synced today") else tr("متزامن مع الهاتف", "Synced with phone"), T.smallB, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (last == null) C.faint else if (stale) C.orange else C.green)); Spacer(Modifier.width(6.dp))
                Txt(last?.let { tr("آخر مرة ${Format.ago(it)}", "Last sync: ${Format.ago(it).replaceFirstChar { c -> c.lowercase() }}") } ?: tr("اضغط لعرض الرمز", "Click to show the code"), T.tiny, C.muted, maxLines = 1)
            }
        }
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(C.accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.QrCode2, tr("مزامنة الآن", "Sync now"), tint = C.accent, modifier = Modifier.size(18.dp))
        }
    }
}
