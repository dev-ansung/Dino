package dev.ansung.dino.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import dev.ansung.dino.data.local.dao.ExpertDao
import dev.ansung.dino.data.local.dao.FossilDao
import dev.ansung.dino.data.local.dao.TaskDao
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity

@Database(
    entities = [ExpertEntity::class, TaskEntity::class, FossilEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expertDao(): ExpertDao
    abstract fun taskDao(): TaskDao
    abstract fun fossilDao(): FossilDao
}
