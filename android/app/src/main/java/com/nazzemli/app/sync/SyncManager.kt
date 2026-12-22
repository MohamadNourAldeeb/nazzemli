package com.nazzemli.app.sync

import android.content.Context
import com.nazzemli.app.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.net.Socket

/** حالة المزامنة اللي بتعرضها الشاشات */
sealed interface SyncUi {
    data object Idle : SyncUi
    data class Running(val peer: String, val p: Progress) : SyncUi
    data class Done(val summary: SyncSummary) : SyncUi
    data class Failed(val message: String) : SyncUi
}

/** بيشغّل جلسة مزامنة الجوال (هو اللي بيتصل بالحاسوب بعد مسح الرمز) */
class SyncManager(private val context: Context, private val repo: Repository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<SyncUi>(SyncUi.Idle)
    val state: StateFlow<SyncUi> = _state
    @Volatile private var socket: Socket? = null
    private var job: Job? = null

    private val syncRepo by lazy {
        SyncRepo(RoomSyncDb(repo.database), repo.attachDir) {
            // بعد ما تجي تغييرات: منعيد جدولة التنبيهات ومنحدّث الويدجت
            scope.launch { runCatching { repo.rescheduleAll() }; runCatching { repo.refreshWidget() } }
        }
    }
    val engine by lazy { SyncEngine(syncRepo) }

    /** هل هالنص رمز مزامنة من الحاسوب؟ */
    fun isPairingCode(text: String) = runCatching { SyncJson.decodeFromString(PairingCode.serializer(), text.trim()) }.isSuccess

    fun peerName(text: String) = runCatching { SyncJson.decodeFromString(PairingCode.serializer(), text.trim()).n }.getOrDefault("")

    fun start(qrText: String, myName: String, english: Boolean) {
        if (_state.value is SyncUi.Running) return
        val peer = peerName(qrText)
        _state.value = SyncUi.Running(peer, Progress(Progress.Stage.CONNECTING))
        job = scope.launch {
            val r = runCatching {
                LanClient.sync(syncRepo, engine, qrText.trim(), myName.ifBlank { "Phone" }, { p -> _state.value = SyncUi.Running(peer, p) }) { socket = it }
            }
            socket = null
            _state.value = r.fold({ SyncUi.Done(it) }, { e -> SyncUi.Failed(message(e, english)) })
        }
    }

    fun cancel() {
        runCatching { socket?.close() }
        job?.cancel()
        _state.value = SyncUi.Idle
    }

    fun reset() { if (_state.value !is SyncUi.Running) _state.value = SyncUi.Idle }

    // ---------------- Google Drive ----------------
    enum class DriveOutcome { OK, OFF, NEEDS_AUTH, FAILED }

    private fun drive(token: () -> String) = DriveSync(syncRepo, engine, token, { syncRepo.db.getMeta("driveKey") })

    /** مزامنة Drive بدون واجهة (من العامل بالخلفية أو عند فتح التطبيق). token=null يعني نطلبه بصمت */
    fun driveSyncBlocking(token: String?): DriveOutcome {
        val db = syncRepo.db
        if (db.getMeta("drive:on") != "1" || db.getMeta("driveKey") == null) return DriveOutcome.OFF
        val t = token ?: DriveAccess.silentToken(context) ?: run { db.setMeta("drive:needsAuth", "1"); return DriveOutcome.NEEDS_AUTH }
        return try {
            drive { t }.syncNow()
            db.deleteMeta("drive:needsAuth"); db.deleteMeta("drive:error")
            DriveOutcome.OK
        } catch (e: DriveAuthException) {
            db.setMeta("drive:needsAuth", "1"); DriveOutcome.NEEDS_AUTH
        } catch (e: Throwable) {
            db.setMeta("drive:error", e.message ?: e.javaClass.simpleName); DriveOutcome.FAILED
        }
    }

    /** "زامن عبر Drive" من شاشة المزامنة: بيعرض شاشة التقدم والملخص متل الواي فاي */
    fun startDrive(token: String, english: Boolean) {
        if (_state.value is SyncUi.Running) return
        val name = "Google Drive"
        _state.value = SyncUi.Running(name, Progress(Progress.Stage.CONNECTING))
        job = scope.launch {
            val r = runCatching {
                check(syncRepo.db.getMeta("driveKey") != null) { "nokey" }
                _state.value = SyncUi.Running(name, Progress(Progress.Stage.TASKS))
                drive { token }.syncNow()
            }
            r.onSuccess { syncRepo.db.deleteMeta("drive:needsAuth"); syncRepo.db.deleteMeta("drive:error") }
            _state.value = r.fold({ SyncUi.Done(it) }, { e -> SyncUi.Failed(driveMessage(e, english)) })
        }
    }

    fun setDriveOn(on: Boolean) = scope.launch {
        if (on) syncRepo.db.setMeta("drive:on", "1") else { syncRepo.db.deleteMeta("drive:on"); syncRepo.db.deleteMeta("drive:needsAuth") }
        DriveAccess.schedule(context, on)
    }

    /** عند فتح التطبيق: إذا Drive مفعّل ومرّت دقيقتان على آخر مزامنة */
    fun driveOnOpen() = scope.launch {
        val last = syncRepo.db.getMeta("drive:lastSync")?.toLongOrNull() ?: 0
        if (System.currentTimeMillis() - last > 2 * 60_000) driveSyncBlocking(null)
    }

    private fun driveMessage(e: Throwable, en: Boolean): String = when {
        e.message == "nokey" -> if (en) "Sync once over Wi-Fi first, so both devices share the key" else "زامن مرة واحدة عبر الواي فاي أولاً، كي يتشارك الجهازان المفتاح"
        e is DriveAuthException -> if (en) "Google Drive access ended. Turn it on again" else "انتهى إذن Google Drive. فعّله من جديد"
        e is javax.crypto.AEADBadTagException || e.cause is javax.crypto.AEADBadTagException ->
            if (en) "The files on Drive use another key. Sync once over Wi-Fi with the computer" else "الملفات على Drive بمفتاح آخر. زامن مرة عبر الواي فاي مع الحاسوب"
        e is java.io.IOException -> if (en) "Couldn't reach Google Drive. Check the internet" else "تعذّر الوصول إلى Google Drive. تحقّق من الإنترنت"
        else -> (if (en) "Sync stopped: " else "توقفت المزامنة: ") + (e.message ?: e.javaClass.simpleName)
    }

    fun peers(): List<PeerInfo> = runCatching { engine.peers() }.getOrDefault(emptyList())
    fun forget(id: String) = scope.launch { runCatching { engine.forget(id) } }

    private fun message(e: Throwable, en: Boolean): String = when {
        e is IllegalArgumentException && e.message?.contains("expired") == true ->
            if (en) "The code expired. Show a new one on the computer" else "انتهت صلاحية الرمز. اعرض رمزاً جديداً على الحاسوب"
        e is javax.crypto.AEADBadTagException || e.cause is javax.crypto.AEADBadTagException ->
            if (en) "This code doesn't match. Scan the code on the screen again" else "الرمز لا يطابق. امسح الرمز الظاهر على الشاشة من جديد"
        e is java.io.IOException ->
            if (en) "Couldn't reach the computer. Make sure both are on the same Wi-Fi" else "تعذّر الوصول إلى الحاسوب. تأكّد أن الجهازين على شبكة الواي فاي نفسها"
        else -> (if (en) "Sync stopped: " else "توقفت المزامنة: ") + (e.message ?: e.javaClass.simpleName)
    }
}
