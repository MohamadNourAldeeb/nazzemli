package com.nazzemli.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.fadingTopEdge
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.roseBackdrop

/** اختيار لغة التطبيق: العربية الفصحى أو الإنجليزية. الإنجليزية بلا قراءة صوتية، ويبقى تحويل الكلام إلى نص */
@Composable
fun LanguagePane(english: Boolean, onBack: () -> Unit, onPick: (english: Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().roseBackdrop().statusBarsPadding()) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, L("رجوع", "Back"), onBack)
            Column {
                Text(L("اللغة", "Language"), style = T.h2, color = C.text)
                Text(L("لغة التطبيق كاملاً", "The whole app's language"), style = T.tiny, color = C.muted)
            }
        }
    Column(
        Modifier.fillMaxWidth().weight(1f).fadingTopEdge().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.line, RoundedCornerShape(22.dp)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LangOption("ع", "العربية", "الفصحى، من اليمين إلى اليسار", !english) { onPick(false) }
            LangOption("En", "English", "Left to right · speech to text, no read-aloud", english) { onPick(true) }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).border(1.dp, C.line, RoundedCornerShape(22.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(L("ما يتوفر في الإنجليزية", "What's in English"), style = T.bodyBold, color = C.text)
            Feature(Icons.Rounded.Checklist, L("كل الشاشات والمهام والمشاريع والفريق", "All screens, tasks, projects and team"), true)
            Feature(Icons.Rounded.QrCode2, L("المشاركة بالرمز والمزامنة", "Sharing by code and sync"), true)
            Feature(Icons.Rounded.Mic, L("الإدخال الصوتي: تحويل الكلام إلى نص", "Voice input: speech to text"), true)
            Feature(Icons.Rounded.RecordVoiceOver, L("الشخصية الصوتية: قراءة المهام والرد بصوت", "Voice persona: reading tasks and spoken replies"), false)
            Feature(Icons.Rounded.Mosque, L("المواعيد حسب الصلاة (يمكن تفعيلها)", "Times by prayer (can be turned on)"), true)
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.task.copy(alpha = 0.10f)).border(1.dp, C.task.copy(alpha = 0.3f), RoundedCornerShape(18.dp)).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Info, null, tint = C.task, modifier = Modifier.size(18.dp))
            Text(
                L("يتغيّر اتجاه الواجهة فوراً، ولا تتغيّر مهامك. ما كتبته بالعربية يبقى كما هو.", "The layout flips right away. Your tasks don't change: what you wrote in Arabic stays as it is."),
                style = T.small, color = C.textSoft,
            )
        }
    }
    }
}

@Composable
private fun LangOption(badge: String, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).clip(RoundedCornerShape(16.dp))
            .background(if (selected) C.gold.copy(alpha = 0.10f) else C.surface)
            .border(1.dp, if (selected) C.gold else C.surface, RoundedCornerShape(16.dp))
            .semantics { role = Role.RadioButton; this.selected = selected }
            .pressClick(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(C.surfaceHi), contentAlignment = Alignment.Center) {
            Text(badge, style = T.bodyBold.copy(fontWeight = FontWeight.ExtraBold), color = C.gold)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.bodyBold, color = C.text)
            Text(sub, style = T.tiny, color = C.muted)
        }
        Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) C.gold else C.muted, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(11.dp).clip(CircleShape).background(C.gold))
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String, on: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = C.muted, modifier = Modifier.size(18.dp))
        Text(text, style = T.small, color = if (on) C.text else C.muted, modifier = Modifier.weight(1f))
        Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.Block, if (on) L("متوفر", "Included") else L("غير متوفر", "Not included"),
            tint = if (on) C.follow else C.muted, modifier = Modifier.size(18.dp))
    }
}
