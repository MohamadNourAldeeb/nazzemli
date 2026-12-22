package com.nazzemli.app.util

import com.nazzemli.app.ui.theme.L
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.nazzemli.app.data.ItemFull
import java.io.File

object Share {
    fun taskText(full: ItemFull): String = buildString {
        append(L("السلام عليكم", "Hi"))
        full.person?.let { append(" ${it.name}") }
        append(L("،\n", ",\n"))
        append("${full.item.type.label}: ${full.item.title}")
        full.project?.let { append(L("\nالمشروع: ", "\nProject: ") + it.name) }
        full.item.deadlineAt?.let { append(L("\nالتسليم: ${Format.relative(it)} بإذن الله", "\nDue: ${Format.relative(it)}")) }
        if (full.item.notes.isNotBlank()) append("\n\n${full.item.notes}")
        append(L("\n\nبارك الله فيك", "\n\nThanks!"))
    }

    /** بيفتح واتساب برسالة جاهزة. إذا في رقم، بيفتح محادثة الشخص مباشرة */
    fun whatsapp(context: Context, phone: String?, text: String) {
        val digits = phone?.takeIf { it.isNotBlank() }?.let { Contacts.international(it) }?.filter { it.isDigit() }
        val intent = if (!digits.isNullOrBlank()) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=${Uri.encode(text)}"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                setPackage("com.whatsapp")
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) },
                L("شارك المهمة", "Share task"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    fun fileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    fun openMedia(context: Context, path: String, mime: String) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(fileUri(context, File(path)), mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }
    }

    fun openVideo(context: Context, path: String) {
        val uri = fileUri(context, File(path))
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }
    }

    fun newCameraFile(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val f = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        return f to fileUri(context, f)
    }

    /** يرسل ملف مشاركة مهمة. بلوتوث: يحاول يفتح تطبيق البلوتوث مباشرة، وإلا يفتح قائمة المشاركة */
    fun file(context: Context, file: File, bluetooth: Boolean) {
        val uri = fileUri(context, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (bluetooth) {
            val bt = context.packageManager.queryIntentActivities(send, 0).firstOrNull { it.activityInfo.packageName.contains("bluetooth", true) }
            if (bt != null) {
                runCatching { context.startActivity(Intent(send).setClassName(bt.activityInfo.packageName, bt.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onSuccess { return }
            }
        }
        context.startActivity(Intent.createChooser(send, file.nameWithoutExtension).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    /** نص المهمة مع رمزها: إذا المستلم عنده نظّملي بيلصقه أو بيفتحه */
    fun text(context: Context, text: String) {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
