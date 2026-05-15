package dev.ansung.dino.data.local

import androidx.room.TypeConverter
import dev.ansung.dino.data.local.entities.TaskStatus

class Converters {
    @TypeConverter
    fun fromTaskStatus(status: TaskStatus): String = status.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus = TaskStatus.valueOf(value)
}
