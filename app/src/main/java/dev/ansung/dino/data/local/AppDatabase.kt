package dev.ansung.dino.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.ansung.dino.data.local.dao.ExpertDao
import dev.ansung.dino.data.local.dao.FollowUpDao
import dev.ansung.dino.data.local.dao.FossilDao
import dev.ansung.dino.data.local.dao.TaskDao
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.data.local.entities.FollowUpEntity
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity

@Database(
    entities = [ExpertEntity::class, TaskEntity::class, FossilEntity::class, FollowUpEntity::class],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expertDao(): ExpertDao
    abstract fun taskDao(): TaskDao
    abstract fun fossilDao(): FossilDao
    abstract fun followUpDao(): FollowUpDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE experts ADD COLUMN memoryEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE experts ADD COLUMN memoryLimit INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Room stored enums as ordinals by default; convert to string names
                db.execSQL("UPDATE tasks SET status = 'PENDING' WHERE status = '0'")
                db.execSQL("UPDATE tasks SET status = 'PROCESSING' WHERE status = '1'")
                db.execSQL("UPDATE tasks SET status = 'COMPLETED' WHERE status = '2'")
                db.execSQL("UPDATE tasks SET status = 'FAILED' WHERE status = '3'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE fossils ADD COLUMN truncated INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS follow_ups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fossilId INTEGER NOT NULL,
                        question TEXT NOT NULL,
                        answer TEXT NOT NULL DEFAULT '',
                        truncated INTEGER NOT NULL DEFAULT 0,
                        timestamp INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Recreate experts table without iconResId
                db.execSQL("""
                    CREATE TABLE experts_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        systemPrompt TEXT NOT NULL,
                        memoryEnabled INTEGER NOT NULL DEFAULT 0,
                        memoryLimit INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                db.execSQL("INSERT INTO experts_new (id, name, systemPrompt, memoryEnabled, memoryLimit) SELECT id, name, systemPrompt, memoryEnabled, memoryLimit FROM experts")
                db.execSQL("DROP TABLE experts")
                db.execSQL("ALTER TABLE experts_new RENAME TO experts")
            }
        }
    }
}
