package com.nazzemli.desktop.system

import com.nazzemli.desktop.data.ChangeSet
import com.nazzemli.desktop.data.Repo
import com.nazzemli.desktop.sync.SyncEngine
import com.nazzemli.desktop.sync.SyncJson
import java.awt.FileDialog
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One zip: data.json (every row, deletions included) plus the attachment files. Restoring merges, it never wipes. */
object Backup {
    fun export(repo: Repo): File? {
        val fd = FileDialog(null as java.awt.Frame?, "Nazzemli", FileDialog.SAVE)
        fd.file = "nazzemli-${java.time.LocalDate.now()}.nazzemli"
        fd.isVisible = true
        val name = fd.file ?: return null
        val out = File(fd.directory, if (name.endsWith(".nazzemli")) name else "$name.nazzemli")
        writeTo(repo, out); return out
    }

    fun writeTo(repo: Repo, out: File) {
        val all = repo.db.changesSince(-1)
        ZipOutputStream(out.outputStream().buffered()).use { z ->
            z.putNextEntry(ZipEntry("data.json")); z.write(SyncJson.encodeToString(ChangeSet.serializer(), all).toByteArray()); z.closeEntry()
            repo.attachDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }?.forEach { f ->
                z.putNextEntry(ZipEntry("attachments/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
            }
        }
    }

    fun import(repo: Repo): Int? {
        val fd = FileDialog(null as java.awt.Frame?, "Nazzemli", FileDialog.LOAD)
        fd.setFilenameFilter { _, n -> n.endsWith(".nazzemli") || n.endsWith(".zip") }
        fd.isVisible = true
        val name = fd.file ?: return null
        return readFrom(repo, File(fd.directory, name))
    }

    fun readFrom(repo: Repo, file: File): Int {
        var set: ChangeSet? = null
        var task: String? = null
        val images = mutableListOf<File>()
        val tmp = kotlin.io.path.createTempDirectory("nz").toFile()
        ZipInputStream(file.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                when {
                    e.name == "data.json" -> set = SyncJson.decodeFromString(ChangeSet.serializer(), String(z.readBytes()))
                    e.name == "task.json" -> task = String(z.readBytes())
                    e.name.startsWith("images/") && !e.isDirectory -> images += File(tmp, File(e.name).name).also { f -> f.outputStream().use { z.copyTo(it) } }
                    e.name.startsWith("attachments/") -> {
                        val f = File(repo.attachDir, File(e.name).name)
                        if (!f.exists()) f.outputStream().use { z.copyTo(it) }
                    }
                }
            }
        }
        task?.let { t ->
            com.nazzemli.desktop.util.ShareCodes.importTask(repo, kotlinx.serialization.json.Json.parseToJsonElement(t).let { it as kotlinx.serialization.json.JsonObject }, images)
            tmp.deleteRecursively(); return 1
        }
        tmp.deleteRecursively()
        val s = set ?: return 0
        SyncEngine(repo).merge(s)
        return s.items.size
    }
}

object Autostart {
    private const val KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private val isWindows = System.getProperty("os.name").lowercase().contains("win")

    /** The launcher path, set by the native Nazzemli.exe via -Dnazzemli.exe=... */
    private val exe: String? get() = System.getProperty("nazzemli.exe")

    fun set(on: Boolean) {
        if (!isWindows) return
        val cmd = if (on) exe?.let { listOf("reg", "add", KEY, "/v", "Nazzemli", "/t", "REG_SZ", "/d", "\"$it\" --background", "/f") }
        else listOf("reg", "delete", KEY, "/v", "Nazzemli", "/f")
        cmd?.let { runCatching { ProcessBuilder(it).redirectErrorStream(true).start().waitFor() } }
    }
}
