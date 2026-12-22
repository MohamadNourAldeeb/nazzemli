package com.nazzemli.desktop.ui

import com.nazzemli.desktop.data.ItemStatus
import com.nazzemli.desktop.data.ItemType
import com.nazzemli.desktop.data.Priority
import com.nazzemli.desktop.data.Profession

/** All user-facing text. Arabic is formal (فصحى); English is the alternative chosen in settings. */
object S {
    @Volatile var cur: Strings = Ar
    val isAr get() = cur === Ar
    fun set(lang: String) { cur = if (lang == "en") En else Ar }
}

abstract class Strings {
    abstract val appName: String
    abstract val today: String; abstract val tomorrow: String; abstract val yesterday: String
    abstract val justNow: String
    abstract fun daysAgo(n: Int): String
    abstract fun minutesAgo(n: Int): String
    abstract fun duration(minutes: Int): String
    abstract fun inDuration(minutes: Int): String

    // activity log
    abstract val logCreated: String; abstract val logDone: String; abstract val logCancelled: String
    abstract fun logStatus(s: String): String
    abstract fun logAssigned(name: String): String
    abstract val logUnassigned: String; abstract val logMoved: String; abstract val logToInbox: String
    abstract fun logDeadline(t: String): String
    abstract val logDeadlineRemoved: String
    abstract fun logSnoozed(d: String): String
    abstract val logImage: String; abstract val logVideo: String

    abstract fun status(s: ItemStatus): String
    abstract fun type(t: ItemType): String
    abstract fun priority(p: Priority): String
    abstract fun profession(p: Profession, female: Boolean): String
    abstract fun title(p: Profession, female: Boolean): String
}

object Ar : Strings() {
    override val appName = "نظّملي"
    override val today = "اليوم"; override val tomorrow = "غداً"; override val yesterday = "أمس"
    override val justNow = "الآن"
    override fun daysAgo(n: Int) = if (n == 2) "منذ يومين" else "منذ $n أيام"
    override fun minutesAgo(n: Int) = "منذ $n دقيقة"
    override fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes دقيقة"
        minutes == 60 -> "ساعة"
        minutes == 120 -> "ساعتين"
        minutes < 1440 && minutes % 60 == 0 -> "${minutes / 60} ساعات"
        minutes == 1440 -> "يوم"
        minutes == 2880 -> "يومين"
        minutes == 10080 -> "أسبوع"
        minutes % 1440 == 0 -> "${minutes / 1440} أيام"
        minutes < 1440 -> "${minutes / 60} ساعة و${minutes % 60} دقيقة"
        else -> "${minutes / 1440} يوم"
    }
    override fun inDuration(minutes: Int) = if (minutes < 1) "الآن" else "بعد ${duration(minutes)}"

    override val logCreated = "أُنشئت"; override val logDone = "أُنجزت، الحمد لله"; override val logCancelled = "أُلغيت"
    override fun logStatus(s: String) = "أصبحت $s"
    override fun logAssigned(name: String) = "أُسندت إلى $name"
    override val logUnassigned = "أُزيل الإسناد"; override val logMoved = "نُقلت إلى مشروع"; override val logToInbox = "أُعيدت إلى الوارد"
    override fun logDeadline(t: String) = "أصبح الموعد $t"
    override val logDeadlineRemoved = "أُزيل الموعد"
    override fun logSnoozed(d: String) = "أُجّلت $d"
    override val logImage = "أُضيفت صورة"; override val logVideo = "أُضيف فيديو"

    override fun status(s: ItemStatus) = when (s) { ItemStatus.NEW -> "جديدة"; ItemStatus.IN_PROGRESS -> "قيد التنفيذ"; ItemStatus.DONE -> "مُنجزة"; ItemStatus.CANCELLED -> "ملغاة" }
    override fun type(t: ItemType) = when (t) { ItemType.IDEA -> "فكرة"; ItemType.TASK -> "مهمة"; ItemType.BUG -> "خطأ"; ItemType.FOLLOW_UP -> "متابعة" }
    override fun priority(p: Priority) = when (p) { Priority.NORMAL -> "عادية"; Priority.HIGH -> "عالية"; Priority.URGENT -> "عاجلة" }
    override fun profession(p: Profession, female: Boolean) = when (p) {
        Profession.ENGINEER -> if (female) "مهندسة" else "مهندس"; Profession.DOCTOR -> if (female) "طبيبة" else "طبيب"
        Profession.TEACHER -> if (female) "معلّمة" else "معلّم"; Profession.LAWYER -> if (female) "محامية" else "محامٍ"
        Profession.MANAGER -> if (female) "مديرة" else "مدير"; Profession.DEVELOPER -> if (female) "مطوّرة" else "مطوّر"
        Profession.DESIGNER -> if (female) "مصمّمة" else "مصمّم"; Profession.WORKER -> if (female) "حِرَفية" else "حِرَفي"
        Profession.OTHER -> "غير ذلك"
    }
    override fun title(p: Profession, female: Boolean) = when (p) {
        Profession.ENGINEER, Profession.DEVELOPER -> if (female) "المهندسة" else "المهندس"
        Profession.DOCTOR -> if (female) "الدكتورة" else "الدكتور"
        Profession.TEACHER, Profession.LAWYER, Profession.MANAGER -> if (female) "الأستاذة" else "الأستاذ"
        Profession.DESIGNER -> if (female) "المبدعة" else "المبدع"
        Profession.WORKER -> if (female) "المعلّمة" else "المعلّم"
        Profession.OTHER -> ""
    }
}

object En : Strings() {
    override val appName = "Nazzemli"
    override val today = "Today"; override val tomorrow = "Tomorrow"; override val yesterday = "Yesterday"
    override val justNow = "Just now"
    override fun daysAgo(n: Int) = "$n days ago"
    override fun minutesAgo(n: Int) = "$n min ago"
    override fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 1440 == 0 -> (minutes / 1440).let { if (it == 1) "1 day" else if (it == 7) "1 week" else "$it days" }
        minutes % 60 == 0 -> (minutes / 60).let { if (it == 1) "1 hour" else "$it hours" }
        minutes < 1440 -> "${minutes / 60} h ${minutes % 60} min"
        else -> "${minutes / 1440} days"
    }
    override fun inDuration(minutes: Int) = if (minutes < 1) "now" else "in ${duration(minutes)}"

    override val logCreated = "Created"; override val logDone = "Done, alhamdulillah"; override val logCancelled = "Cancelled"
    override fun logStatus(s: String) = "Marked $s"
    override fun logAssigned(name: String) = "Assigned to $name"
    override val logUnassigned = "Unassigned"; override val logMoved = "Moved to a project"; override val logToInbox = "Moved back to Inbox"
    override fun logDeadline(t: String) = "Due $t"
    override val logDeadlineRemoved = "Due date removed"
    override fun logSnoozed(d: String) = "Snoozed $d"
    override val logImage = "Image added"; override val logVideo = "Video added"

    override fun status(s: ItemStatus) = when (s) { ItemStatus.NEW -> "new"; ItemStatus.IN_PROGRESS -> "in progress"; ItemStatus.DONE -> "done"; ItemStatus.CANCELLED -> "cancelled" }
    override fun type(t: ItemType) = when (t) { ItemType.IDEA -> "Idea"; ItemType.TASK -> "Task"; ItemType.BUG -> "Bug"; ItemType.FOLLOW_UP -> "Follow-up" }
    override fun priority(p: Priority) = when (p) { Priority.NORMAL -> "Normal"; Priority.HIGH -> "High"; Priority.URGENT -> "Urgent" }
    override fun profession(p: Profession, female: Boolean) = when (p) {
        Profession.ENGINEER -> "Engineer"; Profession.DOCTOR -> "Doctor"; Profession.TEACHER -> "Teacher"; Profession.LAWYER -> "Lawyer"
        Profession.MANAGER -> "Manager"; Profession.DEVELOPER -> "Developer"; Profession.DESIGNER -> "Designer"; Profession.WORKER -> "Craftsperson"; Profession.OTHER -> "Other"
    }
    override fun title(p: Profession, female: Boolean) = when (p) { Profession.ENGINEER, Profession.DEVELOPER -> "Eng."; Profession.DOCTOR -> "Dr."; else -> "" }
}
