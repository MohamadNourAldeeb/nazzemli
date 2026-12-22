package com.nazzemli.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.nazzemli.app.data.Repository
import com.nazzemli.app.reminders.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NazzemliApp : Application(), ImageLoaderFactory {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        com.nazzemli.app.util.Variety.init(this)
        // منقرا اللغة والجنس قبل ما نسمّي قنوات الإشعارات (current() بتعبّي Messages.english)
        runCatching { kotlinx.coroutines.runBlocking { com.nazzemli.app.data.ProfileStore(this@NazzemliApp).current() } }
        Notifier.createChannels(this)
        // منرجع نسجل المنبهات كل ما يفتح التطبيق، احتياط إذا النظام شالها
        appScope.launch { Repository.get(this@NazzemliApp).rescheduleAll() }
    }

    /** الصور والفيديوهات كلها من ملفات محلية، مع صورة مصغرة للفيديو */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(VideoFrameDecoder.Factory()) }
        .crossfade(true)
        .build()
}
