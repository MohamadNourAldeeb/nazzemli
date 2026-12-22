import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.sync.*
import java.io.File
import java.nio.file.Files
import kotlin.test.*

class SyncTest {
    private fun repo(name: String) = Repo(Files.createTempDirectory(name).toFile())

    private fun syncOnce(pc: Repo, phone: Repo): Pair<SyncSummary, SyncSummary> {
        var pcSummary: SyncSummary? = null; var err: Throwable? = null
        val latch = java.util.concurrent.CountDownLatch(1)
        val s = LanServer(pc, SyncEngine(pc), "Laptop").start(onProgress = {}, onDone = { pcSummary = it; latch.countDown() }, onError = { err = it; latch.countDown() })
        // force loopback for the test
        val code = SyncJson.decodeFromString(PairingCode.serializer(), s.qrText).copy(ips = listOf("127.0.0.1"))
        val phoneSummary = LanClient.sync(phone, SyncEngine(phone), SyncJson.encodeToString(PairingCode.serializer(), code), "Phone")
        latch.await()
        err?.let { throw it }
        return pcSummary!! to phoneSummary
    }

    @Test fun twoWayMergeAndFiles() {
        val pc = repo("pc"); val phone = repo("phone")
        val a = pc.capture("فكرة تصميم الشاشة #المتجر")
        val img = File.createTempFile("img", ".jpg").apply { writeBytes(ByteArray(1_300_000) { (it % 251).toByte() }) }
        pc.addAttachment(a, img)
        val b = phone.capture("زر الدفع ما بيشتغل @سامر")
        val (s1, p1) = syncOnce(pc, phone)
        assertEquals(2, pc.items().size); assertEquals(2, phone.items().size)
        assertEquals(1, p1.filesReceived)
        val att = phone.db.allAttachments().single()
        assertEquals(pc.db.allAttachments().single().sha256, Repo.sha256(phone.attachmentFile(att)))
        assertEquals(2, s1.added); assertEquals(2, p1.added)

        // edits on both, delete on one, then sync again
        Thread.sleep(5)
        phone.toggleDone(a)
        pc.delete(b)
        pc.capture("مهمة جديدة")
        val (s2, p2) = syncOnce(pc, phone)
        assertEquals(phone.items().map { it.id }.toSet(), pc.items().map { it.id }.toSet())
        assertEquals(2, pc.items().size)
        assertEquals(ItemStatus.DONE, pc.item(a)!!.status)
        for (x in listOf(s2, p2)) { assertEquals(1, x.done); assertEquals(1, x.deleted); assertEquals(1, x.added); assertEquals(0, x.edited) }
        println("pc: $s2\nphone: $p2")
    }

    @Test fun wrongKeyIsRejected() {
        val pc = repo("pc2"); val phone = repo("phone2")
        val s = LanServer(pc, SyncEngine(pc), "Laptop").start(onProgress = {}, onDone = {}, onError = {})
        val code = SyncJson.decodeFromString(PairingCode.serializer(), s.qrText).copy(ips = listOf("127.0.0.1"), k = Crypto.b64(Crypto.randomSecret()))
        assertFails { LanClient.sync(phone, SyncEngine(phone), SyncJson.encodeToString(PairingCode.serializer(), code), "Evil") }
    }
}
