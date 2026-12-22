package com.nazzemli.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import com.nazzemli.app.ui.AppNav
import com.nazzemli.app.ui.AppViewModel
import com.nazzemli.app.ui.theme.NazzemliTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        // منقرا لون التطبيق قبل أول رسمة لحتى ما يرمش
        com.nazzemli.app.ui.theme.C.rose = runCatching {
            kotlinx.coroutines.runBlocking { com.nazzemli.app.data.ProfileStore(applicationContext).current().rose }
        }.getOrDefault(false)
        setContent {
            val rose = com.nazzemli.app.ui.theme.C.rose
            androidx.compose.runtime.LaunchedEffect(rose) {
                val bar = if (rose) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            NazzemliTheme { AppNav(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        // منشان رسائل التشجيع ما تذكّره بشي هو شايفه هلّق
        com.nazzemli.app.util.Variety.markAt("app_open")
        // Drive: نجيب تغييرات الحاسوب عند الفتح (إذا مفعّل)
        vm.sync.driveOnOpen()
    }

    override fun onStop() {
        super.onStop()
        // ومنرفع تعديلات الجوال بعد ما يطلع من التطبيق بشوي
        if (vm.driveOn.value) com.nazzemli.app.sync.DriveAccess.soon(applicationContext, 20)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** مشاركة من واتساب أو أي تطبيق، أو زر الويدجت، أو الضغط على إشعار */
    private fun handle(intent: Intent?) {
        intent ?: return
        when {
            intent.action == Intent.ACTION_VIEW && intent.data != null -> vm.offerFile(intent.data!!)
            intent.action == Intent.ACTION_SEND && isTaskFile(intent) ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { vm.offerFile(it) }
            intent.action == Intent.ACTION_SEND && vm.offerCode(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()) -> Unit
            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("audio/") == true -> {
                val stream: Uri? = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (stream != null) vm.startVoiceNote(stream, sharedPerson(intent)?.name)
            }
            intent.action == Intent.ACTION_SEND -> {
                val text = listOfNotNull(
                    intent.getStringExtra(Intent.EXTRA_SUBJECT),
                    intent.getStringExtra(Intent.EXTRA_TEXT),
                ).joinToString("\n").trim()
                val stream: Uri? = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                // من اختصار "مهمة لـ سامر": منضيف @سامر للنص
                val who = sharedPerson(intent)?.name?.let { " @" + it.trim().replace(Regex("\\s+"), "_") }.orEmpty()
                vm.captureRequest.value = AppViewModel.CaptureRequest(text + who, listOfNotNull(stream))
            }
            intent.action == ACTION_CAPTURE -> vm.captureRequest.value = AppViewModel.CaptureRequest()
            intent.action == ACTION_VOICE -> vm.captureRequest.value = AppViewModel.CaptureRequest(voice = true)
            intent.hasExtra(EXTRA_ITEM_ID) -> vm.openItemRequest.value = intent.getStringExtra(EXTRA_ITEM_ID)
        }
    }

    private fun sharedPerson(intent: Intent) =
        com.nazzemli.app.util.ShareTargets.personIdOf(intent.getStringExtra(androidx.core.content.pm.ShortcutManagerCompat.EXTRA_SHORTCUT_ID))
            ?.let { id -> vm.people.value.firstOrNull { it.id == id } }

    /** ملف .nazzemli (أو zip فيه task.json) وصل بالمشاركة */
    private fun isTaskFile(intent: Intent): Boolean {
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return false
        if (intent.type?.startsWith("application/") != true) return false
        val name = runCatching {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()
        return name.endsWith(".nazzemli", true) || name.endsWith(".zip", true) || intent.type == "application/octet-stream"
    }

    companion object {
        const val EXTRA_ITEM_ID = "open_item_id"
        const val ACTION_CAPTURE = "com.nazzemli.app.CAPTURE"
        const val ACTION_VOICE = "com.nazzemli.app.VOICE"
    }
}

@Suppress("unused")
private val isAtLeastT = Build.VERSION.SDK_INT >= 33
