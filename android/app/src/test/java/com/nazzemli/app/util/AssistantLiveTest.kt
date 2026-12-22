package com.nazzemli.app.util

import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Profile
import com.nazzemli.app.data.Project
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Calendar

class AssistantLiveTest {
    private val now = Calendar.getInstance().apply { set(2026, 10, 25, 12, 5, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    private fun at(d: Int, h: Int) = Calendar.getInstance().apply { set(2026, 10, d, h, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    private val projects = listOf(Project("p1", "المعرض", 0), Project("p2", "تطبيق نظّملي", 0), Project("p3", "العيادة", 0), Project("p4", "البيت", 0))
    private val people = listOf(Person("u1", "أحمد", color = 0), Person("u2", "سامر", color = 0), Person("u3", "رنا", color = 0), Person("u4", "أبو خالد", color = 0))
    private val items = listOf(
        ItemFull(Item("i12", "تجهيز العرض", projectId = "p1", assigneeId = "u1", deadlineAt = at(26, 15)), projects[0], people[0]),
        ItemFull(Item("i15", "دفع فاتورة الكهربا", projectId = "p4", deadlineAt = at(24, 10)), projects[3], null),
        ItemFull(Item("i18", "مراجعة تصميم الشاشة الرئيسية", projectId = "p2", assigneeId = "u3"), projects[1], people[2]),
        ItemFull(Item("i21", "اجتماع مع أبو خالد", projectId = "p3", deadlineAt = at(27, 11)), projects[2], null),
    )

    @Test fun parsesJson() {
        Assistant.refs = listOf("i12", "i15")
        val r = Assistant.parse("""{"reply":"تمام","actions":[{"op":"create","title":"وليـد","type":"bug","priority":"urgent","deadline":"2026-11-26T16:00","alerts":[60],"project":{"name":"المعرض","is_new":false},"assignee":null,"notes":null},{"op":"complete","task_id":2},{"op":"weird"}],"question":null}""", now)
        assertEquals(2, r.actions.size)
        val c = r.actions[0] as Assistant.Action.Create
        assertEquals("وليد", c.title)
        assertEquals(at(26, 16), c.deadline)
        assertEquals(listOf(60), c.alerts)
        assertEquals(null, c.assignee)
        assertEquals(null, r.question)
        assertEquals("i15", (r.actions[1] as Assistant.Action.Complete).taskId)
    }

    @Test fun contextHasDays() {
        val ctx = Assistant.context(Profile(name = "جورج"), items, projects, people, now)
        assertTrue(ctx.contains("بكرا الخميس 2026-11-26"))
        assertTrue(ctx.contains("#1 دفع فاتورة الكهربا"))
        assertEquals("i15", Assistant.refs[0])
        assertTrue(ctx.contains("(متأخرة)"))
    }

    @Test fun live() = runBlocking {
        val key = System.getenv("GROQ_KEY").orEmpty()
        assumeTrue(key.isNotBlank())
        val sentences = listOf(
            "معلم ظبط بمشروع الليبان كول موضوع انو الاشعارات ما تشتغل فوار . ابو شريك ليك بكرا عنا روحة عاجامعة ضروري . بكرا روح عالبنك اسحب 200 الف ضروري بالفورم ايزي اعمل الاشتراك بعد التحقق من الايميل",
            "اعملي مهمة تجهيز البروشورات للمعرض وسندها لسامر بدي ياها الخميس العصر وذكرني قبل بساعة",
            "أجل اجتماع أبو خالد للأحد الساعة ١٢ وخلصت فاتورة الكهربا",
            "شو عند أحمد؟",
        )
        for (s in sentences.filterIndexed { i, _ -> i == 0 }) {
            Thread.sleep(14_000)
            val r = Assistant.ask(key, s, emptyList(), Profile(name = "جورج"), items, projects, people, now)
            println("\n>> $s\n   ${r.text} | q=${r.question}")
            r.actions.forEach { a ->
                println("   " + when (a) {
                    is Assistant.Action.Create -> "create ${a.title} [${a.type}/${a.priority}] dl=${a.deadline?.let { Format.relative(it, now) }} alerts=${a.alerts} proj=${a.project} who=${a.assignee} notes=${a.notes}"
                    else -> a.toString().let { t -> a.javaClass.simpleName + " " + t.substringAfter("(") }
                })
            }
        }
    }
}
