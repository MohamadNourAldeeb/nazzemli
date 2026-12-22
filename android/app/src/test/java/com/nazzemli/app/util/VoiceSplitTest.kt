package com.nazzemli.app.util

import com.nazzemli.app.data.ItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class VoiceSplitTest {
    private val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 22, 9, 40, 0) }.timeInMillis

    @Test fun splitsLongTalkOnJoiners() {
        val t = "لازم كلّم رامي عن الكوبون بكرا الساعة 9، وكمان خلّص التقرير قبل 12:30. وبعدين الفاتورة تبع المتجر يوم الخميس"
        val d = VoiceSplit.splitLocal(t, listOf("المتجر"), listOf("رامي"), now)
        assertEquals(d.joinToString { it.title }, 3, d.size)
        assertNotNull(d[0].deadline)
        assertFalse(d[1].afterPrevious)
        assertTrue("وبعدين means after the previous", d[2].afterPrevious)
    }

    @Test fun singleRequestStaysOne() {
        val d = VoiceSplit.splitLocal("فكرة: إشعار لما يوصل الطلب للزبون", emptyList(), emptyList(), now)
        assertEquals(1, d.size)
        assertEquals(ItemType.IDEA, d[0].type)
    }
}
