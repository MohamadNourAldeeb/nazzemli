package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.theme.L
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Translate
import com.nazzemli.app.ui.theme.roseBackdrop
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.Profile
import com.nazzemli.app.reminders.Notifier
import com.nazzemli.app.reminders.Scheduler
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.Logo
import com.nazzemli.app.ui.components.Orbits
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.components.riseIn
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AboutScreen(vm: AppViewModel, profile: Profile, onBack: () -> Unit, onEditProfile: () -> Unit, onSync: () -> Unit = {}, onLanguage: () -> Unit = {}) {
    val ctx = LocalContext.current
    var confirmImport by remember { mutableStateOf<Uri?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(vm::exportBackup) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { confirmImport = it }
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), onBack)
            Spacer(Modifier.width(10.dp))
            Text(L("عن التطبيق", "About"), style = T.h3, color = C.text)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.fillMaxWidth().riseIn(0), contentAlignment = Alignment.Center) {
                Orbits(Modifier.size(width = 300.dp, height = 200.dp), alpha = 0.35f)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(C.surface).border(1.dp, C.pick(0xFF2A2F3B, 0xFFE6D6DD), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Logo(Modifier.size(72.dp)) }
                    Spacer(Modifier.height(12.dp))
                    Text(L("نظّملي", "Nazzemli"), style = T.title, color = C.text)
                    Text(L("الإصدار $version", "Version $version"), style = T.caption, color = C.muted)
                }
            }

            Row(
                Modifier.riseIn(1).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.pick(0xFF2E2A20, 0xFFEFD9E2), RoundedCornerShape(22.dp)).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Code, null, tint = C.gold, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(L("تصميم وتطوير", "Design and development"), style = T.tiny, color = C.muted)
                    Text(L("المهندس محمد نور الديب", "Eng. Mohammad Nour Al-Deeb"), style = T.h3.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), color = C.text)
                }
            }

            Group(Modifier.riseIn(2)) {
                InfoRow(Icons.Rounded.Lock, C.follow, L("بياناتك على جهازك فقط، ولا يُرفع شيء إلى أي خادم", "Your data stays on your device. Nothing is uploaded to any server"))
                InfoRow(Icons.Rounded.CloudOff, C.task, L("يعمل بالكامل دون إنترنت", "Works fully offline"))
                InfoRow(Icons.Rounded.NotificationsActive, C.gold, L("التذكيرات تصدر من الهاتف نفسه، حتى لو كان التطبيق مغلقاً", "Reminders come from the phone itself, even when the app is closed"), last = true)
            }

            Text(com.nazzemli.app.ui.theme.L("المزامنة", "Sync"), style = T.smallBold, color = C.muted)
            Group {
                val ls by vm.lastSync.collectAsStateWithLifecycle()
                ActionRow(Icons.Rounded.Laptop, com.nazzemli.app.ui.theme.L("مزامنة مع الحاسوب", "Sync with computer"),
                    ls?.let { com.nazzemli.app.ui.theme.L("آخر مرة ", "Last ") + com.nazzemli.app.util.Format.relative(it) } ?: com.nazzemli.app.ui.theme.L("امسح الرمز من نظّملي على الحاسوب", "Scan the code from Nazzemli on your computer"), onSync)
            }

            Text(L("حسابي", "My account"), style = T.smallBold, color = C.muted)
            Group {
                ActionRow(Icons.Rounded.Translate, L("اللغة", "Language"), L("العربية", "English"), onLanguage)
                ActionRow(Icons.Rounded.Person, L("الاسم والمهنة", "Name and profession"), profile.fullTitle, onEditProfile)
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L("كيف نخاطبك", "How we address you"), style = T.small, color = C.text)
                    com.nazzemli.app.ui.components.Segmented(
                        com.nazzemli.app.data.Gender.entries, profile.gender, { it.label },
                    ) { vm.setGender(it) }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L("لون التطبيق", "App color"), style = T.small, color = C.text)
                    com.nazzemli.app.ui.components.Segmented(
                        listOf(false, true), profile.rose, { if (it) L("وردي", "Pink") else L("ذهبي", "Gold") },
                        { if (it) androidx.compose.ui.graphics.Color(0xFFB8476F) else androidx.compose.ui.graphics.Color(0xFFD9B26A) },
                    ) { C.rose = it; vm.setRose(it) }
                }
                run {
                    val on by vm.prayerOn.collectAsStateWithLifecycle()
                    val city by vm.prayerCity.collectAsStateWithLifecycle()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Mosque, null, tint = C.gold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(com.nazzemli.app.ui.theme.L("مواقيت الصلاة", "Prayer times"), style = T.small, color = C.text)
                                Text(com.nazzemli.app.ui.theme.L("تقسيم اليوم وخيار «حسب الصلاة» في المواعيد", "Split the day and pick times by prayer"), style = T.tiny, color = C.muted)
                            }
                            androidx.compose.material3.Switch(on, { vm.setPrayer(it) }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = C.gold))
                        }
                        if (on) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            com.nazzemli.app.util.Prayer.CITIES.forEach { c ->
                                ChoiceBox(if (com.nazzemli.app.ui.theme.isEnglish) c.en else c.ar, c == city) { vm.setPrayer(true, c) }
                            }
                        }
                    }
                }
                run {
                    var editingCode by remember { mutableStateOf(false) }
                    var code by remember { mutableStateOf("") }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = C.gold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(L("رمز خاص", "Special code"), style = T.small, color = C.text)
                                Text(if (profile.isTala) L("نسخة تالا مفعّلة", "Tala edition is on") else L("إن كان لديك رمز، فاكتبه هنا", "If you have a code, enter it here"), style = T.tiny, color = if (profile.isTala) C.gold else C.muted)
                            }
                            if (profile.specialCode.isNotBlank()) TextButton(onClick = { vm.setSpecialCode(""); editingCode = false }) { Text(L("احذف", "Remove"), style = T.tiny, color = C.bug) }
                            else TextButton(onClick = { editingCode = !editingCode; code = "" }) { Text(L("أدخل رمزاً", "Enter code"), style = T.tiny, color = C.gold) }
                        }
                        if (editingCode && profile.specialCode.isBlank()) {
                            NzField(code, { code = it.trim() }, L("الرمز", "Code"), placeholder = "", singleLine = true)
                            TextButton(onClick = { vm.setSpecialCode(code); editingCode = false }, enabled = code.isNotBlank()) {
                                Text(L("فعّل", "Activate"), style = T.smallBold, color = C.gold)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WbSunny, null, tint = C.gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(L("رسالة الصباح", "Morning message"), style = T.small, color = C.text)
                        Text(if (profile.morningEnabled) L("يومياً الساعة ${profile.morningHour}:00", "Daily at ${profile.morningHour}:00") else L("متوقفة", "Off"), style = T.tiny, color = C.muted)
                    }
                    if (profile.morningEnabled) {
                        TextButton(onClick = { vm.setMorning(true, if (profile.morningHour >= 10) 6 else profile.morningHour + 1) }) {
                            Text(L("غيّر الساعة", "Change hour"), style = T.tiny, color = C.gold)
                        }
                    }
                    Switch(
                        checked = profile.morningEnabled,
                        onCheckedChange = { vm.setMorning(it, profile.morningHour) },
                        colors = SwitchDefaults.colors(checkedThumbColor = C.onGold, checkedTrackColor = C.gold, uncheckedTrackColor = C.chip),
                    )
                }
            }

            Group {
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = C.follow, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(L("تشجيع الظهر والعصر والمساء", "Afternoon and evening nudges"), style = T.small, color = C.text)
                        Text(if (profile.nudgesEnabled) L("الواحدة ظهراً، الرابعة عصراً، الثامنة مساءً", "1 PM, 4 PM and 8 PM") else L("متوقف", "Off"), style = T.tiny, color = C.muted)
                    }
                    Switch(
                        checked = profile.nudgesEnabled,
                        onCheckedChange = { vm.setNudges(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = C.onGold, checkedTrackColor = C.gold, uncheckedTrackColor = C.chip),
                    )
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = C.gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (profile.female) L("صوت «الحمد لله» عند إنجاز مهمة", "\"Alhamdulillah\" sound when you finish a task") else L("صوت «الحمد لله» عند إنجاز مهمة", "\"Alhamdulillah\" sound when you finish a task"), style = T.small, color = C.text)
                        Text(if (profile.naturalVoice) L("مفعّل", "On") else L("متوقف", "Off"), style = T.tiny, color = C.muted)
                    }
                    Switch(
                        checked = profile.naturalVoice,
                        onCheckedChange = { vm.setNaturalVoice(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = C.onGold, checkedTrackColor = C.gold, uncheckedTrackColor = C.chip),
                    )
                }
            }

            Text(L("المساعد", "Assistant"), style = T.smallBold, color = C.muted)
            Group {
                val key by vm.groqKey.collectAsState()
                var editing by remember { mutableStateOf(false) }
                var draft by remember { mutableStateOf("") }
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = C.gold, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(L("مفتاح Groq", "Groq key"), style = T.small, color = C.text)
                            Text(if (key.isBlank()) L("لا يوجد مفتاح، المساعد متوقف", "No key, the assistant is off") else L("محفوظ على الهاتف: ", "Saved on phone: ") + "${key.take(6)}…${key.takeLast(4)}", style = T.tiny, color = C.muted)
                        }
                        TextButton(onClick = { editing = !editing; draft = "" }) { Text(if (key.isBlank()) L("أضف مفتاحاً", "Add key") else L("غيّر", "Change"), style = T.tiny, color = C.gold) }
                        if (key.isNotBlank()) TextButton(onClick = { vm.setGroqKey(""); editing = false }) { Text(L("احذف", "Remove"), style = T.tiny, color = C.bug) }
                    }
                    if (editing) {
                        NzField(draft, { draft = it.trim() }, L("الصق المفتاح", "Paste the key"), placeholder = "gsk_...", singleLine = true)
                        TextButton(onClick = { vm.setGroqKey(draft); editing = false }, enabled = draft.startsWith("gsk_") && draft.length > 20) {
                            Text(L("احفظ", "Save"), style = T.smallBold, color = C.gold)
                        }
                    }
                }
            }

            Text(L("التذكيرات", "Reminders"), style = T.smallBold, color = C.muted)
            Group {
                ActionRow(Icons.Rounded.NotificationsActive, L("الإشعارات", "Notifications"), if (Notifier.canNotify(ctx)) L("مفعّلة", "On") else L("متوقفة، اضغط لتفعيلها", "Off, tap to turn on")) {
                    ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ActionRow(Icons.Rounded.Alarm, L("التنبيه في الوقت الدقيق", "Exact-time alerts"), if (Scheduler.canExact(ctx)) L("مسموح", "Allowed") else L("غير مسموح، اضغط للسماح", "Not allowed, tap to allow")) {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))) }
                    }
                }
                ActionRow(
                    Icons.Rounded.BatteryChargingFull, L("توفير البطارية", "Battery saver"),
                    L("بعض الهواتف (شاومي، هواوي، سامسونج) تغلق التطبيقات. استثنِ نظّملي كي لا تضيع التنبيهات", "Some phones (Xiaomi, Huawei, Samsung) close apps. Exclude Nazzemli so alerts aren't lost"),
                ) {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            }

            Text(L("النسخة الاحتياطية", "Backup"), style = T.smallBold, color = C.muted)
            Group {
                ActionRow(Icons.Rounded.Upload, L("حفظ نسخة احتياطية", "Save a backup"), L("ملف يضم كل شيء مع الصور والفيديوهات", "One file with everything, including photos and videos")) {
                    val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    exporter.launch("nazzemli-backup-$stamp.zip")
                }
                ActionRow(Icons.Rounded.Download, L("الاسترجاع من نسخة", "Restore from a backup"), L("يستبدل البيانات الحالية", "Replaces the current data")) {
                    importer.launch(arrayOf("application/zip", "application/octet-stream"))
                }
            }

            Text(L("صُنع بحبّ لتنظيم العمل · 2026", "Made with love for organized work · 2026"), style = T.tiny, color = C.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
        }
    }

    confirmImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmImport = null },
            containerColor = C.surface,
            title = { Text(L("استرجاع النسخة؟", "Restore this backup?"), style = T.h3) },
            text = { Text(L("ستُستبدل كل البيانات الحالية بالنسخة التي اخترتها.", "All current data will be replaced by the backup you chose."), style = T.small, color = C.textSoft) },
            confirmButton = { TextButton(onClick = { vm.importBackup(uri); confirmImport = null }) { Text(L("استرجع", "Restore"), color = C.gold) } },
            dismissButton = { TextButton(onClick = { confirmImport = null }) { Text(L("إلغاء", "Cancel"), color = C.muted) } },
        )
    }
}

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.line, RoundedCornerShape(22.dp)).padding(vertical = 4.dp)) {
        content()
    }
}

@Composable
private fun InfoRow(icon: ImageVector, tint: Color, text: String, last: Boolean = false) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = T.small, color = C.text)
    }
    if (!last) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(C.line))
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp)).pressClick(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = C.gold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.small, color = C.text)
            Text(sub, style = T.tiny, color = C.muted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = C.faint, modifier = Modifier.size(20.dp))
    }
}
