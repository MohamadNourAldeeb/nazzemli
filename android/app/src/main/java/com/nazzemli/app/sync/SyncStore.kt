package com.nazzemli.app.sync

import com.nazzemli.app.data.Activity
import com.nazzemli.app.data.AppDatabase
import com.nazzemli.app.data.Attachment
import com.nazzemli.app.data.Item
import com.nazzemli.app.data.ItemLink
import com.nazzemli.app.data.Meta
import com.nazzemli.app.data.Person
import com.nazzemli.app.data.Project
import com.nazzemli.app.data.Reminder
import com.nazzemli.app.data.Step
import androidx.room.withTransaction
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * الواجهة اللي بيحتاجها محرك المزامنة من قاعدة البيانات. المحرك نفسه (SyncEngine) منسوخ من نسخة الحاسوب
 * ومكتوب بشكل متزامن، فهون منلف استعلامات Room بـ runBlocking (المزامنة كلها بتشتغل على خيط IO).
 */
interface SyncDb {
    fun getMeta(key: String): String?
    fun setMeta(key: String, value: String)
    fun deleteMeta(key: String)
    fun metaValues(prefix: String): List<String>
    fun tx(block: () -> Unit)
    fun changesSince(t: Long): ChangeSet
    fun allAttachments(): List<Attachment>
    fun item(id: String): Item?
    fun project(id: String): Project?
    fun person(id: String): Person?
    fun reminder(id: String): Reminder?
    fun attachment(id: String): Attachment?
    fun activityRow(id: String): Activity?
    fun step(id: String): Step?
    fun link(id: String): ItemLink?
    fun put(r: Project); fun put(r: Person); fun put(r: Item); fun put(r: Reminder)
    fun put(r: Attachment); fun put(r: Activity); fun put(r: Step); fun put(r: ItemLink)
}

class SyncRepo(val db: SyncDb, val attachDir: File, private val onChanged: () -> Unit = {}) {
    /** معرّف هالجهاز، بينعمل مرة وحدة */
    val deviceId: String get() = db.getMeta("deviceId") ?: com.nazzemli.app.data.newId().also { db.setMeta("deviceId", it) }
    fun changed() = onChanged()
}

/** قاعدة Room الحقيقية */
class RoomSyncDb(private val d: AppDatabase) : SyncDb {
    private fun <T> b(f: suspend () -> T): T = runBlocking { f() }
    override fun getMeta(key: String) = b { d.meta().get(key) }
    override fun setMeta(key: String, value: String) = b { d.meta().set(Meta(key, value)) }
    override fun deleteMeta(key: String) = b { d.meta().delete(key) }
    override fun metaValues(prefix: String) = b { d.meta().valuesWithPrefix("$prefix%") }
    override fun tx(block: () -> Unit) {
        // block متزامن وبيستدعي runBlocking جوّاه، فمنستعمل المعاملة العادية على نفس الخيط
        d.runInTransaction(block)
    }
    override fun changesSince(t: Long) = b {
        ChangeSet(
            projects = d.projects().changedSince(t), people = d.people().changedSince(t), items = d.items().changedSince(t),
            reminders = d.reminders().changedSince(t), attachments = d.attachments().changedSince(t),
            activity = d.activity().changedSince(t), steps = d.steps().changedSince(t), links = d.links().changedSince(t),
        )
    }
    override fun allAttachments() = b { d.attachments().all() }
    override fun item(id: String) = b { d.items().get(id) }
    override fun project(id: String) = b { d.projects().get(id) }
    override fun person(id: String) = b { d.people().get(id) }
    override fun reminder(id: String) = b { d.reminders().get(id) }
    override fun attachment(id: String) = b { d.attachments().get(id) }
    override fun activityRow(id: String) = b { d.activity().get(id) }
    override fun step(id: String) = b { d.steps().get(id) }
    override fun link(id: String) = b { d.links().get(id) }
    override fun put(r: Project) = b { d.projects().put(r) }
    override fun put(r: Person) = b { d.people().put(r) }
    override fun put(r: Item) = b { d.items().put(r) }
    override fun put(r: Reminder) = b { d.reminders().put(r) }
    override fun put(r: Attachment) = b { d.attachments().put(r) }
    override fun put(r: Activity) = b { d.activity().put(r) }
    override fun put(r: Step) = b { d.steps().put(r) }
    override fun put(r: ItemLink) = b { d.links().put(r) }
}
