package com.nazzemli.app.shots

import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.ItemLink
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Profession
import com.nazzemli.app.data.Profile
import com.nazzemli.app.data.Project
import com.nazzemli.app.data.StepCount
import com.nazzemli.app.ui.components.ItemExtras
import com.nazzemli.app.ui.components.waitingMap
import java.util.Calendar

/** بيانات تجريبية بتشبه اللي بالتصميم */
object Fx {
    /** الثلاثاء 22 كانون الأول 2026، 9:40 الصبح */
    val now: Long = Calendar.getInstance().apply { clear(); set(2026, 11, 22, 9, 40) }.timeInMillis
    fun at(dayOffset: Int, h: Int, m: Int = 0) = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, dayOffset); set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m) }.timeInMillis

    val profile = Profile(name = "جورج", profession = Profession.ENGINEER, onboarded = true)
    val store = Project("p1", "المتجر", 0xFFB49CF5)
    val delivery = Project("p2", "تطبيق التوصيل", 0xFFF2A65A)
    val site = Project("p3", "الموقع", 0xFF5FC7A8)
    val projects = listOf(store, delivery, site)
    val samer = Person("u1", "سامر", "مطور تطبيقات", "+963944123456", 0xFF8FB3F7, team = "فريق التطوير")
    val laila = Person("u2", "ليلى", "مصممة واجهات", null, 0xFFF2A65A, team = "فريق التصميم")
    val rami = Person("u3", "رامي", "مختبر جودة", null, 0xFF74D4C4, team = "فريق التطوير")
    val people = listOf(samer, laila, rami)

    private fun f(i: Item) = ItemFull(i, projects.firstOrNull { it.id == i.projectId }, people.firstOrNull { it.id == i.assigneeId })
    val items = listOf(
        f(Item("i1", "زر الدفع ما بيشتغل على أندرويد", type = ItemType.BUG, priority = Priority.URGENT, projectId = "p1", assigneeId = "u1", deadlineAt = at(-1, 17), createdAt = at(-2, 9))),
        f(Item("i2", "اجتماع مع العميل على التصميم", type = ItemType.FOLLOW_UP, projectId = "p2", deadlineAt = at(0, 11, 30), createdAt = at(-1, 9))),
        f(Item("i3", "مراجعة شاشة تسجيل الدخول", priority = Priority.HIGH, projectId = "p3", assigneeId = "u2", deadlineAt = at(0, 14), createdAt = at(-1, 9))),
        f(Item("i4", "ابعت تقرير الأسبوع لسامر", projectId = "p1", deadlineAt = at(0, 16), recurrence = "WEEKLY:MO,TH", createdAt = at(-1, 9))),
        f(Item("i5", "فكرة: إشعار لما يوصل الطلب للزبون", type = ItemType.IDEA, projectId = "p2", deadlineAt = at(0, 19), createdAt = at(-1, 9))),
        f(Item("i6", "تجهيز عرض الأسعار للعميل", projectId = "p2", assigneeId = "u3", deadlineAt = at(1, 10), createdAt = at(-1, 9))),
        f(Item("i7", "تسليم النسخة التجريبية للمتجر", priority = Priority.URGENT, projectId = "p1", deadlineAt = at(1, 17), createdAt = at(-1, 9))),
        f(Item("i8", "متابعة مع ليلى على الألوان", type = ItemType.FOLLOW_UP, projectId = "p3", assigneeId = "u2", deadlineAt = at(5, 12), createdAt = at(-1, 9))),
        f(Item("i9", "ربط بوابة الدفع الجديدة", status = ItemStatus.DONE, projectId = "p1", completedAt = at(0, 8), createdAt = at(-3, 9))),
        f(Item("i10", "رامي بيقول في خطأ بصفحة الدفع، لازم نشوفه", type = ItemType.BUG, createdAt = at(0, 9, 20))),
        f(Item("i11", "فكرة: نضيف وضع ليلي لتطبيق التوصيل", type = ItemType.IDEA, source = "مشاركة من محادثة", createdAt = at(0, 9, 30))),
    )
    val links = listOf(ItemLink("l1", "i1", "i7"))
    val extras = ItemExtras(mapOf("i1" to StepCount("i1", 1, 3), "i4" to StepCount("i4", 0, 2)), waitingMap(links, items))
}
