package com.nazzemli.app.util

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * مواقيت الصلاة محسوبة على الجهاز بدون إنترنت (معادلات موقع الشمس المعروفة).
 * الافتراضي دمشق، والعصر على المذهب الشافعي (ظل الشيء مثله).
 */
object Prayer {
    enum class Name(val ar: String, val en: String) {
        FAJR("الفجر", "Fajr"), DHUHR("الظهر", "Dhuhr"), ASR("العصر", "Asr"), MAGHRIB("المغرب", "Maghrib"), ISHA("العشاء", "Isha")
    }

    data class City(val ar: String, val en: String, val lat: Double, val lon: Double, val tz: String)

    val DAMASCUS = City("دمشق", "Damascus", 33.5138, 36.2765, "Asia/Damascus")
    val CITIES = listOf(
        DAMASCUS,
        City("حلب", "Aleppo", 36.2021, 37.1343, "Asia/Damascus"),
        City("حمص", "Homs", 34.7324, 36.7137, "Asia/Damascus"),
        City("اللاذقية", "Latakia", 35.5317, 35.7915, "Asia/Damascus"),
        City("حماة", "Hama", 35.1318, 36.7578, "Asia/Damascus"),
        City("دير الزور", "Deir ez-Zor", 35.3359, 40.1408, "Asia/Damascus"),
        City("بيروت", "Beirut", 33.8938, 35.5018, "Asia/Beirut"),
        City("عمّان", "Amman", 31.9539, 35.9106, "Asia/Amman"),
        City("دبي", "Dubai", 25.2048, 55.2708, "Asia/Dubai"),
        City("إسطنبول", "Istanbul", 41.0082, 28.9784, "Europe/Istanbul"),
    )

    /** زوايا الفجر والعشاء (الهيئة المصرية العامة للمساحة، المعتمدة غالباً بالشام) */
    private const val FAJR_ANGLE = 19.5
    private const val ISHA_ANGLE = 17.5

    /** أوقات يوم [day] (أي لحظة منه) بالملّي ثانية */
    fun times(day: Long, city: City = DAMASCUS): Map<Name, Long> {
        val tz = TimeZone.getTimeZone(city.tz)
        val c = Calendar.getInstance(tz).apply { timeInMillis = day }
        val y = c.get(Calendar.YEAR); val m = c.get(Calendar.MONTH) + 1; val d = c.get(Calendar.DAY_OF_MONTH)
        val jd = julian(y, m, d) - city.lon / (15 * 24.0)
        val (decl, eqt) = sun(jd + 0.5)
        val noon = 12 - city.lon / 15 - eqt // بتوقيت غرينتش (ساعات)
        fun hourAngle(angle: Double): Double {
            val v = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(city.lat))) / (cos(rad(decl)) * cos(rad(city.lat)))
            return deg(acos(v.coerceIn(-1.0, 1.0))) / 15
        }
        val sunset = noon + hourAngle(0.833)
        val asrAlt = -deg(atan(1 / (1 + tan(rad(abs(city.lat - decl))))))
        val utc = mapOf(
            Name.FAJR to noon - hourAngle(FAJR_ANGLE),
            Name.DHUHR to noon + 1.0 / 60, // دقيقة احتياط بعد الزوال
            Name.ASR to noon + hourAngle(asrAlt),
            Name.MAGHRIB to sunset,
            Name.ISHA to noon + hourAngle(ISHA_ANGLE),
        )
        val midnightUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d, 0, 0, 0) }.timeInMillis
        // منقرّب لأقرب دقيقة
        return utc.mapValues { (_, h) -> val ms = midnightUtc + (h * 3_600_000).toLong(); (ms + 30_000) / 60_000 * 60_000 }
    }

    /** الصلاة الحالية (آخر صلاة دخل وقتها) */
    fun current(now: Long, city: City = DAMASCUS): Name? = times(now, city).entries.lastOrNull { it.value <= now }?.key

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    private fun julian(y0: Int, m0: Int, d: Int): Double {
        var y = y0; var m = m0
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0); val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    /** الميل الشمسي ومعادلة الزمن (ساعات) */
    private fun sun(jd: Double): Pair<Double, Double> {
        val dd = jd - 2451545.0
        val g = fix(357.529 + 0.98560028 * dd)
        val q = fix(280.459 + 0.98564736 * dd)
        val l = fix(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * dd
        val ra = deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15
        val decl = deg(asin(sin(rad(e)) * sin(rad(l))))
        val eqt = q / 15 - fixHour(ra)
        return decl to (if (eqt > 12) eqt - 24 else if (eqt < -12) eqt + 24 else eqt)
    }
    private fun fix(a: Double) = ((a % 360) + 360) % 360
    private fun fixHour(a: Double) = ((a % 24) + 24) % 24
}
