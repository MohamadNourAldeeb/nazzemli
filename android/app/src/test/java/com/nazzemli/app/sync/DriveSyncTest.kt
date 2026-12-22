package com.nazzemli.app.sync

import com.nazzemli.app.data.Attachment
import com.nazzemli.app.data.AttachmentKind
import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemStatus
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** خادم Drive وهمي (HTTP بسيط على سوكيت): قائمة، رفع multipart، تنزيل */
private class FakeDrive {
    data class F(val id: String, val name: String, val props: Map<String, String>, val bytes: ByteArray)
    val files = java.util.Collections.synchronizedList(mutableListOf<F>())
    @Volatile var uploads = 0
    private val ss = ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())
    val base get() = "http://127.0.0.1:${ss.localPort}"
    fun stop() = ss.close()
    init { thread(isDaemon = true) { while (!ss.isClosed) { val s = runCatching { ss.accept() }.getOrNull() ?: break; thread(isDaemon = true) { s.use(::serve) } } } }

    private fun serve(s: java.net.Socket) {
        val ins = java.io.BufferedInputStream(s.getInputStream())
        fun line(): String { val b = ByteArrayOutputStream(); while (true) { val c = ins.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) b.write(c) }; return b.toString("ISO-8859-1") }
        val req = line().split(" "); val method = req[0]; val uri = java.net.URI(req[1]); val path = uri.path
        val h = HashMap<String, String>()
        while (true) { val l = line(); if (l.isEmpty()) break; h[l.substringBefore(":").lowercase()] = l.substringAfter(":").trim() }
        val body = h["content-length"]?.toInt()?.let { n -> ByteArray(n).also { var o = 0; while (o < n) { val r = ins.read(it, o, n - o); if (r < 0) break; o += r } } } ?: ByteArray(0)
        fun reply(code: Int, out: ByteArray) { s.getOutputStream().apply { write("HTTP/1.1 $code X\r\nContent-Length: ${out.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(out); flush() } }
        if (h["authorization"] != "Bearer T") return reply(401, ByteArray(0))
        val out: ByteArray = when {
            method == "POST" && path.startsWith("/upload/drive/v3/files") -> {
                val boundary = h["content-type"]!!.substringAfter("boundary=")
                val parts = String(body, Charsets.ISO_8859_1).split("--$boundary")
                val meta = parts[1].substringAfter("\r\n\r\n").substringBeforeLast("\r\n")
                val data = parts[2].substringAfter("\r\n\r\n").removeSuffix("\r\n").toByteArray(Charsets.ISO_8859_1)
                val o = org.json.JSONObject(String(meta.toByteArray(Charsets.ISO_8859_1)))
                val p = o.getJSONObject("appProperties").let { j -> j.keys().asSequence().associateWith { j.getString(it) } }
                synchronized(files) { files += F("id${files.size}", o.getString("name"), p, data) }
                uploads++
                """{"id":"x"}""".toByteArray()
            }
            path == "/drive/v3/files" -> {
                val arr = org.json.JSONArray()
                synchronized(files) { files.forEach { f -> arr.put(org.json.JSONObject().put("id", f.id).put("name", f.name).put("appProperties", org.json.JSONObject(f.props))) } }
                org.json.JSONObject().put("files", arr).toString().toByteArray()
            }
            path.startsWith("/drive/v3/files/") -> synchronized(files) { files.first { it.id == path.removePrefix("/drive/v3/files/") }.bytes }
            else -> ByteArray(0)
        }
        reply(200, out)
    }
}

class DriveSyncTest {
    private val drive = FakeDrive()
    @After fun stop() = drive.stop()

    private fun device(key: String?): Triple<MemDb, SyncRepo, DriveSync> {
        val db = MemDb(); val repo = SyncRepo(db, Files.createTempDirectory("att").toFile())
        key?.let { db.setMeta("driveKey", it) }
        return Triple(db, repo, DriveSync(repo, SyncEngine(repo), { "T" }, { db.getMeta("driveKey") }, drive.base))
    }

    @Test fun twoDevicesThroughDrive() {
        val key = Crypto.b64(Crypto.randomSecret())
        val (pdb, phone, pSync) = device(key)
        val (cdb, pc, cSync) = device(key)
        val a = Item(title = "من الجوال").also { pdb.put(it) }
        val img = File(phone.attachDir, "a_1.jpg").apply { writeBytes(ByteArray(300_000) { (it % 251).toByte() }) }
        pdb.put(Attachment(itemId = a.id, kind = AttachmentKind.IMAGE, fileName = img.name))
        val b = Item(title = "من الحاسوب").also { cdb.put(it) }

        pSync.syncNow(); val s = cSync.syncNow(); pSync.syncNow()
        assertEquals("من الجوال", cdb.item(a.id)?.title)
        assertEquals("من الحاسوب", pdb.item(b.id)?.title)
        assertEquals(1, s.added)
        assertTrue(File(pc.attachDir, "a_1.jpg").readBytes().contentEquals(img.readBytes()))
        // ما في شي مقروء على Drive
        assertTrue(drive.files.none { String(it.bytes, Charsets.ISO_8859_1).contains("a_1") || String(it.bytes).contains("الجوال") })
        assertTrue(drive.files.all { it.props["kind"] == "att" || it.props["seq"] != null })

        // الحاسوب أنجز مهمة الجوال
        Thread.sleep(5)
        cdb.put(cdb.item(a.id)!!.copy(status = ItemStatus.DONE, updatedAt = System.currentTimeMillis()))
        cSync.syncNow()
        val s2 = pSync.syncNow()
        assertEquals(ItemStatus.DONE, pdb.item(a.id)?.status)
        assertEquals(1, s2.done)

        // ما تغيّر شي: ما في ملفات جديدة
        pSync.syncNow(); cSync.syncNow()
        val n = drive.uploads
        pSync.syncNow(); cSync.syncNow()
        assertEquals(n, drive.uploads)
    }

    @Test fun wrongKeyCannotRead() {
        val (pdb, _, pSync) = device(Crypto.b64(Crypto.randomSecret()))
        val (cdb, _, cSync) = device(Crypto.b64(Crypto.randomSecret()))
        pdb.put(Item(title = "سر"))
        pSync.syncNow()
        assertTrue(runCatching { cSync.syncNow() }.isFailure)
        assertFalse(cdb.changesSince(0).items.any { it.title == "سر" })
    }

    @Test fun badTokenIsAnAuthError() {
        val (_, repo, _) = device("x")
        val ds = DriveSync(repo, SyncEngine(repo), { "bad" }, { Crypto.b64(Crypto.randomSecret()) }, drive.base)
        assertTrue(runCatching { ds.syncNow() }.exceptionOrNull() is DriveAuthException)
    }
}
