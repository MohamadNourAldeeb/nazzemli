package com.nazzemli.app.util

import android.content.Context
import android.content.SharedPreferences

/**
 * اختيار بدون تكرار: بيتذكر آخر الجمل اللي طلعت لكل نوع رسالة (حتى بعد ما يتسكّر التطبيق)،
 * وما بيرجع يختار وحدة منهن لحتى يمرق على أغلب الباقي. هيك الصوت والإشعارات ما بيعيدوا حالهن.
 */
object Variety {
    private var prefs: SharedPreferences? = null
    private val memory = HashMap<String, MutableList<Int>>()
    private val lock = Any()

    fun init(context: Context) {
        if (prefs == null) prefs = context.applicationContext.getSharedPreferences("variety", Context.MODE_PRIVATE)
    }

    private fun recent(key: String): MutableList<Int> = memory.getOrPut(key) {
        prefs?.getString(key, null)?.split(',')?.mapNotNull { it.toIntOrNull() }?.toMutableList() ?: mutableListOf()
    }

    /** بيرجع رقم من 0 لـ size-1 ما طلع بآخر (size - 1) مرات، أو بآخر memoryOf مرات إذا محدد */
    fun index(key: String, size: Int, memoryOf: Int = size - 1): Int {
        if (size <= 1) return 0
        synchronized(lock) {
            val last = recent(key)
            val keep = memoryOf.coerceIn(1, size - 1)
            val avoid = last.takeLast(keep).toSet()
            val choices = (0 until size).filter { it !in avoid }.ifEmpty { (0 until size).filter { it != last.lastOrNull() } }
            val pick = choices.random()
            last += pick
            while (last.size > keep) last.removeAt(0)
            prefs?.edit()?.putString(key, last.joinToString(","))?.apply()
            return pick
        }
    }

    fun <T> pick(key: String, options: List<T>, memoryOf: Int = options.size - 1): T = options[index(key, options.size, memoryOf)]

    // ---- متى آخر مرة صار شي (منشان ما نعيد نفس الإشعار أو نفس التحية) ----

    fun lastAt(key: String): Long = prefs?.getLong("at_$key", 0L) ?: 0L
    fun markAt(key: String, at: Long = System.currentTimeMillis()) { prefs?.edit()?.putLong("at_$key", at)?.apply() }
    fun lastText(key: String): String = prefs?.getString("tx_$key", "").orEmpty()
    fun markText(key: String, text: String) { prefs?.edit()?.putString("tx_$key", text)?.apply() }
}
