package com.nazzemli.app.ui.components

import com.nazzemli.app.ui.theme.L
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nazzemli.app.ui.theme.C
import com.nazzemli.app.ui.theme.T

/**
 * الإدخال الصوتي باستخدام خدمة التعرّف على الكلام الموجودة بالموبايل (Google أو غيرها).
 * منجرب اللهجة السورية أول، وإذا ما كانت مدعومة منرجع للأردنية واللبنانية وبعدين العربي العام.
 * التطبيق نفسه ما بيبعت شي لأي سيرفر.
 */
@Stable
class VoiceInput internal constructor(private val context: Context) {
    var listening by mutableStateOf(false); internal set
    var partial by mutableStateOf(""); internal set
    var error by mutableStateOf<String?>(null); internal set
    var level by mutableFloatStateOf(0f); internal set

    internal var onFinal: (String) -> Unit = {}
    internal var requestPermission: () -> Unit = {}
    internal var launchFallback: (Intent) -> Unit = {}

    private var recognizer: SpeechRecognizer? = null
    private var langIndex = 0
    private var gotSomething = false

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context) || fallbackIntent().resolveActivity(context.packageManager) != null

    fun toggle() = if (listening) stop() else start()

    fun start() {
        error = null
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            launchFallback(fallbackIntent()); return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermission(); return
        }
        langIndex = 0
        begin()
    }

    internal fun onPermission(granted: Boolean) {
        if (granted) { langIndex = 0; begin() } else launchFallback(fallbackIntent())
    }

    private fun recognizerIntent(lang: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
        putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        // اسمحلو يستنى شوي إذا وقفت لتفكر
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        putExtra(RecognizerIntent.EXTRA_PROMPT, L("تحدّث بما يشغل بالك", "Say what's on your mind"))
    }

    internal fun fallbackIntent() = recognizerIntent(LANGS[0])

    private fun begin() {
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        gotSomething = false
        partial = ""
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { level = 0f }
            override fun onError(code: Int) {
                // اللغة مو مدعومة: منجرب اللي بعدها
                if ((code == 12 || code == 13) && langIndex < LANGS.lastIndex) {
                    langIndex++; begin(); return
                }
                listening = false; level = 0f
                if (gotSomething && partial.isNotBlank()) { val t = partial; partial = ""; onFinal(t); return }
                error = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> L("لم أسمع شيئاً واضحاً، حاول مرة أخرى", "Didn't catch that, try again")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                        L("خدمة الصوت في الهاتف تحتاج إلى إنترنت، أو نزّل العربية للاستخدام دون اتصال من إعدادات Google", "Phone speech service needs internet, or download the language for offline use in Google settings")
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> L("يجب السماح باستخدام الميكروفون", "Allow microphone access")
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> L("الميكروفون مشغول، حاول بعد قليل", "Microphone is busy, try again shortly")
                    else -> L("حدث خطأ في التعرّف على الصوت، حاول مرة أخرى", "Speech recognition failed, try again")
                }
            }
            override fun onResults(results: Bundle?) {
                listening = false; level = 0f
                val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() } ?: partial
                partial = ""
                if (best.isNotBlank()) onFinal(best) else error = L("لم أسمع شيئاً واضحاً، حاول مرة أخرى", "Didn't catch that, try again")
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let {
                    if (it.isNotBlank()) { partial = it; gotSomething = true }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        runCatching { r.startListening(recognizerIntent(LANGS[langIndex])) }
            .onFailure { listening = false; launchFallback(fallbackIntent()) }
        listening = true
    }

    fun stop() {
        runCatching { recognizer?.stopListening() }
    }

    internal fun release() {
        runCatching { recognizer?.cancel(); recognizer?.destroy() }
        recognizer = null
        listening = false
    }

    companion object {
        private val AR = listOf("ar-SY", "ar-JO", "ar-LB", "ar-PS", "ar-SA", "ar")
        private val EN = listOf("en-US", "en")
        val LANGS: List<String> get() = if (com.nazzemli.app.util.Messages.english) EN else AR
    }
}

@Composable
fun rememberVoiceInput(onFinal: (String) -> Unit): VoiceInput {
    val ctx = LocalContext.current
    val voice = remember { VoiceInput(ctx) }
    val latest by rememberUpdatedState(onFinal)
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { voice.onPermission(it) }
    val fallback = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { if (it.isNotBlank()) latest(it) }
        }
    }
    voice.onFinal = { latest(it) }
    voice.requestPermission = { perm.launch(Manifest.permission.RECORD_AUDIO) }
    voice.launchFallback = { i ->
        runCatching { fallback.launch(i) }.onFailure { voice.error = L("لا توجد خدمة للتعرّف على الكلام في الهاتف. نزّل تطبيق Google", "No speech recognition on this phone. Install the Google app") }
    }
    DisposableEffect(Unit) { onDispose { voice.release() } }
    return voice
}

/** زر المايكروفون: بينبض وقت عم يسمع */
@Composable
fun MicButton(voice: VoiceInput, modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "mic")
    val p by pulse.animateFloat(1f, 1.12f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "p")
    val lvl by animateFloatAsState(voice.level, tween(120), label = "lvl")
    val on = voice.listening
    Box(
        modifier.size(48.dp).scale(if (on) p + lvl * 0.15f else 1f).clip(RoundedCornerShape(14.dp))
            .background(if (on) C.bug else C.gold.copy(alpha = 0.14f))
            .border(1.dp, if (on) C.bug else C.gold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .pressClick { voice.toggle() }
            .semantics { contentDescription = if (on) L("أوقف التسجيل", "Stop recording") else L("تحدّث بدل الكتابة", "Speak instead of typing") },
        contentAlignment = Alignment.Center,
    ) { Icon(if (on) Icons.Rounded.Stop else Icons.Rounded.Mic, null, tint = if (on) C.text else C.gold, modifier = Modifier.size(22.dp)) }
}

/** شريط "عم اسمعك" مع النص اللي عم ينفهم لحظة بلحظة */
@Composable
fun ListeningBar(voice: VoiceInput, modifier: Modifier = Modifier) {
    val lvl by animateFloatAsState(voice.level, tween(120), label = "lvl")
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.bug.copy(alpha = 0.08f))
            .border(1.dp, C.bug.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(0.5f, 1f, 0.7f, 0.9f).forEach { k ->
                Box(Modifier.width(3.dp).height((6 + 18 * lvl * k).dp).clip(CircleShape).background(C.bug))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(L("أستمع إليك...", "Listening..."), style = T.tiny, color = C.bug)
            Text(voice.partial.ifBlank { L("تحدّث بشكل طبيعي: «ذكّرني غداً الساعة 5 أن أتصل بسامر»", "Speak naturally: \"Remind me tomorrow at 5 to call Sam\"") }, style = T.small, color = if (voice.partial.isBlank()) C.muted else C.text)
        }
    }
}
