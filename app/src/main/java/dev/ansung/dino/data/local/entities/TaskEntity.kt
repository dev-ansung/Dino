package dev.ansung.dino.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TaskStatus {
    PENDING, PROCESSING, COMPLETED, FAILED
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expertId: Long,
    val imagePath: String,
    val status: TaskStatus,
    val createdAt: Long = System.currentTimeMillis()
)
