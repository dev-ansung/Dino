package dev.ansung.dino.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "follow_ups")
data class FollowUpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fossilId: Long,
    val question: String,
    val answer: String = "",
    val truncated: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
