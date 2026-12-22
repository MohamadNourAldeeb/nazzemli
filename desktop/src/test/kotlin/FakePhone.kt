import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.sync.LanClient
import com.nazzemli.desktop.sync.SyncEngine
import java.io.File

/** Acts as the phone against a running desktop app: `FakePhone <qrFile> <dataDir>`. Used for manual end-to-end checks. */
fun main(args: Array<String>) {
    val repo = Repo(File(args[1]).apply { mkdirs() })
    if (repo.items().isEmpty()) {
        repo.capture("شراء هدية لعيد ميلاد ريم", ItemType.TASK, System.currentTimeMillis() + 3 * 3600_000)
        repo.capture("فكرة: قسم للعروض في التطبيق", ItemType.IDEA)
    }
    val desk = repo.items().firstOrNull { it.title.contains("ملخص الأسبوع") }
    if (desk != null) repo.setStatus(desk.id, ItemStatus.DONE)
    val s = LanClient.sync(repo, SyncEngine(repo), File(args[0]).readText(), "Galaxy S24")
    println("phone: added=${s.added} done=${s.done} deleted=${s.deleted} edited=${s.edited} files=${s.filesReceived}")
}
