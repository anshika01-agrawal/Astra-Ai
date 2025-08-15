package com.example.aisecretary.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.aisecretary.data.local.database.converters.DateConverter
import com.example.aisecretary.data.local.database.dao.MemoryDao
import com.example.aisecretary.data.local.database.dao.MemoryFactDao
import com.example.aisecretary.data.local.database.dao.MessageDao
import com.example.aisecretary.data.local.database.dao.TaskDao
import com.example.aisecretary.data.model.Message
import com.example.aisecretary.data.model.MemoryFact
import com.example.aisecretary.data.model.Task

@Database(
    entities = [Message::class, MemoryFact::class, Task::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(DateConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun memoryFactDao(): MemoryFactDao
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Migration from version 1 to 2
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Recreate memory_facts table with the index
                // First, create a backup of existing data
                database.execSQL("CREATE TABLE IF NOT EXISTS `memory_facts_backup` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
                database.execSQL("INSERT INTO `memory_facts_backup` SELECT * FROM `memory_facts`")
                
                // Drop the old table
                database.execSQL("DROP TABLE IF EXISTS `memory_facts`")
                
                // Create the new table with the index
                database.execSQL("CREATE TABLE IF NOT EXISTS `memory_facts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_facts_key` ON `memory_facts` (`key`)")
                
                // Restore the data
                database.execSQL("INSERT INTO `memory_facts` SELECT * FROM `memory_facts_backup`")
                
                // Drop the backup table
                database.execSQL("DROP TABLE IF EXISTS `memory_facts_backup`")
            }
        }

        // Migration from version 2 to 3
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create tasks table
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `due_date` INTEGER,
                        `completed` INTEGER NOT NULL DEFAULT 0,
                        `created_at` INTEGER NOT NULL
                    )
                """)
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}