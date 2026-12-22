package com.nazzemli.app.util

import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemType
import com.nazzemli.app.data.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskShareTest {
    @Test fun roundTripFitsInQr() {
        val item = Item(title = "زر الدفع ما بيشتغل على أندرويد", notes = "بيعلق عند الضغط على \"ادفع\" بموبايلات سامسونج، جربت على نسختين.", type = ItemType.BUG, priority = Priority.URGENT, deadlineAt = 1_797_000_000_000, recurrence = "WEEKLY:SU")
        val p = TaskShare.payload(item, "سامر", "المتجر", listOf("رجّع المشكلة على جهاز تجربة", "شوف سجل الأخطاء", "جرّب التحديث الجديد للمكتبة"), "جورج", withNotes = true, withSteps = true)
        val code = TaskShare.encode(p)
        assertTrue(code.startsWith("NZT1:"))
        assertTrue("QR text should stay small: ${code.length}", code.length < 900)
        val back = TaskShare.decode(code)!!
        assertEquals(p, back)
        assertEquals(ItemType.BUG, TaskShare.typeOf(back))
    }

    @Test fun rejectsOtherCodes() {
        assertNull(TaskShare.decode("https://example.com"))
        assertNull(TaskShare.decode("NZT1:@@@"))
        assertNull(TaskShare.payload(Item(title = "x"), "", null, emptyList(), null, false, false).notes)
    }

    /** الرمز بينقرا حتى مع الشعار بالنص (منغطّي 17% من العرض بالأبيض متل الشعار) */
    @Test fun qrReadableWithLogo() {
        val p = TaskShare.payload(Item(title = "تسليم النسخة التجريبية للمتجر", notes = "مع صور الشاشات وملاحظات الإصدار"), "جورج", "المتجر",
            listOf("رفع رقم الإصدار وبناء النسخة", "صور الشاشات للمتجر", "كتابة ملاحظات الإصدار"), null, true, true)
        val code = TaskShare.encode(p)
        val px = 600
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(code, com.google.zxing.BarcodeFormat.QR_CODE, px, px,
            mapOf(com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.Q, com.google.zxing.EncodeHintType.MARGIN to 2))
        val hole = (m.width * 0.17).toInt(); val c0 = (m.width - hole) / 2
        val lum = ByteArray(m.width * m.height) { i ->
            val x = i % m.width; val y = i / m.width
            if (x in c0 until c0 + hole && y in c0 until c0 + hole) 255.toByte() else if (m.get(x, y)) 0 else 255.toByte()
        }
        val src = com.google.zxing.RGBLuminanceSource(m.width, m.height, IntArray(lum.size) { if (lum[it] == 0.toByte()) 0xFF000000.toInt() else -1 })
        val r = com.google.zxing.qrcode.QRCodeReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(src)))
        assertEquals(p, TaskShare.decode(r.text))
    }
}
