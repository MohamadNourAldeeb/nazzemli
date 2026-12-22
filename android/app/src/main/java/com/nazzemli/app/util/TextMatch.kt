package com.nazzemli.app.util

/**
 * بحث عربي متسامح: بيتجاهل التشكيل والتطويل، وبيعامل أ إ آ ا متل بعض، وة/ه، وى/ي.
 * وبيرجع أماكن التطابق بالنص الأصلي لنلوّنها.
 */
object TextMatch {
    private fun fold(c: Char): Char? = when (c) {
        in '\u064B'..'\u065F', '\u0670', '\u0640' -> null // تشكيل وتطويل
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ة' -> 'ه'
        'ى' -> 'ي'
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        else -> c.lowercaseChar()
    }

    /** النص المطبّع، ومع كل حرف مكانه بالأصل */
    private fun normalize(s: String): Pair<String, IntArray> {
        val sb = StringBuilder(); val map = ArrayList<Int>(s.length)
        s.forEachIndexed { i, c -> fold(c)?.let { sb.append(it); map.add(i) } }
        return sb.toString() to map.toIntArray()
    }

    fun norm(s: String) = normalize(s).first

    fun contains(text: String, query: String): Boolean {
        val q = norm(query.trim()); if (q.isEmpty()) return false
        return norm(text).contains(q)
    }

    /** أماكن كل تطابق بالنص الأصلي */
    fun ranges(text: String, query: String): List<IntRange> {
        val q = norm(query.trim()); if (q.isEmpty()) return emptyList()
        val (n, map) = normalize(text)
        val out = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val i = n.indexOf(q, from); if (i < 0) break
            out += map[i]..map[i + q.length - 1]
            from = i + q.length
        }
        return out
    }
}
