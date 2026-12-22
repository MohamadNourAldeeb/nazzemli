package com.nazzemli.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * من النسخة 1 (معرّفات أرقام) للنسخة 2 (معرّفات UUID + وقت التعديل + علامة الحذف + الخطوات والربط).
 * كلها SQL لحتى تنفحص بسهولة خارج أندرويد (MigrationSqlTest).
 * كل سطر بياخد معرّف جديد، والروابط بين الجداول بتنترجم عن طريق جدول مؤقت _idmap.
 * المرفقات: منحفظ اسم الملف بس بدل المسار الكامل.
 */
object Migrations {
    val SQL_1_2: List<String> = listOf(
        "CREATE TABLE _idmap(tbl TEXT NOT NULL, old INTEGER NOT NULL, new TEXT NOT NULL, PRIMARY KEY(tbl, old))",
        "INSERT INTO _idmap SELECT 'projects', id, lower(hex(randomblob(4)))||'-'||lower(hex(randomblob(2)))||'-4'||substr(lower(hex(randomblob(2))),2)||'-'||substr('89ab',abs(random())%4+1,1)||substr(lower(hex(randomblob(2))),2)||'-'||lower(hex(randomblob(6))) FROM `projects`",
        "INSERT INTO _idmap SELECT 'people', id, lower(hex(randomblob(4)))||'-'||lower(hex(randomblob(2)))||'-4'||substr(lower(hex(randomblob(2))),2)||'-'||substr('89ab',abs(random())%4+1,1)||substr(lower(hex(randomblob(2))),2)||'-'||lower(hex(randomblob(6))) FROM `people`",
        "INSERT INTO _idmap SELECT 'items', id, lower(hex(randomblob(4)))||'-'||lower(hex(randomblob(2)))||'-4'||substr(lower(hex(randomblob(2))),2)||'-'||substr('89ab',abs(random())%4+1,1)||substr(lower(hex(randomblob(2))),2)||'-'||lower(hex(randomblob(6))) FROM `items`",
        "INSERT INTO _idmap SELECT 'reminders', id, lower(hex(randomblob(4)))||'-'||lower(hex(randomblob(2)))||'-4'||substr(lower(hex(randomblob(2))),2)||'-'||substr('89ab',abs(random())%4+1,1)||substr(lower(hex(randomblob(2))),2)||'-'||lower(hex(randomblob(6))) FROM `reminders`",
        "INSERT INTO _idmap SELECT 'attachments', id, lower(hex(randomblob(4)))||'-'||lower(hex(randomblob(2)))||'-4'||substr(lower(hex(randomblob(2))),2)||'-'||substr('89ab',abs(random())%4+1,1)||substr(lower(hex(randomblob(2))),2)||'-'||lower(hex(randomblob(6))) FROM `attachments`",
        "INSERT INTO _idmap SELECT 'activity', id, lower(hex(randomblob(4)))||'-'||lower(hex(randomblob(2)))||'-4'||substr(lower(hex(randomblob(2))),2)||'-'||substr('89ab',abs(random())%4+1,1)||substr(lower(hex(randomblob(2))),2)||'-'||lower(hex(randomblob(6))) FROM `activity`",
        "DROP INDEX IF EXISTS `index_items_projectId`",
        "DROP INDEX IF EXISTS `index_items_assigneeId`",
        "DROP INDEX IF EXISTS `index_items_status`",
        "DROP INDEX IF EXISTS `index_items_deadlineAt`",
        "DROP INDEX IF EXISTS `index_reminders_itemId`",
        "DROP INDEX IF EXISTS `index_attachments_itemId`",
        "DROP INDEX IF EXISTS `index_activity_itemId`",
        "ALTER TABLE `projects` RENAME TO `projects_old`",
        "ALTER TABLE `people` RENAME TO `people_old`",
        "ALTER TABLE `items` RENAME TO `items_old`",
        "ALTER TABLE `reminders` RENAME TO `reminders_old`",
        "ALTER TABLE `attachments` RENAME TO `attachments_old`",
        "ALTER TABLE `activity` RENAME TO `activity_old`",
        "CREATE TABLE IF NOT EXISTS `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `color` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT, `phone` TEXT, `color` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `team` TEXT, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `items` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `type` TEXT NOT NULL, `status` TEXT NOT NULL, `priority` TEXT NOT NULL, `projectId` TEXT, `assigneeId` TEXT, `deadlineAt` INTEGER, `source` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `completedAt` INTEGER, `deleted` INTEGER NOT NULL, `recurrence` TEXT, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_items_projectId` ON `items` (`projectId`)",
        "CREATE INDEX IF NOT EXISTS `index_items_assigneeId` ON `items` (`assigneeId`)",
        "CREATE INDEX IF NOT EXISTS `index_items_status` ON `items` (`status`)",
        "CREATE INDEX IF NOT EXISTS `index_items_deadlineAt` ON `items` (`deadlineAt`)",
        "CREATE INDEX IF NOT EXISTS `index_items_updatedAt` ON `items` (`updatedAt`)",
        "CREATE TABLE IF NOT EXISTS `reminders` (`id` TEXT NOT NULL, `itemId` TEXT NOT NULL, `kind` TEXT NOT NULL, `offsetMinutes` INTEGER, `remindAt` INTEGER NOT NULL, `isFired` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_reminders_itemId` ON `reminders` (`itemId`)",
        "CREATE TABLE IF NOT EXISTS `attachments` (`id` TEXT NOT NULL, `itemId` TEXT NOT NULL, `kind` TEXT NOT NULL, `fileName` TEXT NOT NULL, `annotatedName` TEXT, `sha256` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_attachments_itemId` ON `attachments` (`itemId`)",
        "CREATE TABLE IF NOT EXISTS `activity` (`id` TEXT NOT NULL, `itemId` TEXT NOT NULL, `text` TEXT NOT NULL, `at` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_activity_itemId` ON `activity` (`itemId`)",
        "CREATE TABLE IF NOT EXISTS `steps` (`id` TEXT NOT NULL, `itemId` TEXT NOT NULL, `text` TEXT NOT NULL, `done` INTEGER NOT NULL, `position` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_steps_itemId` ON `steps` (`itemId`)",
        "CREATE TABLE IF NOT EXISTS `item_links` (`id` TEXT NOT NULL, `blockerId` TEXT NOT NULL, `blockedId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_item_links_blockerId` ON `item_links` (`blockerId`)",
        "CREATE INDEX IF NOT EXISTS `index_item_links_blockedId` ON `item_links` (`blockedId`)",
        "CREATE TABLE IF NOT EXISTS `meta` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))",
        "INSERT INTO projects SELECT (SELECT new FROM _idmap WHERE tbl='projects' AND old=o.id), name, color, isArchived, createdAt, createdAt, 0 FROM projects_old o",
        "INSERT INTO people SELECT (SELECT new FROM _idmap WHERE tbl='people' AND old=o.id), name, role, phone, color, isActive, (CAST(strftime('%s','now') AS INTEGER)*1000), 0, NULL FROM people_old o",
        "INSERT INTO items SELECT (SELECT new FROM _idmap WHERE tbl='items' AND old=o.id), title, notes, type, status, priority, (SELECT new FROM _idmap WHERE tbl='projects' AND old=o.projectId), (SELECT new FROM _idmap WHERE tbl='people' AND old=o.assigneeId), deadlineAt, source, createdAt, max(updatedAt, createdAt), completedAt, 0, NULL FROM items_old o",
        "INSERT INTO reminders SELECT (SELECT new FROM _idmap WHERE tbl='reminders' AND old=o.id), (SELECT new FROM _idmap WHERE tbl='items' AND old=o.itemId), kind, offsetMinutes, remindAt, isFired, (CAST(strftime('%s','now') AS INTEGER)*1000), 0 FROM reminders_old o WHERE o.itemId IN (SELECT id FROM items_old)",
        "INSERT INTO attachments SELECT (SELECT new FROM _idmap WHERE tbl='attachments' AND old=o.id), (SELECT new FROM _idmap WHERE tbl='items' AND old=o.itemId), kind, replace(filePath, rtrim(filePath, replace(filePath, '/', '')), ''), CASE WHEN annotatedPath IS NULL THEN NULL ELSE replace(annotatedPath, rtrim(annotatedPath, replace(annotatedPath, '/', '')), '') END, '', createdAt, createdAt, 0 FROM attachments_old o WHERE o.itemId IN (SELECT id FROM items_old)",
        "INSERT INTO activity SELECT (SELECT new FROM _idmap WHERE tbl='activity' AND old=o.id), (SELECT new FROM _idmap WHERE tbl='items' AND old=o.itemId), text, at, at, 0 FROM activity_old o WHERE o.itemId IN (SELECT id FROM items_old)",
        "DROP TABLE `projects_old`",
        "DROP TABLE `people_old`",
        "DROP TABLE `items_old`",
        "DROP TABLE `reminders_old`",
        "DROP TABLE `attachments_old`",
        "DROP TABLE `activity_old`",
        "DROP TABLE _idmap"
    )

    val M1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            SQL_1_2.forEach { db.execSQL(it) }
        }
    }
}
