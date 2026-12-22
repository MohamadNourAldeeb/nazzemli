package com.nazzemli.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Project::class, Person::class, Item::class, Reminder::class, Attachment::class, Activity::class,
        Step::class, ItemLink::class, Meta::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projects(): ProjectDao
    abstract fun people(): PersonDao
    abstract fun items(): ItemDao
    abstract fun reminders(): ReminderDao
    abstract fun attachments(): AttachmentDao
    abstract fun activity(): ActivityDao
    abstract fun steps(): StepDao
    abstract fun links(): LinkDao
    abstract fun meta(): MetaDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "nazzemli.db")
                .addMigrations(Migrations.M1_2)
                .build()
                .also { instance = it }
        }
    }
}
