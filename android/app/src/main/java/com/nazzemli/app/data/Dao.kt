package com.nazzemli.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/*
 * الحذف هون "علامة" (deleted = 1) مو حذف فعلي، لحتى يوصل الحذف للحاسوب بالمزامنة.
 * كل استعلامات العرض بتفلتر deleted = 0.
 * changedSince() بترجع كل شي تغيّر بعد وقت معيّن (حتى المحذوف) للمزامنة.
 */

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE isArchived = 0 AND deleted = 0 ORDER BY createdAt")
    fun observeActive(): Flow<List<Project>>

    @Query("SELECT * FROM projects WHERE deleted = 0")
    suspend fun all(): List<Project>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observe(id: String): Flow<Project?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: String): Project?

    @Upsert suspend fun put(p: Project)
    @Upsert suspend fun putAll(list: List<Project>)

    @Query("SELECT * FROM projects WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Project>

    @Query("DELETE FROM projects")
    suspend fun clear()
}

@Dao
interface PersonDao {
    @Query("SELECT * FROM people WHERE isActive = 1 AND deleted = 0 ORDER BY name")
    fun observeActive(): Flow<List<Person>>

    @Query("SELECT * FROM people WHERE deleted = 0")
    suspend fun all(): List<Person>

    @Query("SELECT * FROM people WHERE id = :id")
    fun observe(id: String): Flow<Person?>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun get(id: String): Person?

    @Upsert suspend fun put(p: Person)
    @Upsert suspend fun putAll(list: List<Person>)

    @Query("SELECT * FROM people WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Person>

    @Query("DELETE FROM people")
    suspend fun clear()
}

@Dao
interface ItemDao {
    @Transaction
    @Query("SELECT * FROM items WHERE status != 'CANCELLED' AND deleted = 0 ORDER BY CASE WHEN deadlineAt IS NULL THEN 1 ELSE 0 END, deadlineAt, createdAt DESC")
    fun observeAll(): Flow<List<ItemFull>>

    @Transaction
    @Query("SELECT * FROM items WHERE id = :id AND deleted = 0")
    fun observe(id: String): Flow<ItemFull?>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun get(id: String): Item?

    @Query("SELECT * FROM items WHERE deleted = 0")
    suspend fun all(): List<Item>

    @Query("SELECT COUNT(*) FROM items WHERE deleted = 0 AND status IN ('NEW','IN_PROGRESS') AND deadlineAt IS NOT NULL AND deadlineAt < :endOfDay")
    suspend fun countDueBy(endOfDay: Long): Int

    @Upsert suspend fun put(item: Item)
    @Upsert suspend fun putAll(list: List<Item>)

    @Query("SELECT * FROM items WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Item>

    @Query("DELETE FROM items")
    suspend fun clear()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE itemId = :itemId AND deleted = 0 ORDER BY remindAt")
    fun observeForItem(itemId: String): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE itemId = :itemId AND deleted = 0")
    suspend fun forItem(itemId: String): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: String): Reminder?

    @Query("SELECT * FROM reminders WHERE isFired = 0 AND deleted = 0")
    suspend fun pending(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE deleted = 0")
    suspend fun all(): List<Reminder>

    @Upsert suspend fun put(r: Reminder)
    @Upsert suspend fun putAll(list: List<Reminder>)

    @Query("UPDATE reminders SET deleted = 1, updatedAt = :now WHERE itemId = :itemId AND deleted = 0")
    suspend fun deleteForItem(itemId: String, now: Long = nowMs())

    @Query("SELECT * FROM reminders WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Reminder>

    @Query("DELETE FROM reminders")
    suspend fun clear()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE itemId = :itemId AND deleted = 0 ORDER BY createdAt")
    fun observeForItem(itemId: String): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE itemId = :itemId AND deleted = 0")
    suspend fun forItem(itemId: String): List<Attachment>

    @Query("SELECT * FROM attachments WHERE id = :id")
    suspend fun get(id: String): Attachment?

    @Query("SELECT * FROM attachments WHERE deleted = 0")
    suspend fun all(): List<Attachment>

    @Upsert suspend fun put(a: Attachment)
    @Upsert suspend fun putAll(list: List<Attachment>)

    @Query("SELECT * FROM attachments WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Attachment>

    @Query("DELETE FROM attachments")
    suspend fun clear()
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity WHERE itemId = :itemId AND deleted = 0 ORDER BY at DESC")
    fun observeForItem(itemId: String): Flow<List<Activity>>

    @Query("SELECT * FROM activity WHERE deleted = 0")
    suspend fun all(): List<Activity>

    @Query("SELECT * FROM activity WHERE id = :id")
    suspend fun get(id: String): Activity?

    @Upsert suspend fun put(a: Activity)
    @Upsert suspend fun putAll(list: List<Activity>)

    @Query("UPDATE activity SET deleted = 1, updatedAt = :now WHERE itemId = :itemId AND deleted = 0")
    suspend fun deleteForItem(itemId: String, now: Long = nowMs())

    @Query("SELECT * FROM activity WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Activity>

    @Query("DELETE FROM activity")
    suspend fun clear()
}

@Dao
interface StepDao {
    @Query("SELECT * FROM steps WHERE itemId = :itemId AND deleted = 0 ORDER BY position, updatedAt")
    fun observeForItem(itemId: String): Flow<List<Step>>

    @Query("SELECT * FROM steps WHERE itemId = :itemId AND deleted = 0 ORDER BY position, updatedAt")
    suspend fun forItem(itemId: String): List<Step>

    /** عدد الخطوات المنجزة والكلية لكل مهمة، لعرض "2 من 5" بالقوائم */
    @Query("SELECT itemId, SUM(done) AS done, COUNT(*) AS total FROM steps WHERE deleted = 0 GROUP BY itemId")
    fun observeCounts(): Flow<List<StepCount>>

    @Query("SELECT * FROM steps WHERE id = :id")
    suspend fun get(id: String): Step?

    @Query("SELECT * FROM steps WHERE deleted = 0")
    suspend fun all(): List<Step>

    @Upsert suspend fun put(s: Step)
    @Upsert suspend fun putAll(list: List<Step>)

    @Query("UPDATE steps SET deleted = 1, updatedAt = :now WHERE itemId = :itemId AND deleted = 0")
    suspend fun deleteForItem(itemId: String, now: Long = nowMs())

    @Query("SELECT * FROM steps WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<Step>

    @Query("DELETE FROM steps")
    suspend fun clear()
}

data class StepCount(val itemId: String, val done: Int, val total: Int)

@Dao
interface LinkDao {
    @Query("SELECT * FROM item_links WHERE deleted = 0")
    fun observeAll(): Flow<List<ItemLink>>

    @Query("SELECT * FROM item_links WHERE deleted = 0")
    suspend fun all(): List<ItemLink>

    @Query("SELECT * FROM item_links WHERE id = :id")
    suspend fun get(id: String): ItemLink?

    @Query("SELECT * FROM item_links WHERE deleted = 0 AND blockerId = :blocker AND blockedId = :blocked LIMIT 1")
    suspend fun find(blocker: String, blocked: String): ItemLink?

    @Upsert suspend fun put(l: ItemLink)
    @Upsert suspend fun putAll(list: List<ItemLink>)

    @Query("UPDATE item_links SET deleted = 1, updatedAt = :now WHERE (blockerId = :itemId OR blockedId = :itemId) AND deleted = 0")
    suspend fun deleteForItem(itemId: String, now: Long = nowMs())

    @Query("SELECT * FROM item_links WHERE updatedAt > :t")
    suspend fun changedSince(t: Long): List<ItemLink>

    @Query("DELETE FROM item_links")
    suspend fun clear()
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(m: Meta)

    @Query("SELECT value FROM meta WHERE `key` = :key")
    fun observe(key: String): Flow<String?>

    @Query("DELETE FROM meta WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("SELECT value FROM meta WHERE `key` LIKE :pattern")
    suspend fun valuesWithPrefix(pattern: String): List<String>

    @Query("SELECT value FROM meta WHERE `key` LIKE :pattern")
    fun observeWithPrefix(pattern: String): Flow<List<String>>
}
