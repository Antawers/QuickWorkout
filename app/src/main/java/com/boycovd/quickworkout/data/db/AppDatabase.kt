package com.boycovd.quickworkout.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackerItemEntity::class,
        ItemGoalEntity::class,
        EntryEntity::class,
        WeightEntryEntity::class,
        WorkoutPlanItemEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackerDao(): TrackerDao
    abstract fun entryDao(): EntryDao
    abstract fun weightDao(): WeightDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `weight_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, " +
                        "`weightKg` REAL NOT NULL, " +
                        "`recordedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_weight_entries_epochDay` " +
                        "ON `weight_entries` (`epochDay`)",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `tracker_items` ADD COLUMN `equipment` TEXT NOT NULL DEFAULT 'NONE'",
                )
                db.execSQL("ALTER TABLE `tracker_items` ADD COLUMN `defaultWeightKg` REAL")
                db.execSQL(
                    "ALTER TABLE `entries` ADD COLUMN `equipment` TEXT NOT NULL DEFAULT 'NONE'",
                )
                db.execSQL("ALTER TABLE `entries` ADD COLUMN `weightKg` REAL")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `workout_plan_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`itemId` INTEGER NOT NULL, " +
                        "`sets` INTEGER NOT NULL, " +
                        "`target` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_plan_items_itemId` " +
                        "ON `workout_plan_items` (`itemId`)",
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "quickworkout.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
        }
    }
}
