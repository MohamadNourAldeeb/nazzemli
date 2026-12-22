import com.nazzemli.desktop.data.*
import com.nazzemli.desktop.sync.*
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.*
import java.net.InetSocketAddress
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import org.junit.jupiter.api.Test

/** A tiny in-memory stand-in for the Drive v3 endpoints DriveSync uses. */
class FakeDrive {
    data class F(val id: String, val name: String, val props: Map<String, String>, val bytes: ByteArray)
    val files = mutableListOf<F>()
    val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { ex ->
            val path = ex.requestURI.path; val q = ex.requestURI.rawQuery ?: ""
            check(ex.requestHeaders.getFirst("Authorization") == "Bearer t")
            val (code, body) = when {
                ex.requestMethod == "GET" && path == "/drive/v3/files" -> 200 to buildJsonObject {
                    putJsonArray("files") { files.forEach { f -> addJsonObject { put("id", f.id); put("name", f.name); putJsonObject("appProperties") { f.props.forEach { (k, v) -> put(k, v) } } } } }
                }.toString().toByteArray()
                ex.requestMethod == "GET" && path.startsWith("/drive/v3/files/") && "alt=media" in q -> 200 to files.first { it.id == path.substringAfterLast('/') }.bytes
                ex.requestMethod == "POST" && path == "/upload/drive/v3/files" -> {
                    val boundary = ex.requestHeaders.getFirst("Content-Type").substringAfter("boundary=")
                    val raw = ex.requestBody.readBytes(); val text = String(raw, Charsets.ISO_8859_1)
                    val parts = text.split("--$boundary")
                    val meta = Json.parseToJsonElement(String(parts[1].substringAfter("\r\n\r\n").removeSuffix("\r\n").toByteArray(Charsets.ISO_8859_1))).jsonObject
                    val data = parts[2].substringAfter("\r\n\r\n").removeSuffix("\r\n").toByteArray(Charsets.ISO_8859_1)
                    val f = F("id${files.size}", meta["name"]!!.jsonPrimitive.content, meta["appProperties"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content }, data)
                    files += f; 200 to """{"id":"${f.id}"}""".toByteArray()
                }
                else -> 404 to ByteArray(0)
            }
            ex.sendResponseHeaders(code, body.size.toLong().coerceAtLeast(1).let { if (body.isEmpty()) -1 else it }); if (body.isNotEmpty()) ex.responseBody.use { it.write(body) } else ex.close()
        }
        start()
    }
    val base get() = "http://127.0.0.1:${server.address.port}"
}

class DriveTest {
    @Test fun twoDevicesThroughDrive() {
        val drive = FakeDrive()
        val key = Crypto.b64(Crypto.randomSecret())
        val pc = Repo(createTempDirectory("pc").toFile()); val phone = Repo(createTempDirectory("ph").toFile())
        fun ds(r: Repo) = DriveSync(r, SyncEngine(r), { "t" }, { key }, drive.base)
        val a = pc.capture("من الحاسوب", ItemType.TASK)
        val img = java.io.File.createTempFile("img", ".jpg").apply { writeBytes(ByteArray(300_000) { (it % 251).toByte() }) }
        val att = pc.addAttachment(a, img)!!
        ds(pc).syncNow()
        val s1 = ds(phone).syncNow()
        assertEquals("من الحاسوب", phone.item(a)?.title); assertEquals(1, s1.filesReceived)
        assertContentEquals(img.readBytes(), phone.attachmentFile(att).readBytes())
        // phone completes it and adds one; pc pulls
        phone.setStatus(a, ItemStatus.DONE); val b = phone.capture("من الهاتف", ItemType.IDEA)
        ds(phone).syncNow()
        val s2 = ds(pc).syncNow()
        assertEquals(ItemStatus.DONE, pc.item(a)?.status); assertEquals("من الهاتف", pc.item(b)?.title); assertTrue(s2.done >= 1)
        // nothing new: no new change files are written
        val n = drive.files.size; ds(pc).syncNow(); ds(phone).syncNow()
        assertEquals(n, drive.files.size)
        // content on Drive is not readable
        assertTrue(drive.files.none { String(it.bytes, Charsets.UTF_8).contains("الحاسوب") })
        drive.server.stop(0)
    }
}
