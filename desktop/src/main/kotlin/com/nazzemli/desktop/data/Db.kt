package com.nazzemli.desktop.data

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types

/** SQLite on disk. One connection, guarded by a lock: the app is small and single-user. */
class Db(file: File) {
    private val conn: Connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
    fun close() = synchronized(this) { conn.close() }
    private val lock = Any()

    init {
        exec("PRAGMA journal_mode=WAL")
        exec("PRAGMA foreign_keys=OFF")
        migrate()
    }

    private fun exec(sql: String) = conn.createStatement().use { it.execute(sql) }

    private fun migrate() {
        val v = conn.createStatement().use { s -> s.executeQuery("PRAGMA user_version").use { it.next(); it.getInt(1) } }
        if (v < 1) {
            exec("""CREATE TABLE IF NOT EXISTS projects(id TEXT PRIMARY KEY, name TEXT NOT NULL, color INTEGER NOT NULL,
                isArchived INTEGER NOT NULL DEFAULT 0, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("""CREATE TABLE IF NOT EXISTS people(id TEXT PRIMARY KEY, name TEXT NOT NULL, role TEXT, phone TEXT, color INTEGER NOT NULL,
                isActive INTEGER NOT NULL DEFAULT 1, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("""CREATE TABLE IF NOT EXISTS items(id TEXT PRIMARY KEY, title TEXT NOT NULL, notes TEXT NOT NULL DEFAULT '',
                type TEXT NOT NULL, status TEXT NOT NULL, priority TEXT NOT NULL, projectId TEXT, assigneeId TEXT, deadlineAt INTEGER,
                source TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, completedAt INTEGER, deleted INTEGER NOT NULL DEFAULT 0, recurrence TEXT)""")
            exec("CREATE INDEX IF NOT EXISTS items_status ON items(status)")
            exec("CREATE INDEX IF NOT EXISTS items_deadline ON items(deadlineAt)")
            exec("""CREATE TABLE IF NOT EXISTS reminders(id TEXT PRIMARY KEY, itemId TEXT NOT NULL, kind TEXT NOT NULL, offsetMinutes INTEGER,
                remindAt INTEGER NOT NULL, isFired INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("""CREATE TABLE IF NOT EXISTS attachments(id TEXT PRIMARY KEY, itemId TEXT NOT NULL, kind TEXT NOT NULL, fileName TEXT NOT NULL,
                annotatedName TEXT, sha256 TEXT NOT NULL DEFAULT '', createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("""CREATE TABLE IF NOT EXISTS activity(id TEXT PRIMARY KEY, itemId TEXT NOT NULL, text TEXT NOT NULL, at INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("""CREATE TABLE IF NOT EXISTS steps(id TEXT PRIMARY KEY, itemId TEXT NOT NULL, text TEXT NOT NULL, done INTEGER NOT NULL DEFAULT 0,
                position INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("""CREATE TABLE IF NOT EXISTS item_links(id TEXT PRIMARY KEY, blockerId TEXT NOT NULL, blockedId TEXT NOT NULL,
                updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
            exec("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            for (t in listOf("projects", "people", "items", "reminders", "attachments", "activity"))
                exec("CREATE INDEX IF NOT EXISTS ${t}_upd ON $t(updatedAt)")
            exec("PRAGMA user_version=1")
        }
        if (v < 2) {
            exec("ALTER TABLE people ADD COLUMN team TEXT")
            exec("PRAGMA user_version=2")
        }
    }

    fun <T> tx(block: () -> T): T = synchronized(lock) {
        conn.autoCommit = false
        try { block().also { conn.commit() } } catch (e: Throwable) { conn.rollback(); throw e } finally { conn.autoCommit = true }
    }

    private fun PreparedStatement.bind(args: Array<out Any?>) = args.forEachIndexed { i, a ->
        when (a) {
            null -> setNull(i + 1, Types.NULL)
            is String -> setString(i + 1, a)
            is Long -> setLong(i + 1, a)
            is Int -> setInt(i + 1, a)
            is Boolean -> setInt(i + 1, if (a) 1 else 0)
            is Enum<*> -> setString(i + 1, a.name)
            else -> setString(i + 1, a.toString())
        }
    }

    fun update(sql: String, vararg args: Any?): Int = synchronized(lock) {
        conn.prepareStatement(sql).use { it.bind(args); it.executeUpdate() }
    }

    fun <T> query(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> = synchronized(lock) {
        conn.prepareStatement(sql).use { st ->
            st.bind(args)
            st.executeQuery().use { rs -> buildList { while (rs.next()) add(map(rs)) } }
        }
    }

    // ---- meta ----
    fun getMeta(key: String): String? = query("SELECT value FROM meta WHERE key=?", key) { it.getString(1) }.firstOrNull()
    fun setMeta(key: String, value: String) { update("INSERT INTO meta(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value", key, value) }

    // ---- row mappers ----
    private fun ResultSet.lnull(c: String): Long? = getLong(c).let { if (wasNull()) null else it }
    private fun ResultSet.inull(c: String): Int? = getInt(c).let { if (wasNull()) null else it }
    private fun ResultSet.b(c: String) = getInt(c) != 0

    val mapProject: (ResultSet) -> Project = { r -> Project(r.getString("id"), r.getString("name"), r.getLong("color"), r.b("isArchived"), r.getLong("createdAt"), r.getLong("updatedAt"), r.b("deleted")) }
    val mapPerson: (ResultSet) -> Person = { r -> Person(r.getString("id"), r.getString("name"), r.getString("role"), r.getString("phone"), r.getLong("color"), r.b("isActive"), r.getLong("updatedAt"), r.b("deleted"), r.getString("team")) }
    val mapItem: (ResultSet) -> Item = { r ->
        Item(r.getString("id"), r.getString("title"), r.getString("notes"), ItemType.valueOf(r.getString("type")), ItemStatus.valueOf(r.getString("status")),
            Priority.valueOf(r.getString("priority")), r.getString("projectId"), r.getString("assigneeId"), r.lnull("deadlineAt"), r.getString("source"),
            r.getLong("createdAt"), r.getLong("updatedAt"), r.lnull("completedAt"), r.b("deleted"), r.getString("recurrence"))
    }
    val mapReminder: (ResultSet) -> Reminder = { r -> Reminder(r.getString("id"), r.getString("itemId"), ReminderKind.valueOf(r.getString("kind")), r.inull("offsetMinutes"), r.getLong("remindAt"), r.b("isFired"), r.getLong("updatedAt"), r.b("deleted")) }
    val mapAttachment: (ResultSet) -> Attachment = { r -> Attachment(r.getString("id"), r.getString("itemId"), AttachmentKind.valueOf(r.getString("kind")), r.getString("fileName"), r.getString("annotatedName"), r.getString("sha256"), r.getLong("createdAt"), r.getLong("updatedAt"), r.b("deleted")) }
    val mapActivity: (ResultSet) -> Activity = { r -> Activity(r.getString("id"), r.getString("itemId"), r.getString("text"), r.getLong("at"), r.getLong("updatedAt"), r.b("deleted")) }

    val mapStep: (ResultSet) -> Step = { r -> Step(r.getString("id"), r.getString("itemId"), r.getString("text"), r.b("done"), r.getInt("position"), r.getLong("updatedAt"), r.b("deleted")) }

    // ---- upserts (used both by the app and by sync) ----
    fun put(p: Project) = update("INSERT OR REPLACE INTO projects VALUES(?,?,?,?,?,?,?)", p.id, p.name, p.color, p.isArchived, p.createdAt, p.updatedAt, p.deleted)
    fun put(p: Person) = update("INSERT OR REPLACE INTO people(id,name,role,phone,color,isActive,updatedAt,deleted,team) VALUES(?,?,?,?,?,?,?,?,?)", p.id, p.name, p.role, p.phone, p.color, p.isActive, p.updatedAt, p.deleted, p.team)
    fun put(i: Item) = update("INSERT OR REPLACE INTO items VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", i.id, i.title, i.notes, i.type, i.status, i.priority,
        i.projectId, i.assigneeId, i.deadlineAt, i.source, i.createdAt, i.updatedAt, i.completedAt, i.deleted, i.recurrence)
    fun put(r: Reminder) = update("INSERT OR REPLACE INTO reminders VALUES(?,?,?,?,?,?,?,?)", r.id, r.itemId, r.kind, r.offsetMinutes, r.remindAt, r.isFired, r.updatedAt, r.deleted)
    fun put(a: Attachment) = update("INSERT OR REPLACE INTO attachments VALUES(?,?,?,?,?,?,?,?,?)", a.id, a.itemId, a.kind, a.fileName, a.annotatedName, a.sha256, a.createdAt, a.updatedAt, a.deleted)
    fun put(a: Activity) = update("INSERT OR REPLACE INTO activity VALUES(?,?,?,?,?,?)", a.id, a.itemId, a.text, a.at, a.updatedAt, a.deleted)

    fun put(s: Step) = update("INSERT OR REPLACE INTO steps VALUES(?,?,?,?,?,?,?)", s.id, s.itemId, s.text, s.done, s.position, s.updatedAt, s.deleted)
    val mapLink: (ResultSet) -> ItemLink = { r -> ItemLink(r.getString("id"), r.getString("blockerId"), r.getString("blockedId"), r.getLong("updatedAt"), r.b("deleted")) }
    fun put(l: ItemLink) = update("INSERT OR REPLACE INTO item_links VALUES(?,?,?,?,?)", l.id, l.blockerId, l.blockedId, l.updatedAt, l.deleted)
    fun links() = query("SELECT * FROM item_links WHERE deleted=0", map = mapLink)
    fun link(id: String) = query("SELECT * FROM item_links WHERE id=?", id, map = mapLink).firstOrNull()
    fun stepsFor(itemId: String) = query("SELECT * FROM steps WHERE itemId=? AND deleted=0 ORDER BY position, updatedAt", itemId, map = mapStep)
    fun step(id: String) = query("SELECT * FROM steps WHERE id=?", id, map = mapStep).firstOrNull()
    fun stepCounts(): Map<String, Pair<Int, Int>> = query("SELECT itemId, SUM(done), COUNT(*) FROM steps WHERE deleted=0 GROUP BY itemId") { it.getString(1) to (it.getInt(2) to it.getInt(3)) }.toMap()

    fun projects(includeDeleted: Boolean = false) = query("SELECT * FROM projects ${if (includeDeleted) "" else "WHERE deleted=0"} ORDER BY createdAt", map = mapProject)
    fun people(includeDeleted: Boolean = false) = query("SELECT * FROM people ${if (includeDeleted) "" else "WHERE deleted=0"} ORDER BY name", map = mapPerson)
    fun items() = query("SELECT * FROM items WHERE deleted=0", map = mapItem)
    fun item(id: String) = query("SELECT * FROM items WHERE id=?", id, map = mapItem).firstOrNull()
    fun project(id: String) = query("SELECT * FROM projects WHERE id=?", id, map = mapProject).firstOrNull()
    fun person(id: String) = query("SELECT * FROM people WHERE id=?", id, map = mapPerson).firstOrNull()
    fun remindersFor(itemId: String) = query("SELECT * FROM reminders WHERE itemId=? AND deleted=0 ORDER BY remindAt", itemId, map = mapReminder)
    fun pendingReminders() = query("SELECT * FROM reminders WHERE deleted=0 AND isFired=0 ORDER BY remindAt", map = mapReminder)
    fun reminder(id: String) = query("SELECT * FROM reminders WHERE id=?", id, map = mapReminder).firstOrNull()
    fun attachmentsFor(itemId: String) = query("SELECT * FROM attachments WHERE itemId=? AND deleted=0 ORDER BY createdAt", itemId, map = mapAttachment)
    fun attachment(id: String) = query("SELECT * FROM attachments WHERE id=?", id, map = mapAttachment).firstOrNull()
    fun allAttachments() = query("SELECT * FROM attachments WHERE deleted=0", map = mapAttachment)
    fun activityFor(itemId: String) = query("SELECT * FROM activity WHERE itemId=? AND deleted=0 ORDER BY at DESC", itemId, map = mapActivity)
    fun activityRow(id: String) = query("SELECT * FROM activity WHERE id=?", id, map = mapActivity).firstOrNull()

    /** Everything that changed after [since], deleted rows included, for sync. */
    fun changesSince(since: Long) = ChangeSet(
        projects = query("SELECT * FROM projects WHERE updatedAt>?", since, map = mapProject),
        people = query("SELECT * FROM people WHERE updatedAt>?", since, map = mapPerson),
        items = query("SELECT * FROM items WHERE updatedAt>?", since, map = mapItem),
        reminders = query("SELECT * FROM reminders WHERE updatedAt>?", since, map = mapReminder),
        attachments = query("SELECT * FROM attachments WHERE updatedAt>?", since, map = mapAttachment),
        activity = query("SELECT * FROM activity WHERE updatedAt>?", since, map = mapActivity),
        steps = query("SELECT * FROM steps WHERE updatedAt>?", since, map = mapStep),
        links = query("SELECT * FROM item_links WHERE updatedAt>?", since, map = mapLink),
    )
}
