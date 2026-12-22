package com.nazzemli.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class RecurrenceTest {
    private fun at(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 0) =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    @Test fun roundTrip() {
        for (s in listOf("DAILY", "WEEKLY:SU,TH", "MONTHLY:15", "YEARLY:03-21")) assertEquals(s, Recurrence.parse(s)!!.encode())
        assertNull(Recurrence.parse("WEEKLY:")); assertNull(Recurrence.parse("MONTHLY:40")); assertNull(Recurrence.parse("nope"))
    }

    @Test fun daily() {
        // موعد اليوم الساعة 9، خلصت الساعة 10: الجاية بكرا 9
        assertEquals(at(2026, 12, 23), Recurrence.Daily.next(at(2026, 12, 22), at(2026, 12, 22, 10)))
        // موعد قديم من أسبوع: الجاية بعد هلّق مو بعد الموعد القديم
        assertEquals(at(2026, 12, 23), Recurrence.Daily.next(at(2026, 12, 15), at(2026, 12, 22, 10)))
    }

    @Test fun weekly() {
        // 22/12/2026 ثلاثاء. كل أحد وخميس: الجاية الخميس 24
        val r = Recurrence.parse("WEEKLY:SU,TH")!!
        assertEquals(at(2026, 12, 24, 14), r.next(at(2026, 12, 22, 14), at(2026, 12, 22, 15)))
        assertEquals(at(2026, 12, 27, 14), r.next(at(2026, 12, 24, 14), at(2026, 12, 24, 15)))
    }

    @Test fun monthlyClampsShortMonths() {
        val r = Recurrence.Monthly(31)
        assertEquals(at(2027, 2, 28), r.next(at(2027, 1, 31), at(2027, 1, 31, 10)))
    }

    @Test fun yearly() {
        val r = Recurrence.Yearly(3, 21)
        assertEquals(at(2027, 3, 21), r.next(at(2026, 3, 21), at(2026, 12, 22)))
    }

    @Test fun labels() {
        assertEquals("كل أحد وخميس", Recurrence.parse("WEEKLY:SU,TH")!!.label())
        assertEquals("أيام العمل", Recurrence.parse("WEEKLY:SU,MO,TU,WE,TH")!!.label())
    }
}

class RecurrenceDetectTest {
    private fun rule(t: String) = Recurrence.detect(t)?.rule?.encode()

    @Test fun arabicAndEnglishPhrases() {
        org.junit.Assert.assertEquals("DAILY", rule("اشرب مي كل يوم الساعة 9"))
        org.junit.Assert.assertEquals("DAILY", rule("راجع الإيميل يومياً"))
        org.junit.Assert.assertEquals("WEEKLY:TH", rule("اجتماع الفريق كل خميس"))
        org.junit.Assert.assertEquals("WEEKLY:TH", rule("اجتماع الفريق كل يوم الخميس"))
        org.junit.Assert.assertEquals("WEEKLY:SU,WE", rule("رياضة كل أحد وأربعاء"))
        org.junit.Assert.assertEquals("WEEKLY:SU,MO,TU,WE,TH", rule("تقرير أيام الدوام"))
        org.junit.Assert.assertTrue(rule("دفع الإيجار كل شهر")!!.startsWith("MONTHLY:"))
        org.junit.Assert.assertTrue(rule("تجديد الدومين كل سنة")!!.startsWith("YEARLY:"))
        org.junit.Assert.assertEquals("DAILY", rule("Water the plants every day"))
        org.junit.Assert.assertEquals("WEEKLY:MO,FR", rule("Gym every Monday and Friday"))
        org.junit.Assert.assertNull(rule("اتصل بسامر بكرا"))
        org.junit.Assert.assertNull(rule("كل الملفات جاهزة"))
    }

    @Test fun phraseIsRemovedFromTitle() {
        val f = Recurrence.detect("اجتماع الفريق كل خميس")!!
        org.junit.Assert.assertEquals("اجتماع الفريق", Recurrence.stripPhrase("اجتماع الفريق كل خميس", f.phrase))
    }

    @Test fun firstOccurrence() {
        val c = java.util.Calendar.getInstance().apply { set(2026, 11, 22, 8, 0, 0); set(java.util.Calendar.MILLISECOND, 0) } // الثلاثاء 8 صباحاً
        val now = c.timeInMillis
        val today9 = now + 3_600_000
        org.junit.Assert.assertEquals(today9, Recurrence.Daily.first(now))
        org.junit.Assert.assertEquals(today9, Recurrence.Weekly(setOf(3)).first(now))
        val thu = Recurrence.Weekly(setOf(5)).first(now)
        org.junit.Assert.assertEquals(today9 + 2 * 86_400_000L, thu)
        org.junit.Assert.assertEquals(today9 + 86_400_000L, Recurrence.Daily.first(now + 2 * 3_600_000))
    }
}
