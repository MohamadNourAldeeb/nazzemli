package com.nazzemli.app.widget

import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.util.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayWidgetModelTest {
    private val now = 1_797_920_000_000L
    private fun f(i: Item) = ItemFull(i, null, null)

    @Test fun overdueFirstThenToday_doneCounted() {
        val all = listOf(
            f(Item("a", "اليوم مساءً", deadlineAt = Format.startOfDay(now) + 20 * Format.HOUR)),
            f(Item("b", "متأخرة", deadlineAt = now - 2 * Format.DAY)),
            f(Item("c", "بكرا", deadlineAt = now + Format.DAY + Format.HOUR * 2)),
            f(Item("d", "منجزة اليوم", status = ItemStatus.DONE, completedAt = now - Format.HOUR)),
            f(Item("e", "بلا موعد")),
        )
        val m = TodayWidget.model(all, now, english = false)
        assertEquals(listOf("b", "a"), m.rows.map { it.id })
        assertTrue(m.rows[0].overdue)
        assertEquals(1, m.doneToday); assertEquals(3, m.totalToday); assertEquals(0, m.more)
    }
}
