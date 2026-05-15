package dev.ansung.dino.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "experts")
data class ExpertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val systemPrompt: String,
    val iconResId: Int,
    val memoryEnabled: Boolean = false,
    val memoryLimit: Int = 0  // 0 = infinite
)
