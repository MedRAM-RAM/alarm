package com.example.data.local

import android.content.Context
import android.os.UserManager
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AlarmEntity::class, WakeHistoryEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao

    companion object {
        const val NAME = "fajr_alarm_database"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN maxSnoozes INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE alarms ADD COLUMN skippedUntilMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN snoozedUntilMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE alarms ADD COLUMN snoozeCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE alarms ADD COLUMN nextTriggerMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE alarms ADD COLUMN deleteAfterUse INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE alarms ADD COLUMN fajrOffset INTEGER")
        }

        fun getInstance(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: open(context.applicationContext).also { INSTANCE = it }
        }

        internal fun open(app: Context): AppDatabase =
            Room.databaseBuilder(storageContext(app), AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()

        /** Device-protected storage, so alarms can ring after a reboot before the phone is first unlocked. */
        private fun storageContext(app: Context): Context {
            val deviceProtected = app.createDeviceProtectedStorageContext()
            if (deviceProtected.getDatabasePath(NAME).exists()) return deviceProtected
            // Creating an empty database here would hide the one that still waits to be moved.
            check(app.getSystemService(UserManager::class.java).isUserUnlocked) { "Alarms not moved yet" }
            if (!app.getDatabasePath(NAME).exists()) return deviceProtected
            return if (deviceProtected.moveDatabaseFrom(app, NAME)) deviceProtected else app
        }
    }
}
