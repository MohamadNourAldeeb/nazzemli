package com.nazzemli.app.util

import android.content.Context
import android.provider.ContactsContract
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Base64

/** جهات الاتصال: منقرأ الاسم والرقم بس، وما بيطلع شي من الجهاز */
object Contacts {
    data class Contact(val name: String, val phone: String, val starred: Boolean)

    /** أرقام بدون رموز، ومنقارن آخر 9 أرقام لحتى +963 و09 يطلعوا نفس الرقم */
    fun key(phone: String?): String? = phone?.filter { it.isDigit() }?.takeLast(9)?.takeIf { it.length >= 7 }

    fun load(context: Context): List<Contact> {
        val out = LinkedHashMap<String, Contact>()
        val cols = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED,
        )
        runCatching {
            context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0)?.trim().orEmpty(); val num = c.getString(1)?.trim().orEmpty()
                    val k = key(num) ?: continue
                    if (name.isBlank()) continue
                    val prev = out[k]
                    if (prev == null || (!prev.starred && c.getInt(2) == 1)) out[k] = Contact(name, num, c.getInt(2) == 1)
                }
            }
        }
        // المميّزين بنجمة أول، وبعدين بالترتيب الأبجدي
        return out.values.sortedWith(compareBy({ !it.starred }, { it.name }))
    }

    /** واتساب بدو الرقم دولي: 09xxxxxxxx -> 9639xxxxxxxx */
    fun international(phone: String, defaultCc: String = "963"): String {
        val d = phone.filter { it.isDigit() || it == '+' }
        return when {
            d.startsWith("+") -> d.drop(1)
            d.startsWith("00") -> d.drop(2)
            d.startsWith("0") -> defaultCc + d.drop(1)
            else -> d
        }
    }
}

/** بطاقة عضو بالفريق كرمز QR: "NZP1:" + base64url(JSON) */
object PersonCard {
    const val PREFIX = "NZP1:"
    @Serializable data class Card(val name: String, val phone: String? = null, val role: String? = null)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    fun encode(c: Card) = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(json.encodeToString(Card.serializer(), c).toByteArray())
    fun decode(s: String): Card? {
        val t = Regex("NZP1:[A-Za-z0-9_-]+").find(s)?.value ?: return null
        return runCatching { json.decodeFromString(Card.serializer(), String(Base64.getUrlDecoder().decode(t.removePrefix(PREFIX)))) }.getOrNull()?.takeIf { it.name.isNotBlank() }
    }
}
