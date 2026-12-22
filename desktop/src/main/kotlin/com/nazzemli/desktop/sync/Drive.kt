package com.nazzemli.desktop.sync

import com.nazzemli.desktop.data.ChangeSet
import com.nazzemli.desktop.data.Repo
import com.nazzemli.desktop.data.now
import kotlinx.serialization.json.*
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.util.Base64

/** OAuth client for the "Desktop app" type, read from google.properties on the classpath (not in git). */
object DriveConfig {
    private val props by lazy {
        java.util.Properties().apply { Thread.currentThread().contextClassLoader.getResourceAsStream("google.properties")?.use { load(it) } }
    }
    val clientId: String? get() = props.getProperty("client_id")?.takeIf { it.isNotBlank() }
    val clientSecret: String? get() = props.getProperty("client_secret")?.takeIf { it.isNotBlank() }
    val available get() = clientId != null && clientSecret != null
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata openid email"
}

/**
 * Google sign-in for installed apps: loopback redirect + PKCE, as Google documents for desktop clients.
 * Stores the refresh token and the account email in meta.
 */
class DriveAuth(private val repo: Repo) {
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
    private var access: String? = null
    private var accessUntil = 0L

    val email: String? get() = repo.db.getMeta("drive:email")
    val linked: Boolean get() = repo.db.getMeta("drive:refresh") != null

    /** Opens the browser, waits up to 5 minutes for the redirect. Blocking: call off the UI thread. */
    fun signIn(openBrowser: (String) -> Unit): String {
        val verifier = b64(ByteArray(48).also(SecureRandom()::nextBytes))
        val challenge = b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val state = b64(ByteArray(16).also(SecureRandom()::nextBytes))
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            server.soTimeout = 5 * 60_000
            val redirect = "http://127.0.0.1:${server.localPort}"
            val url = "https://accounts.google.com/o/oauth2/v2/auth?" + form(
                "client_id" to DriveConfig.clientId!!, "redirect_uri" to redirect, "response_type" to "code", "scope" to DriveConfig.SCOPE,
                "code_challenge" to challenge, "code_challenge_method" to "S256", "state" to state, "access_type" to "offline", "prompt" to "consent")
            openBrowser(url)
            server.accept().use { s ->
                val line = s.getInputStream().bufferedReader().readLine() ?: error("no response")
                val q = line.substringAfter("?", "").substringBefore(" ").split("&").associate { kv -> kv.substringBefore("=") to URLDecoder.decode(kv.substringAfter("=", ""), "UTF-8") }
                val ok = q["state"] == state && q["code"] != null
                val page = if (ok) "<h2 style='font-family:sans-serif'>&#10003; Nazzemli is linked to Google Drive. You can close this tab.</h2>"
                           else "<h2 style='font-family:sans-serif'>Sign-in was cancelled.</h2>"
                s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\n\r\n<meta charset='utf-8'>$page").toByteArray())
                if (!ok) error(q["error"] ?: "cancelled")
                val tok = post("https://oauth2.googleapis.com/token", form(
                    "code" to q["code"]!!, "client_id" to DriveConfig.clientId!!, "client_secret" to DriveConfig.clientSecret!!,
                    "redirect_uri" to redirect, "grant_type" to "authorization_code", "code_verifier" to verifier))
                tok["refresh_token"]?.jsonPrimitive?.content?.let { repo.db.setMeta("drive:refresh", it) } ?: error("no refresh token")
                access = tok["access_token"]!!.jsonPrimitive.content
                accessUntil = now() + (tok["expires_in"]?.jsonPrimitive?.long ?: 3600) * 1000 - 60_000
                val mail = tok["id_token"]?.jsonPrimitive?.content?.let { jwt ->
                    runCatching { Json.parseToJsonElement(String(Base64.getUrlDecoder().decode(jwt.split(".")[1]))).jsonObject["email"]?.jsonPrimitive?.content }.getOrNull()
                } ?: ""
                repo.db.setMeta("drive:email", mail)
                repo.changed()
                return mail
            }
        }
    }

    fun signOut() {
        repo.db.getMeta("drive:refresh")?.let { t -> runCatching { post("https://oauth2.googleapis.com/revoke", form("token" to t)) } }
        repo.db.update("DELETE FROM meta WHERE key IN ('drive:refresh','drive:email')")
        access = null; repo.changed()
    }

    fun token(): String {
        access?.takeIf { now() < accessUntil }?.let { return it }
        val refresh = repo.db.getMeta("drive:refresh") ?: error("not linked")
        val tok = post("https://oauth2.googleapis.com/token", form(
            "client_id" to DriveConfig.clientId!!, "client_secret" to DriveConfig.clientSecret!!, "refresh_token" to refresh, "grant_type" to "refresh_token"))
        access = tok["access_token"]!!.jsonPrimitive.content
        accessUntil = now() + (tok["expires_in"]?.jsonPrimitive?.long ?: 3600) * 1000 - 60_000
        return access!!
    }

    private fun post(url: String, body: String): JsonObject {
        val r = http.send(HttpRequest.newBuilder(URI(url)).header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
            HttpResponse.BodyHandlers.ofString())
        if (r.statusCode() == 400 && r.body().contains("invalid_grant")) { repo.db.update("DELETE FROM meta WHERE key='drive:refresh'"); repo.changed() }
        check(r.statusCode() in 200..299) { "auth ${r.statusCode()}: ${r.body().take(200)}" }
        return if (r.body().isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(r.body()).jsonObject
    }

    companion object {
        fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
        fun form(vararg p: Pair<String, String>) = p.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }
    }
}

/**
 * Encrypted sync through the user's Google Drive app folder (hidden, only this app sees it). See sync-spec/DRIVE.md.
 * Files: "<deviceId>-<seq>.nzc" = AES-GCM(Msg.Changes JSON), appProperties {kind=changes, device, seq};
 *        "att-<name>" = AES-GCM(file bytes), appProperties {kind=att, name}.
 * Key = HKDF(driveKey from the QR pairing, "nazzemli-drive-v1").
 */
class DriveSync(private val repo: Repo, private val engine: SyncEngine, private val token: () -> String, private val driveKey: () -> String,
                base: String = "https://www.googleapis.com") {
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).followRedirects(HttpClient.Redirect.NORMAL).build()
    private val api = "$base/drive/v3/files"
    private val upload = "$base/upload/drive/v3/files?uploadType=multipart&fields=id"

    data class Remote(val id: String, val name: String, val props: Map<String, String>)

    @Synchronized
    fun syncNow(): SyncSummary {
        val started = now()
        val crypto = Crypto(Crypto.unb64(driveKey()), "nazzemli-drive-v1")
        val me = repo.deviceId
        val files = list()
        val incoming = mutableListOf<Pair<ChangeKind, String>>()
        var received = 0

        // 1) pull other devices' change files in seq order
        files.filter { it.props["kind"] == "changes" && it.props["device"] != me }
            .groupBy { it.props["device"]!! }
            .forEach { (dev, list) ->
                var cursor = repo.db.getMeta("cursor:drive:$dev")?.toLongOrNull() ?: -1
                list.mapNotNull { f -> f.props["seq"]?.toLongOrNull()?.let { it to f } }.filter { it.first > cursor }.sortedBy { it.first }.forEach { (seq, f) ->
                    val msg = SyncJson.decodeFromString(Msg.serializer(), String(crypto.open(download(f.id), f.name.toByteArray())))
                    if (msg is Msg.Changes) { incoming += engine.merge(msg.set); received += msg.set.size }
                    cursor = seq; repo.db.setMeta("cursor:drive:$dev", seq.toString())
                }
            }

        // 2) push what changed here since the last push
        val snapshot = now()
        val since = repo.db.getMeta("drive:pushedAt")?.toLongOrNull() ?: -1
        val out = repo.db.changesSince(since)
        if (out.size > 0) {
            val seq = (repo.db.getMeta("drive:seq")?.toLongOrNull() ?: 0) + 1
            val name = "$me-$seq.nzc"
            val bytes = crypto.seal(SyncJson.encodeToString(Msg.serializer(), Msg.Changes(out, now())).toByteArray(), name.toByteArray())
            create(name, mapOf("kind" to "changes", "device" to me, "seq" to seq.toString()), bytes)
            repo.db.setMeta("drive:seq", seq.toString())
        }
        repo.db.setMeta("drive:pushedAt", snapshot.toString())

        // 3) attachments both ways
        val remoteAtt = files.filter { it.props["kind"] == "att" }.associateBy { it.props["name"] ?: it.name.removePrefix("att-") }
        var filesIn = 0
        repo.db.allAttachments().forEach { a ->
            val f = repo.attachmentFile(a)
            val r = remoteAtt[a.displayName]
            if (f.exists() && r == null) create("att-${a.displayName}", mapOf("kind" to "att", "name" to a.displayName), crypto.seal(f.readBytes(), a.displayName.toByteArray()))
            else if (!f.exists() && r != null) { f.writeBytes(crypto.open(download(r.id), a.displayName.toByteArray())); filesIn++ }
        }

        repo.db.setMeta("drive:lastSync", now().toString())
        repo.db.setMeta("lastSync", now().toString())
        repo.changed()
        return SyncSummary(peerName = "Google Drive", route = Route.DRIVE.name, at = now(), tookMs = now() - started,
            added = incoming.count { it.first == ChangeKind.NEW }, done = incoming.count { it.first == ChangeKind.DONE },
            deleted = incoming.count { it.first == ChangeKind.DELETED }, edited = incoming.count { it.first == ChangeKind.EDITED },
            lines = incoming.take(50).map { ChangeLine(it.first.name, it.second, true) }, filesReceived = filesIn)
    }

    private fun req(url: String) = HttpRequest.newBuilder(URI(url)).header("Authorization", "Bearer ${token()}").timeout(Duration.ofMinutes(2))

    private fun list(): List<Remote> {
        val all = mutableListOf<Remote>(); var page: String? = null
        do {
            val url = "$api?spaces=appDataFolder&pageSize=1000&fields=" + URLEncoder.encode("nextPageToken,files(id,name,appProperties)", "UTF-8") +
                (page?.let { "&pageToken=" + URLEncoder.encode(it, "UTF-8") } ?: "")
            val r = http.send(req(url).GET().build(), HttpResponse.BodyHandlers.ofString())
            check(r.statusCode() == 200) { "drive list ${r.statusCode()}: ${r.body().take(200)}" }
            val o = Json.parseToJsonElement(r.body()).jsonObject
            o["files"]?.jsonArray?.forEach { f -> val j = f.jsonObject
                all += Remote(j["id"]!!.jsonPrimitive.content, j["name"]!!.jsonPrimitive.content,
                    j["appProperties"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap()) }
            page = o["nextPageToken"]?.jsonPrimitive?.content
        } while (page != null)
        return all
    }

    private fun download(id: String): ByteArray {
        val r = http.send(req("$api/$id?alt=media").GET().build(), HttpResponse.BodyHandlers.ofByteArray())
        check(r.statusCode() == 200) { "drive get ${r.statusCode()}" }
        return r.body()
    }

    private fun create(name: String, props: Map<String, String>, bytes: ByteArray) {
        val meta = buildJsonObject { put("name", name); putJsonArray("parents") { add("appDataFolder") }; putJsonObject("appProperties") { props.forEach { (k, v) -> put(k, v) } } }
        val boundary = "nz" + System.nanoTime()
        val body = java.io.ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray())
            write(bytes); write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()
        val r = http.send(req(upload).header("Content-Type", "multipart/related; boundary=$boundary").POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(),
            HttpResponse.BodyHandlers.ofString())
        check(r.statusCode() in 200..299) { "drive upload ${r.statusCode()}: ${r.body().take(200)}" }
    }
}
