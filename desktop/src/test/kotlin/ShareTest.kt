import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.sync.SyncEngine
import com.nazzemli.desktop.util.ShareCodes
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import org.junit.jupiter.api.Test

class ShareTest {
    private fun repo() = Repo(createTempDirectory("nz").toFile())

    @Test fun taskCodeRoundTrip() {
        val a = repo(); val b = repo()
        a.addPerson("سامي", null, null)
        val id = a.capture("تسليم التصميم", ItemType.TASK, System.currentTimeMillis() + 3_600_000, assigneeId = a.people().first().id)
        a.update(a.item(id)!!.copy(notes = "ملاحظة", recurrence = "WEEKLY:SU", priority = Priority.HIGH)); a.addStep(id, "خطوة ١")
        val code = ShareCodes.encodeTask(a, a.item(id)!!, "جورج")
        assertTrue(code.startsWith("NZT1:"))
        val r = ShareCodes.import(b, code) as ShareCodes.Result.Task
        val got = b.item(r.itemId)!!
        assertEquals("تسليم التصميم", got.title); assertEquals("ملاحظة", got.notes); assertEquals("WEEKLY:SU", got.recurrence); assertEquals(Priority.HIGH, got.priority)
        assertEquals(listOf("خطوة ١"), b.steps(r.itemId).map { it.text }); assertEquals("جورج", r.from)
    }

    @Test fun personCodeWithTeam() {
        val b = repo()
        val json = """{"name":"لينا","phone":"0933","role":"مصممة","team":"فريق التصميم"}"""
        val code = "NZP1:" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())
        assertIs<ShareCodes.Result.Person>(ShareCodes.import(b, code))
        assertEquals("فريق التصميم", b.people().single().team)
    }

    @Test fun audioAndTeamSurviveMerge() {
        val b = repo()
        val p = Person(name = "رامي", color = PALETTE[0], team = "فريق التطوير")
        val i = Item(title = "رسالة صوتية", type = ItemType.TASK, status = ItemStatus.NEW, priority = Priority.NORMAL, source = "Shared by رامي")
        val att = Attachment(itemId = i.id, kind = AttachmentKind.AUDIO, fileName = "v.ogg", sha256 = "x")
        SyncEngine(b).merge(ChangeSet(people = listOf(p), items = listOf(i), attachments = listOf(att)))
        assertEquals("فريق التطوير", b.people().single().team)
        assertEquals(AttachmentKind.AUDIO, b.db.attachmentsFor(i.id).single().kind)
    }
}
