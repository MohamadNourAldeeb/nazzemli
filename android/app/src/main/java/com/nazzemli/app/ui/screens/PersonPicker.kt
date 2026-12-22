package com.nazzemli.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.Person
import com.nazzemli.app.ui.components.Avatar
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.L
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.TextMatch

/** اقتراح: مين عادةً بيعمل هالنوع من الشغل بهالمشروع */
data class AssignHint(val personId: String, val reason: String)

fun suggestAssignee(target: ItemFull?, all: List<ItemFull>): AssignHint? {
    val t = target?.item ?: return null
    val pid = t.projectId ?: return null
    val scores = all.filter { it.item.projectId == pid && it.item.assigneeId != null && it.item.id != t.id }
        .groupBy { it.item.assigneeId!! }
        .mapValues { (_, l) -> l.sumOf { if (it.item.type == t.type) 2L else 1L } }
    val best = scores.maxByOrNull { it.value } ?: return null
    if (best.key == t.assigneeId) return null
    val proj = target.project?.name.orEmpty()
    return AssignHint(best.key, L("مقترح لأنه ${t.type.label} في مشروع $proj: ", "Suggested for ${t.type.label} in $proj: "))
}

/** اختيار الشخص مقسوم على الفرق، مع حمل كل واحد (معلّقة ومتأخرة) */
@Composable
fun PersonPickerContent(
    people: List<Person>,
    items: List<ItemFull>,
    selected: String?,
    hint: AssignHint?,
    now: Long,
    onPick: (String?) -> Unit,
    onAddMember: () -> Unit,
) {
    var q by remember { mutableStateOf("") }
    var team by remember { mutableStateOf<String?>(null) }
    val teams = people.mapNotNull { it.team }.distinct()
    val noTeam = L("بلا فريق", "No team")
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("من سيقوم بها؟", "Who will do it?"), style = T.h2, color = C.text, modifier = Modifier.weight(1f))
            Text(L("${people.size} بالفريق", "${people.size} in team"), style = T.tiny, color = C.muted)
        }
        Spacer(Modifier.height(12.dp))
        NzField(q, { q = it }, L("ابحث عن اسم أو مهمة", "Search a name"), singleLine = true)
        if (teams.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TeamChip(L("الكل", "All"), people.size, team == null) { team = null }
                teams.forEach { t -> TeamChip(t.removePrefix("فريق "), people.count { it.team == t }, team == t) { team = if (team == t) null else t } }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp)).background(if (selected == null) C.gold.copy(alpha = 0.12f) else C.surfaceHi)
                .border(1.dp, if (selected == null) C.gold else C.lineHi, RoundedCornerShape(14.dp)).pressClick(role = Role.RadioButton) { onPick(null) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Rounded.Person, null, tint = if (selected == null) C.gold else C.textSoft, modifier = Modifier.size(18.dp))
            Text(L("أنا", "Me"), style = T.bodyBold, color = if (selected == null) C.gold else C.text)
        }
        val hp = hint?.let { h -> people.firstOrNull { it.id == h.personId } }
        if (hint != null && hp != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, C.gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .pressClick { onPick(hp.id) }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = C.gold, modifier = Modifier.size(18.dp))
                Text(buildAnnotatedString { append(hint.reason); withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = C.text)) { append(hp.name) } },
                    style = T.caption, color = C.textSoft)
            }
        }
        val shown = people.filter { (team == null || it.team == team) && (q.isBlank() || TextMatch.contains(it.name, q) || TextMatch.contains(it.role.orEmpty(), q)) }
        Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
            shown.groupBy { it.team ?: noTeam }.toSortedMap(compareBy { if (it == noTeam) "\uFFFF" else it }).forEach { (t, list) ->
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(list.first().color)))
                    Text(t, style = T.smallBold, color = C.textSoft)
                    Text("${list.size}", style = T.tinyBold, color = C.muted, modifier = Modifier.clip(CircleShape).background(C.chip).padding(horizontal = 7.dp))
                    Box(Modifier.weight(1f).height(1.dp).background(C.line))
                }
                list.forEach { p -> PersonRow(p, items, now, p.id == selected) { onPick(p.id) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        com.nazzemli.app.ui.components.GhostButton(L("أضف عضواً", "Add member"), onAddMember, Modifier.fillMaxWidth(), Icons.Rounded.PersonAdd, C.gold)
    }
}

@Composable
private fun TeamChip(text: String, n: Int, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(13.dp)).background(if (on) C.gold.copy(alpha = 0.12f) else C.surfaceHi)
            .border(1.dp, if (on) C.gold else C.lineHi, RoundedCornerShape(13.dp)).pressClick(role = Role.Tab, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, style = T.smallBold, color = if (on) C.gold else C.textSoft)
        Text("$n", style = T.tinyBold, color = C.muted)
    }
}

@Composable
private fun PersonRow(p: Person, items: List<ItemFull>, now: Long, on: Boolean, onClick: () -> Unit) {
    val open = items.filter { it.item.assigneeId == p.id && it.item.isOpen }
    val late = open.count { (it.item.deadlineAt ?: Long.MAX_VALUE) < now }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp))
            .background(if (on) C.gold.copy(alpha = 0.10f) else Color.Transparent)
            .border(1.dp, if (on) C.gold.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(16.dp))
            .pressClick(role = Role.RadioButton, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(p, 40.dp)
        Column(Modifier.weight(1f)) {
            Text(p.name, style = T.bodyBold, color = C.text)
            Text(
                buildAnnotatedString {
                    p.role?.let { append(it); append(" · ") }
                    when {
                        open.isEmpty() -> withStyle(SpanStyle(color = C.follow)) { append(L("متاح", "Free")) }
                        else -> {
                            append(L("${open.size} معلّقة", "${open.size} open"))
                            if (late > 0) withStyle(SpanStyle(color = C.bug)) { append(L("، $late متأخرة", ", $late late")) }
                        }
                    }
                },
                style = T.tiny, color = C.muted, maxLines = 1,
            )
        }
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (on) C.gold else Color.Transparent).border(1.5.dp, if (on) C.gold else C.lineHi, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Rounded.Check, null, tint = C.onGold, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
fun PersonPickerSheet(
    people: List<Person>, items: List<ItemFull>, target: ItemFull?, onDismiss: () -> Unit, onPick: (String?) -> Unit, onAddMember: () -> Unit,
) {
    NzSheet(onDismiss) {
        PersonPickerContent(people, items, target?.item?.assigneeId, suggestAssignee(target, items), System.currentTimeMillis(), onPick, onAddMember)
    }
}
