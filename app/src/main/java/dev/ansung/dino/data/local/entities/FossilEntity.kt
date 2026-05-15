package dev.ansung.dino.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fossils")
data class FossilEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val responseContent: String,
    val truncated: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
