package com.nazzemli.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerTest {
    private val tz = TimeZone.getTimeZone("Asia/Damascus")
    private fun hm(ms: Long): Int { val c = Calendar.getInstance(tz).apply { timeInMillis = ms }; return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE) }
    private fun day(y: Int, m: Int, d: Int) = Calendar.getInstance(tz).apply { set(y, m, d, 10, 0) }.timeInMillis

    /**
     * دمشق بتوقيت +3 الدائم (منذ 2022): الزوال بكانون الأول قرابة 12:33 والغروب قرابة 17:30،
     * وبحزيران الظهر قرابة 12:38 والمغرب قرابة 19:50 (نهار 14 ساعة و25 دقيقة).
     */
    @Test fun damascusMatchesSolarFacts() {
        val dec = Prayer.times(day(2026, Calendar.DECEMBER, 22))
        assertNear(12 * 60 + 34, hm(dec[Prayer.Name.DHUHR]!!))
        assertNear(17 * 60 + 31, hm(dec[Prayer.Name.MAGHRIB]!!))
        val jun = Prayer.times(day(2026, Calendar.JUNE, 21))
        assertNear(12 * 60 + 38, hm(jun[Prayer.Name.DHUHR]!!))
        assertNear(19 * 60 + 50, hm(jun[Prayer.Name.MAGHRIB]!!))
    }

    @Test fun orderAndCurrent() {
        val t = Prayer.times(day(2026, Calendar.DECEMBER, 22)).values.toList()
        assertEquals(t.sorted(), t)
        val afterAsr = Prayer.times(day(2026, Calendar.DECEMBER, 22))[Prayer.Name.ASR]!! + 60_000
        assertEquals(Prayer.Name.ASR, Prayer.current(afterAsr))
    }

    private fun assertNear(exp: Int, got: Int) = assertTrue("expected ${exp / 60}:${exp % 60} got ${got / 60}:${got % 60}", kotlin.math.abs(exp - got) <= 4)
}
