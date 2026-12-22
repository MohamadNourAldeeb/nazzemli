package com.nazzemli.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nazzemli.app.data.Person
import com.nazzemli.app.ui.components.GhostButton
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.roseBackdrop
import com.nazzemli.app.util.Contacts
import com.nazzemli.app.util.PersonCard
import com.nazzemli.app.util.TextMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AddTab { CONTACTS, MANUAL, CARD }

class TeamAddActions(
    val onClose: () -> Unit = {},
    /** (الاسم، الرقم، الدور) والفريق */
    val onAdd: (List<Triple<String, String?, String?>>, String?) -> Unit = { _, _ -> },
    val onScan: () -> Unit = {},
    val onMyPhone: (String) -> Unit = {},
)

/** شاشة الإضافة مع تحميل جهات الاتصال (بإذن) */
@Composable
fun TeamAddScreen(people: List<Person>, myName: String, myRole: String?, myPhone: String, a: TeamAddActions) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var contacts by remember { mutableStateOf<List<Contacts.Contact>?>(null) }
    LaunchedEffect(granted) { if (granted) contacts = withContext(Dispatchers.IO) { Contacts.load(ctx) } }
    TeamAddPane(people, contacts, granted, { ask.launch(Manifest.permission.READ_CONTACTS) }, myName, myRole, myPhone, a)
}

@Composable
fun TeamAddPane(
    people: List<Person>,
    contacts: List<Contacts.Contact>?,
    granted: Boolean,
    onAskPermission: () -> Unit,
    myName: String, myRole: String?, myPhone: String,
    a: TeamAddActions,
    initialTab: AddTab = AddTab.CONTACTS,
    initialQuery: String = "",
) {
    var tab by remember { mutableStateOf(initialTab) }
    var q by remember { mutableStateOf(initialQuery) }
    var picked by remember { mutableStateOf(listOf<Contacts.Contact>()) }
    val teams = people.mapNotNull { it.team }.distinct()
    var team by remember { mutableStateOf(teams.firstOrNull()) }
    val inTeam = people.mapNotNull { Contacts.key(it.phone) }.toSet()

    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(L("أضف إلى الفريق", "Add to team"), style = T.h2, color = C.text)
                Text(
                    when (tab) { AddTab.CONTACTS -> L("من جهات الاتصال في هاتفك", "From your phone contacts"); AddTab.MANUAL -> L("اكتب الاسم والرقم", "Type a name and number"); AddTab.CARD -> L("بطاقة نظّملي بين جوالين", "Swap Nazzemli cards") },
                    style = T.caption, color = C.muted,
                )
            }
            IconBtn(Icons.Rounded.Close, L("إغلاق", "Close"), a.onClose)
        }
        Box(Modifier.padding(horizontal = 20.dp)) {
            Segmented(AddTab.entries.toList(), tab, { when (it) { AddTab.CONTACTS -> L("جهات الاتصال", "Contacts"); AddTab.MANUAL -> L("إدخال يدوي", "Manual"); AddTab.CARD -> L("امسح رمزاً", "Scan code") } }) { tab = it }
        }
        Spacer(Modifier.height(14.dp))
        when (tab) {
            AddTab.CONTACTS -> Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                if (!granted) {
                    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(L("اسمح بقراءة جهات الاتصال لتختار زملاءك بسرعة", "Allow contacts to pick teammates fast"), style = T.body, color = C.text, textAlign = TextAlign.Center)
                        PrimaryButton(L("اسمح بجهات الاتصال", "Allow contacts"), onAskPermission, Modifier.fillMaxWidth())
                    }
                } else {
                    NzField(q, { q = it }, L("ابحث بالاسم أو الرقم", "Search name or number"), singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    val qd = q.filter { it.isDigit() }
                    val shown = contacts.orEmpty().filter { c -> q.isBlank() || TextMatch.contains(c.name, q) || (qd.length >= 3 && c.phone.filter { it.isDigit() }.contains(qd)) }
                    Text(if (q.isBlank()) L("المميّزون أولاً", "Starred first") else L("${shown.size} نتيجة", "${shown.size} results"), style = T.tinyBold, color = C.muted, modifier = Modifier.padding(bottom = 8.dp))
                    LazyColumn(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.surface).border(1.dp, C.lineHi, RoundedCornerShape(20.dp)),
                        contentPadding = PaddingValues(6.dp),
                    ) {
                        items(shown.take(200), key = { it.phone }) { c ->
                            val already = Contacts.key(c.phone) in inTeam
                            val on = picked.any { it.phone == c.phone }
                            ContactRow(c, on, already) { picked = if (on) picked.filter { it.phone != c.phone } else picked + c }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.surfaceHi).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = C.muted, modifier = Modifier.size(16.dp))
                        Text(L("نستخدم الرقم لميزة «ذكّره بلطف» عبر واتساب. نقرأ الأسماء والأرقام فقط، ولا يخرج شيء من جهازك.", "We use the number for WhatsApp nudges. Only names and numbers are read, and nothing leaves your phone."),
                            style = T.tiny, color = C.textSoft)
                    }
                }
            }
            AddTab.MANUAL -> Column(Modifier.weight(1f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                var name by remember { mutableStateOf("") }
                var phone by remember { mutableStateOf("") }
                var role by remember { mutableStateOf("") }
                NzField(name, { name = it }, L("الاسم", "Name"), singleLine = true)
                NzField(phone, { phone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' } }, L("رقم واتساب (اختياري)", "WhatsApp number (optional)"), placeholder = "09XXXXXXXX", singleLine = true)
                NzField(role, { role = it }, L("الدور (اختياري)", "Role (optional)"), placeholder = L("مثلاً: مطوّر تطبيقات", "e.g. App developer"), singleLine = true)
                Spacer(Modifier.weight(1f))
                PrimaryButton(L("أضف", "Add"), { a.onAdd(listOf(Triple(name.trim(), phone.trim().ifBlank { null }, role.trim().ifBlank { null })), team); name = ""; phone = ""; role = "" },
                    Modifier.fillMaxWidth(), Icons.Rounded.PersonAdd, enabled = name.isNotBlank())
            }
            AddTab.CARD -> Column(Modifier.weight(1f).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                var phone by remember(myPhone) { mutableStateOf(myPhone) }
                Text(L("بطاقتي: يمسحها زميلك فتُضاف إلى فريقه", "My card: a teammate scans it to add you"), style = T.smallBold, color = C.text, textAlign = TextAlign.Center)
                QrImage(PersonCard.encode(PersonCard.Card(myName.ifBlank { L("أنا", "Me") }, phone.ifBlank { null }, myRole)), 210.dp)
                NzField(phone, { phone = it.filter { c -> c.isDigit() || c == '+' }; a.onMyPhone(phone) }, L("رقمي على واتساب (يظهر في البطاقة)", "My WhatsApp number (shown on card)"), singleLine = true)
                Spacer(Modifier.weight(1f))
                GhostButton(L("امسح بطاقة زميل", "Scan a teammate's card"), a.onScan, Modifier.fillMaxWidth(), Icons.Rounded.QrCodeScanner, C.gold)
            }
        }
        if (tab == AddTab.CONTACTS && granted) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L("اخترت ${picked.size}", "${picked.size} picked"), style = T.small, color = C.textSoft, modifier = Modifier.weight(1f))
                    if (teams.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (teams + listOf<String?>(null)).forEach { t ->
                            val on = team == t
                            Text(t ?: L("بلا فريق", "No team"), style = T.tinyBold, color = if (on) C.gold else C.muted,
                                modifier = Modifier.clip(CircleShape).background(if (on) C.gold.copy(alpha = 0.12f) else C.surfaceHi).pressClick { team = t }.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
                PrimaryButton(
                    if (picked.isEmpty()) L("اختر من جهات الاتصال", "Pick contacts") else L("أضف ${picked.size} إلى الفريق", "Add ${picked.size} to team"),
                    { a.onAdd(picked.map { Triple(it.name, it.phone, null) }, team); picked = emptyList() },
                    Modifier.fillMaxWidth(), Icons.Rounded.PersonAdd, enabled = picked.isNotEmpty(),
                )
            }
        }
    }
}

@Composable
private fun ContactRow(c: Contacts.Contact, on: Boolean, already: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).background(if (on) C.surfaceHi else Color.Transparent)
            .pressClick(enabled = !already, role = Role.Checkbox, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (on) C.gold else Color.Transparent)
                .border(1.5.dp, if (on) C.gold else if (already) Color.Transparent else C.lineHi, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(16.dp)) }
        val hue = listOf(0xFF8FB3F7, 0xFFF2A65A, 0xFF74D4C4, 0xFFC9A0F2, 0xFFE6C37A, 0xFFF2937A)[Math.floorMod(c.name.hashCode(), 6)]
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(hue).copy(alpha = if (already) 0.5f else 1f)), contentAlignment = Alignment.Center) {
            Text(c.name.take(1), style = T.bodyBold, color = Color(0xFF10131B))
        }
        Column(Modifier.weight(1f)) {
            Text(c.name, style = T.bodyBold, color = if (already) C.muted else C.text)
            Text("\u2066" + c.phone + "\u2069", style = T.tiny, color = C.muted)
        }
        if (already) Text(L("بالفريق", "In team"), style = T.tinyBold, color = C.muted,
            modifier = Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 10.dp, vertical = 3.dp))
    }
}
