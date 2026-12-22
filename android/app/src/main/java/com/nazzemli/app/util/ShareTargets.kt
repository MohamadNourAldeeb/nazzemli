package com.nazzemli.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.nazzemli.app.MainActivity
import com.nazzemli.app.data.ItemFull
import com.nazzemli.app.data.Person

/**
 * المشاركة المباشرة: لما تشارك نص أو فويس من واتساب، بيطلع "نظّملي: للوارد" و"نظّملي: مهمة لرامي"
 * بأول القائمة. الأشخاص هم الأكثر شغلاً معك هالفترة.
 */
object ShareTargets {
    const val CATEGORY = "com.nazzemli.app.category.SHARE"
    const val INBOX = "share_inbox"
    const val PERSON_PREFIX = "share_person_"

    fun personIdOf(shortcutId: String?): String? = shortcutId?.takeIf { it.startsWith(PERSON_PREFIX) }?.removePrefix(PERSON_PREFIX)

    fun update(context: Context, people: List<Person>, items: List<ItemFull>, english: Boolean) = runCatching {
        val top = people.filter { it.isActive }
            .sortedByDescending { p -> items.count { it.item.assigneeId == p.id && it.item.isOpen } * 3 + items.count { it.item.assigneeId == p.id } }
            .take(3)
        val intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_DEFAULT)
        val list = buildList {
            add(
                ShortcutInfoCompat.Builder(context, INBOX)
                    .setShortLabel(if (english) "Nazzemli: Inbox" else "نظّملي: للوارد")
                    .setIcon(IconCompat.createWithAdaptiveBitmap(letter("✓", 0xFFE0B865.toInt())))
                    .setCategories(setOf(CATEGORY)).setIntent(intent).setLongLived(true).setRank(0).build(),
            )
            top.forEachIndexed { i, p ->
                add(
                    ShortcutInfoCompat.Builder(context, PERSON_PREFIX + p.id)
                        .setShortLabel(if (english) "Task for ${p.name}" else "مهمة لـ${p.name}")
                        .setLongLabel(if (english) "Nazzemli: task for ${p.name}" else "نظّملي: مهمة لـ${p.name}")
                        .setIcon(IconCompat.createWithAdaptiveBitmap(letter(p.name.take(1), p.color.toInt())))
                        .setCategories(setOf(CATEGORY)).setIntent(intent).setLongLived(true).setRank(i + 1).build(),
                )
            }
        }
        val keep = list.map { it.id }.toSet()
        ShortcutManagerCompat.getDynamicShortcuts(context).map { it.id }.filter { it !in keep }.takeIf { it.isNotEmpty() }
            ?.let { ShortcutManagerCompat.removeDynamicShortcuts(context, it) }
        list.forEach { ShortcutManagerCompat.pushDynamicShortcut(context, it) }
    }

    /** دائرة ملونة فيها أول حرف (بمقاس الأيقونات التكيّفية) */
    private fun letter(text: String, color: Int): Bitmap {
        val s = 216
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFF161A23.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        c.drawCircle(s / 2f, s / 2f, s * 0.3f, p)
        p.color = 0xFF10131B.toInt(); p.textSize = s * 0.26f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
        c.drawText(text, s / 2f, s / 2f - (p.descent() + p.ascent()) / 2, p)
        return b
    }
}
