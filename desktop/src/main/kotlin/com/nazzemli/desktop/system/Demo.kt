package com.nazzemli.desktop.system

import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.util.Format

/** Sample data for screenshots: `Nazzemli --demo` on an empty data folder. */
object Demo {
    fun seed(repo: Repo) {
        if (repo.db.items().isNotEmpty()) return
        repo.saveProfile(repo.profile.value.copy(name = "جورج", onboarded = true))
        val sod = Format.startOfDay(System.currentTimeMillis())
        val h = Format.HOUR
        val design = repo.addProject("التصميم").id
        val shop = repo.addProject("المتجر").id
        val sami = repo.addPerson("سامي", "مطوّر", "0933000000").id
        val lina = repo.addPerson("لينا", "مصمّمة", null).id
        val a = repo.capture("مراجعة تقرير المبيعات الشهري", ItemType.TASK, sod - 20 * h)
        val b = repo.capture("اجتماع مع العميل على التصميم", ItemType.TASK, sod + 11 * h + 30 * Format.MINUTE, listOf(AlertSpec.Before(60)), design)
        repo.addStep(b, "تجهيز العرض"); repo.addStep(b, "إرسال الرابط للعميل"); repo.toggleStep(repo.steps(b).first())
        repo.capture("إصلاح خطأ الدفع في صفحة السلة", ItemType.BUG, sod + 14 * h, projectId = shop, assigneeId = sami)
        repo.capture("متابعة عرض السعر مع شركة النور", ItemType.FOLLOW_UP, sod + 16 * h, assigneeId = lina)
        repo.capture("فكرة: وضع ليلي لصفحة المتجر", ItemType.IDEA, projectId = shop)
        repo.capture("كتابة ملخص الأسبوع", ItemType.TASK, sod + 19 * h)
        repo.capture("تجديد اشتراك الاستضافة", ItemType.TASK, sod + 34 * h)
        val done = repo.capture("الرد على رسائل البريد", ItemType.TASK, sod + 9 * h)
        repo.setStatus(done, ItemStatus.DONE)
        repo.addBlocker(b, a)
    }
}
