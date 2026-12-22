package com.nazzemli.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nazzemli.desktop.data.Repo
import com.nazzemli.desktop.sync.LanServer
import com.nazzemli.desktop.sync.SyncEngine

sealed interface Section {
    data object Today : Section
    data object Upcoming : Section
    data object Inbox : Section
    data object Done : Section
    data object Team : Section
    data class Project(val id: String) : Section
    data class Person(val id: String) : Section
    data object Settings : Section
}

enum class SettingsPage { ACCOUNT, APPEARANCE, LANGUAGE, NOTIFICATIONS, SYNC, SHORTCUTS, BACKUP }

class AppState(val repo: Repo, val computerName: String) {
    val sync = SyncEngine(repo)
    val lan = LanServer(repo, sync, computerName)
    val driveAuth = com.nazzemli.desktop.sync.DriveAuth(repo)
    val drive = com.nazzemli.desktop.sync.DriveSync(repo, sync, driveAuth::token, lan::driveKey)
    var driveBusy by mutableStateOf(false)
    var driveError: String? by mutableStateOf(null)

    /** Runs a Drive sync on a background thread if Drive is linked. */
    fun syncDrive(manual: Boolean = false) {
        if (driveBusy || !com.nazzemli.desktop.sync.DriveConfig.available || !driveAuth.linked) return
        driveBusy = true
        Thread {
            runCatching { drive.syncNow() }
                .onSuccess { s -> driveError = null; if (manual) showToast(tr("تمت المزامنة عبر Drive", "Synced through Drive") + if (s.added + s.done + s.edited + s.deleted > 0) tr(" · ${s.added + s.done + s.edited + s.deleted} تغييراً", " · ${s.added + s.done + s.edited + s.deleted} changes") else "") }
                .onFailure { e -> driveError = e.message; if (manual) showToast(tr("تعذّرت المزامنة عبر Drive", "Drive sync failed")) }
            driveBusy = false
        }.apply { isDaemon = true }.start()
    }

    var section: Section by mutableStateOf(Section.Today)
    var selected: String? by mutableStateOf(null)
    var quickAdd by mutableStateOf(false)
    var quickAddText by mutableStateOf("")
    var search by mutableStateOf(false)
    var syncOpen by mutableStateOf(false)
    var settingsPage by mutableStateOf(SettingsPage.ACCOUNT)
    var toast: String? by mutableStateOf(null)
    var deadlineFor: String? by mutableStateOf(null)

    fun go(s: Section) { section = s; if (s is Section.Settings) selected = null }
    fun openSettings(p: SettingsPage) { settingsPage = p; go(Section.Settings) }
    fun showToast(t: String) { toast = t }

    /** Pasted phone share code (NZT1/NZP1). Returns true if it was one. */
    fun importCode(text: String): Boolean {
        if (!com.nazzemli.desktop.util.ShareCodes.looksLikeCode(text)) return false
        when (val r = com.nazzemli.desktop.util.ShareCodes.import(repo, text)) {
            is com.nazzemli.desktop.util.ShareCodes.Result.Task -> { selected = r.itemId; showToast(tr("استُوردت المهمة" + (r.from?.let { " من $it" } ?: ""), "Task imported" + (r.from?.let { " from $it" } ?: ""))) }
            is com.nazzemli.desktop.util.ShareCodes.Result.Person -> showToast(tr("أُضيف ${r.name} إلى الفريق", "${r.name} added to your team"))
            null -> showToast(tr("تعذّرت قراءة الرمز", "Couldn't read that code"))
        }
        return true
    }
}
