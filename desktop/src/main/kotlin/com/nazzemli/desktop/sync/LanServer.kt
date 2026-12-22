package com.nazzemli.desktop.sync

import com.nazzemli.desktop.data.Repo
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

/**
 * The computer's side of Wi-Fi sync: opens a port for two minutes, shows a QR with the
 * addresses and a fresh secret, and syncs with the first phone that proves it read the QR.
 */
class LanServer(private val repo: Repo, private val engine: SyncEngine, private val computerName: String) {
    @Volatile private var server: ServerSocket? = null

    data class Session(val code: PairingCode, val qrText: String)

    fun start(
        validMs: Long = 120_000,
        onProgress: (Progress) -> Unit,
        onDone: (SyncSummary) -> Unit,
        onError: (Throwable) -> Unit,
    ): Session {
        stop()
        val ss = ServerSocket()
        ss.reuseAddress = true
        ss.bind(InetSocketAddress(PREFERRED_PORT).takeIf { portFree(PREFERRED_PORT) } ?: InetSocketAddress(0))
        server = ss
        val secret = Crypto.randomSecret()
        val code = PairingCode(n = computerName, d = repo.deviceId, ips = lanAddresses(), port = ss.localPort, k = Crypto.b64(secret), x = System.currentTimeMillis() + validMs)
        val crypto = Crypto(secret)
        thread(name = "lan-sync", isDaemon = true) {
            try {
                ss.soTimeout = validMs.toInt()
                while (true) {
                    val sock: Socket = try { ss.accept() } catch (e: SocketTimeoutException) { onError(TimeoutException()); break }
                    sock.soTimeout = 60_000
                    try {
                        val ins = DataInputStream(BufferedInputStream(sock.getInputStream()))
                        val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                        val summary = engine.runSession(crypto, ins, out, first = false, myName = computerName, platform = "windows",
                            route = Route.WIFI, driveKey = driveKey(), progress = onProgress)
                        onDone(summary)
                        break
                    } catch (e: javax.crypto.AEADBadTagException) {
                        // someone without the QR secret: ignore and keep waiting
                    } catch (e: Exception) {
                        onError(e); break
                    } finally { runCatching { sock.close() } }
                }
            } finally { stop() }
        }
        val text = SyncJson.encodeToString(PairingCode.serializer(), code)
        System.getProperty("nazzemli.debugQrFile")?.let { java.io.File(it).writeText(text) }
        return Session(code, text)
    }

    fun stop() { runCatching { server?.close() }; server = null }

    /** The long-term key the two devices share for encrypted Google Drive sync. Made once, sent to the phone on each Wi-Fi sync. */
    fun driveKey(): String = repo.db.getMeta("driveKey") ?: Crypto.b64(Crypto.randomSecret()).also { repo.db.setMeta("driveKey", it) }

    class TimeoutException : Exception("QR expired")

    companion object {
        const val PREFERRED_PORT = 47231

        private fun portFree(p: Int) = runCatching { ServerSocket(p).close(); true }.getOrDefault(false)

        fun lanAddresses(): List<String> = System.getProperty("nazzemli.lanIp")?.let { listOf(it) } ?: NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .sortedBy { n -> val nm = (n.displayName + n.name).lowercase(); if ("wi" in nm || "wlan" in nm || "wireless" in nm) 0 else if ("vbox" in nm || "vmware" in nm || "hyper-v" in nm || "docker" in nm || "wsl" in nm) 2 else 1 }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .map { it.hostAddress }
            .distinct()
    }
}

/** The phone's side, in plain JVM code so the Android app can use the same file. */
object LanClient {
    fun sync(repo: Repo, engine: SyncEngine, qrText: String, myName: String, onProgress: (Progress) -> Unit = {}): SyncSummary {
        val code = SyncJson.decodeFromString(PairingCode.serializer(), qrText)
        require(System.currentTimeMillis() < code.x) { "QR expired" }
        var last: Exception? = null
        for (ip in code.ips) {
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ip, code.port), 3000)
                    s.soTimeout = 60_000
                    val ins = DataInputStream(BufferedInputStream(s.getInputStream()))
                    val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                    return engine.runSession(Crypto(Crypto.unb64(code.k)), ins, out, first = true, myName = myName, platform = "android",
                        route = Route.WIFI, driveKey = null, onPeerKey = { repo.db.setMeta("driveKey", it) }, progress = onProgress)
                }
            } catch (e: java.io.IOException) { last = e }
        }
        throw last ?: IllegalStateException("no address")
    }
}
