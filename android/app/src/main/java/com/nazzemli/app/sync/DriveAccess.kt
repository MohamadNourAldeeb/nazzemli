package com.nazzemli.app.sync

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.nazzemli.app.data.Repository
import java.util.concurrent.TimeUnit

/**
 * إذن Google Drive على الجوال: AuthorizationClient بنطاق drive.appdata وبس (مجلد مخفي خاص بالتطبيق).
 * ما في client secret على الجوال: Google بتعرف التطبيق من اسم الحزمة وبصمة مفتاح التوقيع.
 */
object DriveAccess {
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private fun request() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    sealed interface Result {
        data class Token(val token: String) : Result
        data class NeedsUser(val intent: PendingIntent) : Result
        data class Error(val e: Throwable) : Result
    }

    /** من الشاشة: إما بيرجع توكن فوراً أو شاشة اختيار حساب من Google */
    fun authorize(activity: Activity, done: (Result) -> Unit) {
        Identity.getAuthorizationClient(activity).authorize(request())
            .addOnSuccessListener { r ->
                val pi = r.pendingIntent
                done(if (r.hasResolution() && pi != null) Result.NeedsUser(pi) else r.accessToken?.let { Result.Token(it) } ?: Result.Error(IllegalStateException("no token")))
            }
            .addOnFailureListener { done(Result.Error(it)) }
    }

    fun fromIntent(activity: Activity, data: Intent?): String? =
        runCatching { Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data).accessToken }.getOrNull()

    /** بالخلفية: بدون أي شاشة. إذا لازم المستخدم يوافق من جديد بيرجع null. لا تستدعيه على الخيط الرئيسي */
    fun silentToken(context: Context): String? = runCatching {
        val r = Tasks.await(Identity.getAuthorizationClient(context).authorize(request()), 30, TimeUnit.SECONDS)
        if (r.hasResolution()) null else r.accessToken
    }.getOrNull()

    // ---------- جدولة ----------
    private const val PERIODIC = "drive-sync"
    private const val ONCE = "drive-sync-once"
    private val net get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(context: Context, on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (on) wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DriveWorker>(15, TimeUnit.MINUTES).setConstraints(net).build())
        else { wm.cancelUniqueWork(PERIODIC); wm.cancelUniqueWork(ONCE) }
    }

    /** مزامنة واحدة قريبة (مثلاً لما يطلع من التطبيق بعد تعديلات) */
    fun soon(context: Context, delaySec: Long = 0) {
        WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DriveWorker>().setConstraints(net).setInitialDelay(delaySec, TimeUnit.SECONDS).build())
    }
}

class DriveWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = Repository.get(applicationContext)
        val mgr = SyncManager(applicationContext, repo)
        return when (mgr.driveSyncBlocking(token = null)) {
            SyncManager.DriveOutcome.OK, SyncManager.DriveOutcome.OFF -> Result.success()
            SyncManager.DriveOutcome.NEEDS_AUTH -> Result.success() // الشاشة بتطلب الإذن من جديد
            SyncManager.DriveOutcome.FAILED -> Result.retry()
        }
    }
}
