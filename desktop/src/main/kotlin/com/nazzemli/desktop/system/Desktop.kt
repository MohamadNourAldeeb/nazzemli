package com.nazzemli.desktop.system

import java.io.File
import java.net.URI
import java.net.URLEncoder

object Desktop {
    fun browse(uri: String) = runCatching { java.awt.Desktop.getDesktop().browse(URI(uri)) }
    fun open(f: File) = runCatching { java.awt.Desktop.getDesktop().open(f) }

    /** Opens WhatsApp (app or web) with a message ready to the number. */
    fun whatsapp(phone: String, text: String) {
        val digits = phone.filter { it.isDigit() }.let { if (it.startsWith("00")) it.drop(2) else if (it.startsWith("0")) "963" + it.drop(1) else it }
        browse("https://wa.me/$digits?text=" + URLEncoder.encode(text, "UTF-8").replace("+", "%20"))
    }

    val appDir: File by lazy {
        val base = System.getenv("APPDATA")?.let(::File) ?: File(System.getProperty("user.home"), ".local/share")
        File(base, "Nazzemli").apply { mkdirs() }
    }

    val computerName: String get() = System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }
        ?: runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrDefault("PC")
}

fun Desktop.chooseFiles(title: String): List<File> {
    val fd = java.awt.FileDialog(null as java.awt.Frame?, title, java.awt.FileDialog.LOAD)
    fd.isMultipleMode = true
    fd.setFilenameFilter { _, name -> name.substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "mp4", "mov", "mkv", "webm", "avi", "3gp") }
    fd.isVisible = true
    return fd.files?.toList() ?: emptyList()
}
