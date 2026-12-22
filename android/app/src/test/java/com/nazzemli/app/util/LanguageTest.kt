package com.nazzemli.app.util

import com.nazzemli.app.data.Gender
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Priority
import com.nazzemli.app.data.Profession
import com.nazzemli.app.data.Profile
import com.nazzemli.app.ui.theme.L
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** الواجهة بالفصحى أو بالإنجليزية حسب الإعداد، وتتبدّل فوراً دون إعادة تشغيل التطبيق */
class LanguageTest {
    @After fun reset() { Messages.english = false; Messages.female = false }

    private fun at(h: Int, m: Int, plusDays: Int = 0): Long = Calendar.getInstance(TimeZone.getDefault()).apply {
        add(Calendar.DAY_OF_YEAR, plusDays); set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0)
    }.timeInMillis

    @Test fun labelsFollowTheSetting() {
        Messages.english = false
        assertEquals("مهمة", ItemType.TASK.label)
        assertEquals("عاجلة", Priority.URGENT.label)
        assertEquals("غداً 5:00 م", Format.relative(at(17, 0, 1)))
        assertEquals("ساعتان", Format.duration(120))
        assertEquals("حفظ", L("حفظ", "Save"))
        Messages.english = true
        assertEquals("Task", ItemType.TASK.label)
        assertEquals("Urgent", Priority.URGENT.label)
        assertEquals("Tomorrow 5:00 PM", Format.relative(at(17, 0, 1)))
        assertEquals("2 hours", Format.duration(120))
        assertEquals("Save", L("حفظ", "Save"))
    }

    @Test fun greetingUsesFormalTitles() {
        val eng = Profile(name = "محمد", profession = Profession.ENGINEER)
        assertEquals("المهندس محمد", eng.fullTitle)
        assertEquals("صباح الخير أيها المهندس", Messages.greeting(9, eng.title))
        Messages.female = true
        val f = Profile(name = "سارة", profession = Profession.ENGINEER, gender = Gender.FEMALE)
        assertEquals("مساء الخير أيتها المهندسة", Messages.greeting(20, f.title))
        Messages.female = false
        assertEquals("صباح الخير", Messages.greeting(9, Profile(profession = Profession.OTHER).title))
        Messages.english = true
        assertEquals("Good morning", Messages.greeting(9, eng.title))
        assertEquals("Eng. محمد", eng.fullTitle)
    }

    @Test fun oldSourcesAreShownInTheChosenLanguage() {
        assertEquals("مشاركة من تطبيق آخر", Format.source("مشاركة من تطبيق تاني"))
        Messages.english = true
        assertEquals("Quick capture", Format.source("كتابة سريعة"))
        assertEquals("Shared by سامر", Format.source("مشاركة من سامر"))
        assertTrue(Format.fullDate(at(9, 0)).contains(","))
    }
}
