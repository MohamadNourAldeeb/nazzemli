package com.nazzemli.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextMatchTest {
    @Test fun ignoresHamzaAndTashkeel() {
        assertTrue(TextMatch.contains("زر الدفع ما بيشتغل على أندرويد", "اندرويد"))
        assertTrue(TextMatch.contains("مراجعةُ الشاشة", "مراجعه"))
        assertTrue(TextMatch.contains("Login Screen", "login"))
        assertFalse(TextMatch.contains("طابعة", "دفع"))
    }

    @Test fun rangesPointAtOriginalText() {
        val t = "زر الدّفع ورابط الدفع"
        val r = TextMatch.ranges(t, "دفع")
        assertEquals(2, r.size)
        assertEquals("دّفع", t.substring(r[0]))
        assertEquals("دفع", t.substring(r[1]))
    }
}
