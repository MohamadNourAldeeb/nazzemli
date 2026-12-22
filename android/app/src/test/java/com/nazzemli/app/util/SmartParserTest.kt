package com.nazzemli.app.util

import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class SmartParserTest {
    private val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Damascus")).apply {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Damascus"))
        set(2026, Calendar.NOVEMBER, 24, 16, 50, 0); set(Calendar.MILLISECOND, 0) // الثلاثاء
    }.timeInMillis
    private val fmt = SimpleDateFormat("EEE dd/MM HH:mm", Locale.US)
    private val projects = listOf("المتجر", "تطبيق المطعم", "الموقع")
    private val people = listOf("سامر", "أحمد خليل", "رنا")

    @Test fun samples() {
        val inputs = listOf(
            "ذكرني بكرا الساعة خمسة المسا اتصل بسامر بخصوص الفاتورة ضروري",
            "عندي فكرة لمشروع المتجر نعمل خصم للطلاب",
            "في مشكلة بزر الدفع ما عم يشتغل لازم تنحل قبل الخميس الجاي",
            "بعد ساعتين ذكرني اطفي الغسالة",
            "اجتماع مع العميل يوم الخميس الساعة 3 ونص بالمكتب ونبهني قبل بساعة",
            "سجلي مهمة جديدة ارسل العرض لأحمد خليل يوم الأحد الصبح كتير مهم",
            "اشتري خبز وحليب",
            "تابع مع رنا موضوع التصميم الأسبوع الجاي",
            "ذكرني ب 15 كانون الأول ادفع الإيجار",
            "خلص التقارير اليوم بالليل مو مستعجل",
            "عالساعة تسعة الصبح عندي موعد دكتور",
            "بعد بكرا عالعصر روح عالبنك",
            "تطبيق المطعم صفحة المنيو بطيئة كتير بغ عاجل",
            "ذكرني بالاجتماع الساعة 8",
            "ملاحظة الألوان بالواجهة لازم تكون أهدى",
            "الساعة اربعة الا ربع اتصل بالمورد",
            "بعد نص ساعة ذكرني بالدوا",
            "هالجمعة نزل النسخة الجديدة عالموقع",
        )
        for (s in inputs) {
            val r = SmartParser.parse(s, projects, people, now)
            println("« $s »\n   -> title=[${r.title}] kind=${r.kind} prio=${r.priority} deadline=${r.deadline?.let { fmt.format(it) }} alerts=${r.alerts.map { if (it is SmartParser.Alert.Before) "قبل ${it.minutes}د" else "بالوقت" }} project=${r.projectName}${if (r.projectIsNew) "(جديد)" else ""} person=${r.personName}\n   quick=[${r.toQuickText()}]")
        }
    }

    private fun at(day: Int, h: Int, m: Int = 0) = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, day, h, m, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private fun p(s: String) = SmartParser.parse(s, projects, people, now)

    @Test fun checks() {
        fun eq(a: Any?, b: Any?, msg: String) = org.junit.Assert.assertEquals(msg, b, a)
        p("ذكرني بكرا الساعة خمسة المسا اتصل بسامر بخصوص الفاتورة ضروري").let {
            eq(it.title, "اتصل بسامر بخصوص الفاتورة", "title"); eq(it.deadline, at(25, 17), "dl"); eq(it.personName, "سامر", "person")
            eq(it.priority, SmartParser.Prio.HIGH, "prio")
        }
        eq(p("بعد ساعتين ذكرني اطفي الغسالة").deadline, now + 120 * 60_000L, "after 2h")
        eq(p("اجتماع يوم الخميس الساعة 3 ونص").deadline, at(26, 15, 30), "thu 3:30")
        eq(p("الساعة اربعة الا ربع اتصل بالمورد").deadline, at(25, 15, 45), "3:45 tomorrow (passed today)")
        eq(p("الساعة اربعة الا ربع اتصل بالمورد").kind, SmartParser.Kind.FOLLOW_UP, "call=follow")
        eq(p("خلص التقارير اليوم بالليل مو مستعجل").title, "خلص التقارير", "keep verb")
        eq(p("خلص التقارير اليوم بالليل مو مستعجل").priority, SmartParser.Prio.NORMAL, "neg prio")
        eq(p("ذكرني بالاجتماع الساعة 8").deadline, at(24, 20), "8 -> pm today")
        eq(p("روح عالبنك يوم السبت الصبح").deadline, at(28, 9), "sat morning")
        eq(p("ادفع الفاتورة الجمعة الجاية").deadline, at(27, 17), "next fri")
        eq(p("سلّم التقرير بعد 3 أيام").deadline, at(27, 17), "3 days")
        eq(p("مهمة: حدث صفحة الأسعار #الموقع").title.contains("حدث صفحة الأسعار"), true, "typed keeps")
        eq(p("اشتري خبز وحليب").deadline, null, "no date")
        eq(p("مكالمة مع رنا الساعة 10 الصبح بكرا").deadline, at(25, 10), "10am tomorrow")
        eq(p("بكرا").title, "بكرا", "only date keeps raw title")
    }
}
