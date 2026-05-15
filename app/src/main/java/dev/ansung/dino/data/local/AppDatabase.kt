package dev.ansung.dino.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.ansung.dino.data.local.dao.ExpertDao
import dev.ansung.dino.data.local.dao.FossilDao
import dev.ansung.dino.data.local.dao.TaskDao
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity

@Database(
    entities = [ExpertEntity::class, TaskEntity::class, FossilEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expertDao(): ExpertDao
    abstract fun taskDao(): TaskDao
    abstract fun fossilDao(): FossilDao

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
    }
}
