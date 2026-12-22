package com.nazzemli.desktop.sync

import com.nazzemli.desktop.data.ChangeSet
import com.nazzemli.desktop.data.Item
import com.nazzemli.desktop.data.ItemStatus
import com.nazzemli.desktop.data.Repo
import com.nazzemli.desktop.data.now
import kotlinx.serialization.Serializable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Base64

enum class ChangeKind { NEW, DONE, DELETED, EDITED }
enum class Route { WIFI, DRIVE }

@Serializable
data class ChangeLine(val kind: String, val title: String, val fromPeer: Boolean)

@Serializable
data class PeerInfo(val id: String, val name: String, val platform: String, val lastSync: Long)

@Serializable
data class SyncSummary(
    val peerName: String,
    val route: String,
    val at: Long,
    val tookMs: Long,
    val added: Int = 0,
    val done: Int = 0,
    val deleted: Int = 0,
    val edited: Int = 0,
    val lines: List<ChangeLine> = emptyList(),
    val filesReceived: Int = 0,
) {
    val total get() = added + done + deleted + edited
}

data class Progress(val stage: Stage, val tasksDone: Int = 0, val tasksTotal: Int = 0, val filesDone: Int = 0, val filesTotal: Int = 0) {
    enum class Stage { CONNECTING, TASKS, FILES, DONE }
}

/** Merging and the session itself. The same code runs on both ends; only who speaks first differs. */
class SyncEngine(private val repo: Repo) {
    private val db get() = repo.db

    fun peers(): List<PeerInfo> = db.query("SELECT value FROM meta WHERE key LIKE 'peer:%'") { it.getString(1) }
        .mapNotNull { runCatching { SyncJson.decodeFromString(PeerInfo.serializer(), it) }.getOrNull() }.sortedByDescending { it.lastSync }
    fun forget(peerId: String) { db.update("DELETE FROM meta WHERE key=? OR key=?", "peer:$peerId", "cursor:$peerId") }

    fun cursorFor(peer: String): Long = db.getMeta("cursor:$peer")?.toLongOrNull() ?: 0L
    fun setCursor(peer: String, t: Long) = db.setMeta("cursor:$peer", t.toString())

    /** Applies the peer's rows where they are newer. Returns what changed, for the summary. */
    fun merge(set: ChangeSet): List<Pair<ChangeKind, String>> {
        val out = mutableListOf<Pair<ChangeKind, String>>()
        db.tx {
            set.projects.forEach { r -> val l = db.project(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
            set.people.forEach { r -> val l = db.person(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
            set.items.forEach { r ->
                val l = db.item(r.id)
                if (l == null || r.updatedAt > l.updatedAt) {
                    db.put(r)
                    kindOf(l, r)?.let { out += it to r.title }
                }
            }
            set.reminders.forEach { r -> val l = db.reminder(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
            set.attachments.forEach { r -> val l = db.attachment(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
            set.activity.forEach { r -> val l = db.activityRow(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
            set.steps.forEach { r -> val l = db.step(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
            set.links.forEach { r -> val l = db.link(r.id); if (l == null || r.updatedAt > l.updatedAt) db.put(r) }
        }
        if (out.isNotEmpty() || set.size > 0) repo.changed()
        return out
    }

    private fun kindOf(local: Item?, incoming: Item): ChangeKind? = when {
        local == null -> if (incoming.deleted) null else ChangeKind.NEW
        incoming.deleted && !local.deleted -> ChangeKind.DELETED
        incoming.status == ItemStatus.DONE && local.status != ItemStatus.DONE -> ChangeKind.DONE
        else -> ChangeKind.EDITED
    }

    /** What our own changes look like to the summary (the peer will see them as new/done/...). */
    private fun describeOutgoing(set: ChangeSet, peerKnows: (String) -> Boolean): List<Pair<ChangeKind, String>> =
        set.items.mapNotNull { i ->
            val k = when {
                i.deleted -> ChangeKind.DELETED
                i.status == ItemStatus.DONE && (i.completedAt ?: 0) >= i.createdAt && peerKnows(i.id) -> ChangeKind.DONE
                !peerKnows(i.id) -> ChangeKind.NEW
                else -> ChangeKind.EDITED
            }
            k to i.title
        }

    private fun missingFiles(): List<String> =
        db.allAttachments().flatMap { listOfNotNull(it.fileName, it.annotatedName) }.distinct().filter { !File(repo.attachDir, it).exists() }

    /**
     * Runs one session on an open, already-keyed connection.
     * [first]: true on the side that speaks first (the phone).
     */
    fun runSession(
        crypto: Crypto, ins: DataInputStream, out: DataOutputStream, first: Boolean,
        myName: String, platform: String, route: Route, driveKey: String?,
        onPeerKey: (String) -> Unit = {}, progress: (Progress) -> Unit = {},
    ): SyncSummary {
        val started = now()
        fun send(m: Msg) = crypto.write(out, SyncJson.encodeToString(Msg.serializer(), m).toByteArray())
        fun recv(): Msg = SyncJson.decodeFromString(Msg.serializer(), String(crypto.read(ins)))

        progress(Progress(Progress.Stage.CONNECTING))
        val hello = Msg.Hello(repo.deviceId, myName, platform, driveKey = driveKey)
        val peer: Msg.Hello
        if (first) { send(hello); peer = recv() as Msg.Hello } else { peer = recv() as Msg.Hello; send(hello) }
        peer.driveKey?.let(onPeerKey)

        val since = cursorFor(peer.deviceId)
        val snapshotAt = now()
        val mine = db.changesSince(since)
        progress(Progress(Progress.Stage.TASKS, 0, mine.items.size))

        val theirs: ChangeSet
        if (first) { send(Msg.Changes(mine, snapshotAt)); theirs = (recv() as Msg.Changes).set }
        else { theirs = (recv() as Msg.Changes).set; send(Msg.Changes(mine, snapshotAt)) }

        val theirIds = theirs.items.map { it.id }.toSet()
        val incoming = merge(theirs)
        val outgoingLines = describeOutgoing(mine.copy(items = mine.items.filter { it.id !in theirIds })) { id -> since > 0 && db.item(id)?.createdAt?.let { it <= since } == true }
        progress(Progress(Progress.Stage.TASKS, theirs.items.size + mine.items.size, theirs.items.size + mine.items.size))

        // ---- files ----
        val want = missingFiles()
        val peerWant: List<String>
        if (first) { send(Msg.Want(want)); peerWant = (recv() as Msg.Want).files } else { peerWant = (recv() as Msg.Want).files; send(Msg.Want(want)) }
        val total = want.size + peerWant.size
        var doneFiles = 0
        progress(Progress(Progress.Stage.FILES, filesDone = 0, filesTotal = total))

        fun sendFiles() {
            peerWant.forEach { name ->
                val f = File(repo.attachDir, name)
                if (!f.exists() || f.parentFile.canonicalPath != repo.attachDir.canonicalPath) return@forEach
                val chunk = 512 * 1024
                f.inputStream().use { s ->
                    val len = f.length(); var idx = 0; var sent = 0L
                    do {
                        val buf = s.readNBytes(chunk); sent += buf.size
                        send(Msg.File(name, idx++, sent >= len, Base64.getEncoder().encodeToString(buf)))
                    } while (sent < len)
                }
                doneFiles++; progress(Progress(Progress.Stage.FILES, filesDone = doneFiles, filesTotal = total))
            }
            send(Msg.FilesDone)
        }
        var received = 0
        fun recvFiles() {
            val parts = mutableMapOf<String, java.io.OutputStream>()
            while (true) {
                when (val m = recv()) {
                    is Msg.File -> {
                        val safe = File(m.name).name
                        if (safe !in want) continue
                        val tmp = File(repo.attachDir, "$safe.part")
                        val os = parts.getOrPut(safe) { tmp.outputStream() }
                        os.write(Base64.getDecoder().decode(m.data))
                        if (m.last) {
                            os.close(); parts.remove(safe)
                            tmp.renameTo(File(repo.attachDir, safe)); received++; doneFiles++
                            progress(Progress(Progress.Stage.FILES, filesDone = doneFiles, filesTotal = total))
                        }
                    }
                    Msg.FilesDone -> break
                    else -> error("unexpected $m")
                }
            }
            parts.values.forEach { it.close() }
        }
        if (first) { sendFiles(); recvFiles() } else { recvFiles(); sendFiles() }

        if (first) { send(Msg.Bye); recv() } else { recv(); send(Msg.Bye) }
        setCursor(peer.deviceId, snapshotAt)
        db.setMeta("lastSync", now().toString())
        db.setMeta("lastPeer", peer.name)
        db.setMeta("peer:${peer.deviceId}", SyncJson.encodeToString(PeerInfo.serializer(), PeerInfo(peer.deviceId, peer.name, peer.platform, now())))
        repo.changed()

        val all = incoming.map { Triple(it.first, it.second, true) } + outgoingLines.map { Triple(it.first, it.second, false) }
        val summary = SyncSummary(
            peerName = peer.name, route = route.name, at = now(), tookMs = now() - started,
            added = all.count { it.first == ChangeKind.NEW }, done = all.count { it.first == ChangeKind.DONE },
            deleted = all.count { it.first == ChangeKind.DELETED }, edited = all.count { it.first == ChangeKind.EDITED },
            lines = all.take(50).map { ChangeLine(it.first.name, it.second, it.third) }, filesReceived = received,
        )
        db.setMeta("lastSummary", SyncJson.encodeToString(SyncSummary.serializer(), summary))
        progress(Progress(Progress.Stage.DONE))
        return summary
    }
}
