package com.nazzemli.app.sync
// منسوخ من نسخة الحاسوب (sync-spec/kotlin). أي تغيير بالبروتوكول لازم يصير بالطرفين.

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/** The phone's side, in plain JVM code so the Android app can use the same file. */
object LanClient {
    fun sync(repo: SyncRepo, engine: SyncEngine, qrText: String, myName: String, onProgress: (Progress) -> Unit = {}, onSocket: (Socket) -> Unit = {}): SyncSummary {
        val code = SyncJson.decodeFromString(PairingCode.serializer(), qrText)
        require(System.currentTimeMillis() < code.x) { "QR expired" }
        var last: Exception? = null
        for (ip in code.ips) {
            try {
                Socket().use { s ->
                    onSocket(s)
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
