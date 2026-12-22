package com.nazzemli.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.DriverManager

/** بيشغّل نقل البيانات من النسخة 1 للنسخة 2 على قاعدة SQLite حقيقية، ومنتأكد إنو الروابط ما ضاعت */
class MigrationSqlTest {
    private fun schema(v: Int) = JSONObject(File("schemas/com.nazzemli.app.data.AppDatabase/$v.json").readText()).getJSONObject("database")

    /** جمل CREATE بالنقل لازم تطابق اللي بتتوقعه Room بالزبط، وإلا التطبيق بيوقع عند الفتح */
    @Test fun createStatementsMatchRoomSchema() {
        val ents = schema(2).getJSONArray("entities")
        for (i in 0 until ents.length()) {
            val e = ents.getJSONObject(i); val t = e.getString("tableName")
            assertTrue("table $t", Migrations.SQL_1_2.contains(e.getString("createSql").replace("\${TABLE_NAME}", t)))
            val idx = e.optJSONArray("indices") ?: continue
            for (j in 0 until idx.length()) assertTrue(Migrations.SQL_1_2.contains(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", t)))
        }
    }

    @Test fun migratesAndKeepsLinks() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { c ->
            val st = c.createStatement()
            val ents = schema(1).getJSONArray("entities")
            for (i in 0 until ents.length()) {
                val e = ents.getJSONObject(i); val t = e.getString("tableName")
                st.execute(e.getString("createSql").replace("\${TABLE_NAME}", t))
                val idx = e.optJSONArray("indices") ?: continue
                for (j in 0 until idx.length()) st.execute(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", t))
            }
            st.execute("INSERT INTO projects VALUES(7,'المتجر',123,0,1000)")
            st.execute("INSERT INTO people VALUES(3,'سامر',NULL,'0999',5,1)")
            st.execute("INSERT INTO items VALUES(1,'زر الدفع','','BUG','NEW','HIGH',7,3,5000,'x',1000,2000,NULL)")
            st.execute("INSERT INTO items VALUES(2,'مهمة','','TASK','DONE','NORMAL',NULL,NULL,NULL,'x',1000,500,1500)")
            st.execute("INSERT INTO reminders VALUES(1,1,'OVERDUE',NULL,6000,0)")
            st.execute("INSERT INTO reminders VALUES(2,99,'OVERDUE',NULL,6000,0)") // يتيم: بينشال
            st.execute("INSERT INTO attachments VALUES(1,1,'IMAGE','/data/user/0/com.nazzemli.app/files/attachments/a_1.jpg','/x/attachments/ann_1.jpg',1000)")
            st.execute("INSERT INTO activity VALUES(1,2,'hi',1200)")

            Migrations.SQL_1_2.forEach { st.execute(it) }

            val item = st.executeQuery("SELECT id, projectId, assigneeId, updatedAt, deleted FROM items WHERE title='زر الدفع'")
            item.next()
            val itemId = item.getString(1)
            assertEquals(36, itemId.length)
            val pid = st.executeQuery("SELECT id FROM projects").let { it.next(); it.getString(1) }
            val uid = st.executeQuery("SELECT id FROM people").let { it.next(); it.getString(1) }
            val again = st.executeQuery("SELECT projectId, assigneeId, updatedAt, deleted FROM items WHERE id='$itemId'"); again.next()
            assertEquals(pid, again.getString(1)); assertEquals(uid, again.getString(2))
            assertEquals(2000L, again.getLong(3)); assertEquals(0, again.getInt(4))
            // updatedAt = max(updatedAt, createdAt)
            val old = st.executeQuery("SELECT updatedAt FROM items WHERE title='مهمة'"); old.next(); assertEquals(1000L, old.getLong(1))

            val rem = st.executeQuery("SELECT COUNT(*), MAX(itemId) FROM reminders"); rem.next()
            assertEquals(1, rem.getInt(1)); assertEquals(itemId, rem.getString(2))
            val att = st.executeQuery("SELECT fileName, annotatedName, itemId FROM attachments"); att.next()
            assertEquals("a_1.jpg", att.getString(1)); assertEquals("ann_1.jpg", att.getString(2)); assertEquals(itemId, att.getString(3))

            val ids = st.executeQuery("SELECT id FROM items").let { r -> buildList { while (r.next()) add(r.getString(1)) } }
            assertNotEquals(ids[0], ids[1])
            val tables = st.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").let { r -> buildList { while (r.next()) add(r.getString(1)) } }
            assertTrue(tables.containsAll(listOf("steps", "item_links", "meta")))
            assertTrue(tables.none { it.endsWith("_old") || it == "_idmap" })
        }
    }
}
