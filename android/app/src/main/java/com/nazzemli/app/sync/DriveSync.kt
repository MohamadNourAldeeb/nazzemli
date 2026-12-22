package com.nazzemli.app.sync
// مزامنة عبر مجلد التطبيق المخفي في Google Drive. نفس التنسيق تبع نسخة الحاسوب (sync-spec/DRIVE.md).

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Drive refused the token (expired or revoked): the phone must ask for access again. */
class DriveAuthException(msg: String) : IOException(msg)

/**
 * Files in appDataFolder:
 *  "<deviceId>-<seq>.nzc"  appProperties {kind=changes, device, seq}  = seal(Msg.Changes JSON, aad = name)
 *  "att-<name>"            appProperties {kind=att, name}             = seal(file bytes, aad = name)
 * Key = HKDF(driveKey from the first QR pairing, "nazzemli-drive-v1").
 */
class DriveSync(
    private val repo: SyncRepo,
    private val engine: SyncEngine,
    private val token: () -> String,
    private val driveKey: () -> String?,
    base: String = "https://www.googleapis.com",
) {
    private val api = "$base/drive/v3/files"
    private val upload = "$base/upload/drive/v3/files?uploadType=multipart&fields=id"
    private val db get() = repo.db
    private fun now() = System.currentTimeMillis()

    data class Remote(val id: String, val name: String, val props: Map<String, String>)

    @Synchronized
    fun syncNow(): SyncSummary {
        val started = now()
        val key = driveKey() ?: throw IllegalStateException("no drive key")
        val crypto = Crypto(Crypto.unb64(key), "nazzemli-drive-v1")
        val me = repo.deviceId
        val files = list()
        val incoming = mutableListOf<Pair<ChangeKind, String>>()

        // 1) pull other devices' change files, in seq order
        files.filter { it.props["kind"] == "changes" && it.props["device"] != null && it.props["device"] != me }
            .groupBy { it.props["device"]!! }
            .forEach { (dev, list) ->
                val cursor = db.getMeta("cursor:drive:$dev")?.toLongOrNull() ?: -1
                list.mapNotNull { f -> f.props["seq"]?.toLongOrNull()?.let { it to f } }
                    .filter { it.first > cursor }.sortedBy { it.first }
                    .forEach { (seq, f) ->
                        val msg = SyncJson.decodeFromString(Msg.serializer(), String(crypto.open(download(f.id), f.name.toByteArray())))
                        if (msg is Msg.Changes) incoming += engine.merge(msg.set)
                        db.setMeta("cursor:drive:$dev", seq.toString())
                    }
            }

        // 2) push what changed here since the last push (rows merged above are newer than pushedAt too,
        //    so they go back up once; peers ignore them by LWW. Same as the desktop.)
        val snapshot = now()
        val since = db.getMeta("drive:pushedAt")?.toLongOrNull() ?: -1
        val out = db.changesSince(since)
        if (out.size > 0) {
            val seq = (db.getMeta("drive:seq")?.toLongOrNull() ?: 0) + 1
            val name = "$me-$seq.nzc"
            val bytes = crypto.seal(SyncJson.encodeToString(Msg.serializer(), Msg.Changes(out, now())).toByteArray(), name.toByteArray())
            create(name, mapOf("kind" to "changes", "device" to me, "seq" to seq.toString()), bytes)
            db.setMeta("drive:seq", seq.toString())
        }
        db.setMeta("drive:pushedAt", snapshot.toString())

        // 3) attachments both ways
        val remoteAtt = files.filter { it.props["kind"] == "att" }.associateBy { it.props["name"] ?: it.name.removePrefix("att-") }
        var filesIn = 0
        db.allAttachments().forEach { a ->
            val name = a.annotatedName ?: a.fileName
            val f = File(repo.attachDir, name)
            if (f.parentFile?.canonicalPath != repo.attachDir.canonicalPath) return@forEach
            val r = remoteAtt[name]
            if (f.exists() && r == null) {
                create("att-$name", mapOf("kind" to "att", "name" to name), crypto.seal(f.readBytes(), name.toByteArray()))
            } else if (!f.exists() && r != null) {
                val tmp = File(repo.attachDir, "$name.part")
                tmp.writeBytes(crypto.open(download(r.id), name.toByteArray()))
                tmp.renameTo(f); filesIn++
            }
        }

        val at = now()
        val summary = SyncSummary(
            peerName = "Google Drive", route = Route.DRIVE.name, at = at, tookMs = at - started,
            added = incoming.count { it.first == ChangeKind.NEW }, done = incoming.count { it.first == ChangeKind.DONE },
            deleted = incoming.count { it.first == ChangeKind.DELETED }, edited = incoming.count { it.first == ChangeKind.EDITED },
            lines = incoming.take(50).map { ChangeLine(it.first.name, it.second, true) }, filesReceived = filesIn,
        )
        db.setMeta("drive:lastSync", at.toString())
        db.setMeta("lastSync", at.toString())
        if (summary.total > 0 || filesIn > 0) db.setMeta("lastSummary", SyncJson.encodeToString(SyncSummary.serializer(), summary))
        repo.changed()
        return summary
    }

    private fun open(url: String, method: String = "GET"): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000; readTimeout = 120_000
            setRequestProperty("Authorization", "Bearer ${token()}")
        }

    private fun HttpURLConnection.check(what: String): HttpURLConnection {
        val code = responseCode
        if (code == 401 || code == 403 && errorText().contains("insufficient", ignoreCase = true)) throw DriveAuthException("$what $code")
        if (code !in 200..299) throw IOException("drive $what $code: ${errorText().take(200)}")
        return this
    }

    private fun HttpURLConnection.errorText() = runCatching { errorStream?.readBytes()?.let(::String) }.getOrNull().orEmpty()

    private fun list(): List<Remote> {
        val all = mutableListOf<Remote>(); var page: String? = null
        do {
            val url = "$api?spaces=appDataFolder&pageSize=1000&fields=" + enc("nextPageToken,files(id,name,appProperties)") +
                (page?.let { "&pageToken=" + enc(it) } ?: "")
            val c = open(url).check("list")
            val o = Json.parseToJsonElement(c.inputStream.use { String(it.readBytes()) }).jsonObject
            o["files"]?.jsonArray?.forEach { f ->
                val j = f.jsonObject
                all += Remote(j["id"]!!.jsonPrimitive.content, j["name"]!!.jsonPrimitive.content,
                    j["appProperties"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap())
            }
            page = o["nextPageToken"]?.jsonPrimitive?.content
        } while (page != null)
        return all
    }

    private fun download(id: String): ByteArray = open("$api/$id?alt=media").check("get").inputStream.use { it.readBytes() }

    private fun create(name: String, props: Map<String, String>, bytes: ByteArray) {
        val meta = buildJsonObject {
            put("name", name); putJsonArray("parents") { add("appDataFolder") }
            putJsonObject("appProperties") { props.forEach { (k, v) -> put(k, v) } }
        }
        val boundary = "nz" + System.nanoTime()
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray())
            write(bytes); write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()
        val c = open(upload, "POST").apply {
            doOutput = true
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            setFixedLengthStreamingMode(body.size)
            outputStream.use { it.write(body) }
        }
        c.check("upload").inputStream.use { it.readBytes() }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
