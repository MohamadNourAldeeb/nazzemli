@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.nazzemli.app.ui

import com.nazzemli.app.ui.theme.L
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nazzemli.app.ui.components.LocalSharedScope
import com.nazzemli.app.ui.components.ProvideNavAnim
import com.nazzemli.app.ui.screens.AboutScreen
import com.nazzemli.app.ui.screens.ScanScreen
import com.nazzemli.app.ui.screens.IncomingCard
import com.nazzemli.app.ui.screens.NzSheet
import com.nazzemli.app.ui.screens.AnnotateScreen
import com.nazzemli.app.ui.screens.CaptureSheet
import com.nazzemli.app.ui.screens.HomeScreen
import com.nazzemli.app.ui.screens.ItemScreen
import com.nazzemli.app.ui.screens.PersonScreen
import com.nazzemli.app.ui.screens.ProjectScreen
import com.nazzemli.app.ui.screens.SplashScreen
import com.nazzemli.app.ui.screens.WelcomeScreen
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.Motion
import com.nazzemli.app.ui.theme.T
import com.nazzemli.app.ui.theme.reducedMotion

private object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val ITEM = "item/{id}"
    const val ANNOTATE = "annotate/{id}"
    const val ABOUT = "about"
    const val LANGUAGE = "language"
    const val PROJECT = "project/{id}"
    const val PERSON = "person/{id}"
    const val DONE = "done"
    const val ASSISTANT = "assistant"
    const val SCAN = "scan"
    const val SEARCH = "search"
    const val SYNC = "sync"
    const val SYNC_SCAN = "syncscan"
    fun item(id: String) = "item/$id"
    fun annotate(id: String) = "annotate/$id"
    fun project(id: String) = "project/$id"
    fun person(id: String) = "person/$id"
}

private val idArg = listOf(navArgument("id") { type = NavType.StringType })
private fun NavBackStackEntry.id(): String = arguments?.getString("id").orEmpty()

@Composable
fun AppNav(vm: AppViewModel) {
    val nav = rememberNavController()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val stepCounts by vm.stepCounts.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val extras = remember(stepCounts, links, items) {
        com.nazzemli.app.ui.components.ItemExtras(stepCounts, com.nazzemli.app.ui.components.waitingMap(links, items))
    }
    val capture by vm.captureRequest.collectAsStateWithLifecycle()
    val openItem by vm.openItemRequest.collectAsStateWithLifecycle()
    val incoming by vm.incoming.collectAsStateWithLifecycle()
    val splitSession by vm.split.collectAsStateWithLifecycle()
    val addingMember by vm.addingMember.collectAsStateWithLifecycle()
    val myPhone by vm.myPhone.collectAsStateWithLifecycle()
    val prayerOn by vm.prayerOn.collectAsStateWithLifecycle()
    val prayerCity by vm.prayerCity.collectAsStateWithLifecycle()
    val cityForUi = if (prayerOn) prayerCity else null
    val syncState by vm.sync.state.collectAsStateWithLifecycle()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val snack = remember { SnackbarHostState() }
    val reduced = reducedMotion()

    LaunchedEffect(Unit) { vm.toasts.collect { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(it) } }
    LaunchedEffect(openItem, profile?.onboarded) {
        val id = openItem ?: return@LaunchedEffect
        if (profile?.onboarded == true) {
            nav.navigate(Routes.HOME) { popUpTo(0); launchSingleTop = true }
            nav.navigate(Routes.item(id))
            vm.openItemRequest.value = null
        }
    }

    // RTL: التقدم لقدام بيدخل من اليسار، والرجوع لليمين
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduced) fadeIn(tween(150)) else slideInHorizontally(Motion.push()) { -it / 6 } + fadeIn(Motion.push())
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduced) fadeOut(tween(100)) else slideOutHorizontally(Motion.push()) { it / 12 } + fadeOut(tween(220))
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduced) fadeIn(tween(150)) else slideInHorizontally(Motion.pop()) { it / 12 } + fadeIn(Motion.pop())
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduced) fadeOut(tween(100)) else slideOutHorizontally(tween(Motion.POP * 7 / 10, easing = Motion.accel)) { -it / 6 } + fadeOut(tween(Motion.POP * 7 / 10))
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedScope provides (if (reduced) null else this), com.nazzemli.app.ui.components.LocalItemExtras provides extras, com.nazzemli.app.ui.screens.LocalPrayerCity provides cityForUi) {
                NavHost(
                    navController = nav,
                    startDestination = Routes.SPLASH,
                    enterTransition = enter, exitTransition = exit,
                    popEnterTransition = popEnter, popExitTransition = popExit,
                ) {
                    composable(Routes.SPLASH, exitTransition = { fadeOut(tween(400)) }) {
                        SplashScreen(profile?.onboarded) {
                            val next = if (profile?.onboarded == true) Routes.HOME else Routes.WELCOME
                            nav.navigate(next) { popUpTo(Routes.SPLASH) { inclusive = true } }
                        }
                    }
                    composable(Routes.WELCOME) {
                        WelcomeScreen(
                            initial = profile,
                            onDone = { name, job, gender ->
                                val first = profile?.onboarded != true
                                vm.setGender(gender)
                                vm.saveProfile(name, job)
                                if (first) nav.navigate(Routes.HOME) { popUpTo(0) } else nav.popBackStack()
                            },
                            onSkip = {
                                vm.saveProfile("", com.nazzemli.app.data.Profession.OTHER)
                                nav.navigate(Routes.HOME) { popUpTo(0) }
                            },
                        )
                    }
                    composable(Routes.HOME, enterTransition = { fadeIn(Motion.tab()) }) {
                        ProvideNavAnim(this) {
                            HomeScreen(
                                vm, items, projects, people, profile ?: com.nazzemli.app.data.Profile(),
                                onOpenItem = { nav.navigate(Routes.item(it)) },
                                onOpenProject = { nav.navigate(Routes.project(it)) },
                                onOpenPerson = { nav.navigate(Routes.person(it)) },
                                onAbout = { nav.navigate(Routes.ABOUT) },
                                onCapture = { vm.captureRequest.value = AppViewModel.CaptureRequest() },
                                onVoiceCapture = { vm.captureRequest.value = AppViewModel.CaptureRequest(voice = true) },
                                onDone = { nav.navigate(Routes.DONE) },
                                onSearch = { nav.navigate(Routes.SEARCH) },
                                onSync = { nav.navigate(Routes.SYNC) },
                                onScan = { nav.navigate(Routes.SCAN) },
                                onAssistant = { nav.navigate(Routes.ASSISTANT) },
                            )
                        }
                    }
                    composable(Routes.ITEM, idArg) { e ->
                        ProvideNavAnim(this) {
                            ItemScreen(vm, e.id(), projects, people, onBack = { nav.popBackStack() }, onAnnotate = { nav.navigate(Routes.annotate(it)) }, onOpenItem = { nav.navigate(Routes.item(it)) }, onAddMember = { vm.addingMember.value = true })
                        }
                    }
                    composable(Routes.ANNOTATE, idArg) { e -> AnnotateScreen(vm, e.id(), onBack = { nav.popBackStack() }) }
                    composable(Routes.LANGUAGE) {
                        val act = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
                        com.nazzemli.app.ui.screens.LanguagePane(profile?.english == true, onBack = { nav.popBackStack() }) { en ->
                            if (en != (profile?.english == true)) vm.setLanguage(en) { act?.recreate() }
                        }
                    }
                    composable(Routes.ABOUT) {
                        AboutScreen(vm, profile ?: com.nazzemli.app.data.Profile(), onBack = { nav.popBackStack() }, onEditProfile = { nav.navigate(Routes.WELCOME) }, onSync = { nav.navigate(Routes.SYNC) }, onLanguage = { nav.navigate(Routes.LANGUAGE) })
                    }
                    composable(Routes.PROJECT, idArg) { e ->
                        ProvideNavAnim(this) {
                            ProjectScreen(vm, e.id(), items, onBack = { nav.popBackStack() }, onOpenItem = { nav.navigate(Routes.item(it)) })
                        }
                    }
                    composable(Routes.SYNC) {
                        val ls by vm.lastSync.collectAsStateWithLifecycle()
                        val lp by vm.lastPeer.collectAsStateWithLifecycle()
                        var peers by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptyList<com.nazzemli.app.sync.PeerInfo>()) }
                        LaunchedEffect(ls) { peers = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vm.sync.peers() } }
                        val dOn by vm.driveOn.collectAsStateWithLifecycle()
                        val dKey by vm.driveHasKey.collectAsStateWithLifecycle()
                        val dLast by vm.driveLast.collectAsStateWithLifecycle()
                        val dAuth by vm.driveNeedsAuth.collectAsStateWithLifecycle()
                        val activity = androidx.compose.ui.platform.LocalContext.current as android.app.Activity
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        // بعد الموافقة: إما تفعيل ومزامنة، أو مزامنة فقط
                        var enableAfter by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                        fun gotToken(t: String) {
                            if (enableAfter) vm.sync.setDriveOn(true)
                            vm.sync.startDrive(t, com.nazzemli.app.util.Messages.english)
                        }
                        val authLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) { r ->
                            val t = com.nazzemli.app.sync.DriveAccess.fromIntent(activity, r.data)
                            if (t != null) gotToken(t)
                            else android.widget.Toast.makeText(ctx, com.nazzemli.app.ui.theme.L("لم يُمنح الإذن", "Access not granted"), android.widget.Toast.LENGTH_SHORT).show()
                        }
                        fun askDrive(enable: Boolean) {
                            enableAfter = enable
                            com.nazzemli.app.sync.DriveAccess.authorize(activity) { res ->
                                when (res) {
                                    is com.nazzemli.app.sync.DriveAccess.Result.Token -> gotToken(res.token)
                                    is com.nazzemli.app.sync.DriveAccess.Result.NeedsUser -> authLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(res.intent.intentSender).build())
                                    is com.nazzemli.app.sync.DriveAccess.Result.Error -> android.widget.Toast.makeText(ctx,
                                        com.nazzemli.app.ui.theme.L("تعذّر الاتصال بحساب Google", "Couldn't reach your Google account") + ": " + (res.e.message ?: ""), android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        com.nazzemli.app.ui.screens.SyncHomePane(ls, lp, peers, System.currentTimeMillis(), com.nazzemli.app.ui.screens.SyncHomeActions(
                            onBack = { nav.popBackStack() }, onSyncNow = { nav.navigate(Routes.SYNC_SCAN) },
                            onForget = { id -> vm.sync.forget(id); peers = peers.filter { it.id != id } },
                            onDriveToggle = { on -> if (on) askDrive(true) else vm.sync.setDriveOn(false) },
                            onDriveSync = { askDrive(false) },
                        ), com.nazzemli.app.ui.screens.DriveState(dOn, dKey, dLast, dAuth))
                    }
                    composable(Routes.SYNC_SCAN) {
                        val ls by vm.lastSync.collectAsStateWithLifecycle()
                        val lp by vm.lastPeer.collectAsStateWithLifecycle()
                        ScanScreen(
                            com.nazzemli.app.ui.theme.L("امسح رمز الحاسوب", "Scan the computer's code"),
                            com.nazzemli.app.ui.theme.L("وجّه الكاميرا نحو الرمز على شاشة الحاسوب", "Point the camera at the code on the computer"),
                            com.nazzemli.app.ui.theme.L("في الحاسوب: «مزامنة مع الهاتف»، أو «مزامنة الآن» من أيقونة الشريط", "On the computer: “Sync with phone”"),
                            onClose = { nav.popBackStack() },
                            onCode = { code ->
                                if (vm.sync.isPairingCode(code)) { vm.startSync(code); nav.popBackStack(); true } else false
                            },
                        ) { com.nazzemli.app.ui.screens.SyncScanBottom(ls, lp) }
                    }
                    composable(Routes.SEARCH) {
                        val recent by vm.recentSearches.collectAsStateWithLifecycle()
                        com.nazzemli.app.ui.screens.SearchPane(
                            items, people, recent, System.currentTimeMillis(),
                            com.nazzemli.app.ui.screens.SearchActions(
                                onBack = { nav.popBackStack() }, onOpen = { nav.navigate(Routes.item(it)) }, onToggle = { vm.toggleDone(it) },
                                onRemember = { vm.rememberSearch(it) }, onForget = { vm.forgetSearch(it) },
                            ),
                        )
                    }
                    composable(Routes.SCAN) {
                        ScanScreen(
                            com.nazzemli.app.ui.theme.L("امسح رمز المهمة", "Scan task code"),
                            com.nazzemli.app.ui.theme.L("وجّه الكاميرا نحو الرمز لدى زميلك", "Point the camera at your colleague's code"),
                            com.nazzemli.app.ui.theme.L("يعمل دون إنترنت، ولا يخرج شيء من الجهازين", "Works offline; nothing leaves the two phones"),
                            onClose = { vm.incoming.value = null; nav.popBackStack() },
                            onCode = { code ->
                                val ok = vm.offerCode(code)
                                if (ok && com.nazzemli.app.util.PersonCard.decode(code) != null) nav.popBackStack()
                                ok
                            },
                        ) {
                            incoming?.let { inc ->
                                IncomingCard(inc.payload, inc.projectExists, inc.images.size,
                                    onLater = { vm.incoming.value = null; nav.popBackStack() },
                                    onAccept = { into -> vm.importShared(inc.payload, inc.images, into) { id -> nav.popBackStack(); nav.navigate(Routes.item(id)) } })
                            }
                        }
                    }
                    composable(Routes.ASSISTANT) {
                        com.nazzemli.app.ui.screens.AssistantScreen(vm, items, onBack = { nav.popBackStack() }, onOpenAbout = { nav.navigate(Routes.ABOUT) })
                    }
                    composable(Routes.DONE) {
                        ProvideNavAnim(this) {
                            com.nazzemli.app.ui.screens.DoneScreen(vm, items, onBack = { nav.popBackStack() }, onOpenItem = { nav.navigate(Routes.item(it)) })
                        }
                    }
                    composable(Routes.PERSON, idArg) { e ->
                        ProvideNavAnim(this) {
                            PersonScreen(vm, e.id(), items, onBack = { nav.popBackStack() }, onOpenItem = { nav.navigate(Routes.item(it)) })
                        }
                    }
                }
            }
        }

        capture?.let { req ->
            if (profile?.onboarded == true) {
                CaptureSheet(
                    initialText = req.text,
                    initialMedia = req.media,
                    projects = projects,
                    people = people,
                    autoVoice = req.voice,
                    onScan = { vm.captureRequest.value = null; nav.navigate(Routes.SCAN) },
                    onSplit = { vm.captureRequest.value = null; vm.startSplitText(it) },
                    onDismiss = { vm.captureRequest.value = null },
                    onSave = { text, type, deadline, alerts, media, recurrence ->
                        val source = when {
                            req.text.isNotBlank() || req.media.isNotEmpty() -> L("مشاركة من تطبيق آخر", "Shared from another app")
                            req.voice -> L("إدخال صوتي", "Voice")
                            else -> L("إدخال سريع", "Quick capture")
                        }
                        vm.capture(text, type, deadline, alerts, media, source, recurrence)
                        vm.captureRequest.value = null
                    },
                )
            }
        }

        when (val st = syncState) {
            is com.nazzemli.app.sync.SyncUi.Running -> {
                androidx.activity.compose.BackHandler { }
                com.nazzemli.app.ui.screens.SyncRunningPane(st.peer, st.p) { vm.sync.cancel() }
            }
            is com.nazzemli.app.sync.SyncUi.Done -> {
                androidx.activity.compose.BackHandler { vm.sync.reset() }
                com.nazzemli.app.ui.screens.SyncSummaryPane(st.summary) { vm.sync.reset() }
            }
            is com.nazzemli.app.sync.SyncUi.Failed -> {
                androidx.activity.compose.BackHandler { vm.sync.reset() }
                com.nazzemli.app.ui.screens.SyncFailedPane(st.message, onRetry = { vm.sync.reset(); nav.navigate(Routes.SYNC_SCAN) }, onClose = { vm.sync.reset() })
            }
            else -> {}
        }

        if (addingMember && route != Routes.SCAN) {
            androidx.activity.compose.BackHandler { vm.addingMember.value = false }
            com.nazzemli.app.ui.screens.TeamAddScreen(
                people, profile?.name.orEmpty(), profile?.profession?.label, myPhone,
                com.nazzemli.app.ui.screens.TeamAddActions(
                    onClose = { vm.addingMember.value = false },
                    onAdd = { l, t -> vm.addMembers(l, t); vm.addingMember.value = false },
                    onScan = { nav.navigate(Routes.SCAN) },
                    onMyPhone = { vm.setMyPhone(it) },
                ),
            )
        }

        splitSession?.let { ss ->
            androidx.activity.compose.BackHandler { vm.split.value = null }
            com.nazzemli.app.ui.screens.SplitPane(ss, com.nazzemli.app.ui.screens.SplitActions(
                onClose = { vm.split.value = null },
                onToggle = { i -> ss.drafts.getOrNull(i)?.let { vm.updateDraft(i, it.copy(include = !it.include)) } },
                onRename = { i, t -> ss.drafts.getOrNull(i)?.let { vm.updateDraft(i, it.copy(title = t)) } },
                onAccept = { vm.acceptSplit(toInbox = false) },
                onSecondary = { if (ss.audio != null) vm.saveVoiceOnly() else vm.acceptSplit(toInbox = true) },
            ))
        }

        val inc = incoming
        if (inc != null && route != Routes.SCAN && profile?.onboarded == true) {
            NzSheet({ vm.incoming.value = null }) {
                IncomingCard(inc.payload, inc.projectExists, inc.images.size,
                    onLater = { vm.incoming.value = null },
                    onAccept = { into -> vm.importShared(inc.payload, inc.images, into) { id -> nav.navigate(Routes.item(id)) } })
            }
        }

        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp, start = 16.dp, end = 16.dp)) { data ->
            Snackbar(containerColor = C.surfaceHi, contentColor = C.text, shape = RoundedCornerShape(16.dp)) {
                Text(data.visuals.message, style = T.small, color = C.text)
            }
        }
    }
}

@Suppress("unused")
private fun NavHostController.safePop() = if (previousBackStackEntry != null) popBackStack() else false
