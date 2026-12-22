@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.nazzemli.app.ui.screens

import com.nazzemli.app.ui.theme.L
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.nazzemli.app.data.AlertSpec
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Palette
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Project
import com.nazzemli.app.ui.components.Avatar
import com.nazzemli.app.ui.components.Dot
import com.nazzemli.app.ui.components.GhostButton
import com.nazzemli.app.ui.components.IconBtn
import com.nazzemli.app.ui.components.PrimaryButton
import com.nazzemli.app.ui.components.Segmented
import com.nazzemli.app.ui.components.pressClick
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.QuickParser
import com.nazzemli.app.util.SmartParser
import com.nazzemli.app.ui.components.ListeningBar
import com.nazzemli.app.ui.components.MicButton
import com.nazzemli.app.ui.components.rememberVoiceInput
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import java.util.Calendar
import java.util.TimeZone

@Composable
fun NzSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = C.pick(0xFF12151C, 0xFFFCF9FA),
        scrimColor = C.scrim.copy(alpha = if (C.rose) 0.45f else 0.72f),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(width = 40.dp, height = 5.dp).clip(CircleShape).background(C.pick(0xFF333947, 0xFFE6D6DD)))
        },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            content()
        }
    }
}

@Composable
fun NzField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    minLines: Int = 1,
    singleLine: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = T.caption) },
        placeholder = { Text(placeholder, style = T.body, color = C.faint) },
        textStyle = T.body.copy(color = C.text),
        minLines = minLines,
        singleLine = singleLine,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.gold, unfocusedBorderColor = C.lineHi,
            focusedContainerColor = if (C.rose) C.surfaceLow else C.bg, unfocusedContainerColor = if (C.rose) C.surfaceLow else C.bg,
            cursorColor = C.gold, focusedLabelColor = C.gold, unfocusedLabelColor = C.muted,
            focusedTextColor = C.text, unfocusedTextColor = C.text,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun ParsedChip(text: String, leading: @Composable () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(C.surfaceHi).border(1.dp, C.lineHi, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) { leading(); Text(text, style = T.caption, color = C.text) }
}

// =============== الكتابة السريعة ===============

@Composable
fun CaptureSheet(
    initialText: String,
    initialMedia: List<Uri>,
    projects: List<Project>,
    people: List<Person>,
    onDismiss: () -> Unit,
    onSave: (text: String, type: ItemType?, deadline: Long?, alerts: List<AlertSpec>, media: List<Uri>, recurrence: String?) -> Unit,
    autoVoice: Boolean = false,
    onScan: (() -> Unit)? = null,
    onSplit: ((String) -> Unit)? = null,
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    var type by remember { mutableStateOf<ItemType?>(null) }
    var deadline by remember { mutableStateOf<Long?>(null) }
    var alerts by remember { mutableStateOf<List<AlertSpec>>(emptyList()) }
    val media = remember { mutableStateListOf<Uri>().apply { addAll(initialMedia) } }
    var showDeadline by remember { mutableStateOf(false) }
    // التكرار: يُفهم من الكلام («كل خميس») أو يُختار من زر التكرار. الاختيار اليدوي يغلب
    var repeatPicked by remember { mutableStateOf<String?>(null) }
    var repeatTouched by remember { mutableStateOf(false) }
    var showRepeat by remember { mutableStateOf(false) }
    var pickProject by remember { mutableStateOf(false) }
    var pickPerson by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val parsed = remember(text, projects, people) { QuickParser.parse(text, projects, people) }
    val shownType = type ?: parsed.type ?: if (parsed.person != null) ItemType.FOLLOW_UP else ItemType.TASK
    // إذا كتبت "بكرا الساعة 5" منقترح الديدلاين
    val smartTyped = remember(text, projects, people) {
        if (text.isBlank()) null else SmartParser.parse(text, projects.map { it.name }, people.map { it.name }).takeIf { it.deadline != null }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris -> media.addAll(uris) }

    fun applySmart(r: SmartParser.Result, replaceText: Boolean) {
        if (replaceText) text = r.toQuickText()
        r.kind?.let { k -> type = ItemType.valueOf(k.name) }
        r.deadline?.let { d ->
            deadline = d
            alerts = r.alerts.map { a ->
                when (a) {
                    is SmartParser.Alert.Before -> AlertSpec.Before(a.minutes)
                    is SmartParser.Alert.At -> AlertSpec.At(a.millis)
                }
            }
        }
    }

    val voice = rememberVoiceInput { said ->
        heard = said
        // إذا كان في نص مكتوب قبل، منضيف عليه
        val base = if (text.isBlank()) said else "$text $said"
        val r = SmartParser.parse(base, projects.map { it.name }, people.map { it.name })
        applySmart(r, replaceText = true)
    }

    LaunchedEffect(Unit) {
        if (autoVoice) voice.start() else runCatching { focus.requestFocus() }
    }

    /** بيبدّل #المشروع أو @الشخص بالنص */
    fun setTag(prefix: Char, name: String?) {
        val re = Regex("""\s*""" + Regex.escape(prefix.toString()) + """[\p{L}\p{N}_]+""")
        val cleaned = text.replace(re, "").trim()
        text = if (name == null) cleaned else "$cleaned $prefix${name.trim().replace(Regex("\\s+"), "_")}".trim()
    }

    NzSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("بماذا تفكّر؟", "What's on your mind?"), style = T.h2, color = C.text, modifier = Modifier.weight(1f))
            Text(L("اكتب أو تحدّث", "Type or speak"), style = T.tiny, color = C.muted)
        }
        Spacer(Modifier.height(14.dp))
        AnimatedVisibility(voice.listening) { ListeningBar(voice, Modifier.padding(bottom = 10.dp)) }
        NzField(text, { text = it }, L("الفكرة أو المهمة", "Idea or task"), Modifier.focusRequester(focus), placeholder = L("مثلاً: زر الدفع لا يعمل #المتجر @سامر !", "e.g. Pay button broken #store @sam !"), minLines = 3)
        voice.error?.let { Text(it, style = T.tiny, color = C.bug, modifier = Modifier.padding(top = 6.dp)) }
        heard?.let { h ->
            if (!voice.listening) Text(L("سمعتُك: «$h»", "Heard: \"$h\""), style = T.tiny, color = C.muted, modifier = Modifier.padding(top = 6.dp), maxLines = 2)
        }

        // كلام طويل فيه أكثر من طلب: منعرض تقسيمه لمهام
        val parts = remember(text) { if (onSplit == null || text.length < 40) 0 else com.nazzemli.app.util.VoiceSplit.splitLocal(text, projects.map { it.name }, people.map { it.name }).size }
        AnimatedVisibility(parts >= 2 && !voice.listening) {
            Row(
                Modifier.padding(top = 10.dp).clip(CircleShape).background(C.gold.copy(alpha = 0.12f)).pressClick { voice.stop(); onSplit?.invoke(text) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.CallSplit, null, tint = C.gold, modifier = Modifier.size(15.dp))
                Text(com.nazzemli.app.ui.theme.L("فيها $parts طلبات، قسّمها إلى مهام", "Split into $parts tasks"), style = T.caption, color = C.gold)
            }
        }

        val st = smartTyped
        AnimatedVisibility(deadline == null && st?.deadline != null) {
            if (st?.deadline != null) Row(Modifier.padding(top = 10.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(C.gold.copy(alpha = 0.12f)).border(1.dp, C.gold, RoundedCornerShape(12.dp))
                        .pressClick { applySmart(st, replaceText = true) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Schedule, null, tint = C.gold, modifier = Modifier.size(14.dp))
                    Text(L("تحديد الموعد النهائي ${Format.relative(st.deadline)}؟", "Set due ${Format.relative(st.deadline)}?"), style = T.caption, color = C.gold)
                }
            }
        }

        val repeatFound = remember(text, deadline) { com.nazzemli.app.util.Recurrence.detect(text, deadline) }
        val repeatRule = if (repeatTouched) repeatPicked else repeatFound?.rule?.encode()
        AnimatedVisibility(parsed.project != null || parsed.projectQuery != null || parsed.person != null || parsed.priority != Priority.NORMAL || deadline != null || media.isNotEmpty() || repeatRule != null) {
            Column(Modifier.padding(top = 12.dp)) {
                Text(L("فهمتُ منك", "I understood"), style = T.tiny, color = C.muted)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    parsed.project?.let { p -> ParsedChip(p.name) { Dot(Color(p.color), 8.dp) } }
                    if (parsed.project == null && parsed.projectQuery != null) ParsedChip(L("مشروع جديد: ", "New project: ") + parsed.projectQuery) { Dot(C.gold, 8.dp) }
                    parsed.person?.let { p -> ParsedChip(p.name) { Avatar(p, 20.dp) } }
                    if (parsed.person == null && parsed.personQuery != null) ParsedChip(L("لم أجد ${parsed.personQuery} في الفريق", "${parsed.personQuery} isn't in your team")) { Dot(C.muted, 8.dp) }
                    if (parsed.priority != Priority.NORMAL) ParsedChip(L("أولوية ", "Priority: ") + parsed.priority.label) { Icon(Icons.Rounded.Flag, null, tint = C.bug, modifier = Modifier.size(14.dp)) }
                    deadline?.let { ParsedChip(L("الموعد ", "Due ") + Format.relative(it)) { Icon(Icons.Rounded.Schedule, null, tint = C.gold, modifier = Modifier.size(14.dp)) } }
                    if (deadline != null && alerts.isNotEmpty()) {
                        val label = alerts.joinToString(L("، ", ", ")) { a ->
                            when (a) {
                                is AlertSpec.Before -> L("قبل ", "") + Format.duration(a.minutes) + L("", " before")
                                is AlertSpec.At -> L("في الموعد", "At the time")
                            }
                        }
                        ParsedChip(L("تنبيه ", "Alert ") + label) { Icon(Icons.Rounded.NotificationsActive, null, tint = C.gold, modifier = Modifier.size(14.dp)) }
                    }
                    com.nazzemli.app.util.Recurrence.parse(repeatRule)?.let { r ->
                        ParsedChip(r.label(com.nazzemli.app.util.Messages.english)) { Icon(Icons.Rounded.Repeat, null, tint = C.gold, modifier = Modifier.size(14.dp)) }
                    }
                    if (media.isNotEmpty()) ParsedChip(L("${media.size} مرفق", "${media.size} attached")) { Icon(Icons.Rounded.AttachFile, null, tint = C.textSoft, modifier = Modifier.size(14.dp)) }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Segmented(ItemType.entries, shownType, { it.label }, { C.type(it) }) { type = it }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceBox(parsed.project?.name ?: parsed.projectQuery ?: L("المشروع", "Project"), parsed.project != null || parsed.projectQuery != null, Modifier.weight(1f), Icons.Rounded.Folder) { pickProject = true }
            ChoiceBox(parsed.person?.name ?: L("من سينفّذها؟", "Who does it?"), parsed.person != null, Modifier.weight(1f), Icons.Rounded.Person) { pickPerson = true }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MicButton(voice)
            IconBtn(Icons.Rounded.AttachFile, L("إرفاق صورة أو فيديو", "Attach photo or video"), {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            })
            IconBtn(Icons.Rounded.CalendarMonth, L("الموعد", "Due"), { showDeadline = true }, tint = if (deadline != null) C.gold else C.textSoft)
            IconBtn(Icons.Rounded.Repeat, L("التكرار", "Repeat"), { showRepeat = true }, tint = if (repeatRule != null) C.gold else C.textSoft)
            if (onScan != null) IconBtn(androidx.compose.material.icons.Icons.Rounded.QrCodeScanner, com.nazzemli.app.ui.theme.L("امسح رمز مهمة", "Scan a task code"), { voice.stop(); onScan() })
            PrimaryButton(
                L("حفظ", "Save"), {
                    voice.stop()
                    val found = repeatFound
                    val title = if (!repeatTouched && found != null) com.nazzemli.app.util.Recurrence.stripPhrase(text, found.phrase) else text
                    onSave(title, type, deadline, alerts, media.toList(), repeatRule)
                },
                Modifier.weight(1f), icon = Icons.Rounded.Check, enabled = text.isNotBlank() || media.isNotEmpty(),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(L("اضغط الميكروفون وتحدّث، أو اكتب # للمشروع و@ للشخص و! للأولوية", "Tap the mic and speak, or type # for project, @ for person, ! for priority"), style = T.tiny, color = C.muted, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }

    if (showDeadline) {
        DeadlineSheet(
            subtitle = parsed.title.ifBlank { L("مهمة جديدة", "New task") },
            initialDeadline = deadline,
            initialOffsets = alerts.filterIsInstance<AlertSpec.Before>().map { it.minutes }.toSet(),
            onDismiss = { showDeadline = false },
            onSave = { d, a -> deadline = d; alerts = a; showDeadline = false },
            onClear = { deadline = null; alerts = emptyList(); showDeadline = false },
            initialCustom = alerts.filterIsInstance<AlertSpec.At>().firstOrNull()?.millis,
        )
    }
    if (showRepeat) {
        RecurrenceSheet(
            com.nazzemli.app.util.Recurrence.detect(text, deadline)?.rule?.encode().takeUnless { repeatTouched } ?: repeatPicked,
            deadline, parsed.title.ifBlank { L("مهمة جديدة", "New task") },
            onDismiss = { showRepeat = false },
        ) { r -> repeatPicked = r; repeatTouched = true; showRepeat = false }
    }
    if (pickProject) {
        PickerSheet(L("لأي مشروع؟", "Which project?"), projects, parsed.project?.id, { it.id }, { it.name }, { Dot(Color(it.color), 10.dp) }, L("في الوارد", "In Inbox"),
            onDismiss = { pickProject = false },
            onPick = { id -> setTag('#', projects.firstOrNull { it.id == id }?.name); pickProject = false })
    }
    if (pickPerson) {
        PickerSheet(L("من سينفّذها؟", "Who does it?"), people, parsed.person?.id, { it.id }, { it.name }, { Avatar(it, 28.dp) }, L("أنا", "Me"),
            onDismiss = { pickPerson = false },
            onPick = { id -> setTag('@', people.firstOrNull { it.id == id }?.name); pickPerson = false })
    }
}

// =============== الديدلاين والتنبيهات ===============

private data class AlertOffset(val minutes: Int, private val ar: String, private val en: String) { val label: String get() = L(ar, en) }

private val OFFSETS = listOf(
    AlertOffset(60, "ساعة", "1 hour"), AlertOffset(180, "3 ساعات", "3 hours"), AlertOffset(1440, "يوم", "1 day"),
    AlertOffset(2880, "يومين", "2 days"), AlertOffset(10080, "أسبوع", "1 week"),
)

private fun withTime(dayMillis: Long, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
    timeInMillis = dayMillis
    set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** مدينة مواقيت الصلاة، أو null إذا المستخدم مخفيها */
val LocalPrayerCity = androidx.compose.runtime.staticCompositionLocalOf<com.nazzemli.app.util.Prayer.City?> { null }

/** خيارات L("حسب الصلاة", "By prayer"): بعد الأذان بربع ساعة، و"قبل المغرب" بربع ساعة */
@Composable
fun PrayerGrid(city: com.nazzemli.app.util.Prayer.City, day: Long, selected: Long, onPick: (Long) -> Unit) {
    val t = com.nazzemli.app.util.Prayer.times(day + 12 * Format.HOUR, city)
    val tomorrowFajr = com.nazzemli.app.util.Prayer.times(day + 36 * Format.HOUR, city)[com.nazzemli.app.util.Prayer.Name.FAJR]!!
    val q = 15 * Format.MINUTE
    val opts = listOf(
        com.nazzemli.app.ui.theme.L("بعد الظهر", "After Dhuhr") to t[com.nazzemli.app.util.Prayer.Name.DHUHR]!! + q,
        com.nazzemli.app.ui.theme.L("بعد العصر", "After Asr") to t[com.nazzemli.app.util.Prayer.Name.ASR]!! + q,
        com.nazzemli.app.ui.theme.L("قبل المغرب", "Before Maghrib") to t[com.nazzemli.app.util.Prayer.Name.MAGHRIB]!! - q,
        com.nazzemli.app.ui.theme.L("بعد المغرب", "After Maghrib") to t[com.nazzemli.app.util.Prayer.Name.MAGHRIB]!! + q,
        com.nazzemli.app.ui.theme.L("بعد العشاء", "After Isha") to t[com.nazzemli.app.util.Prayer.Name.ISHA]!! + q,
        com.nazzemli.app.ui.theme.L("بعد الفجر", "After Fajr") to tomorrowFajr + q,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, at) ->
                    val on = kotlin.math.abs(at - selected) < Format.MINUTE
                    Column(
                        Modifier.weight(1f).heightIn(min = 58.dp).clip(RoundedCornerShape(14.dp)).background(if (on) C.gold.copy(alpha = 0.12f) else C.surfaceHi)
                            .border(1.dp, if (on) C.gold else C.lineHi, RoundedCornerShape(14.dp)).pressClick { onPick(at) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(label, style = T.smallBold, color = if (on) C.gold else C.text)
                        Text((if (Format.startOfDay(at) != Format.startOfDay(day)) com.nazzemli.app.ui.theme.L("غداً ", "tmrw ") else "") + Format.time(at), style = T.tiny, color = if (on) C.gold else C.muted)
                    }
                }
            }
        }
        Text(com.nazzemli.app.ui.theme.L("«بعد» تعني بعد الأذان بربع ساعة · ${city.ar}، تُحسب على جهازك دون إنترنت", "“After” means 15 min after the adhan · ${city.en}, computed offline"),
            style = T.tiny, color = C.muted, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun DeadlineSheet(
    subtitle: String,
    initialDeadline: Long?,
    initialOffsets: Set<Int>,
    onDismiss: () -> Unit,
    onSave: (Long, List<AlertSpec>) -> Unit,
    onClear: () -> Unit,
    initialCustom: Long? = null,
) {
    val today = Format.startOfDay()
    val init = initialDeadline ?: withTime(today + Format.DAY, 17, 0)
    var day by remember { mutableStateOf(Format.startOfDay(init)) }
    var hour by remember { mutableStateOf(Format.cal(init).get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableStateOf(Format.cal(init).get(Calendar.MINUTE)) }
    var offsets by remember { mutableStateOf(if (initialDeadline == null) setOf(180, 1440) else initialOffsets) }
    var custom by remember { mutableStateOf(initialCustom) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickCustom by remember { mutableStateOf(false) }
    val deadline = withTime(day, hour, minute)
    val now = System.currentTimeMillis()

    val city = LocalPrayerCity.current
    var byPrayer by remember { mutableStateOf(false) }
    NzSheet(onDismiss) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(com.nazzemli.app.ui.theme.L("متى؟", "When?"), style = T.h2, color = C.text)
                Text(subtitle, style = T.caption, color = C.muted, maxLines = 1)
            }
            if (initialDeadline != null) TextButton(onClick = onClear) { Text(L("أزل الموعد", "Remove due date"), style = T.small, color = C.bug) }
        }
        Spacer(Modifier.height(14.dp))
        if (city != null) {
            com.nazzemli.app.ui.components.Segmented(listOf(false, true), byPrayer, { if (it) com.nazzemli.app.ui.theme.L("حسب الصلاة", "By prayer") else com.nazzemli.app.ui.theme.L("بالساعة", "By clock") }) { byPrayer = it }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(today to L("اليوم", "Today"), today + Format.DAY to L("غداً", "Tomorrow"), today + 2 * Format.DAY to L("بعد غد", "Day after")).forEach { (d, label) ->
                ChoiceBox(label, day == d, Modifier.weight(1f)) { day = d }
            }
            val other = day != today && day != today + Format.DAY && day != today + 2 * Format.DAY
            ChoiceBox(if (other) Format.shortDate(day) else L("تاريخ", "Date"), other, Modifier.weight(1f), icon = Icons.Rounded.CalendarMonth) { pickDate = true }
        }
        Spacer(Modifier.height(10.dp))
        if (city != null && byPrayer) {
            PrayerGrid(city, day, deadline) { t -> day = Format.startOfDay(t); hour = Format.cal(t).get(Calendar.HOUR_OF_DAY); minute = Format.cal(t).get(Calendar.MINUTE) }
        } else Row(
            Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp)).background(C.bg).border(1.dp, C.line, RoundedCornerShape(16.dp))
                .pressClick { pickTime = true }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(Format.fullDate(deadline), style = T.caption, color = C.muted, modifier = Modifier.weight(1f))
            Text(Format.time(deadline), style = T.h3, color = C.text)
        }
        Spacer(Modifier.height(16.dp))
        Text(L("نبّهني قبل", "Remind me before"), style = T.smallBold, color = C.text)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 3) {
            OFFSETS.forEach { o ->
                val on = o.minutes in offsets
                ChoiceBox(o.label, on, Modifier.weight(1f)) { offsets = if (on) offsets - o.minutes else offsets + o.minutes }
            }
            ChoiceBox(custom?.let { Format.relative(it) } ?: L("وقت مخصّص", "Custom time"), custom != null, Modifier.weight(1f)) {
                if (custom != null) custom = null else pickCustom = true
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.bg).border(1.dp, C.line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(L("سينبّهك", "You'll be reminded"), style = T.tiny, color = C.muted)
            OFFSETS.filter { it.minutes in offsets }.forEach { o ->
                val at = deadline - o.minutes * Format.MINUTE
                SummaryRow(if (at > now) Format.relative(at) else L("فات وقته", "Passed"), L("قبل ${o.label}", "${o.label} before"), at > now)
            }
            custom?.let { SummaryRow(Format.relative(it), L("وقت مخصّص", "Custom time"), it > now) }
            SummaryRow(L("إذا فات الموعد ولم تُنجزها", "If it's past due and not done"), L("إشعار التأخّر", "Late notice"), true, C.bug)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(L("حفظ الموعد النهائي", "Save due date"), {
            val list = offsets.sorted().map<Int, AlertSpec> { AlertSpec.Before(it) } + listOfNotNull(custom?.let { AlertSpec.At(it) })
            onSave(deadline, list)
        }, Modifier.fillMaxWidth(), enabled = deadline > now)
        if (deadline <= now) {
            Text(L("الوقت الذي اخترته قد مضى، اختر وقتاً في المستقبل", "That time has passed, pick a future time"), style = T.tiny, color = C.bug, modifier = Modifier.padding(top = 8.dp))
        }
    }

    if (pickDate) DatePick(day, { pickDate = false }) { day = it; pickDate = false }
    if (pickTime) TimePick(hour, minute, { pickTime = false }) { h, m -> hour = h; minute = m; pickTime = false }
    if (pickCustom) {
        var customDay by remember { mutableStateOf<Long?>(null) }
        if (customDay == null) {
            DatePick(today, { pickCustom = false }) { customDay = it }
        } else {
            TimePick(9, 0, { pickCustom = false }) { h, m -> custom = withTime(customDay!!, h, m); pickCustom = false }
        }
    }
}

@Composable
private fun SummaryRow(main: String, side: String, active: Boolean, color: Color = C.gold) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.NotificationsActive, null, tint = if (active) color else C.faint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(main, style = T.caption, color = if (active) (if (color == C.bug) C.bug else C.text) else C.muted, modifier = Modifier.weight(1f))
        Text(side, style = T.tiny, color = if (color == C.bug) C.bug else C.muted)
    }
}

@Composable
fun ChoiceBox(label: String, selected: Boolean, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (selected) C.gold.copy(alpha = 0.12f) else C.surfaceHi)
            .border(1.dp, if (selected) C.gold else C.lineHi, shape)
            .pressClick(onClick = onClick).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (selected) C.gold else C.textSoft, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)) }
        Text(label, style = T.smallBold, color = if (selected) C.gold else C.textSoft, maxLines = 1)
    }
}

@Composable
fun DatePick(initialDay: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    // DatePicker بيشتغل بتوقيت UTC، فمنحوّل
    val offset = TimeZone.getDefault().getOffset(initialDay)
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDay + offset)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { utc ->
                    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
                    val local = Calendar.getInstance().apply {
                        clear(); set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                    }
                    onPick(local.timeInMillis)
                } ?: onDismiss()
            }) { Text(L("تم", "Done"), color = C.gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("إلغاء", "Cancel"), color = C.muted) } },
        colors = DatePickerDefaults.colors(containerColor = C.surface),
    ) {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                containerColor = C.surface, selectedDayContainerColor = C.gold, selectedDayContentColor = C.onGold,
                todayDateBorderColor = C.gold, todayContentColor = C.gold,
            ),
        )
    }
}

@Composable
fun TimePick(hour: Int, minute: Int, onDismiss: () -> Unit, onPick: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.surface,
        confirmButton = { TextButton(onClick = { onPick(state.hour, state.minute) }) { Text(L("تم", "Done"), color = C.gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("إلغاء", "Cancel"), color = C.muted) } },
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = C.surfaceHi, selectorColor = C.gold, periodSelectorSelectedContainerColor = C.gold.copy(alpha = 0.2f),
                    timeSelectorSelectedContainerColor = C.gold.copy(alpha = 0.2f), timeSelectorSelectedContentColor = C.gold,
                ),
            )
        },
    )
}

// =============== اختيار مشروع أو شخص ===============

@Composable
fun <T> PickerSheet(
    title: String,
    options: List<T>,
    selectedId: String?,
    id: (T) -> String,
    label: (T) -> String,
    leading: @Composable (T) -> Unit,
    noneLabel: String,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
    onAdd: (() -> Unit)? = null,
) {
    NzSheet(onDismiss) {
        Text(title, style = T.h2, color = C.text)
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                PickRow(noneLabel, selectedId == null, { Dot(C.faint, 10.dp) }) { onPick(null) }
            }
            items(options, key = { id(it) }) { o ->
                PickRow(label(o), selectedId == id(o), { leading(o) }) { onPick(id(o)) }
            }
            if (onAdd != null) item {
                PickRow(L("إضافة جديد", "Add new"), false, { Icon(Icons.Rounded.Add, null, tint = C.gold, modifier = Modifier.size(20.dp)) }, onAdd)
            }
        }
    }
}

@Composable
private fun PickRow(text: String, selected: Boolean, leading: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) C.gold.copy(alpha = 0.10f) else C.surfaceHi).pressClick(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Text(text, style = T.body, color = C.text, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.Check, null, tint = C.gold, modifier = Modifier.size(20.dp))
    }
}

// =============== إضافة مشروع أو عضو ===============

@Composable
fun AddProjectSheet(onDismiss: () -> Unit, onAdd: (String, Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(Palette.projectColors.first()) }
    NzSheet(onDismiss) {
        Text(L("مشروع جديد", "New project"), style = T.h2, color = C.text)
        Spacer(Modifier.height(14.dp))
        NzField(name, { name = it }, L("اسم المشروع", "Project name"), singleLine = true)
        Spacer(Modifier.height(14.dp))
        Text(L("اللون", "Color"), style = T.smallBold, color = C.text)
        Spacer(Modifier.height(8.dp))
        ColorRow(Palette.projectColors, color) { color = it }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(L("إضافة", "Add"), { onAdd(name, color) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
    }
}

@Composable
fun AddPersonSheet(onDismiss: () -> Unit, onAdd: (String, String?, String?, Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(Palette.personColors.first()) }
    NzSheet(onDismiss) {
        Text(L("عضو جديد في الفريق", "New team member"), style = T.h2, color = C.text)
        Spacer(Modifier.height(14.dp))
        NzField(name, { name = it }, L("الاسم", "Name"), singleLine = true)
        Spacer(Modifier.height(10.dp))
        NzField(role, { role = it }, L("الدور (اختياري)", "Role (optional)"), placeholder = L("مثلاً: مطوّر تطبيقات", "e.g. App developer"), singleLine = true)
        Spacer(Modifier.height(10.dp))
        NzField(phone, { phone = it.filter { c -> c.isDigit() || c == '+' } }, L("رقم واتساب (اختياري)", "WhatsApp number (optional)"), placeholder = "963912345678", singleLine = true)
        Spacer(Modifier.height(14.dp))
        ColorRow(Palette.personColors, color) { color = it }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(L("إضافة", "Add"), { onAdd(name, role, phone, color) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
    }
}

@Composable
private fun ColorRow(colors: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        colors.forEach { c ->
            Box(Modifier.size(48.dp).clip(CircleShape).pressClick { onPick(c) }, contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Color(c))
                        .then(if (c == selected) Modifier.border(3.dp, C.text, CircleShape) else Modifier),
                )
            }
        }
    }
}
