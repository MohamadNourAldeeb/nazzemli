package com.nazzemli.app.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import com.nazzemli.app.ui.components.LocalItemExtras
import com.nazzemli.app.ui.screens.BottomBar
import com.nazzemli.app.ui.screens.DayView
import com.nazzemli.app.ui.screens.SyncBadge
import com.nazzemli.app.ui.screens.Tab
import com.nazzemli.app.ui.screens.TodayActions
import com.nazzemli.app.ui.screens.TodayPane
import com.nazzemli.app.ui.theme.NazzemliTheme
import com.nazzemli.app.ui.theme.roseBackdrop
import org.junit.Rule
import org.junit.Test

/** صور الشاشات من الكود الحقيقي، لمقارنتها بالتصميم. بتطلع بـ app/src/test/snapshots */
class Shots {
    init { java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Damascus")) }
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenWidth = 780, screenHeight = 1688, xdpi = 320, ydpi = 320, density = com.android.resources.Density.XHIGH, orientation = ScreenOrientation.PORTRAIT),
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 100.0,
    )

    /** [page] 0 = أول الشاشة، 1 = النص التاني منها (منعمل الشاشة أطول ومنزيحها لفوق) */
    private fun shot(name: String, withBar: Tab? = null, pages: Int = 1, content: @Composable () -> Unit) = repeat(pages) { page ->
        paparazzi.snapshot("$name-$page") {
            NazzemliTheme {
                CompositionLocalProvider(LocalItemExtras provides Fx.extras) {
                    Box(Modifier.fillMaxSize().clipToBounds()) {
                        Box(Modifier.requiredHeight(844.dp * pages).offset(y = (-844 * page).dp + (844 * (pages - 1) / 2).dp).roseBackdrop()) { content() }
                        if (withBar != null) BottomBar(withBar, 4, {}, {}, {}, Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }

    @Test fun today() = shot("today", Tab.TODAY, pages = 2) { TodayPane(Fx.items, Fx.profile, TodayActions(speak = {}), now = Fx.now, sync = SyncBadge(Fx.at(0, 9, 40))) }
    @Test fun upcoming() = shot("upcoming", Tab.TODAY, pages = 2) { TodayPane(Fx.items, Fx.profile, TodayActions(speak = {}), now = Fx.now, initialView = DayView.UPCOMING) }

    @Test fun itemParts() = shot("itemparts") {
        val i7 = Fx.items.first { it.item.id == "i7" }; val i1 = Fx.items.first { it.item.id == "i1" }
        val steps = listOf(
            com.nazzemli.app.data.Step("s1", "i7", "رفع رقم الإصدار وبناء النسخة", done = true, position = 0),
            com.nazzemli.app.data.Step("s2", "i7", "صور الشاشات للمتجر", done = true, position = 1),
            com.nazzemli.app.data.Step("s3", "i7", "كتابة ملاحظات الإصدار", position = 2),
        )
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 30.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp),
        ) {
            com.nazzemli.app.ui.screens.BlockedBanner(listOf(i1))
            com.nazzemli.app.ui.screens.StepsSection(steps, {}, {}, { _, _ -> }, {}, { _, _ -> })
            com.nazzemli.app.ui.screens.LinksSection(listOf(Fx.links[0] to i1), listOf(Fx.links[0] to Fx.items[5]), {}, {}, {})
            com.nazzemli.app.ui.screens.QrImage(com.nazzemli.app.util.TaskShare.encode(com.nazzemli.app.util.TaskShare.payload(i7.item, "جورج", "المتجر", steps.map { it.text }, null, true, true)), 220.dp, Modifier.align(Alignment.CenterHorizontally))
        }
    }

    @Test fun project() = shot("project", pages = 2) {
        com.nazzemli.app.ui.screens.ProjectPane(Fx.projects[0], Fx.items, Fx.links, Fx.now, com.nazzemli.app.ui.screens.ProjectActions())
    }
    @Test fun projectDeps() = shot("projdeps") {
        com.nazzemli.app.ui.screens.ProjectPane(Fx.projects[0], Fx.items, Fx.links, Fx.now, com.nazzemli.app.ui.screens.ProjectActions(), com.nazzemli.app.ui.screens.ProjectView.DEPS)
    }
    @Test fun search() = shot("search") {
        com.nazzemli.app.ui.screens.SearchPane(Fx.items, Fx.people, listOf("طابعة", "تسجيل الدخول"), Fx.now, com.nazzemli.app.ui.screens.SearchActions(), initialQuery = "دفع", autoFocus = false)
    }
    @Test fun picker() = shot("picker") {
        val target = Fx.items.first { it.item.id == "i10" }.let { it.copy(item = it.item.copy(projectId = "p1"), project = Fx.projects[0]) }
        Box(Modifier.fillMaxSize().padding(20.dp)) {
            com.nazzemli.app.ui.screens.PersonPickerContent(Fx.people, Fx.items, "u1", com.nazzemli.app.ui.screens.suggestAssignee(target, Fx.items), Fx.now, {}, {})
        }
    }
    @Test fun split() = shot("split") {
        val t = "لازم كلّم رامي عن الكوبون بكرا الساعة 9، وكمان خلّص التقرير قبل 12:30 !!. وبعدين الفاتورة تبع المتجر يوم الخميس. فكرة: إشعار لما يوصل الطلب"
        val d = com.nazzemli.app.util.VoiceSplit.splitLocal(t, listOf("المتجر"), listOf("رامي"), Fx.now)
        com.nazzemli.app.ui.screens.SplitPane(com.nazzemli.app.ui.AppViewModel.SplitSession(transcript = t, drafts = d.mapIndexed { i, x -> if (i == 3) x.copy(include = false) else x }, loading = false), com.nazzemli.app.ui.screens.SplitActions())
    }
    @Test fun teamAdd() = shot("teamadd") {
        val cs = listOf(
            com.nazzemli.app.util.Contacts.Contact("رامي حداد", "+963 944 123 456", true),
            com.nazzemli.app.util.Contacts.Contact("رامز خوري", "+963 933 555 210", true),
            com.nazzemli.app.util.Contacts.Contact("ريم الأحمد", "+963 988 402 117", false),
            com.nazzemli.app.util.Contacts.Contact("رامي (الشغل)", "+971 50 112 3344", false),
        )
        val ppl = Fx.people.map { if (it.id == "u3") it.copy(phone = "0944123456") else it }
        com.nazzemli.app.ui.screens.TeamAddPane(ppl, cs, true, {}, "جورج", "مهندس", "", com.nazzemli.app.ui.screens.TeamAddActions(), initialQuery = "ر")
    }
    @Test fun prayerToday() = shot("praytoday", Tab.TODAY, pages = 2) {
        val now = Fx.at(0, 13, 10)
        TodayPane(Fx.items, Fx.profile, TodayActions(speak = {}), now = now, prayers = com.nazzemli.app.util.Prayer.times(now), prayerCity = "دمشق")
    }
    @Test fun syncScreens() {
        shot("synchome") { com.nazzemli.app.ui.screens.SyncHomePane(Fx.at(0, 9, 40), "GEORGE-LAPTOP", listOf(com.nazzemli.app.sync.PeerInfo("d", "GEORGE-LAPTOP", "windows", Fx.at(0, 9, 40))), Fx.now, com.nazzemli.app.ui.screens.SyncHomeActions()) }
        shot("zzdrive") { com.nazzemli.app.ui.screens.SyncHomePane(Fx.at(0, 9, 40), "GEORGE-LAPTOP", emptyList(), Fx.now, com.nazzemli.app.ui.screens.SyncHomeActions(), com.nazzemli.app.ui.screens.DriveState(on = true, hasKey = true, last = Fx.at(0, 11, 40))) }
        shot("syncrun") { com.nazzemli.app.ui.screens.SyncRunningPane("GEORGE-LAPTOP", com.nazzemli.app.sync.Progress(com.nazzemli.app.sync.Progress.Stage.FILES, filesDone = 7, filesTotal = 18)) {} }
        shot("syncsum") {
            com.nazzemli.app.ui.screens.SyncSummaryPane(com.nazzemli.app.sync.SyncSummary("GEORGE-LAPTOP", "WIFI", Fx.now, 8000, 3, 5, 1, 3, listOf(
                com.nazzemli.app.sync.ChangeLine("NEW", "الفاتورة تبع المتجر", true), com.nazzemli.app.sync.ChangeLine("DONE", "زر الدفع ما بيشتغل", false),
                com.nazzemli.app.sync.ChangeLine("EDITED", "مراجعة شاشة الدخول", true), com.nazzemli.app.sync.ChangeLine("DELETED", "مسودة قديمة", false)))) {}
        }
    }
    @Test fun language() = shot("lang") { com.nazzemli.app.ui.screens.LanguagePane(false, {}, {}) }

    @Test fun english() {
        com.nazzemli.app.util.Messages.english = true
        try {
            shot("en_today", Tab.TODAY) { TodayPane(Fx.items, Fx.profile.copy(language = "en"), TodayActions(), now = Fx.now) }
            shot("en_item") { com.nazzemli.app.ui.screens.ProjectPane(Fx.projects.first(), Fx.items, emptyList(), Fx.now, com.nazzemli.app.ui.screens.ProjectActions()) }
            shot("en_lang") { com.nazzemli.app.ui.screens.LanguagePane(true, {}, {}) }
        } finally { com.nazzemli.app.util.Messages.english = false }
    }

    @Test fun brand() {
        com.nazzemli.app.ui.theme.Motion.forceStill = true
        try {
            shot("splash_new") { com.nazzemli.app.ui.screens.SplashScreen(false) {} }
            shot("splash_back") { com.nazzemli.app.ui.screens.SplashScreen(true) {} }
            shot("logos") {
                androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(20.dp)) {
                        // أيقونة التطبيق كما يقصّها أندرويد (دائرة) ومربعة
                        Box(Modifier.size(120.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color(0xFF0B0D12))) {
                            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.nazzemli.app.R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(180.dp).align(Alignment.Center))
                        }
                        Box(Modifier.size(120.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)).background(androidx.compose.ui.graphics.Color(0xFF0B0D12))) {
                            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.nazzemli.app.R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(180.dp).align(Alignment.Center))
                        }
                        Box(Modifier.size(48.dp).background(androidx.compose.ui.graphics.Color(0xFF333333)), contentAlignment = Alignment.Center) {
                            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.nazzemli.app.R.drawable.ic_stat_notify), null, Modifier.size(24.dp))
                        }
                    }
                    com.nazzemli.app.ui.components.Logo(Modifier.size(140.dp))
                }
            }
        } finally { com.nazzemli.app.ui.theme.Motion.forceStill = false }
    }

    @Test fun receive() = shot("receive") {
        val i1 = Fx.items.first { it.item.id == "i1" }
        val p = com.nazzemli.app.util.TaskShare.payload(i1.item, "سامر", "المتجر", listOf("a", "b", "c"), "جورج", withNotes = false, withSteps = true).copy(notes = "x")
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().androidBg()) {
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 120.dp))
            com.nazzemli.app.ui.screens.ScanFrame(Modifier.align(Alignment.CenterHorizontally))
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            com.nazzemli.app.ui.screens.IncomingCard(p, projectExists = true, imageCount = 0, onLater = {}, onAccept = {})
        }
    }
}

private fun Modifier.androidBg() = this.then(Modifier.background(androidx.compose.ui.graphics.Color(0xFF07090D)))
