package com.nazzemli.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nazzemli.app.MainActivity
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Repository
import com.nazzemli.app.util.Format
import com.nazzemli.app.util.Messages
import kotlinx.coroutines.flow.first

/** ويدجت اليوم الكبيرة: المتأخر ومهام اليوم مع مربعات إنجاز، وزر كتابة وزر مايك */
class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    data class Row1(val id: String, val title: String, val sub: String, val bar: Color, val overdue: Boolean, val done: Boolean)

    /** بيانات الويدجت (منفصلة لنقدر نختبرها) */
    data class Model(val rows: List<Row1>, val doneToday: Int, val totalToday: Int, val more: Int)

    companion object {
        val ITEM = ActionParameters.Key<String>("item")
        private const val MAX = 6

        fun model(all: List<ItemFull>, now: Long, english: Boolean): Model {
            val eod = Format.endOfDay(now); val sod = Format.startOfDay(now)
            val open = all.filter { it.item.isOpen && it.item.deadlineAt != null && it.item.deadlineAt <= eod }.sortedBy { it.item.deadlineAt }
            val doneToday = all.filter { it.item.status == ItemStatus.DONE && (it.item.completedAt ?: 0) >= sod }
            val rows = open.take(MAX).map { f ->
                val d = f.item.deadlineAt!!
                val late = d < now
                val when_ = if (d < sod) Format.compact(d, now) else Format.time(d)
                Row1(
                    f.item.id, f.item.title,
                    listOfNotNull(if (late) (if (english) "Overdue · " else "متأخرة · ") + when_ else when_, f.project?.name).joinToString(" · "),
                    barColor(f.item.type, late), late, false,
                )
            }
            return Model(rows, doneToday.size, open.size + doneToday.size, (open.size - MAX).coerceAtLeast(0))
        }

        private fun barColor(t: ItemType, late: Boolean) = when {
            late -> Color(0xFFF28B6E)
            t == ItemType.IDEA -> Color(0xFFE0B865)
            t == ItemType.BUG -> Color(0xFFF28B6E)
            t == ItemType.FOLLOW_UP -> Color(0xFF74D4C4)
            else -> Color(0xFF8DB4FF)
        }

        suspend fun refresh(context: Context) = TodayWidget().updateAll(context)
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val en = runCatching { Repository.get(context).profiles.current().english }.getOrDefault(Messages.english)
        val m = runCatching { model(Repository.get(context).items.first(), now, en) }.getOrDefault(Model(emptyList(), 0, 0, 0))
        val open = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        val capture = Intent(context, MainActivity::class.java).apply { action = MainActivity.ACTION_CAPTURE; flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val voice = Intent(context, MainActivity::class.java).apply { action = MainActivity.ACTION_VOICE; flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val text = ColorProvider(Color(0xFFF2EFE8)); val muted = ColorProvider(Color(0xFF8E95A5)); val gold = Color(0xFFE0B865)
        provideContent {
            Column(GlanceModifier.fillMaxSize().background(Color(0xF0151821)).cornerRadius(26.dp).padding(14.dp)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(GlanceModifier.size(44.dp).background(Color(0xFF232838)).cornerRadius(22.dp).clickable(actionStartActivity(open)), contentAlignment = Alignment.Center) {
                        Text("${m.doneToday}/${m.totalToday}", style = TextStyle(color = ColorProvider(gold), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    }
                    Spacer(GlanceModifier.width(10.dp))
                    Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(open))) {
                        Text(if (en) "Today" else "اليوم", style = TextStyle(color = text, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                        Text(Format.fullDate(now), style = TextStyle(color = muted, fontSize = 11.sp))
                    }
                    Box(GlanceModifier.size(44.dp).background(Color(0xFF2A2418)).cornerRadius(14.dp).clickable(actionStartActivity(voice)), contentAlignment = Alignment.Center) {
                        Text("🎙", style = TextStyle(fontSize = 17.sp))
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Box(GlanceModifier.size(44.dp).background(gold).cornerRadius(14.dp).clickable(actionStartActivity(capture)), contentAlignment = Alignment.Center) {
                        Text("+", style = TextStyle(color = ColorProvider(Color(0xFF17130A)), fontSize = 22.sp, fontWeight = FontWeight.Bold))
                    }
                }
                Spacer(GlanceModifier.height(8.dp))
                Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Color(0xFF262B38))) {}
                if (m.rows.isEmpty()) {
                    Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity(capture)), contentAlignment = Alignment.Center) {
                        Text(if (en) "Nothing due today. Tap + to add" else "لا شيء لليوم، اضغط + لتضيف", style = TextStyle(color = muted, fontSize = 13.sp))
                    }
                } else LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    items(m.rows, itemId = { it.id.hashCode().toLong() }) { r ->
                        Row(GlanceModifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                GlanceModifier.size(30.dp).background(if (r.overdue) Color(0x22F28B6E) else Color(0x00000000)).cornerRadius(9.dp)
                                    .clickable(actionRunCallback<ToggleFromWidget>(actionParametersOf(ITEM to r.id))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(GlanceModifier.size(22.dp).background(Color(0xFF3A4050)).cornerRadius(7.dp).padding(1.5.dp)) {
                                    Box(GlanceModifier.fillMaxSize().background(Color(0xFF151821)).cornerRadius(6.dp)) {}
                                }
                            }
                            Spacer(GlanceModifier.width(10.dp))
                            Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK; putExtra(MainActivity.EXTRA_ITEM_ID, r.id); data = android.net.Uri.parse("nazzemli://item/${r.id}")
                            }))) {
                                Text(r.title, maxLines = 1, style = TextStyle(color = text, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                                Text(r.sub, maxLines = 1, style = TextStyle(color = ColorProvider(if (r.overdue) Color(0xFFF28B6E) else Color(0xFF8E95A5)), fontSize = 11.sp))
                            }
                            Spacer(GlanceModifier.width(8.dp))
                            Box(GlanceModifier.width(3.dp).height(30.dp).background(r.bar).cornerRadius(2.dp)) {}
                        }
                    }
                }
                if (m.more > 0) Text(
                    if (en) "and ${m.more} more" else "و${m.more} أخرى",
                    style = TextStyle(color = muted, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp).clickable(actionStartActivity(open)),
                )
            }
        }
    }
}

/** مربع الإنجاز بالويدجت: بينجز المهمة بدون ما يفتح التطبيق */
class ToggleFromWidget : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TodayWidget.ITEM] ?: return
        runCatching { Repository.get(context).toggleDone(id) }
        TodayWidget.refresh(context)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
