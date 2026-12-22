package com.nazzemli.app.widget

import com.nazzemli.app.ui.theme.L
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nazzemli.app.MainActivity
import com.nazzemli.app.data.Repository

/** ويدجت على شاشة الموبايل: عدد مهام اليوم + زر كتابة سريعة */
class CaptureWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        runCatching { Repository.get(context).profiles.current() } // يضبط لغة الواجهة
        val count = runCatching { Repository.get(context).countDueToday() }.getOrDefault(0)
        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_CAPTURE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val open = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        val voice = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_VOICE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        provideContent {
            Row(
                modifier = GlanceModifier.fillMaxSize().background(Color(0xFF13161D)).cornerRadius(24.dp).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(open))) {
                    Text(
                        L("نظّملي", "Nazzemli"),
                        style = TextStyle(color = ColorProvider(Color(0xFFF2EFE8)), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        if (count == 0) L("لا شيء عاجل اليوم", "Nothing urgent today") else L("لديك $count لليوم", "$count for today"),
                        style = TextStyle(color = ColorProvider(Color(0xFF8E95A5)), fontSize = 12.sp),
                    )
                }
                Spacer(GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier.height(48.dp).width(48.dp).background(Color(0xFF2A2418)).cornerRadius(16.dp)
                        .clickable(actionStartActivity(voice)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("🎙", style = TextStyle(fontSize = 18.sp))
                }
                Spacer(GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier.height(48.dp).width(96.dp).background(Color(0xFFD9B26A)).cornerRadius(16.dp)
                        .clickable(actionStartActivity(intent)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        L("+ اكتب", "+ Add"),
                        style = TextStyle(color = ColorProvider(Color(0xFF17130A)), fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) = CaptureWidget().updateAll(context)
    }
}

class CaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CaptureWidget()
}
