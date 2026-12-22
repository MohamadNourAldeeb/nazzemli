package com.nazzemli.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.sync.LanServer
import com.nazzemli.desktop.system.Backup
import com.nazzemli.desktop.system.Autostart
import com.nazzemli.desktop.util.Format

@Composable
fun SettingsScreen(state: AppState) {
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(220.dp).fillMaxHeight().background(C.panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(tr("الإعدادات", "Settings"), T.h2, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
            val pages = listOf(
                SettingsPage.ACCOUNT to (Icons.Rounded.Person to tr("الحساب", "Account")),
                SettingsPage.APPEARANCE to (Icons.Rounded.Palette to tr("المظهر", "Appearance")),
                SettingsPage.LANGUAGE to (Icons.Rounded.Language to tr("اللغة", "Language")),
                SettingsPage.NOTIFICATIONS to (Icons.Rounded.Notifications to tr("التنبيهات", "Notifications")),
                SettingsPage.SYNC to (Icons.Rounded.Devices to tr("المزامنة", "Sync")),
                SettingsPage.SHORTCUTS to (Icons.Rounded.Keyboard to tr("الاختصارات", "Shortcuts")),
                SettingsPage.BACKUP to (Icons.Rounded.CloudUpload to tr("النسخ الاحتياطي", "Backup")),
            )
            pages.forEach { (p, v) ->
                val on = state.settingsPage == p
                Row(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.raised else Color.Transparent).clickableHand { state.settingsPage = p }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(v.first, null, tint = if (on) C.accent else C.text2, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)); Txt(v.second, if (on) T.bodyB else T.body, if (on) C.text else C.text2)
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(C.line))
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(32.dp)) {
            Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (state.settingsPage) {
                    SettingsPage.ACCOUNT -> Account(state)
                    SettingsPage.APPEARANCE -> { Appearance(state); WidgetSettings(state) }
                    SettingsPage.LANGUAGE -> LanguagePage(state)
                    SettingsPage.NOTIFICATIONS -> Notifications(state)
                    SettingsPage.SYNC -> SyncSettings(state)
                    SettingsPage.SHORTCUTS -> Shortcuts()
                    SettingsPage.BACKUP -> BackupPage(state)
                }
            }
        }
    }
}

@Composable private fun PageTitle(t: String, sub: String) { Column { Txt(t, T.h1.copy(fontSize = T.h2.fontSize)); Txt(sub, T.body, C.muted) } }

@Composable
private fun SettingRow(icon: ImageVector, title: String, sub: String?, iconTint: Color = C.text2, last: Boolean = false, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(C.raised), contentAlignment = Alignment.Center) { Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { Txt(title, T.bodyB); sub?.let { Txt(it, T.small, C.muted) } }
        Spacer(Modifier.width(12.dp)); trailing()
    }
    if (!last) HLine()
}

@Composable
private fun Account(state: AppState) {
    val p by state.repo.profile.collectAsState()
    var name by remember { mutableStateOf(p.name) }
    PageTitle(tr("الحساب", "Account"), tr("كيف يناديك التطبيق", "How the app addresses you"))
    Panel {
        Txt(tr("الاسم", "Name"), T.smallB, C.muted); Spacer(Modifier.height(6.dp))
        Field(name, { name = it; state.repo.saveProfile(state.repo.profile.value.copy(name = it.trim())) }, tr("اسمك", "Your name"), Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        Txt(tr("المخاطبة", "Address me as"), T.smallB, C.muted); Spacer(Modifier.height(6.dp))
        SegTabs(listOf(tr("ذكر", "He") to null, tr("أنثى", "She") to null), p.gender.ordinal) { state.repo.saveProfile(p.copy(gender = Gender.entries[it])) }
        Spacer(Modifier.height(14.dp))
        Txt(tr("المهنة", "Profession"), T.smallB, C.muted); Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Profession.entries.chunked(5).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { pr ->
                    val on = pr == p.profession
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) C.accent.copy(alpha = 0.12f) else Color.Transparent).border(1.dp, if (on) C.accent else C.border, RoundedCornerShape(10.dp))
                        .clickableHand { state.repo.saveProfile(p.copy(profession = pr)) }.padding(horizontal = 12.dp, vertical = 6.dp)) { Txt(S.cur.profession(pr, p.female), T.body, if (on) C.accent else C.text2) }
                }
            } }
        }
    }
}

@Composable
private fun Appearance(state: AppState) {
    val p by state.repo.profile.collectAsState()
    PageTitle(tr("المظهر", "Appearance"), tr("لون التطبيق والويدجت", "App color and widget"))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(false to (tr("ذهبي", "Gold") to Gold.accent), true to (tr("وردي", "Rose") to Rose.accent)).forEach { (rose, v) ->
            val on = p.rose == rose
            Column(Modifier.width(200.dp).clip(RoundedCornerShape(16.dp)).background(C.card).border(2.dp, if (on) v.second else C.line, RoundedCornerShape(16.dp)).clickableHand { state.repo.saveProfile(p.copy(rose = rose)) }.padding(16.dp)) {
                Box(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(12.dp)).background(C.bg), contentAlignment = Alignment.Center) { Box(Modifier.size(100.dp, 26.dp).clip(RoundedCornerShape(8.dp)).background(v.second)) }
                Spacer(Modifier.height(10.dp)); Txt(v.first, T.bodyB, if (on) v.second else C.text)
            }
        }
    }
}

@Composable
private fun WidgetSettings(state: AppState) {
    val p by state.repo.profile.collectAsState()
    Panel {
        SettingRow(Icons.Rounded.Widgets, tr("ويدجت سطح المكتب", "Desktop widget"), tr("مهام اليوم على سطح المكتب: أنجزها وأضف إليها دون فتح التطبيق. اسحبه من أعلاه لتحريكه.", "Today's tasks on your desktop: tick and add without opening the app. Drag its top to move it.")) {
            Toggle(p.widgetEnabled) { state.repo.saveProfile(p.copy(widgetEnabled = it)) }
        }
        SettingRow(Icons.Rounded.PushPin, tr("فوق كل النوافذ", "Keep on top"), tr("يبقى ظاهراً حتى فوق البرامج الأخرى", "Stays visible over other apps"), last = true) {
            Toggle(p.widgetOnTop) { state.repo.saveProfile(p.copy(widgetOnTop = it)) }
        }
    }
}

@Composable
private fun LanguagePage(state: AppState) {
    val p by state.repo.profile.collectAsState()
    PageTitle(tr("اللغة", "Language"), tr("لغة الواجهة", "Interface language"))
    Panel {
        SettingRow(Icons.Rounded.Language, "العربية", "واجهة بالفصحى، من اليمين إلى اليسار") { Toggle(p.language == "ar") { if (it) state.repo.saveProfile(p.copy(language = "ar")) } }
        SettingRow(Icons.Rounded.Translate, "English", "Left-to-right interface. Typing in Arabic or English still works.", last = true) { Toggle(p.language == "en") { if (it) state.repo.saveProfile(p.copy(language = "en")) } }
    }
}

@Composable
private fun Notifications(state: AppState) {
    val p by state.repo.profile.collectAsState()
    PageTitle(tr("التنبيهات", "Notifications"), tr("تظهر من أيقونة الشريط بجانب الساعة", "Shown from the tray icon by the clock"))
    Panel {
        SettingRow(Icons.Rounded.WbSunny, tr("رسالة الصباح", "Morning message"), tr("كل يوم الساعة ${p.morningHour}:00 بعدد مهامك", "Every day at ${p.morningHour}:00 with your task count")) { Toggle(p.morningEnabled) { state.repo.saveProfile(p.copy(morningEnabled = it)) } }
        SettingRow(Icons.Rounded.Schedule, tr("ساعة رسالة الصباح", "Morning hour"), null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(6, 7, 8, 9, 10).forEach { h ->
                val on = p.morningHour == h
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) C.accent else C.raised).clickableHand { state.repo.saveProfile(p.copy(morningHour = h)) }.padding(horizontal = 10.dp, vertical = 4.dp)) { Txt("$h:00", T.smallB, if (on) C.accentInk else C.text2) }
            } }
        }
        SettingRow(Icons.Rounded.VolumeUp, tr("صوت التنبيه", "Notification sound"), tr("صوت ويندوز الافتراضي مع كل تنبيه", "Windows' default sound with each alert")) { Toggle(p.notifySound) { state.repo.saveProfile(p.copy(notifySound = it)) } }
        SettingRow(Icons.Rounded.Favorite, tr("رسائل تشجيعية", "Encouraging nudges"), tr("الظهر والعصر والمساء", "Noon, afternoon and evening")) { Toggle(p.nudgesEnabled) { state.repo.saveProfile(p.copy(nudgesEnabled = it)) } }
        SettingRow(Icons.Rounded.PowerSettingsNew, tr("التشغيل مع ويندوز", "Start with Windows"), tr("يعمل في الخلفية لتصلك التنبيهات", "Runs in the background so reminders arrive"), last = true) {
            Toggle(p.startWithWindows) { state.repo.saveProfile(p.copy(startWithWindows = it)); Autostart.set(it) }
        }
    }
}

@Composable
private fun SyncSettings(state: AppState) {
    val p by state.repo.profile.collectAsState()
    val v by state.repo.version.collectAsState()
    val peers = remember(v, state.syncOpen) { state.sync.peers() }
    val ips = remember { LanServer.lanAddresses() }
    PageTitle(tr("المزامنة مع الهاتف", "Sync with phone"), tr("بلا خادم. مباشرة على الشبكة نفسها، أو عبر Google Drive عند الابتعاد.", "No server. Directly on the same Wi-Fi, or through Google Drive when apart."))
    Panel(padding = 18.dp) {
        SettingRow(Icons.Rounded.QrCode2, tr("المزامنة بالرمز", "Sync with a code"), tr("اعرض الرمز وامسحه بكاميرا الهاتف", "Show the code and scan it with your phone"), C.accent) {
            PrimaryButton(tr("اعرض الرمز", "Show code"), Icons.Rounded.QrCode2) { state.syncOpen = true }
        }
        SettingRow(Icons.Rounded.Wifi, tr("على الشبكة نفسها", "Same Wi-Fi"), tr("مباشرة بين الجهازين، الأسرع", "Directly between the two, fastest"), C.teal) {
            Pill(if (ips.isNotEmpty()) tr("يعمل", "Ready") else tr("غير متصل", "Offline"), if (ips.isNotEmpty()) C.teal else C.orange)
        }
        DriveRow(state)
        SettingRow(Icons.Rounded.Schedule, tr("تذكير إذا مرّ يوم دون مزامنة", "Remind me after a day without syncing"), tr("إشعار صغير من أيقونة الشريط", "A small notice from the tray icon"), last = true) {
            Toggle(p.remindNoSync) { state.repo.saveProfile(p.copy(remindNoSync = it)) }
        }
    }
    Panel {
        Txt(tr("الأجهزة المرتبطة", "Linked devices"), T.h3); Spacer(Modifier.height(8.dp))
        if (peers.isEmpty()) Txt(tr("لم تُزامن مع أي هاتف بعد.", "No phone has synced yet."), T.body, C.muted)
        peers.forEach { peer ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Smartphone, null, tint = C.text2); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Txt(peer.name, T.bodyB); Txt("${peer.platform.replaceFirstChar { it.uppercase() }} · " + tr("آخر مزامنة ${Format.relative(peer.lastSync)}", "last synced ${Format.relative(peer.lastSync)}"), T.small, C.muted) }
                Txt(tr("إلغاء الربط", "Unlink"), T.smallB, C.coral, modifier = Modifier.clickableHand { state.sync.forget(peer.id); state.repo.changed() })
            }
        }
    }
    Txt(tr("إذا عُدّل الشيء نفسه على الجهازين، يُعتمد آخر تعديل.", "If the same thing changes on both, the latest edit wins."), T.small, C.muted)
}

@Composable
private fun Shortcuts() {
    PageTitle(tr("الاختصارات", "Shortcuts"), tr("كل شيء من لوحة المفاتيح", "Everything from the keyboard"))
    Panel {
        listOf(
            "Ctrl+Alt+N" to tr("مهمة جديدة من أي مكان في ويندوز", "New task from anywhere in Windows"),
            "Ctrl+N" to tr("مهمة جديدة", "New task"), "Ctrl+K" to tr("البحث والأوامر", "Search & commands"),
            "Ctrl+1…4" to tr("اليوم، القادم، الوارد، المُنجزات", "Today, Upcoming, Inbox, Done"), "Ctrl+Shift+S" to tr("مزامنة مع الهاتف", "Sync with phone"),
            "↑ ↓" to tr("التنقّل بين المهام", "Move between tasks"), "Space" to tr("إنجاز المهمة المحددة", "Complete selected task"),
            "T" to tr("نقلها إلى الغد", "Move it to tomorrow"), "D" to tr("تعديل الموعد", "Edit due date"), "Delete" to tr("حذفها", "Delete it"), "Esc" to tr("إغلاق اللوحة أو النافذة", "Close panel or dialog"),
        ).forEachIndexed { i, (k, d) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Txt(d, T.body, modifier = Modifier.weight(1f)); KeyHint(k) }
            if (i < 10) HLine()
        }
    }
}

@Composable
private fun BackupPage(state: AppState) {
    PageTitle(tr("النسخ الاحتياطي", "Backup"), tr("ملف واحد فيه كل المهام والصور", "One file with all tasks and images"))
    Panel {
        SettingRow(Icons.Rounded.Download, tr("تصدير نسخة احتياطية", "Export a backup"), tr("ملف ‎.nazzemli تحفظه حيث تشاء", "A .nazzemli file you keep anywhere")) {
            GhostButton(tr("تصدير", "Export")) { Backup.export(state.repo)?.let { state.showToast(tr("حُفظت في ${it.name}", "Saved to ${it.name}")) } }
        }
        SettingRow(Icons.Rounded.Upload, tr("استرجاع نسخة", "Restore a backup"), tr("يدمجها مع ما لديك، ولا يحذف شيئاً", "Merges with what you have, deletes nothing"), last = true) {
            GhostButton(tr("استرجاع", "Restore")) { Backup.import(state.repo)?.let { n -> state.showToast(tr("استُرجع $n عنصراً", "Restored $n items")) } }
        }
    }
    Txt(tr("البيانات محفوظة على هذا الحاسوب فقط، في مجلد التطبيق: ", "Your data stays on this computer, in: ") + state.repo.dir.absolutePath, T.small, C.muted)
}

@Composable
private fun DriveRow(state: AppState) {
    val v by state.repo.version.collectAsState()
    val linked = remember(v) { state.driveAuth.linked }
    val email = remember(v) { state.driveAuth.email }
    val last = remember(v) { state.repo.db.getMeta("drive:lastSync")?.toLongOrNull() }
    var signing by remember { mutableStateOf(false) }
    val sub = when {
        !com.nazzemli.desktop.sync.DriveConfig.available -> tr("عند عدم وجودكما على الشبكة نفسها · قريباً", "When you're not on the same Wi-Fi · coming soon")
        signing -> tr("أكمل تسجيل الدخول في المتصفح…", "Finish signing in in your browser…")
        linked -> (email?.ifBlank { null } ?: "Google Drive") + " · " + (state.driveError?.let { tr("فشلت آخر محاولة", "last attempt failed") }
            ?: last?.let { tr("آخر مزامنة ${Format.relative(it)}", "last synced ${Format.relative(it)}") } ?: tr("لم تُزامن بعد", "not synced yet"))
        else -> tr("مشفّرة بالكامل، في مجلد مخفي لا يراه غير التطبيق", "Fully encrypted, in a hidden folder only the app can see")
    }
    SettingRow(Icons.Rounded.AddToDrive, tr("Google Drive", "Google Drive"), sub, C.blue) {
        when {
            !com.nazzemli.desktop.sync.DriveConfig.available -> Pill(tr("قريباً", "Soon"), C.muted)
            linked -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GhostButton(if (state.driveBusy) tr("يزامن…", "Syncing…") else tr("زامن الآن", "Sync now"), Icons.Rounded.Sync) { state.syncDrive(manual = true) }
                Txt(tr("إلغاء الربط", "Unlink"), T.smallB, C.coral, modifier = Modifier.clickableHand { Thread { state.driveAuth.signOut() }.start() })
            }
            else -> PrimaryButton(tr("ربط", "Link"), enabled = !signing) {
                signing = true
                Thread {
                    runCatching { state.driveAuth.signIn { url -> com.nazzemli.desktop.system.Desktop.browse(url) } }
                        .onSuccess { state.showToast(tr("رُبط Google Drive", "Google Drive linked")); state.syncDrive() }
                        .onFailure { state.showToast(tr("لم يكتمل الربط", "Linking didn't finish")) }
                    signing = false
                }.apply { isDaemon = true }.start()
            }
        }
    }
}
