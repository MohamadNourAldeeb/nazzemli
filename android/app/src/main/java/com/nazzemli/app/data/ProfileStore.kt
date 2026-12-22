package com.nazzemli.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "profile")

private val en get() = com.nazzemli.app.util.Messages.english

/** المهنة واللقب بالفصحى ("المهندس") وبالإنجليزية ("Eng.") */
enum class Profession(
    private val arLabel: String, private val arFemale: String, private val arTitle: String, private val arFemaleTitle: String,
    private val enLabel: String, private val enTitle: String,
) {
    ENGINEER("مهندس", "مهندسة", "المهندس", "المهندسة", "Engineer", "Eng."),
    DOCTOR("دكتور", "دكتورة", "الدكتور", "الدكتورة", "Doctor", "Dr."),
    TEACHER("أستاذ", "أستاذة", "الأستاذ", "الأستاذة", "Teacher", ""),
    LAWYER("محامي", "محامية", "الأستاذ", "الأستاذة", "Lawyer", ""),
    MANAGER("مدير", "مديرة", "الأستاذ", "الأستاذة", "Manager", ""),
    DEVELOPER("مطوّر", "مطوّرة", "المهندس", "المهندسة", "Developer", "Eng."),
    DESIGNER("مصمم", "مصممة", "المبدع", "المبدعة", "Designer", ""),
    WORKER("عامل", "عاملة", "المعلّم", "المعلّمة", "Craftsman", ""),
    OTHER("غير ذلك", "غير ذلك", "", "", "Other", ""),
    ;

    val label: String get() = if (en) enLabel else arLabel
    /** اسم المهنة بصيغة المؤنث لشاشة التعارف */
    val femaleLabel: String get() = if (en) enLabel else arFemale
    val title: String get() = if (en) enTitle else arTitle
    val femaleTitle: String get() = if (en) enTitle else arFemaleTitle
}

/** كيف نخاطبك: بصيغة المذكر أو المؤنث */
enum class Gender(private val ar: String, private val enLabel: String) {
    MALE("شاب", "Man"), FEMALE("فتاة", "Woman");
    val label: String get() = if (en) enLabel else ar
}

/** الكود الخاص اللي بيفتح نسخة تالا */
const val TALA_CODE = "tala"

data class Profile(
    val name: String = "",
    val profession: Profession = Profession.OTHER,
    val onboarded: Boolean = false,
    val morningEnabled: Boolean = true,
    val morningHour: Int = 8,
    val nudgesEnabled: Boolean = true,
    val naturalVoice: Boolean = true,
    val gender: Gender = Gender.MALE,
    /** لون التطبيق: false = دهبي (الأساسي)، true = وردي */
    val rose: Boolean = false,
    val specialCode: String = "",
    /** لغة التطبيق: "ar" (فصحى) أو "en". بالإنكليزي ما في قراءة صوتية */
    val language: String = "ar",
) {
    val english: Boolean get() = language == "en"

    /** نسخة تالا: بتنفتح إذا انكتب الكود tala بالإعدادات */
    val isTala: Boolean get() = specialCode.trim().equals(TALA_CODE, ignoreCase = true)

    /** منحكي بصيغة المؤنث إذا اختارت "صبية" أو إذا نسخة تالا */
    val female: Boolean get() = gender == Gender.FEMALE || isTala

    /** اللقب حسب الجنس: "باش مهندس" أو "باش مهندسة" */
    val title: String get() = if (female) profession.femaleTitle else profession.title

    /** "باش مهندس محمد" أو "محمد" إذا ما في لقب */
    val fullTitle: String
        get() {
            if (isTala) return if (en) "Tala" else "تالا"
            val n = name.ifBlank { if (en) "friend" else if (female) "صديقتي" else "صديقي" }
            return if (title.isBlank()) n else "$title $n"
        }

    /** اللقب لحاله للرسائل القصيرة: "باش مهندس" أو الاسم */
    val shortTitle: String
        get() = if (isTala) (if (en) "Tala" else "تالا") else title.ifBlank { name.ifBlank { if (en) "friend" else if (female) "صديقتي" else "صديقي" } }
}

class ProfileStore(private val context: Context) {
    private object K {
        val name = stringPreferencesKey("name")
        val profession = stringPreferencesKey("profession")
        val onboarded = booleanPreferencesKey("onboarded")
        val morningEnabled = booleanPreferencesKey("morning_enabled")
        val morningHour = intPreferencesKey("morning_hour")
        val nudges = booleanPreferencesKey("nudges_enabled")
        val naturalVoice = booleanPreferencesKey("natural_voice")
        val groqKey = stringPreferencesKey("groq_key")
        val gender = stringPreferencesKey("gender")
        val theme = stringPreferencesKey("theme")
        val specialCode = stringPreferencesKey("special_code")
        val language = stringPreferencesKey("language")
    }

    suspend fun setRose(on: Boolean) {
        context.dataStore.edit { it[K.theme] = if (on) "rose" else "gold" }
    }

    /** تغيير اللغة: بيحدّث أسماء قنوات الإشعارات كمان (شاشة الإعداد عند خيط التصميم) */
    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[K.language] = if (language == "en") "en" else "ar" }
        com.nazzemli.app.util.Messages.english = language == "en"
        com.nazzemli.app.reminders.Notifier.createChannels(context)
    }

    suspend fun setGender(g: Gender) {
        context.dataStore.edit { it[K.gender] = g.name }
    }

    suspend fun setSpecialCode(code: String) {
        context.dataStore.edit { if (code.isBlank()) it.remove(K.specialCode) else it[K.specialCode] = code.trim() }
    }

    /** مفتاح Groq للمساعد. بينحفظ عالموبايل بس، وما بيدخل بالنسخة الاحتياطية */
    val groqKey: Flow<String> = context.dataStore.data.map { it[K.groqKey].orEmpty() }

    suspend fun setGroqKey(key: String) {
        context.dataStore.edit { if (key.isBlank()) it.remove(K.groqKey) else it[K.groqKey] = key.trim() }
    }

    val profile: Flow<Profile> = context.dataStore.data.map { p ->
        Profile(
            name = p[K.name] ?: "",
            profession = p[K.profession]?.let { runCatching { Profession.valueOf(it) }.getOrNull() } ?: Profession.OTHER,
            onboarded = p[K.onboarded] ?: false,
            morningEnabled = p[K.morningEnabled] ?: true,
            morningHour = p[K.morningHour] ?: 8,
            nudgesEnabled = p[K.nudges] ?: true,
            naturalVoice = p[K.naturalVoice] ?: true,
            gender = p[K.gender]?.let { runCatching { Gender.valueOf(it) }.getOrNull() } ?: Gender.MALE,
            rose = p[K.theme] == "rose",
            specialCode = p[K.specialCode].orEmpty(),
            language = if (p[K.language] == "en") "en" else "ar",
        ).also {
            com.nazzemli.app.util.Messages.english = it.english
            com.nazzemli.app.util.Messages.female = it.female
            com.nazzemli.app.util.Messages.tala = it.isTala
            com.nazzemli.app.ui.theme.C.rose = it.rose
        }
    }

    suspend fun current(): Profile = profile.first()

    suspend fun save(name: String, profession: Profession) {
        context.dataStore.edit {
            it[K.name] = name.trim()
            it[K.profession] = profession.name
            it[K.onboarded] = true
        }
    }

    suspend fun setNaturalVoice(enabled: Boolean) {
        context.dataStore.edit { it[K.naturalVoice] = enabled }
    }

    suspend fun setNudges(enabled: Boolean) {
        context.dataStore.edit { it[K.nudges] = enabled }
    }

    suspend fun setMorning(enabled: Boolean, hour: Int) {
        context.dataStore.edit {
            it[K.morningEnabled] = enabled
            it[K.morningHour] = hour
        }
    }
}
