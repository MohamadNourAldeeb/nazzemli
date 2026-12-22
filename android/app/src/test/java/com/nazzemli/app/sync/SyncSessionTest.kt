package com.nazzemli.app.sync

import com.nazzemli.app.data.Activity
import com.nazzemli.app.data.Attachment
import com.nazzemli.app.data.AttachmentKind
import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemLink
import com.nazzemli.app.data.ItemStatus
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Project
import com.nazzemli.app.data.Reminder
import com.nazzemli.app.data.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import kotlin.concurrent.thread

/** قاعدة بيانات بالذاكرة لتجريب المزامنة بين "جوال" و"حاسوب" على سوكيت حقيقي */
internal class MemDb : SyncDb {
    val meta = HashMap<String, String>()
    val rows = HashMap<String, Any>()
    private inline fun <reified T> get(id: String) = rows["${T::class.simpleName}:$id"] as T?
    private fun up(r: Any, id: String) { rows["${r::class.simpleName}:$id"] = r }
    private inline fun <reified T> all() = rows.values.filterIsInstance<T>()
    override fun getMeta(key: String) = meta[key]
    override fun setMeta(key: String, value: String) { meta[key] = value }
    override fun deleteMeta(key: String) { meta.remove(key) }
    override fun metaValues(prefix: String) = meta.filterKeys { it.startsWith(prefix) }.values.toList()
    override fun tx(block: () -> Unit) = block()
    override fun changesSince(t: Long) = ChangeSet(
        all<Project>().filter { it.updatedAt > t }, all<Person>().filter { it.updatedAt > t }, all<Item>().filter { it.updatedAt > t },
        all<Reminder>().filter { it.updatedAt > t }, all<Attachment>().filter { it.updatedAt > t }, all<Activity>().filter { it.updatedAt > t },
        all<Step>().filter { it.updatedAt > t }, all<ItemLink>().filter { it.updatedAt > t },
    )
    override fun allAttachments() = all<Attachment>().filter { !it.deleted }
    override fun item(id: String) = get<Item>(id)
    override fun project(id: String) = get<Project>(id)
    override fun person(id: String) = get<Person>(id)
    override fun reminder(id: String) = get<Reminder>(id)
    override fun attachment(id: String) = get<Attachment>(id)
    override fun activityRow(id: String) = get<Activity>(id)
    override fun step(id: String) = get<Step>(id)
    override fun link(id: String) = get<ItemLink>(id)
    override fun put(r: Project) = up(r, r.id)
    override fun put(r: Person) = up(r, r.id)
    override fun put(r: Item) = up(r, r.id)
    override fun put(r: Reminder) = up(r, r.id)
    override fun put(r: Attachment) = up(r, r.id)
    override fun put(r: Activity) = up(r, r.id)
    override fun put(r: Step) = up(r, r.id)
    override fun put(r: ItemLink) = up(r, r.id)
}

class SyncSessionTest {
    private fun side(): Pair<MemDb, SyncRepo> {
        val db = MemDb(); val dir = Files.createTempDirectory("att").toFile()
        return db to SyncRepo(db, dir)
    }

    /** الحاسوب (يسمع) والجوال (يبدأ) بجلسة وحدة. بيرجع الملخصين */
    private fun session(phone: SyncRepo, pc: SyncRepo, phoneKey: ByteArray, pcKey: ByteArray = phoneKey): Pair<SyncSummary?, Throwable?> {
        val ss = ServerSocket(0)
        var pcErr: Throwable? = null
        val t = thread {
            try {
                ss.accept().use { s ->
                    val ins = DataInputStream(BufferedInputStream(s.getInputStream())); val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                    SyncEngine(pc).runSession(Crypto(pcKey), ins, out, first = false, myName = "GEORGE-LAPTOP", platform = "windows", route = Route.WIFI, driveKey = "DK")
                }
            } catch (e: Throwable) { pcErr = e } finally { ss.close() }
        }
        val code = PairingCode(n = "GEORGE-LAPTOP", d = pc.deviceId, ips = listOf("127.0.0.1"), port = ss.localPort, k = Crypto.b64(phoneKey), x = System.currentTimeMillis() + 60_000)
        val r = runCatching { LanClient.sync(phone, SyncEngine(phone), SyncJson.encodeToString(PairingCode.serializer(), code), "هاتف جورج") }
        t.join(10_000)
        return r.getOrNull() to (r.exceptionOrNull() ?: pcErr)
    }

    @Test fun expiredCodeIsRefusedBeforeConnecting() {
        val (_, phone) = side()
        val code = PairingCode(n = "PC", d = "x", ips = listOf("127.0.0.1"), port = 1, k = Crypto.b64(Crypto.randomSecret()), x = System.currentTimeMillis() - 1)
        val r = runCatching { LanClient.sync(phone, SyncEngine(phone), SyncJson.encodeToString(PairingCode.serializer(), code), "phone") }
        assertTrue(r.exceptionOrNull()?.message?.contains("expired") == true)
    }

    @Test fun twoWayMergeFilesAndDeletes() {
        val (pdb, phone) = side(); val (cdb, pc) = side()
        val proj = Project(name = "المتجر", color = 1).also { pdb.put(it) }
        val a = Item(title = "زر الدفع", projectId = proj.id).also { pdb.put(it) }
        pdb.put(Step(itemId = a.id, text = "سجل الأخطاء"))
        val img = File(phone.attachDir, "a_1.jpg").apply { writeBytes(ByteArray(1_300_000) { (it % 251).toByte() }) }
        pdb.put(Attachment(itemId = a.id, kind = AttachmentKind.IMAGE, fileName = img.name))
        val b = Item(title = "مراجعة التصميم").also { cdb.put(it) }
        pdb.put(ItemLink(blockerId = b.id, blockedId = a.id))
        val key = Crypto.randomSecret()

        val (s1, e1) = session(phone, pc, key)
        if (e1 != null) throw e1
        // الحاسوب صار عنده مهمة الجوال وخطوتها وصورتها، والجوال عنده مهمة الحاسوب
        assertEquals("زر الدفع", cdb.item(a.id)?.title)
        assertEquals(proj.id, cdb.item(a.id)?.projectId)
        assertEquals(1, cdb.changesSince(0).steps.size)
        assertEquals(1, cdb.changesSince(0).links.size)
        assertTrue(File(pc.attachDir, "a_1.jpg").readBytes().contentEquals(img.readBytes()))
        assertEquals("مراجعة التصميم", pdb.item(b.id)?.title)
        assertEquals("DK", pdb.getMeta("driveKey"))
        assertEquals(2, s1!!.added) // وحدة من كل جهة

        // الجلسة التانية: الجوال أنجز وحدة، الحاسوب حذف التانية
        Thread.sleep(5)
        pdb.put(pdb.item(a.id)!!.copy(status = ItemStatus.DONE, completedAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
        cdb.put(cdb.item(b.id)!!.copy(deleted = true, updatedAt = System.currentTimeMillis()))
        val c = Item(title = "جديدة من الحاسوب").also { cdb.put(it) }
        val (s2, e2) = session(phone, pc, key)
        if (e2 != null) throw e2
        assertEquals(ItemStatus.DONE, cdb.item(a.id)?.status)
        assertTrue(pdb.item(b.id)!!.deleted)
        assertEquals("جديدة من الحاسوب", pdb.item(c.id)?.title)
        assertEquals(1, s2!!.deleted); assertEquals(1, s2.added)
        assertTrue(s2.lines.any { it.title == "زر الدفع" && !it.fromPeer })
    }

    @Test fun lastEditWins() {
        val (pdb, phone) = side(); val (cdb, pc) = side()
        val i = Item(title = "قديم", updatedAt = 1000)
        pdb.put(i); cdb.put(i.copy(title = "أحدث من الحاسوب", updatedAt = 2000))
        val (_, e) = session(phone, pc, Crypto.randomSecret())
        if (e != null) throw e
        assertEquals("أحدث من الحاسوب", pdb.item(i.id)?.title)
        assertEquals("أحدث من الحاسوب", cdb.item(i.id)?.title)
    }

    @Test fun wrongKeyIsRefused() {
        val (pdb, phone) = side(); val (_, pc) = side()
        pdb.put(Item(title = "سر"))
        val (s, e) = session(phone, pc, Crypto.randomSecret(), Crypto.randomSecret())
        if (s != null || e == null) fail("session with a wrong key should fail")
    }
}
